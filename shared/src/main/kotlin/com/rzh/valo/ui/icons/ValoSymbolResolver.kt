package com.rzh.valo.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector
import io.github.neoruaa.glasmio.icons.GlasmioIconResolver
import io.github.neoruaa.glasmio.icons.MaterialGlasmioIconResolver

/**
 * 应用自带图标覆盖 Glasmio 的 SF 符号：打包时已排除 sfcompose 资产（约 71MB），
 * 因此这里必须覆盖界面与 Glasmio 组件实际用到的全部符号名；
 * 遗漏的符号会回退为通用占位图标。
 */
object ValoSymbolResolver : GlasmioIconResolver {
    override fun resolve(systemName: String): ImageVector? = when (systemName) {
        // 底栏页签
        "clock" -> ValoIcons.Today
        "square.stack" -> ValoIcons.CalendarMonth
        "square.3.layers.3d" -> ValoIcons.EmojiEvents
        "gearshape" -> ValoIcons.Settings

        // 导航与通用
        "chevron.left", "chevron.backward" -> ValoIcons.ChevronLeft
        "chevron.right", "chevron.forward" -> ValoIcons.ChevronRight
        "chevron.up" -> ValoIcons.ChevronUp
        "chevron.down" -> ValoIcons.ChevronDown
        "chevron.up.chevron.down" -> ValoIcons.UnfoldMore
        "xmark" -> ValoIcons.Close
        "checkmark" -> ValoIcons.Check
        "checkmark.circle.fill" -> ValoIcons.CheckCircle
        "circle" -> ValoIcons.CircleOutlined
        "ellipsis" -> ValoIcons.MoreHoriz

        // 页面元素与加载指示器
        "calendar" -> ValoIcons.CalendarMonth
        "trophy" -> ValoIcons.EmojiEvents
        "line.3.horizontal.decrease" -> ValoIcons.FilterList
        "magnifyingglass" -> ValoIcons.Search
        "arrow.up.right.square" -> ValoIcons.ExitToApp
        "scope" -> ValoIcons.LocateToday
        "arrow.uturn.backward" -> ValoIcons.ReturnToRecent
        "progress.indicator" -> MaterialGlasmioIconResolver.resolve("progress.indicator")

        else -> null
    }
}

/** 日期选择器弹层专用：Glasmio 0.1.7 日历头部 chevron 偏小，换用放大版 Material chevron */
object ValoCalendarSymbolResolver : GlasmioIconResolver {
    override fun resolve(systemName: String): ImageVector? = when (systemName) {
        "chevron.left" -> ValoIcons.ChevronLeftLarge
        "chevron.right" -> ValoIcons.ChevronRightLarge
        "chevron.down" -> ValoIcons.ChevronDownLarge
        else -> ValoSymbolResolver.resolve(systemName)
    }
}
