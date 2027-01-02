package ranarth.kagiri.sources

import java.util.concurrent.atomic.AtomicLong

enum class ChallengeVerdict { NONE, CHALLENGE, BLOCKED }

enum class ChallengeOutcome { SOLVED, CANCELLED, TIMED_OUT, UNAVAILABLE, COOLDOWN }

data class ChallengeAsk(
    val sourceId: String,
    val sourceName: String,
    val url: String,
) {
    val host: String = url.substringAfter("://", url)
        .substringBefore('/').substringBefore('?').substringBefore('#')
        .substringAfter('@').substringBefore(':').lowercase()
    val key: String = "$sourceId|$host"
}

data class PresentedChallenge(
    val id: Long,
    val ask: ChallengeAsk,
    val deadlineMs: Long,
)

object ChallengeDetection {

    private val strongMarkers = listOf(
        "/cdn-cgi/challenge-platform/",
        "cdn-cgi/challenge-platform",
        "__cf_chl",
        "cf-chl-",
        "cf_chl_",
        "challenge-platform",
        "cf-turnstile",
        "challenges.cloudflare.com/turnstile",
        "cf-wrapper",
        "challenge-error-text",
        "attention required! | cloudflare",
        "cloudflare ray id",
    )

    private val weakPhrases = listOf(
        "just a moment",
        "checking your browser",
        "verify you are human",
        "attention required",
        "enable javascript and cookies to continue",
        "performing security verification",
    )

    private val blockedMarkers = listOf(
        "error 1020",
        "error 1015",
        "sorry, you have been blocked",
        "you have been blocked",
    )

    fun classify(
        status: Int,
        headers: Map<String, String>,
        body: String?,
        expectImage: Boolean = false,
    ): ChallengeVerdict {
        if (status != 403 && status != 429 && status != 503) return ChallengeVerdict.NONE
        val normalized = headers.entries.associate { (name, value) ->
            name.lowercase() to value.lowercase()
        }
        val mitigated = normalized["cf-mitigated"]?.contains("challenge") == true
        val serverCloudflare = normalized["server"]?.contains("cloudflare") == true
        val hasRay = !normalized["cf-ray"].isNullOrBlank()
        val text = body?.take(262_144)?.lowercase().orEmpty()

        if (text.isNotBlank() && !mitigated &&
            blockedMarkers.any { it in text } &&
            (serverCloudflare || "cloudflare" in text)
        ) {
            return ChallengeVerdict.BLOCKED
        }
        if (mitigated) return ChallengeVerdict.CHALLENGE
        if (text.isBlank()) {
            val htmlInsteadOfImage = expectImage && status != 429 && serverCloudflare &&
                normalized["content-type"]?.startsWith("text/html") == true
            return if (htmlInsteadOfImage) {
                ChallengeVerdict.CHALLENGE
            } else {
                ChallengeVerdict.NONE
            }
        }
        if (strongMarkers.any { it in text }) return ChallengeVerdict.CHALLENGE
        if (status == 429) return ChallengeVerdict.NONE
        val corroborated = serverCloudflare || hasRay || "cloudflare" in text
        return if (corroborated && weakPhrases.any { it in text }) {
            ChallengeVerdict.CHALLENGE
        } else {
            ChallengeVerdict.NONE
        }
    }

    fun isChallengeTitle(title: String, url: String): Boolean {
        val lowerTitle = title.lowercase()
        return "just a moment" in lowerTitle ||
            "attention required" in lowerTitle ||
            "verify you are human" in lowerTitle ||
            "security verification" in lowerTitle ||
            "/cdn-cgi/challenge" in url.lowercase()
    }
}

/**
 * Serializes interactive solves: concurrent asks for one source+host share a
 * single solve, other sources queue FIFO, and only one sheet is presented at
 * a time. Callers block on their own thread; the UI completes the presented
 * solve. Without a foreground host the ask waits in queue until its deadline.
 */
