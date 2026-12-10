package com.rzh.valo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rzh.valo.data.ThemeMode
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlassDimensions
import io.github.neoruaa.glasmio.core.defaultGlassColors
import io.github.neoruaa.glasmio.core.glasmioColorScheme

/** 强调色：沿用 iOS 端源色 #FF000F 的绯红色相（~357°），降低饱和度避免在 Android 屏幕上过艳；浅/深色分别适配对比度 */
private val ValoAccentLight = Color(0xFFD44048)
private val ValoAccentDark = Color(0xFFE05259)

/** 应用主题：配色与排版沿用 Glasmio 设计规范；卡片圆角统一为 20dp（与赛程卡片一致） */
@Composable
fun ValoTheme(
    themeMode: ThemeMode,
    liquidGlassEnabled: Boolean = true,
    reduceTransparency: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val accent = if (isDark) ValoAccentDark else ValoAccentLight
    GlasmioTheme(
        isDark = isDark,
        colorScheme = glasmioColorScheme(isDark, accent),
        colors = defaultGlassColors(isDark, accent),
        appearance = GlassAppearance(
            liquidGlassEnabled = liquidGlassEnabled,
            reduceTransparency = reduceTransparency,
        ),
        dimensions = GlassDimensions(regularCornerRadius = 20.dp),
        content = content,
    )
}
