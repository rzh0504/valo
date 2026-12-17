package com.rzh.valo.data

import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Precision
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath

private const val IMAGE_CACHE_DIR = "valo_image_cache"
private const val IMAGE_DISK_CACHE_BYTES = 64L * 1024 * 1024

/** 规范化解码尺寸分档：列表/表格小标（<=36dp）统一 108px，详情大标（>36dp）统一 216px */
const val LOGO_BUCKET_SMALL_PX = 108
const val LOGO_BUCKET_LARGE_PX = 216

fun logoBucketPx(sizeDp: Int): Int =
    if (sizeDp <= 36) LOGO_BUCKET_SMALL_PX else LOGO_BUCKET_LARGE_PX

fun logoMemoryCacheKey(url: String, bucketPx: Int): String = "$url#$bucketPx"

/** 构造带规范化尺寸、显式缓存键与大图标小图占位的图标请求 */
fun buildLogoImageRequest(
    context: PlatformContext,
    url: String,
    bucketPx: Int,
): ImageRequest {
    val builder = ImageRequest.Builder(context)
        .data(url)
        .size(bucketPx)
        .precision(Precision.INEXACT)
        .memoryCacheKey(logoMemoryCacheKey(url, bucketPx))
        .diskCacheKey(url)
    if (bucketPx > LOGO_BUCKET_SMALL_PX) {
        // 详情页大标解码期间优先展示列表已缓存的小标位图，避免切页闪白
        builder.placeholderMemoryCacheKey(logoMemoryCacheKey(url, LOGO_BUCKET_SMALL_PX))
    }
    return builder.build()
}

/**
 * 构造进程级 Coil 3 ImageLoader（由 Application 实现 [SingletonImageLoader.Factory] 惰性创建）：
 * - 专用 OkHttpClient 调大单域名并发（图片集中在 files.haojiao.cc），与 API 通道隔离；
 * - 内存缓存 25% 堆占比，磁盘缓存 64MB 放在 cacheDir（不纳入 Android Auto Backup）。
 */
fun buildValoImageLoader(context: PlatformContext): ImageLoader {
    val dispatcher = Dispatcher().apply {
        maxRequests = 48
        maxRequestsPerHost = 10
    }
    val okHttpClient = OkHttpClient.Builder()
        .dispatcher(dispatcher)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    return ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
        }
        .memoryCache {
            MemoryCache.Builder()
                .maxSizePercent(context, 0.25)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve(IMAGE_CACHE_DIR).toOkioPath())
                .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                .build()
        }
        .crossfade(150)
        .build()
}

/**
 * 统一图标预热器：会话级去重、单次限量预取到与 TeamLogo 完全一致的规范化内存缓存键。
 */
object ValoImagePrefetcher {
    private const val DEFAULT_MAX_URLS = 30
    private val prefetchedKeys = ConcurrentHashMap.newKeySet<String>()

    fun prefetchMatchLogos(
        context: PlatformContext,
        matches: List<MatchItem>,
        maxMatches: Int = 15,
    ) {
        if (matches.isEmpty()) return
        val paths = ArrayList<String>(maxMatches * 2)
        for (match in matches.take(maxMatches)) {
            match.versus?.mainCamp?.firstOrNull()?.icon?.let(paths::add)
            match.versus?.guestCamp?.firstOrNull()?.icon?.let(paths::add)
        }
        prefetch(context, paths)
    }

    fun prefetch(
        context: PlatformContext,
        paths: Iterable<String?>,
        bucketPx: Int = LOGO_BUCKET_SMALL_PX,
        maxCount: Int = DEFAULT_MAX_URLS,
    ) {
        val loader = SingletonImageLoader.get(context)
        var enqueued = 0
        for (path in paths) {
            if (enqueued >= maxCount) break
            val url = HaojiaoApi.imageUrl(path) ?: continue
            val key = logoMemoryCacheKey(url, bucketPx)
            if (!prefetchedKeys.add(key)) continue
            loader.enqueue(buildLogoImageRequest(context, url, bucketPx))
            enqueued++
        }
    }

    fun reset() {
        prefetchedKeys.clear()
    }
}

/** 统计图片磁盘缓存占用字节数 */
suspend fun imageCacheSizeBytes(context: Context): Long = withContext(Dispatchers.IO) {
    directorySize(context.cacheDir.resolve(IMAGE_CACHE_DIR))
}

/** 清理图片内存与磁盘缓存 */
suspend fun clearImageCache(context: Context) = withContext(Dispatchers.IO) {
    val loader = SingletonImageLoader.get(context)
    loader.memoryCache?.clear()
    loader.diskCache?.clear()
    ValoImagePrefetcher.reset()
}

private fun directorySize(dir: File): Long {
    if (!dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    var total = 0L
    dir.listFiles()?.forEach { child ->
        total += directorySize(child)
    }
    return total
}
