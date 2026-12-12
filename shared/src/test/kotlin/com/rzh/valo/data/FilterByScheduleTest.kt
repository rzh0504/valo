package com.rzh.valo.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FilterByScheduleTest {

    private fun match(id: String, tournamentId: String? = null, level: String? = null) =
        MatchItem(
            id = id,
            tournament = tournamentId?.let { TournamentInfo(id = it) },
            level = level,
        )

    private val meta = mapOf(
        "t-gc" to TournamentFilterMeta(seriesId = "s-gc", zone = TournamentZones.CHINA),
        "t-vct" to TournamentFilterMeta(seriesId = "s-vct", zone = TournamentZones.GLOBAL),
        "t-emea" to TournamentFilterMeta(zone = TournamentZones.EMEA),
    )

    @Test
    fun `屏蔽系列隐藏其赛事的比赛`() {
        val items = listOf(match("m1", "t-gc"), match("m2", "t-vct"))
        val settings = ScheduleFilterSettings(hiddenSeries = setOf("s-gc"))
        assertEquals(listOf("m2"), items.filterBySchedule(meta, settings).map { it.id })
    }

    @Test
    fun `未收录系列或无系列的赛事始终保留`() {
        val items = listOf(match("m1"), match("m2", "t-unknown"), match("m3", "t-gc"))
        val settings = ScheduleFilterSettings(
            hiddenSeries = setOf("s-gc"),
            zones = setOf(TournamentZones.PACIFIC),
            levels = setOf("S"),
        )
        assertEquals(listOf("m1", "m2"), items.filterBySchedule(meta, settings).map { it.id })
    }

    @Test
    fun `未启用任何维度时不过滤`() {
        val items = listOf(match("m1", "t-gc"), match("m2"))
        assertEquals(items, items.filterBySchedule(meta, ScheduleFilterSettings()))
    }

    @Test
    fun `赛区多选取并集`() {
        val items = listOf(
            match("m1", "t-gc"),
            match("m2", "t-vct"),
            match("m3", "t-emea"),
            match("m4", "t-unknown"),
        )
        val settings = ScheduleFilterSettings(zones = setOf(TournamentZones.CHINA, TournamentZones.EMEA))
        assertEquals(listOf("m1", "m3", "m4"), items.filterBySchedule(meta, settings).map { it.id })
    }

    @Test
    fun `级别多选取并集且无级别的比赛放行`() {
        val items = listOf(
            match("m1", "t-gc", "S"),
            match("m2", "t-gc", "B"),
            match("m3", "t-gc", null),
        )
        val settings = ScheduleFilterSettings(levels = setOf("S", "A"))
        assertEquals(listOf("m1", "m3"), items.filterBySchedule(meta, settings).map { it.id })
    }

    @Test
    fun `默认设置不算自定义 增删维度均视为自定义`() {
        assertFalse(
            ScheduleFilterSettings(
                hiddenSeries = DEFAULT_HIDDEN_SERIES,
                zones = DEFAULT_SCHEDULE_ZONES,
            ).isCustomized
        )
        assertTrue(
            ScheduleFilterSettings(
                hiddenSeries = DEFAULT_HIDDEN_SERIES,
                zones = setOf(TournamentZones.CHINA),
            ).isCustomized
        )
        assertTrue(
            ScheduleFilterSettings(
                hiddenSeries = DEFAULT_HIDDEN_SERIES,
                zones = DEFAULT_SCHEDULE_ZONES,
                levels = setOf("S"),
            ).isCustomized
        )
    }

    @Test
    fun `维度之间取交集`() {
        val items = listOf(
            match("m1", "t-gc", "S"),
            match("m2", "t-gc", "B"),
            match("m3", "t-vct", "S"),
            match("m4", "t-unknown", "B"),
        )
        val settings = ScheduleFilterSettings(
            hiddenSeries = setOf("s-gc"),
            zones = setOf(TournamentZones.GLOBAL),
            levels = setOf("S"),
        )
        assertEquals(listOf("m3"), items.filterBySchedule(meta, settings).map { it.id })
    }
}
