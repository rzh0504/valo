package com.rzh.valo.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.DelegatableNode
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

/** 冷雾灰卡全局配色：浅白画布 + 冷雾灰卡片（浅色纯白队徽清晰可辨，深色炭蓝保持高对比） */
object ValoPalette {
    val GroupedBackgroundLight = Color(0xFFF5F6F8)
    val GroupedBackgroundDark = Color(0xFF0D0E12)
    val CardBackgroundLight = Color(0xFFDCE0E8)
    val CardBackgroundDark = Color(0xFF1B1D24)
    val ChipBackgroundLight = Color(0xFFCDD3DE)
    val ChipBackgroundDark = Color(0xFF272A34)
    val SkeletonFillLight = Color(0xFFC2C9D6)
    val SkeletonFillDark = Color(0xFF2F3340)
    val SeparatorLight = Color(0x241B2436)
    val SeparatorDark = Color(0x28FFFFFF)
}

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
    val groupedBg = if (isDark) ValoPalette.GroupedBackgroundDark else ValoPalette.GroupedBackgroundLight
    val cardBg = if (isDark) ValoPalette.CardBackgroundDark else ValoPalette.CardBackgroundLight
    val chipBg = if (isDark) ValoPalette.ChipBackgroundDark else ValoPalette.ChipBackgroundLight
    val separator = if (isDark) ValoPalette.SeparatorDark else ValoPalette.SeparatorLight
    GlasmioTheme(
        isDark = isDark,
        colorScheme = glasmioColorScheme(isDark, accent).copy(
            background = groupedBg,
            surface = cardBg,
            surfaceVariant = chipBg,
        ),
        colors = defaultGlassColors(isDark, accent).copy(
            groupedBackground = groupedBg,
            elevatedBackground = cardBg,
            separator = separator,
        ),
        appearance = GlassAppearance(
            liquidGlassEnabled = liquidGlassEnabled,
            reduceTransparency = reduceTransparency,
        ),
        dimensions = GlassDimensions(regularCornerRadius = 20.dp),
    ) {
        // 全局禁用 Material 矩形点击 ripple：玻璃控件自带按压高光，其余点击不再叠加水波纹
        CompositionLocalProvider(LocalIndication provides NoRippleIndication) {
            content()
        }
    }
}

private object NoRippleIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node() {}
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = System.identityHashCode(this)
}
