package com.rzh.valo.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.rzh.valo.MainActivity
import com.rzh.valo.ValoApplication
import com.rzh.valo.data.HaojiaoApi
import com.rzh.valo.data.MatchItem
import com.rzh.valo.data.MatchStatus
import com.rzh.valo.data.ScheduleFilterSettings
import com.rzh.valo.data.TeamLogoStore
import com.rzh.valo.data.ThemeMode
import com.rzh.valo.data.TournamentFilterMeta
import com.rzh.valo.data.formatWidgetTime
import com.rzh.valo.data.filterBySchedule
import com.rzh.valo.data.nowMillis
import com.rzh.valo.util.runCatchingCancellable
import java.util.Locale
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 小组件配色：与 shared/ui/theme 的自定义深浅色完全一致（浅色卡片 #F2F2F3 / 深色 #1E1E1E） */
private data class WidgetPaletteColors(
    val background: Color,
    val card: Color,
    val onSurface: Color,
    val secondary: Color,
    val primary: Color,
)

private val WidgetLightColors = WidgetPaletteColors(
    background = Color(0xFFF7F7F7),
    card = Color(0xFFF2F2F3),
    onSurface = Color(0xFF000000),
    secondary = Color(0x99000000),
    primary = Color(0xFF3482FF),
)

private val WidgetDarkColors = WidgetPaletteColors(
    background = Color(0xFF141414),
    card = Color(0xFF1E1E1E),
    onSurface = Color(0xFFF2F2F2),
    secondary = Color(0x80FFFFFF),
    primary = Color(0xFF277AF7),
)

/**
 * 「近期比赛」桌面小组件：展示进行中/未开赛的比赛，开赛后即使数据源状态
 * 尚未更新也保持展示，直到真正结束才移出；全部结束时回退展示最近完赛的比赛。
 * 每场使用独立信息卡；背景按系统深浅色模式取色，配色与主程序主题一致。
 * 数据来自磁盘快照，由 [WidgetRefreshWorker] 每小时刷新一次。
 */
object ScheduleWidget : GlanceAppWidget() {

