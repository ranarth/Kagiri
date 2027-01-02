package ranarth.kagiri.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import java.io.File
import java.security.MessageDigest
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Request
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.images.KagiriImageBounds
import ranarth.kagiri.images.KagiriImageLane
import ranarth.kagiri.images.imageResponseMayBeCached

// Kagiri's own tiled page renderer: pages decode by region at native
// resolution for the visible area only, so tall webtoon strips are never
// shrunk to a bitmap cap and pinch zoom re-decodes sharper tiles instead of
// upscaling. Anything region decoding cannot handle falls back to Coil.

internal data class PageTileKey(
    val path: String,
    val left: Int,
    val top: Int,
    val sample: Int,
    val argb: Boolean,
)

/** Byte-capped LRU; entries in use are reference counted and never recycled. */
internal class PageTileCache<V>(
    private val maxBytes: Long,
    private val sizeOf: (V) -> Long,
    private val recycle: (V) -> Unit,
) {
    private class Entry<V>(val value: V, val bytes: Long, var refs: Int)

    private val entries = LinkedHashMap<PageTileKey, Entry<V>>(16, 0.75f, true)
    private var totalBytes = 0L

    @Synchronized
    fun acquire(key: PageTileKey, decode: () -> V?): V? {
        entries[key]?.let {
            it.refs++
            return it.value
        }
        val value = decode() ?: return null
        val bytes = sizeOf(value)
        entries[key] = Entry(value, bytes, 1)
        totalBytes += bytes
        trim()
        return value
    }

    @Synchronized
    fun release(key: PageTileKey) {
        val entry = entries[key] ?: return
        if (entry.refs > 0) entry.refs--
        trim()
    }

    @Synchronized
    fun trimTo(bytes: Long) {
        val iterator = entries.entries.iterator()
        while (iterator.hasNext() && totalBytes > bytes) {
            val entry = iterator.next()
            if (entry.value.refs == 0) {
                totalBytes -= entry.value.bytes
                recycle(entry.value.value)
                iterator.remove()
            }
        }
    }

    @Synchronized
    fun cachedBytes(): Long = totalBytes

    @Synchronized
    fun size(): Int = entries.size

    private fun trim() {
        if (totalBytes <= maxBytes) return
        val iterator = entries.entries.iterator()
        while (iterator.hasNext() && totalBytes > maxBytes) {
            val entry = iterator.next()
            if (entry.value.refs == 0) {
                totalBytes -= entry.value.bytes
                recycle(entry.value.value)
                iterator.remove()
            }
        }
    }
}

private val sharedTileCache = PageTileCache<Bitmap>(
    maxBytes = KagiriImageBounds.tileCacheBytes(Runtime.getRuntime().maxMemory()),
    sizeOf = { it.allocationByteCount.toLong() },
    recycle = { if (!it.isRecycled) it.recycle() },
)

/**
 * Power-of-two sample for a display scale (screen px per image px). Decoded
 * resolution stays at or just above what is on screen; zooming in lowers the
 * sample back to 1, i.e. native pixels.
 */
/** Drops unreferenced tiles under memory pressure; visible tiles stay. */
internal fun trimPageTileCache(level: Int) {
    when {
        level >= 80 -> sharedTileCache.trimTo(0)
        level >= 15 -> sharedTileCache.trimTo(sharedTileCache.cachedBytes() / 2)
        level >= 10 -> sharedTileCache.trimTo(sharedTileCache.cachedBytes() * 3 / 4)
    }
}

internal fun tileSampleSize(displayScale: Float): Int {
    if (displayScale <= 0f) return 1
    var sample = 1
    while (sample < 32 && sample * 2 * displayScale <= 1.4f) sample *= 2
    return sample
}

/** Image-space tile edge; decoded tiles land near 512 px at any sample. */
internal fun tileEdgePx(sample: Int): Int = 512 * sample

internal data class TileRect(val left: Int, val top: Int, val right: Int, val bottom: Int)

