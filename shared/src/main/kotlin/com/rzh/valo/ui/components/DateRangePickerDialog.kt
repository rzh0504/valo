package com.rzh.valo.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rzh.valo.data.plusDays
import com.rzh.valo.data.todayCn
import com.rzh.valo.ui.icons.ValoCalendarSymbolResolver
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.icons.GlasmioIconProvider
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioHeaderScrollEdge
import io.github.neoruaa.glasmio.ui.GlasmioBottomSheet
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioButtonSize
import io.github.neoruaa.glasmio.ui.GlasmioCard
import io.github.neoruaa.glasmio.ui.GlasmioCardTitle
import io.github.neoruaa.glasmio.ui.GlasmioDatePicker
import io.github.neoruaa.glasmio.ui.GlasmioDatePickerMode
import io.github.neoruaa.glasmio.ui.GlasmioDatePickerStyle
import io.github.neoruaa.glasmio.ui.GlasmioGroupedList
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSheetButton
import io.github.neoruaa.glasmio.ui.GlasmioSheetCardList
import io.github.neoruaa.glasmio.ui.GlasmioSheetTopToolbar
import io.github.neoruaa.glasmio.ui.LocalGlasmioSheetContentPadding
import io.github.neoruaa.glasmio.ui.rememberGlasmioSheetState
import java.time.LocalDate as JavaLocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/**
 * 日期范围选择（底部弹层，对齐 iOS 原生 Form 版）：快捷选择 + 起止紧凑日期选择器；
 * 只选一天即查单日，结束日期不早于开始日期。
 */
@Composable
fun DateRangePickerDialog(
    initialStart: LocalDate?,
    initialEnd: LocalDate?,
    onConfirm: (LocalDate, LocalDate) -> Unit,
    onDismiss: () -> Unit,
    visible: Boolean = true,
) {
    val defaultRange = remember(initialStart, initialEnd) { initialRange(initialStart, initialEnd) }
    var start by remember { mutableStateOf(defaultRange.first) }
    var end by remember { mutableStateOf(defaultRange.second) }
    LaunchedEffect(visible) {
        if (visible) {
            val range = initialRange(initialStart, initialEnd)
            start = range.first
            end = range.second
        }
    }

    val sheetState = rememberGlasmioSheetState(skipPartiallyExpanded = false)
    val listState = rememberLazyListState()
    GlasmioBottomSheet(
        onDismissRequest = onDismiss,
        visible = visible,
        title = "选择日期",
        sheetState = sheetState,
        prefersScrollingExpandsWhenScrolledToEdge = false,
        topBarBlurProgress = rememberGlasmioHeaderScrollEdge(listState),
        topBar = {
            GlasmioSheetTopToolbar(
                title = "选择日期",
                navigation = {
                    GlasmioSheetButton(onClick = onDismiss) { Text("取消") }
                },
                actions = {
                    GlasmioSheetButton(
                        onClick = { onConfirm(minOf(start, end), maxOf(start, end)) },
                    ) { Text("确定") }
                },
            )
        },
    ) {
        val sheetPadding = LocalGlasmioSheetContentPadding.current
        GlasmioSheetCardList(
            Modifier.fillMaxWidth().weight(1f),
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                top = sheetPadding.calculateTopPadding() + 8.dp,
                end = 16.dp,
                bottom = sheetPadding.calculateBottomPadding() + 16.dp,
            ),
        ) {
            item(key = "quick") {
                Column {
                    GlasmioCardTitle("快捷选择")
                    GlasmioCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            QuickButton("今天") {
                                val today = todayCn()
                                start = today
                                end = today
                            }
                            QuickButton("近 7 天") {
                                val today = todayCn()
                                start = today.plusDays(-6)
                                end = today
                            }
                            QuickButton("未来 7 天") {
                                val today = todayCn()
                                start = today
                                end = today.plusDays(6)
                            }
                        }
                    }
                }
            }
            item(key = "range") {
                Column {
                    GlasmioCardTitle("日期区间（北京时间）")
                    GlasmioGroupedList {
                        GlasmioListRow(
                            title = "开始日期",
                            showTopSeparator = false,
                            trailing = {
                                DatePickerPill(
                                    date = start,
                                    onDateChange = { newStart ->
                                        start = newStart
                                        if (end < newStart) end = newStart
                                    },
                                )
                            },
                        )
                        GlasmioListRow(
                            title = "结束日期",
                            trailing = {
                                DatePickerPill(
                                    date = end,
                                    onDateChange = { end = it },
                                    minimumDate = start,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickButton(label: String, onClick: () -> Unit) {
    GlasmioButton(onClick = onClick, size = GlasmioButtonSize.Medium) {
        Text(label, style = IosTypography.footnote, fontWeight = FontWeight.Medium)
    }
}

/** 应用仅提供中文：固定中文 locale，日期胶囊与日历不随系统语言变化 */
private val ValoLocale = Locale.SIMPLIFIED_CHINESE

@Composable
private fun DatePickerPill(
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
    minimumDate: LocalDate? = null,
) {
    GlasmioIconProvider(resolver = ValoCalendarSymbolResolver) {
        GlasmioDatePicker(
            date = date.toPickerDateTime(),
            onDateChange = { selected -> onDateChange(selected.toValoDate()) },
            mode = GlasmioDatePickerMode.Date,
            style = GlasmioDatePickerStyle.Compact,
            minimumDate = minimumDate?.toPickerDateTime(),
            locale = ValoLocale,
        )
    }
}

/** 首次打开时的默认区间：未指定时默认未来 7 天（与 iOS 端一致） */
private fun initialRange(initialStart: LocalDate?, initialEnd: LocalDate?): Pair<LocalDate, LocalDate> {
    val today = todayCn()
    val start = initialStart ?: today
    val end = initialEnd ?: initialStart ?: today.plusDays(6)
    return start to maxOf(start, end)
}

private fun LocalDate.toPickerDateTime(): LocalDateTime =
    JavaLocalDate.of(year, month.number, day).atStartOfDay()

private fun LocalDateTime.toValoDate(): LocalDate =
    LocalDate(year, monthValue, dayOfMonth)