class ChallengeGate(
    private val clock: () -> Long = System::currentTimeMillis,
    private val budgetMs: Long = DEFAULT_BUDGET_MS,
    private val cancelCooldownMs: Long = 30_000L,
    private val timeoutCooldownMs: Long = 120_000L,
    private val stillChallengedCooldownMs: Long = 300_000L,
    private val presenter: (PresentedChallenge?) -> Unit = {},
) {
    private class SharedSolve(
        val id: Long,
        val ask: ChallengeAsk,
        val deadlineMs: Long,
    ) {
        var outcome: ChallengeOutcome? = null
        var presented: Boolean = false
        var waiters: Int = 0
    }

    private val lock = Object()
    private val ids = AtomicLong(1L)
    private val inFlight = mutableMapOf<String, SharedSolve>()
    private val queue = ArrayDeque<SharedSolve>()
    private val cooldownUntil = mutableMapOf<String, Long>()
    private var active: SharedSolve? = null
    private var hostAvailable: Boolean = false
    private var presentedState: PresentedChallenge? = null

    fun setHostAvailable(available: Boolean) {
        val event = synchronized(lock) {
            hostAvailable = available
            maybePresentLocked()
        }
        event?.invoke()
    }

    fun solveBlocking(ask: ChallengeAsk): ChallengeOutcome {
        val (shared, event) = synchronized(lock) {
            val existing = inFlight[ask.key]
            if (existing != null && existing.outcome == null) {
                existing.waiters++
                existing to null
            } else if ((cooldownUntil[ask.key] ?: 0L) > clock()) {
                return ChallengeOutcome.COOLDOWN
            } else {
                val created = SharedSolve(
                    id = ids.getAndIncrement(),
                    ask = ask,
                    deadlineMs = clock() + budgetMs,
                )
                created.waiters = 1
                inFlight[ask.key] = created
                queue.addLast(created)
                created to maybePresentLocked()
            }
        }
        event?.invoke()
        try {
            while (true) {
                val (outcome, waitMs) = synchronized(lock) {
                    shared.outcome to (shared.deadlineMs - clock())
                }
                if (outcome != null) return outcome
                if (waitMs <= 0L) {
                    val expiryEvent = synchronized(lock) {
                        if (shared.outcome == null) {
                            finalizeLocked(
                                shared,
                                if (shared.presented) {
                                    ChallengeOutcome.TIMED_OUT
                                } else {
                                    ChallengeOutcome.UNAVAILABLE
                                },
                            )
                        } else {
                            null
                        }
                    }
                    expiryEvent?.invoke()
                    return synchronized(lock) {
                        shared.outcome ?: ChallengeOutcome.UNAVAILABLE
                    }
                }
                synchronized(lock) {
                    if (shared.outcome == null) lock.wait(waitMs.coerceAtMost(1_000L))
                }
            }
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            val event = synchronized(lock) {
                if (shared.waiters <= 1 && shared.outcome == null) {
                    finalizeLocked(shared, ChallengeOutcome.CANCELLED)
                } else {
                    null
                }
            }
            event?.invoke()
            return ChallengeOutcome.CANCELLED
        } finally {
            synchronized(lock) { shared.waiters = (shared.waiters - 1).coerceAtLeast(0) }
        }
    }

    fun complete(id: Long, outcome: ChallengeOutcome) {
        val event = synchronized(lock) {
            val current = active
            if (current == null || current.id != id || current.outcome != null) {
                null
            } else {
                finalizeLocked(current, outcome)
            }
        }
        event?.invoke()
    }

    fun noteStillChallenged(ask: ChallengeAsk) {
        synchronized(lock) {
            cooldownUntil[ask.key] = clock() + stillChallengedCooldownMs
        }
    }

    fun noteRetrySucceeded(ask: ChallengeAsk) {
        synchronized(lock) { cooldownUntil.remove(ask.key) }
    }

    fun cooldownRemainingMs(ask: ChallengeAsk): Long = synchronized(lock) {
        ((cooldownUntil[ask.key] ?: 0L) - clock()).coerceAtLeast(0L)
    }

    private fun finalizeLocked(
        shared: SharedSolve,
        outcome: ChallengeOutcome,
    ): (() -> Unit)? {
        shared.outcome = outcome
        queue.remove(shared)
        if (inFlight[shared.ask.key] === shared) inFlight.remove(shared.ask.key)
        if (active === shared) active = null
        when (outcome) {
            ChallengeOutcome.SOLVED -> cooldownUntil.remove(shared.ask.key)
            ChallengeOutcome.CANCELLED ->
                cooldownUntil[shared.ask.key] = clock() + cancelCooldownMs
            ChallengeOutcome.TIMED_OUT ->
                cooldownUntil[shared.ask.key] = clock() + timeoutCooldownMs
            ChallengeOutcome.UNAVAILABLE, ChallengeOutcome.COOLDOWN -> Unit
        }
        lock.notifyAll()
        return maybePresentLocked()
    }

    private fun maybePresentLocked(): (() -> Unit)? {
        if (active == null && hostAvailable) {
            val next = queue.firstOrNull { it.outcome == null && it.deadlineMs > clock() }
            if (next != null) {
                queue.remove(next)
                next.presented = true
                active = next
            }
        }
        val nextState = active?.let {
            PresentedChallenge(it.id, it.ask, it.deadlineMs)
        }
        if (nextState == presentedState) return null
        presentedState = nextState
        return { presenter(nextState) }
    }

    companion object {
        const val DEFAULT_BUDGET_MS: Long = 180_000L
    }
}