internal fun visibleTileRects(
    imageWidth: Int,
    imageHeight: Int,
    visibleLeft: Float,
    visibleTop: Float,
    visibleRight: Float,
    visibleBottom: Float,
    sample: Int,
): List<TileRect> {
    if (imageWidth <= 0 || imageHeight <= 0) return emptyList()
    val edge = tileEdgePx(sample)
    val marginX = edge * 0.5f
    val marginY = edge * 0.75f
    val startX = floor((visibleLeft - marginX) / edge).toInt().coerceAtLeast(0)
    val startY = floor((visibleTop - marginY) / edge).toInt().coerceAtLeast(0)
    val endX = ceil((visibleRight + marginX) / edge).toInt()
        .coerceAtMost(ceil(imageWidth.toFloat() / edge).toInt())
    val endY = ceil((visibleBottom + marginY) / edge).toInt()
        .coerceAtMost(ceil(imageHeight.toFloat() / edge).toInt())
    if (endX <= startX || endY <= startY) return emptyList()
    val rects = ArrayList<TileRect>((endX - startX) * (endY - startY))
    for (y in startY until endY) {
        for (x in startX until endX) {
            rects += TileRect(
                left = x * edge,
                top = y * edge,
                right = minOf((x + 1) * edge, imageWidth),
                bottom = minOf((y + 1) * edge, imageHeight),
            )
        }
    }
    return rects
}

private sealed interface PageResolution {
    data object Loading : PageResolution
    data object Unsupported : PageResolution
    data class Ready(val file: File, val width: Int, val height: Int) : PageResolution
}

private val downloadPermits = Semaphore(4)
private const val PageFileCacheMaxBytes = 300L * 1024 * 1024

private fun sha256Hex(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

private fun pageBounds(file: File): Triple<Int, Int, String?>? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) return null
    return Triple(options.outWidth, options.outHeight, options.outMimeType)
}

private fun regionDecodable(file: File, mimeType: String?): Boolean {
    if (mimeType !in setOf("image/jpeg", "image/png", "image/webp")) return false
    if (mimeType == "image/webp") {
        // Animated WebP would freeze on the first frame; Coil animates it.
        val head = ByteArray(64 * 1024)
        val read = runCatching {
            file.inputStream().use { it.read(head) }
        }.getOrDefault(0)
        if (read > 0 && String(head, 0, read, Charsets.ISO_8859_1).contains("ANIM")) {
            return false
        }
    }
    if (mimeType == "image/jpeg") {
        // Region decoding ignores EXIF rotation; Coil applies it.
        val orientation = runCatching {
            ExifInterface(file.absolutePath)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        if (orientation != ExifInterface.ORIENTATION_NORMAL &&
            orientation != ExifInterface.ORIENTATION_UNDEFINED
        ) {
            return false
        }
    }
    return true
}

private fun prunePageFileCache(dir: File, keep: File) {
    val files = dir.listFiles()?.filter {
        it.isFile && it != keep && !it.name.endsWith(".part") && !it.name.endsWith(".tmp")
    } ?: return
    var total = files.sumOf { it.length() } + keep.length()
    if (total <= PageFileCacheMaxBytes) return
    for (file in files.sortedBy { it.lastModified() }) {
        if (total <= PageFileCacheMaxBytes) break
        total -= file.length()
        file.delete()
    }
}

private suspend fun resolvePageFile(
    context: Context,
    settingsStore: KagiriSettingsStore?,
    pageUrl: String,
    downloadedFile: File?,
): File? = withContext(Dispatchers.IO) {
    if (downloadedFile != null && downloadedFile.isFile && downloadedFile.length() > 0) {
        return@withContext downloadedFile
    }
    val uri = runCatching { Uri.parse(pageUrl) }.getOrNull()
    when (uri?.scheme?.lowercase()) {
        null, "" -> File(pageUrl).takeIf { it.isFile }
        "file" -> uri.path?.let { File(it) }?.takeIf { it.isFile }
        "content" -> {
            val dir = File(context.cacheDir, "page-tiles").apply { mkdirs() }
            val target = File(dir, sha256Hex(pageUrl) + ".img")
            if (target.isFile && target.length() > 0) {
                target.setLastModified(System.currentTimeMillis())
                return@withContext target
            }
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val tmp = File(dir, target.name + ".tmp")
                    tmp.outputStream().use { input.copyTo(it) }
                    tmp.renameTo(target)
                } ?: false
            }.getOrDefault(false)
            if (copied && target.isFile) target else null
        }
        "http", "https" -> {
            val dir = File(context.cacheDir, "page-tiles").apply { mkdirs() }
            val target = File(dir, sha256Hex(pageUrl) + ".img")
            if (target.isFile && target.length() > 0 && pageBounds(target) != null) {
                target.setLastModified(System.currentTimeMillis())
                return@withContext target
            }
            downloadPermits.withPermit {
                if (target.isFile && target.length() > 0 && pageBounds(target) != null) {
                    return@withPermit target
                }
                KagiriImageLane.init(settingsStore?.appContext ?: context)
                val client = KagiriImageLane.client()
                val tmp = File(dir, target.name + ".part")
                val downloaded = runCatching {
                    val request = Request.Builder().url(pageUrl).get().build()
                    client.newCall(request).execute().use { response ->
                        if (!imageResponseMayBeCached(
                                response.code,
                                response.header("Content-Type"),
                            )
                        ) {
                            return@use false
                        }
                        val body = response.body ?: return@use false
                        tmp.outputStream().use { body.byteStream().copyTo(it) }
                        true
                    }
                }.getOrDefault(false)
                if (!downloaded || !tmp.isFile || pageBounds(tmp) == null) {
                    tmp.delete()
                    return@withPermit null
                }
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                prunePageFileCache(dir, target)
                target
            }
        }
        else -> null
    }
}

