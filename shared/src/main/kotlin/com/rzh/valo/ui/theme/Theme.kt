package com.rzh.valo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.rzh.valo.data.ThemeMode
import io.github.neoruaa.glasmio.core.GlasmioTheme

/** 应用主题：跟随系统 / 浅色 / 深色，配色与排版完全沿用 Glasmio 设计规范 */
@Composable
fun ValoTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    GlasmioTheme(isDark = isDark, content = content)
}
