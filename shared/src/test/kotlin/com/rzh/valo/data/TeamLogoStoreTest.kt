package com.rzh.valo.data

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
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
        assertNull(store.logoFor("不存在的队伍"))
    }

    @Test
    fun parsesHupuLogosAndSkipsPlaceholders() {
        val json = """
            {"result":{"dayGameData":[{"matchData":[{"againstInfo":{"memberInfos":[
              {"memberName":"EDG","memberLogo":"https://i1.hoopchina.com.cn/edg.png"},
              {"memberName":"待定","memberLogo":"https://i1.hoopchina.com.cn/tbd.png"},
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
    fun rewritesTeamIconsOnly() {
        val store = newStore()
        val edg = assertNotNull(store.logoFor("EDG"))
        val input = """
            {"code":200,"data":{
              "main_camp":[{"participant_id":"t1","name_main":"EDWard Gaming","name_short":"EDG","icon":"/cms/edg.png"}],
              "guest_camp":[{"participant_id":"t2","name_main":"Unknown","name_short":"UNKNOWN","icon":"/cms/x.png"}],
              "legacy_camp":[{"participant_id":"t3","name_main":"EDWard Gaming","name_short":"EDG"}],
              "team_info":{"team_id":"t1","team_name":"EDG","team_name_short":"EDG","team_icon":null},
              "previous_team_info":[{"team_id":"t1","team_name":"EDG","team_name_short":"EDG"}],
              "group_info":{"name_main":"EDG","name_sub":"EDG","icon":"/cms/group.png"}
            }}
        """.trimIndent()
        val data = Json.parseToJsonElement(store.rewriteJson(input)).jsonObject.getValue("data").jsonObject

        fun camp(name: String) = (data.getValue(name) as JsonArray)[0].jsonObject
        assertEquals(edg, camp("main_camp").getValue("icon").jsonPrimitive.content)
        assertEquals("/cms/x.png", camp("guest_camp").getValue("icon").jsonPrimitive.content)
        assertEquals(edg, camp("legacy_camp").getValue("icon").jsonPrimitive.content)
        assertEquals(edg, data.getValue("team_info").jsonObject.getValue("team_icon").jsonPrimitive.content)
        assertEquals(
            edg,
            (data.getValue("previous_team_info") as JsonArray)[0].jsonObject.getValue("team_icon").jsonPrimitive.content,
        )
        assertEquals("/cms/group.png", data.getValue("group_info").jsonObject.getValue("icon").jsonPrimitive.content)
    }

    @Test
    fun rewriteLeavesUnchangedJsonAsIs() {
        val store = newStore()
        val input = """{"name":"地图","icon":"/cms/map.png"}"""
        val rewritten = store.rewriteJson(input)
        assertEquals(input, rewritten)
        assertEquals(input, store.rewriteJson(rewritten))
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
        assertEquals(seedEdg, TeamLogoStore(dir, now = { 2_000L }).logoFor("EDG"))
    }
}
