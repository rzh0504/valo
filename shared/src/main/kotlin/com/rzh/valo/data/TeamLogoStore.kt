package com.rzh.valo.data

import com.rzh.valo.util.logWarn
import com.rzh.valo.util.runCatchingCancellable
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okio.FileSystem
import okio.Path.Companion.toPath

@Serializable
private data class StoredTeamLogos(
    val logos: Map<String, String> = emptyMap(),
    val lastFetchAt: Long = 0L,
    val schemaVersion: Int = 0,
)

/**
 * 队伍徽标映射：内置虎扑队徽种子，并在刷新赛程时从虎扑无畏契约赛程接口增量累积
 * `memberName → memberLogo`（只增不减），供号角 JSON 解析时把所有队伍图标覆盖为虎扑徽标。
 */
class TeamLogoStore(
    baseDir: String,
    private val now: () -> Long = ::nowMillis,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val fs = FileSystem.SYSTEM
    private val file = "$baseDir/team_logos.json".toPath()
    private val mutex = Mutex()
    private val client: HttpClient by lazy {
        HttpClient {
            expectSuccess = false
            install(HttpTimeout) {
                connectTimeoutMillis = 8_000
                requestTimeoutMillis = 15_000
            }
        }
    }

    @Volatile
    private var dynamicLogos: Map<String, String> = emptyMap()

    private val _logos = MutableStateFlow(TeamLogoCatalog.aliases)
    val logosFlow: StateFlow<Map<String, String>> = _logos.asStateFlow()

    private var logos: Map<String, String>
        get() = _logos.value
        set(value) {
            _logos.value = value
        }

    @Volatile
    private var lastFetchAt: Long = 0L

    init {
        loadFromDisk()
    }

    /** 按队名（任一命中即可）返回虎扑徽标 URL；未收录返回 null */
    fun logoFor(vararg names: String?): String? = resolveTeamLogo(logos, names.asList())

    /**
     * 把号角 JSON 里队伍对象（含 name_short/team_name 等）的 icon/team_icon 替换为虎扑徽标；
     * 未命中或本来一致时原样返回输入，避免无谓的重新序列化。
     */
    fun rewriteJson(jsonText: String): String {
        if (logos.isEmpty()) return jsonText
        val root = runCatching { Json.parseToJsonElement(jsonText) }.getOrNull() ?: return jsonText
        val rewritten = rewriteElement(root)
        return if (rewritten === root) jsonText else rewritten.toString()
    }

    /** 拉取虎扑赛程并合并队徽映射；带节流与单飞，失败静默保留旧数据 */
    suspend fun refresh(force: Boolean = false) {
        if (!force && now() - lastFetchAt < REFRESH_INTERVAL_MILLIS) return
        if (!mutex.tryLock()) return
        try {
            if (!force && now() - lastFetchAt < REFRESH_INTERVAL_MILLIS) return
            val fetched = fetch() ?: return
            val stamp = now()
            applyFetched(fetched, stamp)
        } finally {
            mutex.unlock()
        }
    }

    internal fun applyFetched(fetched: Map<String, String>, stamp: Long = now()) {
        if (fetched.isEmpty()) return
        val nextDynamic = HashMap(dynamicLogos)
        for ((key, url) in fetched) {
            if (TeamLogoCatalog.aliases[key] == url) {
                nextDynamic.remove(key)
            } else {
                nextDynamic[key] = url
            }
        }
        dynamicLogos = nextDynamic
        logos = mergeWithSeed(nextDynamic)
        lastFetchAt = stamp
        persist(nextDynamic, stamp)
    }

    private suspend fun fetch(): Map<String, String>? = withContext(Dispatchers.IO) {
        val result = runCatchingCancellable {
            val response = client.get(HUPU_SCHEDULE_URL) {
                header(HttpHeaders.Accept, "application/json")
                header(HttpHeaders.UserAgent, USER_AGENT)
                header("Referer", HUPU_REFERER)
            }
            if (response.status.value !in 200..299) return@runCatchingCancellable emptyMap()
            parseHupuTeamLogos(response.bodyAsText())
        }
        result.onFailure { logWarn("valo", "虎扑队徽映射刷新失败", it) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun loadFromDisk() {
        runCatching {
            if (!fs.exists(file)) return@runCatching
            val stored = json.decodeFromString<StoredTeamLogos>(fs.read(file) { readUtf8() })
            val loadedDynamic = if (stored.schemaVersion >= SCHEMA_VERSION) {
                stored.logos
            } else {
                // 兼容旧版：旧文件曾把种子表一并落盘，升级时剔除与种子一致的条目
                stored.logos.filter { (key, url) -> TeamLogoCatalog.aliases[key] != url }
            }
            dynamicLogos = loadedDynamic
            logos = mergeWithSeed(loadedDynamic)
            lastFetchAt = stored.lastFetchAt
        }.onFailure { logWarn("valo", "队徽映射读取失败", it) }
    }

    private fun mergeWithSeed(dynamic: Map<String, String>): Map<String, String> =
        if (dynamic.isEmpty()) {
            TeamLogoCatalog.aliases
        } else {
            buildMap(TeamLogoCatalog.aliases.size + dynamic.size) {
                putAll(TeamLogoCatalog.aliases)
                putAll(dynamic)
            }
        }

    private fun persist(dynamic: Map<String, String>, lastFetchAt: Long) {
        runCatching {
            val parent = file.parent
            if (parent != null && !fs.exists(parent)) fs.createDirectories(parent)
            val payload = json.encodeToString(
                StoredTeamLogos(
                    logos = dynamic,
                    lastFetchAt = lastFetchAt,
                    schemaVersion = SCHEMA_VERSION,
                )
            )
            val tmp = parent!! / (file.name + ".tmp")
            fs.write(tmp) { writeUtf8(payload) }
            runCatching { fs.atomicMove(tmp, file) }.onFailure {
                fs.write(file) { writeUtf8(payload) }
                fs.delete(tmp)
            }
        }.onFailure { logWarn("valo", "队徽映射写入失败", it) }
    }

    private fun rewriteElement(element: JsonElement): JsonElement = when (element) {
        is JsonObject -> rewriteObject(element)
        is JsonArray -> {
            var changed = false
            val items = ArrayList<JsonElement>(element.size)
            for (item in element) {
                val rewritten = rewriteElement(item)
                if (rewritten !== item) changed = true
                items.add(rewritten)
            }
            if (changed) JsonArray(items) else element
        }
        else -> element
    }

    private fun rewriteObject(obj: JsonObject): JsonObject {
        val iconKey = iconKeyFor(obj)
        var targetKey: String? = null
        var targetLogo: String? = null
        if (iconKey != null) {
            val logo = logoFor(*teamNamesOf(obj).toTypedArray())
            if (logo != null && stringValue(obj, iconKey) != logo) {
                targetKey = iconKey
                targetLogo = logo
            }
        }
        var changed = targetKey != null
        val copy = LinkedHashMap<String, JsonElement>(obj.size + 1)
        for ((key, value) in obj) {
            copy[key] = if (key == targetKey) {
                JsonPrimitive(targetLogo!!)
            } else {
                val rewritten = rewriteElement(value)
                if (rewritten !== value) changed = true
                rewritten
            }
        }
        if (targetKey != null && !obj.containsKey(targetKey)) {
            copy[targetKey] = JsonPrimitive(targetLogo!!)
        }
        return if (changed) JsonObject(copy) else obj
    }

    private fun iconKeyFor(obj: JsonObject): String? {
        val nameShort = stringValue(obj, "name_short")
        val teamShort = stringValue(obj, "team_name_short")
        val teamName = stringValue(obj, "team_name")
        val nameMain = stringValue(obj, "name_main")
        val identifier = stringValue(obj, "participant_id") ?: stringValue(obj, "unique_id")
        val teamLike = nameShort != null || teamShort != null || teamName != null ||
            (identifier != null && nameMain != null)
        if (!teamLike) return null
        return when {
            obj.containsKey("team_icon") -> "team_icon"
            obj.containsKey("icon") -> "icon"
            teamName != null || teamShort != null -> "team_icon"
            else -> "icon"
        }
    }

    private fun teamNamesOf(obj: JsonObject): List<String> = listOfNotNull(
        stringValue(obj, "name_short"),
        stringValue(obj, "team_name_short"),
        stringValue(obj, "team_name"),
        stringValue(obj, "name_main"),
        stringValue(obj, "name"),
    )

    private fun stringValue(obj: JsonObject, key: String): String? {
        val primitive = obj[key] as? JsonPrimitive ?: return null
        if (!primitive.isString) return null
        return primitive.content.takeIf { it.isNotBlank() }
    }

    companion object {
        const val REFRESH_INTERVAL_MILLIS = 12 * 60 * 60 * 1000L
        private const val SCHEMA_VERSION = 1
        private const val HUPU_SCHEDULE_URL =
            "https://match-api.hupu.com/1/8.2.10/matchallapi/bff/standard/getScheduleListByTagForH5" +
                "?businessType=common&businessId=val&datasource=navigation"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Valo) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36"
        private const val HUPU_REFERER =
            "https://offline-download.hupu.com/online/prod/310016/detail.html"
    }
}

/** 从映射表中按候选队名依次查找虎扑徽标 URL；未收录返回 null */
fun resolveTeamLogo(logos: Map<String, String>, names: List<String?>): String? {
    for (name in names) {
        val key = normalizeTeamName(name) ?: continue
        logos[key]?.let { return it }
    }
    return null
}

/** 队名规范化：忽略大小写与空白/标点，仅保留字母、数字与汉字 */
internal fun normalizeTeamName(name: String?): String? {
    if (name.isNullOrBlank()) return null
    val builder = StringBuilder(name.length)
    for (c in name.lowercase()) {
        if (c.isLetterOrDigit()) builder.append(c)
    }
    return builder.toString().takeIf { it.isNotEmpty() }
}

/** 从虎扑赛程响应提取 `memberName → memberLogo`（跳过待定与空值） */
internal fun parseHupuTeamLogos(jsonText: String): Map<String, String> {
    val root = runCatching { Json.parseToJsonElement(jsonText) }.getOrNull() as? JsonObject ?: return emptyMap()
    val days = ((root["result"] as? JsonObject)?.get("dayGameData") as? JsonArray) ?: return emptyMap()
    val result = LinkedHashMap<String, String>()
    for (day in days) {
        val matches = ((day as? JsonObject)?.get("matchData") as? JsonArray) ?: continue
        for (match in matches) {
            val infos = (((match as? JsonObject)?.get("againstInfo") as? JsonObject)?.get("memberInfos") as? JsonArray)
                ?: continue
            for (info in infos) {
                val obj = info as? JsonObject ?: continue
                val name = stringField(obj, "memberName") ?: continue
                val logo = stringField(obj, "memberLogo") ?: continue
                if (!logo.startsWith("http://") && !logo.startsWith("https://")) continue
                val key = normalizeTeamName(name) ?: continue
                if (key == "待定") continue
                result[key] = logo
            }
        }
    }
    return result
}

private fun stringField(obj: JsonObject, key: String): String? {
    val primitive = obj[key] as? JsonPrimitive ?: return null
    if (!primitive.isString) return null
    return primitive.content.takeIf { it.isNotBlank() }
}
