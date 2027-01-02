package ranarth.kagiri.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import ranarth.kagiri.ui.theme.KagiriDisplayFontFamily
import ranarth.kagiri.ui.theme.LocalKagiriColors

@Composable
fun SourceIcon(
    name: String,
    iconUrl: String?,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalKagiriColors.current
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(colors.glassSurface.copy(alpha = 0.34f))
            .border(0.75.dp, colors.glassBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (iconUrl.isNullOrBlank()) {
            SourceIconFallback(name, size)
        } else {
            SubcomposeAsyncImage(
                model = iconUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = { SourceIconFallback(name, size) },
                error = { SourceIconFallback(name, size) },
            )
        }
    }
}

@Composable
private fun SourceIconFallback(name: String, size: Dp) {
    val colors = LocalKagiriColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                colors.solidInLight(
                    Brush.linearGradient(listOf(colors.secondaryContainer, colors.primary)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.take(1).uppercase().ifBlank { "?" },
            color = Color(0xFFF5F7FF),
            fontFamily = KagiriDisplayFontFamily,
            fontSize = (size.value * 0.42f).sp,
            lineHeight = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
