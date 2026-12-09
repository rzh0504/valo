package com.rzh.valo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.rzh.valo.data.ThemeMode
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.GlassAppearance
import io.github.neoruaa.glasmio.core.GlassDimensions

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
    GlasmioTheme(
        isDark = isDark,
        appearance = GlassAppearance(
            liquidGlassEnabled = liquidGlassEnabled,
            reduceTransparency = reduceTransparency,
        ),
        dimensions = GlassDimensions(regularCornerRadius = 20.dp),
        content = content,
    )
}
