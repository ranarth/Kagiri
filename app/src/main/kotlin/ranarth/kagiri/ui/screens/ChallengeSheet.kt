package ranarth.kagiri.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ranarth.kagiri.sources.ChallengeDetection
import ranarth.kagiri.sources.ChallengeOutcome
import ranarth.kagiri.sources.PresentedChallenge
import ranarth.kagiri.sources.harvestWebViewCookies
import ranarth.kagiri.sources.webViewCookieValue
import ranarth.kagiri.ui.components.KagiriGlassSurface
import ranarth.kagiri.ui.components.KagiriIcons
import ranarth.kagiri.ui.components.KagiriPrimaryButton
import ranarth.kagiri.ui.components.KagiriSecondaryButton
import ranarth.kagiri.ui.theme.LocalKagiriColors
import ranarth.kagiri.ui.tr

@Composable
fun KagiriChallengeSheet(
    presented: PresentedChallenge,
    userAgent: String,
    onFinish: (ChallengeOutcome) -> Unit,
) {
    val colors = LocalKagiriColors.current
    val context = LocalContext.current
    val ask = presented.ask
    var finished by remember(presented.id) { mutableStateOf(false) }
    var currentUrl by remember(presented.id) { mutableStateOf(ask.url) }
    var sawChallengePage by remember(presented.id) { mutableStateOf(false) }
    var passedAtMs by remember(presented.id) { mutableLongStateOf(0L) }
    var remainingSeconds by remember(presented.id) {
        mutableLongStateOf(
            ((presented.deadlineMs - System.currentTimeMillis()) / 1_000L)
                .coerceAtLeast(0L),
        )
    }
    val initialClearance = remember(presented.id) {
        webViewCookieValue(ask.url, "cf_clearance")
    }

    fun finish(outcome: ChallengeOutcome) {
        if (finished) return
        finished = true
        if (outcome == ChallengeOutcome.SOLVED) {
            harvestWebViewCookies(context, ask.sourceId, currentUrl)
            harvestWebViewCookies(context, ask.sourceId, ask.url)
        }
        onFinish(outcome)
    }

    BackHandler { finish(ChallengeOutcome.CANCELLED) }

    LaunchedEffect(presented.id) {
        while (!finished) {
            val now = System.currentTimeMillis()
            remainingSeconds = ((presented.deadlineMs - now) / 1_000L).coerceAtLeast(0L)
            if (now >= presented.deadlineMs) {
                finish(ChallengeOutcome.TIMED_OUT)
                break
            }
            val clearance = webViewCookieValue(currentUrl, "cf_clearance")
                ?: webViewCookieValue(ask.url, "cf_clearance")
            val freshClearance = clearance != null && clearance != initialClearance
            val passedWithClearance = passedAtMs > 0L && clearance != null
            val passedAfterChallenge = sawChallengePage && passedAtMs > 0L &&
                now - passedAtMs >= 2_500L
            if (freshClearance || passedWithClearance || passedAfterChallenge) {
                finish(ChallengeOutcome.SOLVED)
                break
            }
            delay(500L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.backgroundDeep)
            .statusBarsPadding(),
    ) {
        KagiriGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(24.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.glassSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            KagiriIcons.Globe,
                            contentDescription = null,
                            tint = colors.cyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                    ) {
                        Text(
                            text = tr("Cloudflare verification"),
                            color = colors.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = listOf(ask.sourceName, ask.host)
                                .filter { it.isNotBlank() }
                                .distinct()
                                .joinToString(" · "),
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = tr("%s s left").format(remainingSeconds),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tr(
                        "This source asked for a browser check. Finish it below and " +
                            "Kagiri will retry your request automatically.",
                    ),
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    KagiriSecondaryButton(
                        text = tr("Cancel"),
                        onClick = { finish(ChallengeOutcome.CANCELLED) },
                        modifier = Modifier.weight(1f),
                    )
                    KagiriPrimaryButton(
                        text = tr("Done — retry"),
                        onClick = { finish(ChallengeOutcome.SOLVED) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            KagiriWebPageScreen(
                request = WebPageRequest(
                    url = ask.url,
                    title = ask.sourceName,
                    sourceId = ask.sourceId,
                ),
                userAgent = userAgent,
                onClose = { finish(ChallengeOutcome.CANCELLED) },
                embedded = true,
                onPageFinished = { url, title ->
                    currentUrl = url
                    if (ChallengeDetection.isChallengeTitle(title, url)) {
                        sawChallengePage = true
                        passedAtMs = 0L
                    } else if (passedAtMs == 0L) {
                        passedAtMs = System.currentTimeMillis()
                    }
                },
            )
        }
    }
}
