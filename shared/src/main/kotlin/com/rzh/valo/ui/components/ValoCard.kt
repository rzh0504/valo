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
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList

/** 列表卡片底色：与 iOS 端一致的分组卡片白底（浅色纯白、暗色抬升深灰） */
@Composable
fun valoCardColor(): Color = GlasmioTheme.colors.elevatedBackground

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
