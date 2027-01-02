package ranarth.kagiri.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ranarth.kagiri.R
import ranarth.kagiri.ui.theme.LocalKagiriColors

@Composable
fun KagiriLogo(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val shape = RoundedCornerShape(percent = 24)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFFFFFFF), Color(0xFFE3E9F7)),
                ),
            )
            .border(0.75.dp, Color(0xFFC7D2EA), shape)
            .padding(size * 0.13f),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.kagiri_logo),
            contentDescription = "Kagiri",
            contentScale = ContentScale.Fit,
            modifier = Modifier.matchParentSize(),
        )
    }
}

@Composable
fun OcrFlagChip(
    languageName: String,
    code: String,
    downloaded: Boolean,
    modifier: Modifier = Modifier,
    selected: Boolean = downloaded,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalKagiriColors.current
    val effectiveSelected = selected && downloaded
    val shape = RoundedCornerShape(percent = 50)
    Row(
        modifier = modifier
            .semantics {
                contentDescription = languageName
                this.selected = effectiveSelected
            }
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .background(
                if (effectiveSelected) {
                    colors.primaryActionBrush()
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            colors.glassSurface.copy(alpha = 0.35f),
                            colors.glassSurface.copy(alpha = 0.35f),
                        ),
                    )
                },
            )
            .border(0.75.dp, if (effectiveSelected) colors.activeBorder else colors.glassBorder, shape)
            .height(32.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (effectiveSelected) {
            Icon(
                KagiriIcons.Check,
                contentDescription = null,
                tint = colors.onPrimaryAction,
                modifier = Modifier.size(14.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(width = 20.dp, height = 14.dp)
                .clip(RoundedCornerShape(3.dp))
                .border(1.dp, colors.onSurface.copy(alpha = 0.20f), RoundedCornerShape(3.dp))
                .alpha(if (effectiveSelected) 1f else 0.45f),
        ) {
            FlagCanvas(code = code, modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
private fun FlagCanvas(code: String, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.width / 20f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(color: Color, x1: Float, y1: Float, x2: Float, y2: Float, width: Float) {
            drawLine(color, p(x1, y1), p(x2, y2), strokeWidth = width * u)
        }
        when (code.uppercase()) {
            "JP", "JA" -> {
                drawRect(Color.White)
                drawCircle(Color(0xFFBC002D), radius = 4f * u, center = p(10f, 7f))
            }
            "EN" -> {
                val clip = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            Rect(0f, 0f, size.width, size.height),
                            androidx.compose.ui.geometry.CornerRadius(u, u),
                        ),
                    )
                }
                clipPath(clip) {
                    drawRect(Color(0xFF012169))
                    line(Color.White, 0f, 0f, 20f, 14f, 2.6f)
                    line(Color.White, 20f, 0f, 0f, 14f, 2.6f)
                    line(Color(0xFFC8102E), 0f, 0f, 20f, 14f, 1.2f)
                    line(Color(0xFFC8102E), 20f, 0f, 0f, 14f, 1.2f)
                    line(Color.White, 10f, 0f, 10f, 14f, 4f)
                    line(Color.White, 0f, 7f, 20f, 7f, 4f)
                    line(Color(0xFFC8102E), 10f, 0f, 10f, 14f, 2.4f)
                    line(Color(0xFFC8102E), 0f, 7f, 20f, 7f, 2.4f)
                }
            }
            "ZH" -> {
                drawRect(Color(0xFFDE2910))
                val star = Path().apply {
                    val points = listOf(
                        4f to 2f, 4.5f to 3.5f, 6f to 3.5f, 4.8f to 4.4f, 5.2f to 5.9f,
                        4f to 5f, 2.8f to 5.9f, 3.2f to 4.4f, 2f to 3.5f, 3.5f to 3.5f,
                    )
                    moveTo(points[0].first * u, points[0].second * u)
                    points.drop(1).forEach { (x, y) -> lineTo(x * u, y * u) }
                    close()
                }
                drawPath(star, Color(0xFFFFDE00))
                listOf(7.4f to 2.2f, 8.5f to 3.4f, 8.3f to 5f, 7.1f to 6.1f).forEach { (x, y) ->
                    drawCircle(Color(0xFFFFDE00), radius = 0.55f * u, center = p(x, y))
                }
            }
            "KO" -> {
                drawRect(Color.White)
                drawCircle(Color(0xFFCD2E3A), radius = 3.2f * u, center = p(10f, 7f))
                val blue = Path().apply {
                    moveTo(6.8f * u, 7f * u)
                    arcTo(Rect(6.8f * u, 3.8f * u, 13.2f * u, 10.2f * u), 180f, -180f, false)
                    arcTo(Rect(10f * u, 5.4f * u, 13.2f * u, 8.6f * u), 0f, 180f, false)
                    arcTo(Rect(6.8f * u, 5.4f * u, 10f * u, 8.6f * u), 0f, -180f, false)
                    close()
                }
                drawPath(blue, Color(0xFF0047A0))
                val trigram = Color(0xFF111111)
                listOf(
                    Triple(3.2f, 3.2f, 5.3f to 1.7f), Triple(3.8f, 4f, 5.9f to 2.5f),
                    Triple(4.4f, 4.8f, 6.5f to 3.3f),
                    Triple(14.7f, 10.7f, 16.8f to 9.2f), Triple(15.3f, 11.5f, 17.4f to 10f),
                    Triple(14.1f, 9.9f, 16.2f to 8.4f),
                    Triple(14.7f, 1.7f, 16.8f to 3.2f), Triple(14.1f, 2.5f, 16.2f to 4f),
                    Triple(13.5f, 3.3f, 15.6f to 4.8f),
                    Triple(3.2f, 10.8f, 5.3f to 12.3f), Triple(3.8f, 10f, 5.9f to 11.5f),
                    Triple(4.4f, 9.2f, 6.5f to 10.7f),
                ).forEach { (x1, y1, end) -> line(trigram, x1, y1, end.first, end.second, 0.7f) }
            }
            "ID" -> {
                drawRect(Color(0xFFE70011), size = Size(size.width, size.height / 2))
                drawRect(
                    Color.White,
                    topLeft = Offset(0f, size.height / 2),
                    size = Size(size.width, size.height / 2),
                )
            }
            else -> drawRect(Color(0xFF3A3A3C))
        }
    }
}
