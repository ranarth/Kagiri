package ranarth.kagiri.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.maxBitmapSize
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size

/**
 * Cover/icon/background image decoded at display size, never source size.
 * A bare AsyncImage(model = url) can decode a multi-megapixel cover for a
 * 100 dp card; with a 256 MB heap a grid of those is an OOM.
 */
@Composable
fun rememberBoundedImageRequest(data: Any, widthPx: Int, heightPx: Int): ImageRequest {
    val context = LocalContext.current
    val width = widthPx.coerceIn(1, 1280)
    val height = heightPx.coerceIn(1, 1920)
    return remember(context, data, width, height) {
        ImageRequest.Builder(context)
            .data(data)
            .size(Size(width, height))
            .scale(Scale.FILL)
            .precision(Precision.EXACT)
            .maxBitmapSize(Size(width, height))
            .build()
    }
}

@Composable
fun BoundedAsyncImage(
    data: Any,
    widthPx: Int,
    heightPx: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alpha: Float = 1f,
) {
    if (widthPx <= 0 || heightPx <= 0) return
    AsyncImage(
        model = rememberBoundedImageRequest(data, widthPx, heightPx),
        contentDescription = contentDescription,
        contentScale = contentScale,
        alpha = alpha,
        modifier = modifier,
    )
}
