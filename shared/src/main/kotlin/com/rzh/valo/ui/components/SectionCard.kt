package com.rzh.valo.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioCardTitle

/** 详情页通用区块：Glasmio 分组标题 + 圆角容器（内容 20dp 内边距与标题文案对齐） */
@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column {
        GlasmioCardTitle(title)
        GlasmioCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) { content() }
        }
    }
}
