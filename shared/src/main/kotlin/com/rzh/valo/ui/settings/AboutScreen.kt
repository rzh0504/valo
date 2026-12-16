package com.rzh.valo.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rzh.valo.ui.LocalVersionName
import com.rzh.valo.ui.ValoDetailPage
import com.rzh.valo.ui.components.ValoGroupedCard
import io.github.neoruaa.glasmio.scaffold.rememberGlasmioFlingBehavior
import io.github.neoruaa.glasmio.ui.GlasmioAlertButtonSpec
import io.github.neoruaa.glasmio.ui.GlasmioAlertDialog
import io.github.neoruaa.glasmio.ui.GlasmioListRow
import io.github.neoruaa.glasmio.ui.GlasmioSectionTitle

/** 关于页：版本、开源仓库、数据来源与免责声明 */
@Composable
fun AboutScreen(bottomPadding: Dp) {
    val versionName = LocalVersionName.current
    val uriHandler = LocalUriHandler.current
    var showDisclaimer by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    ValoDetailPage(bottomPadding = bottomPadding, scrollState = scrollState) { padding, _ ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState, flingBehavior = rememberGlasmioFlingBehavior())
                .padding(padding),
        ) {
            GlasmioSectionTitle("应用")
            ValoGroupedCard {
                GlasmioListRow(
                    title = "版本",
                    detail = versionName.ifBlank { "2.0.0" },
                    showTopSeparator = false,
                    showDisclosure = false,
                )
                GlasmioListRow(
                    title = "开源仓库",
                    subtitle = "github.com/rzh0504/valo",
                    onClick = { runCatching { uriHandler.openUri("https://github.com/rzh0504/valo") } },
                )
                GlasmioListRow(
                    title = "数据来源",
                    subtitle = "haojiao.cc",
                    onClick = { runCatching { uriHandler.openUri("https://web.haojiao.cc") } },
                )
                GlasmioListRow(
                    title = "免责声明",
                    onClick = { showDisclaimer = true },
                )
            }
        }

        GlasmioAlertDialog(
            onDismissRequest = { showDisclaimer = false },
            visible = showDisclaimer,
            title = "免责声明",
            message = "本应用仅为赛程查询工具，请合理使用；仅供个人学习和研究使用，" +
                "不得用于商业用途，请勿高频请求接口。\n\n" +
                "数据可能存在延迟或疏漏，赛程与赛果以赛事官方发布为准。\n\n" +
                "本应用与 Riot Games 无关，VALORANT 及相关标识归其各自所有者所有。",
            buttons = listOf(
                GlasmioAlertButtonSpec("知道了", { showDisclaimer = false }),
            ),
        )
    }
}
