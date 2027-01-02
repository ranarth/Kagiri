package ranarth.kagiri.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .semantics {
                contentDescription = languageName
                this.selected = selected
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
                if (selected) {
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
            .border(0.75.dp, if (selected) colors.activeBorder else colors.glassBorder, shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected) {
            Icon(
                KagiriIcons.Check,
                contentDescription = null,
                tint = if (colors.isDark) colors.cyan else colors.onPrimaryAction,
                modifier = Modifier.size(14.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(width = 26.dp, height = 18.dp)
                .clip(RoundedCornerShape(4.dp))
                .border(0.5.dp, colors.glassBorder, RoundedCornerShape(4.dp))
                .alpha(if (selected) 1f else 0.45f),
        ) {
            FlagCanvas(code = code, modifier = Modifier.matchParentSize())
        }
    }
}

@Composable
private fun FlagCanvas(code: String, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (code.uppercase()) {
            "JP", "JA" -> {
                drawRect(Color.White)
                drawCircle(Color(0xFFBC002D), radius = h * 0.3f, center = center)
            }
            "EN" -> {
                drawRect(Color(0xFF012169))
                drawLine(Color.White, Offset(0f, 0f), Offset(w, h), strokeWidth = h * 0.22f)
                drawLine(Color.White, Offset(w, 0f), Offset(0f, h), strokeWidth = h * 0.22f)
                drawLine(Color(0xFFC8102E), Offset(0f, 0f), Offset(w, h), strokeWidth = h * 0.09f)
                drawLine(Color(0xFFC8102E), Offset(w, 0f), Offset(0f, h), strokeWidth = h * 0.09f)
                drawRect(Color.White, topLeft = Offset(w * 0.38f, 0f), size = androidx.compose.ui.geometry.Size(w * 0.24f, h))
                drawRect(Color.White, topLeft = Offset(0f, h * 0.34f), size = androidx.compose.ui.geometry.Size(w, h * 0.32f))
                drawRect(Color(0xFFC8102E), topLeft = Offset(w * 0.43f, 0f), size = androidx.compose.ui.geometry.Size(w * 0.14f, h))
                drawRect(Color(0xFFC8102E), topLeft = Offset(0f, h * 0.42f), size = androidx.compose.ui.geometry.Size(w, h * 0.16f))
            }
            "ZH" -> {
                drawRect(Color(0xFFDE2910))
                drawCircle(Color(0xFFFFDE00), radius = h * 0.16f, center = Offset(w * 0.22f, h * 0.28f))
                listOf(0.42f to 0.14f, 0.48f to 0.3f, 0.48f to 0.48f, 0.42f to 0.62f).forEach { (x, y) ->
                    drawCircle(Color(0xFFFFDE00), radius = h * 0.07f, center = Offset(w * x, h * y))
                }
            }
            "KO" -> {
                drawRect(Color.White)
                drawArc(Color(0xFFCD2E3A), startAngle = 180f, sweepAngle = 180f, useCenter = true,
                    topLeft = Offset(w / 2 - h * 0.32f, h / 2 - h * 0.32f),
                    size = androidx.compose.ui.geometry.Size(h * 0.64f, h * 0.64f))
                drawArc(Color(0xFF0047A0), startAngle = 0f, sweepAngle = 180f, useCenter = true,
                    topLeft = Offset(w / 2 - h * 0.32f, h / 2 - h * 0.32f),
                    size = androidx.compose.ui.geometry.Size(h * 0.64f, h * 0.64f))
                drawCircle(Color(0xFFCD2E3A), radius = h * 0.16f, center = Offset(w / 2 - h * 0.16f, h / 2))
                drawCircle(Color(0xFF0047A0), radius = h * 0.16f, center = Offset(w / 2 + h * 0.16f, h / 2))
                val trigram = Color(0xFF111111)
                val barW = w * 0.16f
                val barH = h * 0.055f
                listOf(0.10f to 0.16f, 0.74f to 0.16f, 0.10f to 0.66f, 0.74f to 0.66f)
                    .forEach { (x, y) ->
                        repeat(3) { row ->
                            drawRect(
                                trigram,
                                topLeft = Offset(w * x, h * y + row * h * 0.09f),
                                size = androidx.compose.ui.geometry.Size(barW, barH),
                            )
                        }
                    }
            }
            "ID" -> {
                drawRect(Color(0xFFE70011), size = androidx.compose.ui.geometry.Size(w, h / 2))
                drawRect(Color.White, topLeft = Offset(0f, h / 2), size = androidx.compose.ui.geometry.Size(w, h / 2))
            }
            else -> {
                drawRect(Color(0xFF3A3A3C))
            }
        }
    }
}

