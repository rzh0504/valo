package com.rzh.valo.util

import kotlinx.coroutines.CancellationException

/**
 * 协程安全的 runCatching：遇到 [CancellationException] 直接重新抛出，
 * 避免吞掉取消信号破坏结构化并发或将残缺数据写入缓存。
 */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    Result.failure(e)
}