@Composable
internal fun TiledMangaPageImage(
    pageUrl: String,
    downloadedFile: File?,
    settingsStore: KagiriSettingsStore?,
    paged: Boolean,
    scale: Float,
    offset: Offset,
    colorFilter: ColorFilter?,
    modifier: Modifier = Modifier,
    fallback: @Composable (Modifier) -> Unit,
) {
    val context = LocalContext.current
    var resolution by remember(pageUrl, downloadedFile) {
        mutableStateOf<PageResolution>(PageResolution.Loading)
    }
    LaunchedEffect(pageUrl, downloadedFile) {
        resolution = PageResolution.Loading
        resolution = try {
            val file = resolvePageFile(context, settingsStore, pageUrl, downloadedFile)
            val bounds = file?.let { pageBounds(it) }
            if (file == null || bounds == null || !regionDecodable(file, bounds.third)) {
                PageResolution.Unsupported
            } else {
                PageResolution.Ready(file, bounds.first, bounds.second)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PageResolution.Unsupported
        }
    }

    val ready = resolution as? PageResolution.Ready
    if (ready == null) {
        fallback(modifier)
        return
    }

    val decoder = remember(ready.file) {
        runCatching {
            ready.file.inputStream().use { BitmapRegionDecoder.newInstance(it, false) }
        }.getOrNull()
    }
    DisposableEffect(decoder) {
        onDispose { runCatching { decoder?.recycle() } }
    }
    if (decoder == null) {
        fallback(modifier)
        return
    }

    var containerSize by remember(ready.file) { mutableStateOf(IntSize.Zero) }
    var windowPosition by remember(ready.file) { mutableStateOf(Offset.Zero) }
    var rootSize by remember(ready.file) { mutableStateOf(IntSize.Zero) }

    val heldTiles = remember(ready.file, paged) {
        mutableStateMapOf<PageTileKey, Bitmap>()
    }
    DisposableEffect(heldTiles) {
        onDispose {
            heldTiles.keys.forEach { sharedTileCache.release(it) }
            heldTiles.clear()
        }
    }

    val imageWidth = ready.width
    val imageHeight = ready.height
    val contentWidth: Float
    val contentHeight: Float
    val contentLeft: Float
    val contentTop: Float
    if (paged) {
        val fit = if (containerSize.width > 0 && containerSize.height > 0) {
            minOf(
                containerSize.width.toFloat() / imageWidth,
                containerSize.height.toFloat() / imageHeight,
            )
        } else {
            0f
        }
        contentWidth = imageWidth * fit
        contentHeight = imageHeight * fit
        contentLeft = (containerSize.width - contentWidth) / 2f
        contentTop = (containerSize.height - contentHeight) / 2f
    } else {
        contentWidth = containerSize.width.toFloat()
        contentHeight = if (imageWidth > 0) {
            contentWidth * imageHeight / imageWidth
        } else {
            0f
        }
        contentLeft = 0f
        contentTop = 0f
    }
    val displayScale = if (imageWidth > 0 && contentWidth > 0f) {
        contentWidth / imageWidth * scale
    } else {
        0f
    }
    val sample = tileSampleSize(displayScale)

    val wantedRects: List<TileRect> = if (containerSize == IntSize.Zero || contentWidth <= 0f) {
        emptyList()
    } else {
        val centerX = containerSize.width / 2f
        val centerY = containerSize.height / 2f
        fun undoZoomX(screenX: Float): Float =
            centerX + (screenX - centerX - offset.x) / scale
        fun undoZoomY(screenY: Float): Float =
            centerY + (screenY - centerY - offset.y) / scale
        val visibleLeft = maxOf(0f, -windowPosition.x)
        val visibleTop = maxOf(0f, -windowPosition.y)
        val visibleRight = minOf(
            containerSize.width.toFloat(),
            rootSize.width - windowPosition.x,
        )
        val visibleBottom = minOf(
            containerSize.height.toFloat(),
            rootSize.height - windowPosition.y,
        )
        val imageLeft = (undoZoomX(visibleLeft) - contentLeft) / contentWidth * imageWidth
        val imageRight = (undoZoomX(visibleRight) - contentLeft) / contentWidth * imageWidth
        val imageTop = (undoZoomY(visibleTop) - contentTop) / contentHeight * imageHeight
        val imageBottom = (undoZoomY(visibleBottom) - contentTop) / contentHeight * imageHeight
        visibleTileRects(
            imageWidth = imageWidth,
            imageHeight = imageHeight,
            visibleLeft = minOf(imageLeft, imageRight),
            visibleTop = minOf(imageTop, imageBottom),
            visibleRight = maxOf(imageLeft, imageRight),
            visibleBottom = maxOf(imageTop, imageBottom),
            sample = sample,
        )
    }
    // Reader pages always decode full colour; RGB565 is for covers/icons.
    val wantedKeys = wantedRects.map { rect ->
        PageTileKey(ready.file.absolutePath, rect.left, rect.top, sample, argb = true) to rect
    }

    LaunchedEffect(wantedKeys.map { it.first }) {
        val wanted = wantedKeys.map { it.first }.toSet()
        for ((key, rect) in wantedKeys) {
            if (heldTiles.containsKey(key)) continue
            var acquired: Bitmap? = null
            try {
                withContext(Dispatchers.IO) {
                    acquired = sharedTileCache.acquire(key) {
                        runCatching {
                            val options = BitmapFactory.Options().apply {
                                inSampleSize = key.sample
                                inPreferredConfig = if (key.argb) {
                                    Bitmap.Config.ARGB_8888
                                } else {
                                    Bitmap.Config.RGB_565
                                }
                            }
                            synchronized(decoder) {
                                decoder.decodeRegion(
                                    Rect(rect.left, rect.top, rect.right, rect.bottom),
                                    options,
                                )
                            }
                        }.getOrNull()
                    }
                }
            } catch (e: CancellationException) {
                if (acquired != null && !heldTiles.containsKey(key)) {
                    sharedTileCache.release(key)
                }
                throw e
            }
            acquired?.let { heldTiles[key] = it }
        }
        val stale = heldTiles.keys.filter { it !in wanted }
        for (key in stale) {
            heldTiles.remove(key)
            sharedTileCache.release(key)
        }
    }

    var fallbackDismissed by remember(ready.file) { mutableStateOf(false) }
    LaunchedEffect(wantedKeys.map { it.first }, heldTiles.keys.toSet()) {
        if (wantedKeys.isNotEmpty() &&
            wantedKeys.all { heldTiles.containsKey(it.first) }
        ) {
            fallbackDismissed = true
        }
    }

    val boxModifier = if (paged) {
        modifier.fillMaxSize()
    } else {
        modifier.fillMaxWidth().aspectRatio(imageWidth.toFloat() / imageHeight)
    }
    Box(
        modifier = boxModifier.onGloballyPositioned { coordinates ->
            containerSize = coordinates.size
            windowPosition = coordinates.positionInWindow()
            rootSize = coordinates.findRootCoordinates().size
        },
    ) {
        if (!fallbackDismissed) {
            fallback(Modifier.fillMaxSize())
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (contentWidth <= 0f || contentHeight <= 0f) return@Canvas
            val center = Offset(size.width / 2f, size.height / 2f)
            withTransform({
                translate(offset.x, offset.y)
                scale(scale, scale, center)
            }) {
                for ((key, bitmap) in heldTiles) {
                    if (bitmap.isRecycled) continue
                    val tileRight = minOf(key.left + tileEdgePx(key.sample), imageWidth)
                    val tileBottom = minOf(key.top + tileEdgePx(key.sample), imageHeight)
                    val dstLeft = contentLeft + key.left.toFloat() / imageWidth * contentWidth
                    val dstTop = contentTop + key.top.toFloat() / imageHeight * contentHeight
                    val dstRight = contentLeft + tileRight.toFloat() / imageWidth * contentWidth
                    val dstBottom = contentTop + tileBottom.toFloat() / imageHeight * contentHeight
                    drawImage(
                        image = bitmap.asImageBitmap(),
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(bitmap.width, bitmap.height),
                        dstOffset = IntOffset(
                            floor(dstLeft).toInt(),
                            floor(dstTop).toInt(),
                        ),
                        dstSize = IntSize(
                            ceil(dstRight).toInt() - floor(dstLeft).toInt(),
                            ceil(dstBottom).toInt() - floor(dstTop).toInt(),
                        ),
                        colorFilter = colorFilter,
                        filterQuality = FilterQuality.High,
                    )
                }
            }
        }
    }
}
