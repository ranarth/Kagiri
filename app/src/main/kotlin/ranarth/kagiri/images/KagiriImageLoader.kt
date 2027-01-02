package ranarth.kagiri.images

import android.content.Context
import android.content.pm.ApplicationInfo
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.CacheStrategy
import coil3.network.ConnectivityChecker
import coil3.network.DeDupeConcurrentRequestStrategy
import coil3.network.NetworkRequest
import coil3.network.NetworkResponse
import coil3.network.okhttp.OkHttpNetworkFetcher
import coil3.request.Options
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import coil3.util.DebugLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path.Companion.toPath

/**
 * The single app-wide Coil loader. Disk cache lives in filesDir so covers
 * survive cache purges and render offline; network fetches ride the source
 * lane. Reader requests override RGB565/crossfade per request.
 */
@OptIn(ExperimentalCoilApi::class)
fun buildKagiriImageLoader(context: Context): ImageLoader {
    KagiriImageLane.init(context)
    return ImageLoader.Builder(context)
        .fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(4))
        .decoderCoroutineContext(Dispatchers.IO.limitedParallelism(2))
        .allowHardware(true)
        .allowRgb565(true)
        .crossfade(KagiriImageBounds.CROSSFADE_MS)
        .components {
            add(SvgDecoder.Factory())
            add(
                OkHttpNetworkFetcher.factory(
                    { KagiriImageLane.client() },
                    { GuardedImageCacheStrategy },
                    { ctx -> ConnectivityChecker(ctx) },
                    { DeDupeConcurrentRequestStrategy() },
                ),
            )
        }
        .diskCache(
            DiskCache.Builder()
                .directory(
                    KagiriImageBounds.diskDir(context.filesDir).absolutePath.toPath(),
                )
                .maxSizeBytes(KagiriImageBounds.DISK_BYTES)
                .build(),
        )
        .memoryCache(
            MemoryCache.Builder()
                .maxSizeBytes(KagiriImageBounds.imageMemoryCacheBytes(Runtime.getRuntime().maxMemory()))
                .build(),
        )
        .apply {
            if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                logger(DebugLogger())
            }
        }
        .build()
}

/**
 * Drops cached copies of [urls] so an explicit catalog refresh retries
 * icons whose first fetch failed or whose file changed behind the same
 * URL. Memory entries carry size extras in their key, so the whole memory
 * cache goes; disk entries are removed per URL.
 */
suspend fun evictKagiriImageCache(context: Context, urls: Collection<String>) {
    val targets = urls.filter { it.isNotBlank() }.distinct()
    if (targets.isEmpty()) return
    withContext(Dispatchers.IO) {
        runCatching {
            val loader = SingletonImageLoader.get(context)
            loader.memoryCache?.clear()
            targets.forEach { url -> loader.diskCache?.remove(url) }
        }
    }
}

/** Applies the gradual trim policy to the singleton loader's memory cache. */
fun trimKagiriImageMemory(context: Context, level: Int) {
    val cache = runCatching { SingletonImageLoader.get(context).memoryCache }
        .getOrNull() ?: return
    when (val target = imageMemoryTrimTarget(cache.size, level)) {
        null -> Unit
        0L -> cache.clear()
        else -> cache.trimToSize(target)
    }
}

/**
 * Keeps unusable bodies out of the permanent disk cache: a cached 404,
 * text block page or AVIF would otherwise be replayed on every retry
 * instead of refetched.
 */
@OptIn(ExperimentalCoilApi::class)
private object GuardedImageCacheStrategy : CacheStrategy {

    private fun usable(response: NetworkResponse): Boolean =
        imageResponseMayBeCached(response.code, response.headers["content-type"])

    override suspend fun read(
        cacheResponse: NetworkResponse,
        networkRequest: NetworkRequest,
        options: Options,
    ): CacheStrategy.ReadResult =
        if (usable(cacheResponse)) {
            CacheStrategy.ReadResult(cacheResponse)
        } else {
            CacheStrategy.ReadResult(networkRequest)
        }

    override suspend fun write(
        cacheResponse: NetworkResponse?,
        networkRequest: NetworkRequest,
        networkResponse: NetworkResponse,
        options: Options,
    ): CacheStrategy.WriteResult = when {
        usable(networkResponse) -> CacheStrategy.WriteResult(networkResponse)
        // An open snapshot must be closed without writing the bad body;
        // DISABLED would leak its file descriptor.
        cacheResponse != null ->
            CacheStrategy.WriteResult(networkResponse.copy(body = null))
        else -> CacheStrategy.WriteResult.DISABLED
    }
}
