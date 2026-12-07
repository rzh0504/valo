package com.rzh.valo

import androidx.compose.ui.window.ComposeUIViewController
import com.rzh.valo.data.AppContainer
import com.rzh.valo.ui.App
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSBundle
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSUserDomainMask

/** 进程级依赖容器单例，避免 SwiftUI 重建视图时重复创建同路径 DataStore 引发崩溃 */
private val iosContainer: AppContainer by lazy { AppContainer(iosFilesDir()) }

/** 从 Info.plist 读取版本号，避免与 Xcode 工程多处同步 */
private fun iosVersionName(): String =
    NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""

fun MainViewController() = ComposeUIViewController {
    App(
        container = iosContainer,
        versionName = iosVersionName(),
    )
}

/** iOS 应用私有 Documents 目录（DataStore / 快照文件所在） */
@OptIn(ExperimentalForeignApi::class)
private fun iosFilesDir(): String {
    val url = NSFileManager.defaultManager.URLForDirectory(
        NSDocumentDirectory,
        NSUserDomainMask,
        null,
        true,
        null,
    )
    return url?.path ?: (NSHomeDirectory() + "/Documents")
}
