package com.rzh.valo.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector
import io.github.neoruaa.glasmio.icons.GlasmioIconResolver

/**
 * 底栏页签用应用自带矢量图标；其余符号名返回 null，交给 Glasmio 内置的 SF 符号渲染。
 */
object ValoSymbolResolver : GlasmioIconResolver {
    override fun resolve(systemName: String): ImageVector? = when (systemName) {
        "clock" -> ValoIcons.Today
        "square.stack" -> ValoIcons.CalendarMonth
        "square.3.layers.3d" -> ValoIcons.EmojiEvents
        "gearshape" -> ValoIcons.Settings
        else -> null
    }
}
