package com.rzh.valo.data

import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath

private const val IMAGE_CACHE_DIR = "valo_image_cache"
private const val IMAGE_DISK_CACHE_BYTES = 64L * 1024 * 1024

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

/** 统计图片磁盘缓存占用字节数 */
suspend fun imageCacheSizeBytes(context: Context): Long = withContext(Dispatchers.IO) {
    directorySize(context.cacheDir.resolve(IMAGE_CACHE_DIR))
}

/** 清理图片内存与磁盘缓存 */
suspend fun clearImageCache(context: Context) = withContext(Dispatchers.IO) {
    val loader = SingletonImageLoader.get(context)
    loader.memoryCache?.clear()
    loader.diskCache?.clear()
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
