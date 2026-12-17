package com.rzh.valo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rzh.valo.ui.theme.ValoPalette
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList

/** 列表卡片底色：冷雾灰卡（浅色 #DCE0E8，深色 #1B1D24） */
@Composable
fun valoCardColor(): Color = GlasmioTheme.colors.elevatedBackground

/** 卡片内次级胶囊/信息块底色（与冷雾灰卡拉开一档层次） */
@Composable
fun valoChipColor(): Color =
    if (GlasmioTheme.colors.isDark) ValoPalette.ChipBackgroundDark else ValoPalette.ChipBackgroundLight

/** 卡片内骨架占位块底色 */
@Composable
fun valoSkeletonColor(): Color =
    if (GlasmioTheme.colors.isDark) ValoPalette.SkeletonFillDark else ValoPalette.SkeletonFillLight

/** 全应用统一 20dp 连续圆角的实底卡片容器（与赛程卡片一致） */
@Composable
fun ValoCard(
    modifier: Modifier = Modifier,
    color: Color = valoCardColor(),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(squircleShape(20.dp))
            .background(color)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

/** 分组列表容器：白色卡片底 + 与卡片一致的 20dp 圆角（GlasmioGroupedList 自带 26dp，改为外容器裁剪） */
@Composable
fun ValoGroupedCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    ValoCard(modifier = modifier, color = valoCardColor()) {
        GlasmioGroupedList(framed = false, content = content)
    }
}
