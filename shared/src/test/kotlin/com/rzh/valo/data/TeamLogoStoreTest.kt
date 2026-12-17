package com.rzh.valo.data

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class TeamLogoStoreTest {

    private fun newStore(now: Long = 0L): TeamLogoStore =
        TeamLogoStore(Files.createTempDirectory("valo-team-logos").toString(), now = { now })

    @Test
    fun normalizesTeamNames() {
        assertEquals("100thieves", normalizeTeamName("100 Thieves"))
        assertEquals("gengesports", normalizeTeamName("Gen.G Esports"))
        assertEquals("广州花都blg", normalizeTeamName(" 广州花都BLG "))
        assertEquals("leviatan", normalizeTeamName("Leviatán"))
        assertEquals("leviatan", normalizeTeamName("Leviata\u0301n"))
        assertNull(normalizeTeamName("   "))
        assertNull(normalizeTeamName(null))
    }

    @Test
    fun seedCatalogMatchesAliases() {
        val store = newStore()
        val edg = store.logoFor("EDG")
        assertNotNull(edg)
        assertTrue(edg.startsWith("https://"))
        assertEquals(edg, store.logoFor("EDWard Gaming"))
        assertEquals(store.logoFor("NV"), store.logoFor("ENVY"))
        assertEquals(store.logoFor("100T"), store.logoFor("100 Thieves"))
        assertEquals(store.logoFor("LEV"), store.logoFor("Leviatán"))
        assertEquals(store.logoFor("LEV"), store.logoFor("Leviatan"))
        assertNull(store.logoFor("不存在的队伍"))
    }

    @Test
    fun parsesHupuLogosAndSkipsPlaceholders() {
        val json = """
            {"result":{"dayGameData":[{"matchData":[{"againstInfo":{"memberInfos":[
              {"memberName":"EDG","memberLogo":"https://i1.hoopchina.com.cn/edg.png"},
              {"memberName":"待定","memberLogo":"https://i1.hoopchina.com.cn/tbd.png"},
              {"memberName":"TBD","memberLogo":"https://i1.hoopchina.com.cn/tbd2.png"},
              {"memberName":"NOVA","memberLogo":null},
              {"memberName":null,"memberLogo":"https://i1.hoopchina.com.cn/none.png"},
              {"memberName":"KBG","memberLogo":"/relative.png"}
            ]}}]}]}}
        """.trimIndent()
        assertEquals(
            mapOf("edg" to "https://i1.hoopchina.com.cn/edg.png"),
            parseHupuTeamLogos(json),
        )
    }

    @Test
    fun resolvesFirstMatchingTeamName() {
        val store = newStore()
        val edg = assertNotNull(store.logoFor("EDG"))
        assertEquals(edg, resolveTeamLogo(store.logosFlow.value, listOf(null, "未知队", "EDWard Gaming")))
        assertNull(resolveTeamLogo(store.logosFlow.value, listOf(null, "   ", "不存在的队伍")))
    }

    @Test
    fun persistedEntriesAreMergedWithSeed() {
        val dir = Files.createTempDirectory("valo-team-logos").toString()
        var clock = 1_000L
        val store = TeamLogoStore(dir, now = { clock })
        // 模拟外部写入的累积映射（规范化 key）
        val stored = """
            {"logos":{"newteam":"https://i1.hoopchina.com.cn/new.png","edg":"https://i1.hoopchina.com.cn/edg2.png"},"lastFetchAt":900}
        """.trimIndent()
        Files.writeString(java.nio.file.Path.of(dir, "team_logos.json"), stored)
        val reloaded = TeamLogoStore(dir, now = { clock })
        // 构造阶段不阻塞主线程读盘，ensureLoaded 后才载入磁盘增量映射
        assertNull(reloaded.logoFor("NewTeam"))
        runBlocking { reloaded.ensureLoaded() }
        assertEquals("https://i1.hoopchina.com.cn/new.png", reloaded.logoFor("NewTeam"))
        assertEquals("https://i1.hoopchina.com.cn/edg2.png", reloaded.logoFor("EDG"))
        assertNotNull(reloaded.logoFor("100T"))
        assertNotEquals(reloaded.logoFor("EDG"), store.logoFor("EDG"))
    }

    @Test
    fun persistWritesDynamicEntriesOnlyWithoutSeedPollution() {
        val dir = Files.createTempDirectory("valo-team-logos-dynamic").toString()
        val store = TeamLogoStore(dir, now = { 2_000L })
        val seedEdg = assertNotNull(TeamLogoCatalog.aliases["edg"])
        store.applyFetched(
            mapOf(
                "newteam" to "https://i1.hoopchina.com.cn/new.png",
                "edg" to seedEdg,
            ),
            stamp = 2_000L,
        )
        val raw = Files.readString(java.nio.file.Path.of(dir, "team_logos.json"))
        val logos = Json.parseToJsonElement(raw).jsonObject.getValue("logos").jsonObject
        assertEquals(setOf("newteam"), logos.keys)
        assertEquals("https://i1.hoopchina.com.cn/new.png", logos.getValue("newteam").jsonPrimitive.content)
        // 种子表仍可正常命中
        val reloaded = TeamLogoStore(dir, now = { 2_000L })
        runBlocking { reloaded.ensureLoaded() }
        assertEquals(seedEdg, reloaded.logoFor("EDG"))
        assertEquals("https://i1.hoopchina.com.cn/new.png", reloaded.logoFor("NewTeam"))
    }
}
