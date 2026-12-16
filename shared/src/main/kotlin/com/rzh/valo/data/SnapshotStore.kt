package com.rzh.valo.data

import com.rzh.valo.util.logWarn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path.Companion.toPath

private const val MAX_API_CACHE_ENTRIES = 300
private const val PRUNE_INTERVAL = 20

@Serializable
private data class ApiCacheEntry(val json: String = "", val savedAt: Long = 0L)

/** 磁盘长缓存条目：内容 + 写入时间，供内存缓存恢复剩余有效期 */
class CachedJson(val json: String, val savedAt: Long)

/**
 * 磁盘快照：最近一次赛程数据落盘，供桌面小组件离线渲染、应用冷启动兜底。
 */
class SnapshotStore(
    baseDir: String,
    /** 读取缓存 JSON 前的改写（把旧缓存/快照里的号角队徽替换为虎扑队徽） */
    private val transformJson: (String) -> String = { it },
) {

    @Serializable
    data class HomeSnapshot(
        val date: String = "",
        val items: List<MatchItem> = emptyList(),
    )

    @Serializable
    data class Snapshot(
        val fetchedAt: Long = 0L,
        val items: List<MatchItem> = emptyList(),
        /** 「今天」页上次展示的列表（保存时已按过滤设置筛选），冷启动直接原样展示 */
        val homeItems: List<MatchItem> = emptyList(),
        /** 上面列表对应的日期（ISO）；当天才有意义，跨天视为未命中 */
        val homeDate: String = "",
        /**
         * [items] 实际拉取时使用的时间窗 [coveredStart, coveredEnd)。
         * 赛程页与小组件任务的窗口不同，读取方须确认请求窗口被覆盖才能命中；
         * 旧快照缺省为 0，视作不覆盖任何窗口。
         */
        val coveredStart: Long = 0L,
        val coveredEnd: Long = 0L,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val fs = FileSystem.SYSTEM
    private val file = "$baseDir/schedule_snapshot.json".toPath()
    /** 「今天」页独立小快照，避免冷启动时反序列化整个 21 天赛程文件 */
    private val homeFile = "$baseDir/home_snapshot.json".toPath()
    private val filterMetaFile = "$baseDir/tournament_filter_meta.json".toPath()
    /** 旧版只存系列赛映射的快照，仅读取兼容，不再写入 */
    private val legacySeriesFile = "$baseDir/series_index.json".toPath()
    /** 旧版单文件长缓存，首次写入新目录时清理 */
    private val legacyApiCacheFile = "$baseDir/api_cache.json".toPath()
    private val apiCacheDir = "$baseDir/api_cache".toPath()
    private val mutex = Mutex()
    private val homeMutex = Mutex()
    private var apiCacheWrites = 0

    suspend fun save(items: List<MatchItem>, coveredStart: Long, coveredEnd: Long) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val previous = loadLocked()
            writeJson(
                file,
                Snapshot(
                    fetchedAt = nowMillis(),
                    items = items,
                    homeItems = previous?.homeItems.orEmpty(),
                    homeDate = previous?.homeDate.orEmpty(),
                    coveredStart = coveredStart,
                    coveredEnd = coveredEnd,
                )
            )
        }
    }

    suspend fun saveHome(items: List<MatchItem>, date: String) = withContext(Dispatchers.IO) {
        homeMutex.withLock {
            writeJson(homeFile, HomeSnapshot(date = date, items = items))
        }
    }

    /** 优先读独立小文件；升级过渡期兼容旧版 schedule_snapshot 内的 homeItems */
    suspend fun loadHome(): HomeSnapshot? = withContext(Dispatchers.IO) {
        homeMutex.withLock {
            readJson<HomeSnapshot>(homeFile)
        } ?: mutex.withLock {
            loadLocked()?.takeIf { it.homeDate.isNotBlank() }?.let {
                HomeSnapshot(date = it.homeDate, items = it.homeItems)
            }
        }
    }

    suspend fun load(): Snapshot? = withContext(Dispatchers.IO) { mutex.withLock { loadLocked() } }

    /** 赛事过滤元数据（系列赛 + 赛区桶）：成功拉取后写入，供离线与冷启动兜底 */
    suspend fun saveFilterMeta(meta: Map<String, TournamentFilterMeta>) = withContext(Dispatchers.IO) {
        mutex.withLock { writeJson(filterMetaFile, meta) }
    }

    /** 读取过滤元数据；旧版只有系列映射时降级为仅系列信息（赛区等首次联网后补全） */
    suspend fun loadFilterMeta(): Map<String, TournamentFilterMeta>? = withContext(Dispatchers.IO) {
        mutex.withLock {
            readJson<Map<String, TournamentFilterMeta>>(filterMetaFile)
                ?: readJson<Map<String, String>>(legacySeriesFile)?.mapValues { (_, seriesId) ->
                    TournamentFilterMeta(seriesId = seriesId)
                }
        }
    }

    /**
     * 长缓存 JSON 兜底：按 key 拆分为独立小文件存放在 api_cache/ 下，避免单文件全量写放大；
     * 超过 [maxAgeMillis] 视为过期。
     */
    suspend fun loadCachedJson(key: String, maxAgeMillis: Long): CachedJson? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val entry = readJson<ApiCacheEntry>(cacheEntryPath(key))
            if (entry == null || nowMillis() - entry.savedAt > maxAgeMillis) {
                null
            } else {
                CachedJson(transformJson(entry.json), entry.savedAt)
            }
        }
    }

    suspend fun saveCachedJson(key: String, json: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            writeJson(cacheEntryPath(key), ApiCacheEntry(json = json, savedAt = nowMillis()))
            if (fs.exists(legacyApiCacheFile)) {
                runCatching { fs.delete(legacyApiCacheFile) }
            }
            apiCacheWrites++
            if (apiCacheWrites % PRUNE_INTERVAL == 0) {
                pruneApiCacheLocked()
            }
        }
    }

    private fun cacheEntryPath(key: String): okio.Path = apiCacheDir / "${sha1Hex(key)}.json"

    private fun pruneApiCacheLocked() {
        runCatching {
            if (!fs.exists(apiCacheDir)) return
            val files = fs.list(apiCacheDir).filter { it.name.endsWith(".json") }
            if (files.size <= MAX_API_CACHE_ENTRIES) return
            files
                .sortedBy { fs.metadataOrNull(it)?.lastModifiedAtMillis ?: 0L }
                .take(files.size - MAX_API_CACHE_ENTRIES)
                .forEach { fs.delete(it) }
        }.onFailure { logWarn("valo", "长缓存目录清理失败", it) }
    }

    private fun loadLocked(): Snapshot? = readJson(file)

    private inline fun <reified T : Any> readJson(path: okio.Path): T? = runCatching {
        if (!fs.exists(path)) return null
        fs.read(path) { readUtf8() }
    }
        .mapCatching { json.decodeFromString<T>(transformJson(it)) }
        .onFailure { logWarn("valo", "快照读取失败", it) }
        .getOrNull()

    private inline fun <reified T> writeJson(path: okio.Path, value: T) {
        runCatching {
            val parent = path.parent
            if (parent != null && !fs.exists(parent)) {
                fs.createDirectories(parent)
            }
            val payload = json.encodeToString(value)
            val tmp = path.parent!! / (path.name + ".tmp")
            fs.write(tmp) { writeUtf8(payload) }
            // 原子替换失败时退回直接覆盖
            runCatching { fs.atomicMove(tmp, path) }
                .onFailure {
                    fs.write(path) { writeUtf8(payload) }
                    fs.delete(tmp)
                }
        }.onFailure { logWarn("valo", "快照写入失败", it) }
    }
}