    /** 窄/宽两档响应式布局：宽档放宽队名与赛事名列 */
    private val NARROW = DpSize(250.dp, 110.dp)
    private val WIDE = DpSize(320.dp, 110.dp)

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(NARROW, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as ValoApplication).container
        val data = withContext(Dispatchers.IO) {
            container.teamLogos.ensureLoaded()
            val filterSettings = container.settingsStore.scheduleFilterSettings.first()
            WidgetData(
                items = container.repository.loadSnapshot()?.items.orEmpty(),
                filterSettings = filterSettings,
                // 后台刷新优先读磁盘快照（不发网络）；无快照时才按 TTL 拉取。
                // 条件不含 levels 是有意的：级别随 MatchItem 下发，过滤不依赖 meta，无需为此联网
                filterMeta = if (filterSettings.hiddenSeries.isEmpty() && filterSettings.zones.isEmpty()) {
                    emptyMap()
                } else {
                    runCatchingCancellable {
                        container.repository.cachedFilterMeta() ?: container.repository.tournamentFilterMeta()
                    }.getOrDefault(emptyMap())
                },
                themeMode = container.settingsStore.themeMode.first(),
            )
        }
        val palette = widgetPalette(data.themeMode)
        // 队标并发加载，优先虎扑徽标并在失败时回退号角原图（Coil 磁盘缓存命中时不发网络）
        val rows = coroutineScope {
            widgetRows(data.items, data.filterMeta, data.filterSettings).map { row ->
                async {
                    row.copy(
                        mainLogo = loadLogo(context, container.teamLogos, row.mainLogoPath, row.mainTeamNames),
                        guestLogo = loadLogo(context, container.teamLogos, row.guestLogoPath, row.guestTeamNames),
                    )
                }
            }.awaitAll()
        }
        provideContent {
            Content(
                rows = rows,
                palette = palette,
            )
        }
    }

    private data class WidgetData(
        val items: List<MatchItem>,
        val filterSettings: ScheduleFilterSettings,
        val filterMeta: Map<String, TournamentFilterMeta>,
        val themeMode: ThemeMode,
    )

    @Composable
    private fun Content(rows: List<RowModel>, palette: WidgetPalette) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(palette.background)
                .padding(10.dp),
        ) {
            if (rows.isEmpty()) {
                Column(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("暂无比赛数据", style = TextStyle(palette.secondary, fontSize = 12.sp))
                    Spacer(GlanceModifier.height(8.dp))
                    Text(
                        "点击刷新",
                        style = TextStyle(palette.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        modifier = GlanceModifier
                            .background(palette.card)
                            .cornerRadius(12.dp)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .clickable(actionRunCallback<WidgetRefreshAction>()),
                    )
                }
            } else {
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(rows) { row -> WidgetRow(row, palette) }
                }
            }
        }
    }

    @Composable
    private fun WidgetRow(row: RowModel, palette: WidgetPalette) {
        val wide = LocalSize.current.width >= WIDE.width
        val teamNameWidth = if (wide) 76.dp else 48.dp
        val competitionWidth = if (wide) 210.dp else 148.dp
        Column(GlanceModifier.fillMaxWidth()) {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(palette.card)
                    .cornerRadius(16.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clickable(
                        actionStartActivity<MainActivity>(
                            parameters = actionParametersOf(MATCH_ID_KEY to row.matchId),
                        )
                    ),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        row.timeText,
                        style = TextStyle(palette.primary, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        row.competition,
                        style = TextStyle(palette.secondary, fontSize = 10.sp),
                        maxLines = 1,
                        modifier = GlanceModifier.width(competitionWidth),
                    )
                }
                Spacer(GlanceModifier.height(6.dp))
                Box(GlanceModifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TeamBadge(row.mainTeam, row.mainLogo, palette.secondary)
                        Spacer(GlanceModifier.width(6.dp))
                        Text(
                            row.mainTeam,
                            style = TextStyle(
                                palette.onCard,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Start,
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.width(teamNameWidth),
                        )
                        Text(
                            row.score,
                            style = TextStyle(palette.onCard, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                            modifier = GlanceModifier.width(54.dp),
                        )
                        Text(
                            row.guestTeam,
                            style = TextStyle(
                                palette.onCard,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.End,
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.width(teamNameWidth),
                        )
                        Spacer(GlanceModifier.width(6.dp))
                        TeamBadge(row.guestTeam, row.guestLogo, palette.secondary)
                    }
                }
            }
            Spacer(GlanceModifier.height(8.dp))
        }
    }

    @Composable
    private fun TeamBadge(name: String, logo: Bitmap?, fallbackColor: ColorProvider) {
        Box(
            modifier = GlanceModifier.size(26.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (logo != null) {
                Image(
                    provider = ImageProvider(logo),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = GlanceModifier.size(22.dp),
                )
            } else {
                Text(
                    name.trim().take(1).uppercase(Locale.ROOT).ifBlank { "?" },
                    style = TextStyle(fallbackColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                )
            }
        }
    }

    private data class RowModel(
        val matchId: String,
        val timeText: String,
        val competition: String,
        val mainTeam: String,
        val guestTeam: String,
        val score: String,
        val mainLogoPath: String?,
        val guestLogoPath: String?,
        val mainTeamNames: List<String?> = emptyList(),
        val guestTeamNames: List<String?> = emptyList(),
        val mainLogo: Bitmap? = null,
        val guestLogo: Bitmap? = null,
    )

    private fun widgetRows(
        items: List<MatchItem>,
        filterMeta: Map<String, TournamentFilterMeta>,
        filterSettings: ScheduleFilterSettings,
    ): List<RowModel> {
        val now = nowMillis()
        val filtered = items.filterBySchedule(filterMeta, filterSettings)
        // 按状态过滤：进行中/未开赛都保留（开赛时间已过但状态未更新也继续展示），
        // 直到真正结束后才移出；全部结束时回退展示最近的完赛比赛。
        val active = filtered
            .filter { it.status != MatchStatus.FINISHED }
            .sortedBy { it.startTime }
            .take(4)
        val selected = active.ifEmpty {
            filtered.filter { it.status == MatchStatus.FINISHED }.sortedByDescending { it.startTime }.take(4)
        }
        return selected.map { item ->
            val mainParticipant = item.versus?.mainCamp?.firstOrNull()
            val guestParticipant = item.versus?.guestCamp?.firstOrNull()
            val main = mainParticipant?.displayName ?: "待定"
            val guest = guestParticipant?.displayName ?: "待定"
            val competition = item.group?.nameSub ?: item.group?.nameMain ?: item.tournament?.nameMain.orEmpty()
            RowModel(
                matchId = item.id,
                timeText = if (item.status == MatchStatus.LIVE) "进行中" else formatWidgetTime(item.startTime, now),
                competition = competition,
                mainTeam = main,
                guestTeam = guest,
                mainLogoPath = mainParticipant?.icon,
                guestLogoPath = guestParticipant?.icon,
                mainTeamNames = listOf(mainParticipant?.nameShort, mainParticipant?.nameMain),
                guestTeamNames = listOf(guestParticipant?.nameShort, guestParticipant?.nameMain),
                score = if (item.status == MatchStatus.SCHEDULED) {
                    "  VS  "
                } else {
                    "  ${item.versus?.mainScore ?: "0"} : ${item.versus?.guestScore ?: "0"}  "
                },
            )
        }
    }

    private suspend fun loadLogo(
        context: Context,
        teamLogos: TeamLogoStore,
        path: String?,
        names: List<String?>,
    ): Bitmap? {
        val fallbackUrl = HaojiaoApi.imageUrl(path)
        val primaryUrl = teamLogos.logoFor(*names.toTypedArray())
        if (primaryUrl != null) {
            executeLogo(context, primaryUrl)?.let { return it }
            if (fallbackUrl == primaryUrl) return null
        }
        return fallbackUrl?.let { executeLogo(context, it) }
    }

    private suspend fun executeLogo(context: Context, url: String): Bitmap? {
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(96)
            .allowHardware(false)
            .build()
        val result = SingletonImageLoader.get(context).execute(request)
        return (result as? SuccessResult)?.image?.toBitmap()
    }

    val MATCH_ID_KEY = ActionParameters.Key<String>(MainActivity.EXTRA_MATCH_ID)
}

/** 小组件配色（与主程序主题一致；跟随系统时使用日夜 ColorProvider 实时响应切换） */
private class WidgetPalette(
    val background: ColorProvider,
    val card: ColorProvider,
    val onCard: ColorProvider,
    val secondary: ColorProvider,
    val primary: ColorProvider,
) {
    constructor(colors: WidgetPaletteColors) : this(
        background = ColorProvider(colors.background),
        card = ColorProvider(colors.card),
        onCard = ColorProvider(colors.onSurface),
        secondary = ColorProvider(colors.secondary),
        primary = ColorProvider(colors.primary),
    )
}

private fun widgetPalette(mode: ThemeMode): WidgetPalette = when (mode) {
    ThemeMode.SYSTEM -> WidgetPalette(
        background = ColorProvider(day = WidgetLightColors.background, night = WidgetDarkColors.background),
        card = ColorProvider(day = WidgetLightColors.card, night = WidgetDarkColors.card),
        onCard = ColorProvider(day = WidgetLightColors.onSurface, night = WidgetDarkColors.onSurface),
        secondary = ColorProvider(day = WidgetLightColors.secondary, night = WidgetDarkColors.secondary),
        primary = ColorProvider(day = WidgetLightColors.primary, night = WidgetDarkColors.primary),
    )
    ThemeMode.LIGHT -> WidgetPalette(WidgetLightColors)
    ThemeMode.DARK -> WidgetPalette(WidgetDarkColors)
}

/** 小组件空态「点击刷新」：复用刷新任务的拉取→落盘→重绘链路，按唯一任务名去重入队 */
class WidgetRefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "valo_widget_refresh_once",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build(),
        )
    }
}

class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScheduleWidget

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetRefreshWorker.schedule(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetRefreshWorker.cancel(context)
    }
}
