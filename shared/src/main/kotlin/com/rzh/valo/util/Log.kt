package com.rzh.valo.util

import android.util.Log

/** 统一日志入口 */
fun logWarn(tag: String, message: String, error: Throwable? = null) {
    Log.w(tag, message, error)
}
