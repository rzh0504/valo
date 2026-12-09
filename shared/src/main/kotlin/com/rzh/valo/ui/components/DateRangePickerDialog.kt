package com.rzh.valo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rzh.valo.data.formatCnDate
import com.rzh.valo.data.plusDays
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.systemGray5
import io.github.neoruaa.glasmio.icons.SfIcon
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioIconButton
import io.github.neoruaa.glasmio.ui.GlasmioSheetToolbarButton
import io.github.neoruaa.glasmio.ui.GlasmioSheetTopToolbar
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetContentPadding
import io.github.neoruaa.glasmio.glass.GlassEmphasis
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

/**
 * 日期范围选择（底部弹层）：月历翻页 + 起止两段式选择；只选一天即查单日。周一为每周首日。
 */
@Composable
fun DateRangePickerDialog(
    initialStart: LocalDate?,
    initialEnd: LocalDate?,
    onConfirm: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit,
    visible: Boolean = true,
) {
    var start by remember { mutableStateOf(initialStart) }
    var end by remember { mutableStateOf(initialEnd) }
    // 月历游标：所选区间的锚点月份（默认当前月）
    var monthAnchor by remember { mutableStateOf((initialStart ?: initialEnd ?: todayOrAnchor()).withDayOfMonth(1)) }
    LaunchedEffect(visible) {
        if (visible) {
            start = initialStart
            end = initialEnd
            monthAnchor = (initialStart ?: initialEnd ?: todayOrAnchor()).withDayOfMonth(1)
        }
    }

    val currentMonth = todayOrAnchor().withDayOfMonth(1)

    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        visible = visible,
        title = "选择日期范围",
        // 内容高度自适应，避免全高留白
        fitContent = true,
        topBar = {
            GlasmioSheetTopToolbar(
                title = "选择日期范围",
                navigation = if (monthAnchor != currentMonth) {
                    {
                        GlasmioButton(
                            onClick = { monthAnchor = currentMonth },
                            size = GlasmioButtonSize.Small,
                        ) {
                            Text("本月")
                        }
                    }
                } else {
                    null
                },
                actions = {
                    GlasmioSheetToolbarButton(onClick = onDismiss) {
                        SfIcon("xmark", "关闭")
                    }
                },
            )
        },
    ) {
        val sheetPadding = LocalGlasmioSheetContentPadding.current
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                // 顶栏悬浮在内容上方，内容需让出顶栏高度
                .padding(top = sheetPadding.calculateTopPadding()),
        ) {
            // ---- 已选区间摘要 ----
            Text(
                when {
                    start == null -> "开始日期 – 结束日期"
                    end == null || start == end -> formatCnDate(start!!)
                    else -> "${formatCnDate(start!!)} – ${formatCnDate(end!!)}"
                },
                style = GlasmioTheme.textStyles.subheadline,
                color = GlasmioTheme.colors.secondaryContent,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            // ---- 月份行 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlasmioIconButton(onClick = { monthAnchor = monthAnchor.minus(1, DateTimeUnit.MONTH) }) {
                    SfIcon("chevron.left", "上一月")
                }
                Text(
                    "${monthAnchor.year}年${monthAnchor.month.number}月",
                    style = GlasmioTheme.textStyles.body,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                GlasmioIconButton(onClick = { monthAnchor = monthAnchor.plus(1, DateTimeUnit.MONTH) }) {
                    SfIcon("chevron.right", "下一月")
                }
            }
            Spacer(Modifier.height(6.dp))
            // ---- 星期表头（周一起始） ----
            Row(Modifier.fillMaxWidth()) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Text(
                        label,
                        style = GlasmioTheme.textStyles.footnote,
                        color = GlasmioTheme.colors.tertiaryContent,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            // ---- 日历网格 ----
            val firstDay = monthAnchor
            // kotlinx LocalDate 的 dayOfWeek 与 ISO 一致，周一 = 0
            val leadingBlanks = firstDay.dayOfWeek.ordinal
            val daysInMonth = firstDay.monthNumberOfDays()
            val rows = (leadingBlanks + daysInMonth + 6) / 7
            repeat(rows) { row ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { col ->
                        val index = row * 7 + col - leadingBlanks
                        Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                            if (index in 0 until daysInMonth) {
                                val date = firstDay.plusDays(index)
                                DayCell(
                                    date = date,
                                    state = dayState(date, start, end),
                                    onClick = {
                                        when {
                                            start == null || (start != null && end != null) -> {
                                                start = date
                                                end = null
                                            }
                                            date < start!! -> start = date
                                            else -> end = date
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlasmioButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("取消", Modifier.weight(1f), textAlign = TextAlign.Center)
                }
                GlasmioButton(
                    onClick = {
                        val s = start ?: return@GlasmioButton
                        onConfirm(s, end ?: s)
                    },
                    modifier = Modifier.weight(1f),
                    enabled = start != null,
                    emphasis = GlassEmphasis.Prominent,
                ) {
                    Text("查询", Modifier.weight(1f), textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, state: Int, onClick: () -> Unit) {
    // state：0 普通 · 1 区间起点/终点 · 2 区间中间
    val colors = GlasmioTheme.colors
    val container = when (state) {
        1 -> colors.accent
        2 -> colors.accent.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    val content = when (state) {
        1 -> Color.White
        else -> colors.content
    }
    Box(
        Modifier
            .padding(2.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(container)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "${date.day}",
            style = GlasmioTheme.textStyles.body,
            fontWeight = if (state == 1) FontWeight.Bold else FontWeight.Normal,
            color = content,
        )
    }
}

private fun dayState(date: LocalDate, start: LocalDate?, end: LocalDate?): Int = when {
    date == start || date == end -> 1
    start != null && end != null && date > start && date < end -> 2
    else -> 0
}

private fun todayOrAnchor(): LocalDate = com.rzh.valo.data.todayCn()

/** 该月天数（kotlinx LocalDate 没有 lengthOfMonth，按 1 日 + 1 月 - 1 天推算） */
private fun LocalDate.monthNumberOfDays(): Int {
    val nextMonth = plus(1, DateTimeUnit.MONTH).withDayOfMonth(1)
    return nextMonth.minus(1, DateTimeUnit.DAY).day
}

/** 取当月 1 号 */
private fun LocalDate.withDayOfMonth(day: Int): LocalDate = LocalDate(year, month.number, day)
