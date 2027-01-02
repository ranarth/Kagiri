package ranarth.kagiri.sources

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object KagiriChallengeSolver {

    private val _presented = MutableStateFlow<PresentedChallenge?>(null)
    val presented: StateFlow<PresentedChallenge?> = _presented.asStateFlow()

    private val gate = ChallengeGate(presenter = { _presented.value = it })

    fun solveBlocking(ask: ChallengeAsk): ChallengeOutcome = gate.solveBlocking(ask)

    fun setHostAvailable(available: Boolean) = gate.setHostAvailable(available)

    fun finish(id: Long, outcome: ChallengeOutcome) = gate.complete(id, outcome)

    fun noteStillChallenged(ask: ChallengeAsk) = gate.noteStillChallenged(ask)

    fun noteRetrySucceeded(ask: ChallengeAsk) = gate.noteRetrySucceeded(ask)
}
