package com.istiak.auraplayer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

private val Context.playbackProgressDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_playback_progress"
)

const val WATCHED_COMPLETION_THRESHOLD_RATIO = 0.95f
const val WATCHED_FINAL_SECONDS_LONG_VIDEO_MS = 15_000L
const val LONG_VIDEO_MIN_DURATION_MS = 300_000L

private val canonicalPathCache = ConcurrentHashMap<String, String>()

/**
 * Strict fully-watched threshold:
 * - `true` ONLY when playback reaches `Player.STATE_ENDED`, OR
 *   `positionMs >= (durationMs * 0.95f).toLong()`, OR within the final 15 seconds
 *   of a long video (`durationMs >= 5 minutes`).
 * - `false` whenever `positionMs < (durationMs * 0.95f).toLong()` (and not ended).
 */
fun isVideoPositionWatched(
    positionMs: Long,
    durationMs: Long,
    isPlaybackEnded: Boolean = false
): Boolean {
    if (isPlaybackEnded) return true
    if (durationMs <= 0L || positionMs <= 0L) return false
    val threshold95Ms = (durationMs * WATCHED_COMPLETION_THRESHOLD_RATIO).toLong()
    val withinFinal15sOfLongVideo = durationMs >= LONG_VIDEO_MIN_DURATION_MS &&
        (durationMs - positionMs) <= WATCHED_FINAL_SECONDS_LONG_VIDEO_MS
    return positionMs >= threshold95Ms || withinFinal15sOfLongVideo
}

data class VideoPlaybackProgress(
    val videoUri: String,
    val filePath: String? = null,
    val videoId: Long = -1L,
    val savedPositionMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val updatedAtMs: Long = 0L,
    val isWatched: Boolean = false
) {
    val watchProgressFraction: Float
        get() {
            if (isCompleted) return 1.0f
            if (totalDurationMs <= 0L || savedPositionMs <= 0L) return 0f
            return (savedPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
        }

    val isCompleted: Boolean
        get() = (isWatched && (totalDurationMs <= 0L || isVideoPositionWatched(savedPositionMs, totalDurationMs))) ||
            isVideoPositionWatched(savedPositionMs, totalDurationMs)
}

data class PlaybackProgressSnapshot(
    val lastPlayedVideoUri: String? = null,
    val lastPlayedFilePath: String? = null,
    val lastPlayedVideoId: Long = -1L,
    val progressByKey: Map<String, VideoPlaybackProgress> = emptyMap()
) {
    fun findProgress(video: VideoItem): VideoPlaybackProgress? {
        val canonicalPath = video.effectiveCanonicalPath()
        if (canonicalPath != null) {
            progressByKey[PlaybackProgressStore.canonicalStorageKey(video.uri.toString(), canonicalPath)]
                ?.let { return it }
            progressByKey.values.firstOrNull { it.filePath == canonicalPath }
                ?.let { return it }
        }
        val uriString = video.uri.toString()
        progressByKey[PlaybackProgressStore.uriStorageKey(uriString)]?.let { return it }
        progressByKey.values.firstOrNull { it.videoUri == uriString }?.let { return it }
        if (video.id > 0L) {
            progressByKey.values.firstOrNull { it.videoId == video.id }?.let { return it }
        }
        return null
    }

    fun isLastPlayed(video: VideoItem): Boolean {
        val uriMatches = !lastPlayedVideoUri.isNullOrBlank() &&
            lastPlayedVideoUri == video.uri.toString()
        if (uriMatches) return true

        val canonicalPath = video.effectiveCanonicalPath()
        if (!lastPlayedFilePath.isNullOrBlank() && canonicalPath != null && lastPlayedFilePath == canonicalPath) {
            return true
        }
        return lastPlayedVideoId > 0L && video.id > 0L && lastPlayedVideoId == video.id
    }

    fun savedPositionMsFor(video: VideoItem, fallbackSavedPosMs: Long = 0L): Long {
        val tracked = findProgress(video)?.savedPositionMs
        return tracked ?: fallbackSavedPosMs
    }

    fun isWatched(video: VideoItem, fallbackSavedPosMs: Long = 0L): Boolean {
        val entry = findProgress(video)
        val effectivePosMs = entry?.savedPositionMs ?: fallbackSavedPosMs
        val effectiveDurationMs = (entry?.totalDurationMs ?: 0L).takeIf { it > 0L } ?: video.durationMs
        if (entry != null) {
            val reachedThreshold = isVideoPositionWatched(effectivePosMs, effectiveDurationMs)
            return (entry.isWatched && (effectiveDurationMs <= 0L || reachedThreshold)) || reachedThreshold
        }
        return isVideoPositionWatched(effectivePosMs, effectiveDurationMs)
    }

    fun watchProgressFractionFor(video: VideoItem, fallbackSavedPosMs: Long = 0L): Float {
        if (isWatched(video, fallbackSavedPosMs)) return 1.0f
        val entry = findProgress(video)
        val effectivePosMs = entry?.savedPositionMs ?: fallbackSavedPosMs
        val effectiveDurationMs = (entry?.totalDurationMs ?: 0L).takeIf { it > 0L } ?: video.durationMs
        if (effectiveDurationMs <= 0L || effectivePosMs <= 0L) return 0f
        return (effectivePosMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun hasStarted(video: VideoItem): Boolean {
        return findProgress(video) != null
    }

    fun findLastPlayedVideo(videos: List<VideoItem>): VideoItem? {
        if (videos.isEmpty()) return null
        if (!lastPlayedVideoUri.isNullOrBlank()) {
            videos.firstOrNull { it.uri.toString() == lastPlayedVideoUri }?.let { return it }
        }
        if (!lastPlayedFilePath.isNullOrBlank()) {
            videos.firstOrNull { it.effectiveCanonicalPath() == lastPlayedFilePath }?.let { return it }
        }
        if (lastPlayedVideoId > 0L) {
            videos.firstOrNull { it.id == lastPlayedVideoId }?.let { return it }
        }
        return null
    }

    fun continueWatchingItems(
        videos: List<VideoItem>,
        maxCount: Int = 5
    ): List<ContinueWatchingItem> {
        if (videos.isEmpty() || progressByKey.isEmpty() || maxCount <= 0) return emptyList()
        return videos.mapNotNull { video ->
            val entry = findProgress(video) ?: return@mapNotNull null
            if (!video.stillExistsOnStorage()) return@mapNotNull null
            val savedPosMs = entry.savedPositionMs
            val durationMs = entry.totalDurationMs.takeIf { it > 0L } ?: video.durationMs
            if (durationMs <= 0L || savedPosMs <= 5_000L || savedPosMs >= durationMs) {
                return@mapNotNull null
            }
            if (entry.isCompleted || isVideoPositionWatched(savedPosMs, durationMs)) {
                return@mapNotNull null
            }
            val progressRatio = savedPosMs.toFloat() / durationMs.toFloat()
            if (progressRatio < 0.05f || progressRatio >= WATCHED_COMPLETION_THRESHOLD_RATIO) return@mapNotNull null
            ContinueWatchingItem(
                video = video,
                savedPositionMs = savedPosMs,
                durationMs = durationMs,
                progressRatio = progressRatio.coerceIn(0f, 1f),
                remainingMs = (durationMs - savedPosMs).coerceAtLeast(0L),
                updatedAtMs = entry.updatedAtMs
            )
        }
            .sortedByDescending { it.updatedAtMs }
            .distinctBy { it.video.id }
            .take(maxCount)
    }
}

data class ContinueWatchingItem(
    val video: VideoItem,
    val savedPositionMs: Long,
    val durationMs: Long,
    val progressRatio: Float,
    val remainingMs: Long,
    val updatedAtMs: Long
)

private fun VideoItem.stillExistsOnStorage(): Boolean {
    if (uri.scheme == "file") {
        val path = uri.path
        if (!path.isNullOrBlank() && !runCatching { File(path).exists() }.getOrDefault(true)) {
            return false
        }
    }
    val rawPath = (filePath ?: vaultFilePath)?.trim()?.takeIf { it.isNotEmpty() }
    if (rawPath != null) {
        val file = File(rawPath)
        val canVerify = runCatching { file.parentFile?.canRead() == true }.getOrDefault(false)
        if (canVerify && !runCatching { file.exists() }.getOrDefault(true)) {
            return false
        }
    }
    return true
}

fun VideoItem.effectiveCanonicalPath(): String? {
    val raw = filePath?.trim()?.takeIf { it.isNotEmpty() }
        ?: vaultFilePath?.trim()?.takeIf { it.isNotEmpty() }
        ?: uri.path?.takeIf { uri.scheme == "file" && it.isNotBlank() }
    return raw?.let { candidate ->
        canonicalPathCache[candidate] ?: runCatching {
            File(candidate).canonicalPath
        }.getOrElse { candidate }.also { resolved ->
            canonicalPathCache[candidate] = resolved
        }
    }
}

/**
 * In-memory + SharedPreferences + Jetpack DataStore repository tracking:
 * - The single most recently played video (`lastPlayedVideoUri`, `lastPlayedFilePath`, `lastPlayedVideoId`)
 * - Per-video `savedPositionMs` and `totalDurationMs` keyed by canonical file path / URI so
 *   watch progress bars and Aura Blue last-played highlights stay synchronized across Home and All Videos.
 * - Updates the in-memory `StateFlow` immediately (<1ms) on player exit so `Continue Watching`
 *   reflects the new timestamp on the very first frame, then persists asynchronously on `Dispatchers.IO`
 *   using `SharedPreferences.Editor.apply()` (never `.commit()`).
 */
class PlaybackProgressStore(private val context: Context) {

    private object Keys {
        val LAST_PLAYED_URI = stringPreferencesKey("last_played_video_uri")
        val LAST_PLAYED_PATH = stringPreferencesKey("last_played_file_path")
        val LAST_PLAYED_ID = longPreferencesKey("last_played_video_id")
        val PROGRESS_MAP_JSON = stringPreferencesKey("video_progress_map_json")

        const val PREF_NAME = "aura_playback_progress_fast_cache"
        const val PREF_LAST_PLAYED_URI = "last_played_video_uri"
        const val PREF_LAST_PLAYED_PATH = "last_played_file_path"
        const val PREF_LAST_PLAYED_ID = "last_played_video_id"
        const val PREF_PROGRESS_MAP_JSON = "video_progress_map_json"
    }

    private val fastPrefs = context.applicationContext.getSharedPreferences(
        Keys.PREF_NAME,
        Context.MODE_PRIVATE
    )

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _progressStateFlow = MutableStateFlow(loadInitialSnapshotFromFastPrefs())
    val progressFlow: StateFlow<PlaybackProgressSnapshot> = _progressStateFlow.asStateFlow()

    val currentSnapshot: PlaybackProgressSnapshot
        get() = _progressStateFlow.value

    init {
        ioScope.launch {
            context.playbackProgressDataStore.data.collectLatest { prefs ->
                val dsSnapshot = PlaybackProgressSnapshot(
                    lastPlayedVideoUri = prefs[Keys.LAST_PLAYED_URI]?.takeIf { it.isNotBlank() },
                    lastPlayedFilePath = prefs[Keys.LAST_PLAYED_PATH]?.takeIf { it.isNotBlank() },
                    lastPlayedVideoId = prefs[Keys.LAST_PLAYED_ID] ?: -1L,
                    progressByKey = parseProgressJson(prefs[Keys.PROGRESS_MAP_JSON])
                )
                val current = _progressStateFlow.value
                if (dsSnapshot.progressByKey.isNotEmpty() || current.progressByKey.isEmpty()) {
                    // Merge so newer in-memory optimistic entries are never overwritten by older disk emissions
                    val mergedMap = LinkedHashMap<String, VideoPlaybackProgress>(dsSnapshot.progressByKey)
                    current.progressByKey.forEach { (key, memEntry) ->
                        val dsEntry = mergedMap[key]
                        if (dsEntry == null || memEntry.updatedAtMs >= dsEntry.updatedAtMs) {
                            mergedMap[key] = memEntry
                        }
                    }
                    _progressStateFlow.value = PlaybackProgressSnapshot(
                        lastPlayedVideoUri = current.lastPlayedVideoUri ?: dsSnapshot.lastPlayedVideoUri,
                        lastPlayedFilePath = current.lastPlayedFilePath ?: dsSnapshot.lastPlayedFilePath,
                        lastPlayedVideoId = if (current.lastPlayedVideoId > 0L) current.lastPlayedVideoId else dsSnapshot.lastPlayedVideoId,
                        progressByKey = mergedMap
                    )
                }
            }
        }
    }

    private fun loadInitialSnapshotFromFastPrefs(): PlaybackProgressSnapshot {
        return runCatching {
            PlaybackProgressSnapshot(
                lastPlayedVideoUri = fastPrefs.getString(Keys.PREF_LAST_PLAYED_URI, null)?.takeIf { it.isNotBlank() },
                lastPlayedFilePath = fastPrefs.getString(Keys.PREF_LAST_PLAYED_PATH, null)?.takeIf { it.isNotBlank() },
                lastPlayedVideoId = fastPrefs.getLong(Keys.PREF_LAST_PLAYED_ID, -1L),
                progressByKey = parseProgressJson(fastPrefs.getString(Keys.PREF_PROGRESS_MAP_JSON, null))
            )
        }.getOrDefault(PlaybackProgressSnapshot())
    }

    suspend fun getSnapshot(): PlaybackProgressSnapshot = _progressStateFlow.value

    /**
     * Immediately updates the in-memory `Continue Watching` progress state on the spot (0ms, first frame)
     * without blocking on any disk I/O.
     */
    fun updateProgressOptimistically(
        video: VideoItem,
        savedPositionMs: Long,
        totalDurationMs: Long,
        isPlaybackEnded: Boolean = false
    ): PlaybackProgressSnapshot {
        val uriString = video.uri.toString()
        val canonicalPath = video.effectiveCanonicalPath()
        val effectiveDurationMs = totalDurationMs.takeIf { it > 0L } ?: video.durationMs.coerceAtLeast(0L)
        val clampedPosMs = savedPositionMs.coerceAtLeast(0L).let { pos ->
            if (effectiveDurationMs > 0L) pos.coerceAtMost(effectiveDurationMs) else pos
        }
        val reachedWatched = isVideoPositionWatched(
            positionMs = clampedPosMs,
            durationMs = effectiveDurationMs,
            isPlaybackEnded = isPlaybackEnded
        )
        val normalizedPosMs = if (reachedWatched && effectiveDurationMs > 0L) {
            effectiveDurationMs
        } else {
            clampedPosMs
        }
        val nowMs = System.currentTimeMillis()
        val primaryKey = canonicalStorageKey(uriString, canonicalPath)

        val current = _progressStateFlow.value
        val updatedMap = current.progressByKey.toMutableMap()
        if (canonicalPath != null) {
            updatedMap.remove(uriStorageKey(uriString))
        }
        updatedMap[primaryKey] = VideoPlaybackProgress(
            videoUri = uriString,
            filePath = canonicalPath,
            videoId = video.id,
            savedPositionMs = normalizedPosMs,
            totalDurationMs = effectiveDurationMs,
            updatedAtMs = nowMs,
            isWatched = reachedWatched
        )
        val updatedSnapshot = PlaybackProgressSnapshot(
            lastPlayedVideoUri = uriString,
            lastPlayedFilePath = canonicalPath,
            lastPlayedVideoId = video.id,
            progressByKey = updatedMap
        )
        _progressStateFlow.value = updatedSnapshot
        return updatedSnapshot
    }

    /**
     * Updates in-memory state immediately and persists to storage asynchronously on `Dispatchers.IO`
     * using `SharedPreferences.Editor.apply()` (never `.commit()`) and DataStore.
     */
    suspend fun saveProgress(
        video: VideoItem,
        savedPositionMs: Long,
        totalDurationMs: Long,
        isPlaybackEnded: Boolean = false
    ) {
        val updatedSnapshot = updateProgressOptimistically(
            video = video,
            savedPositionMs = savedPositionMs,
            totalDurationMs = totalDurationMs,
            isPlaybackEnded = isPlaybackEnded
        )
        withContext(Dispatchers.IO) {
            val serializedJson = serializeProgressJson(updatedSnapshot.progressByKey)
            fastPrefs.edit()
                .putString(Keys.PREF_LAST_PLAYED_URI, updatedSnapshot.lastPlayedVideoUri ?: "")
                .putString(Keys.PREF_LAST_PLAYED_PATH, updatedSnapshot.lastPlayedFilePath ?: "")
                .putLong(Keys.PREF_LAST_PLAYED_ID, updatedSnapshot.lastPlayedVideoId)
                .putString(Keys.PREF_PROGRESS_MAP_JSON, serializedJson)
                .apply()

            context.playbackProgressDataStore.edit { prefs ->
                if (!updatedSnapshot.lastPlayedVideoUri.isNullOrBlank()) {
                    prefs[Keys.LAST_PLAYED_URI] = updatedSnapshot.lastPlayedVideoUri
                }
                if (updatedSnapshot.lastPlayedFilePath != null) {
                    prefs[Keys.LAST_PLAYED_PATH] = updatedSnapshot.lastPlayedFilePath
                } else {
                    prefs.remove(Keys.LAST_PLAYED_PATH)
                }
                prefs[Keys.LAST_PLAYED_ID] = updatedSnapshot.lastPlayedVideoId
                prefs[Keys.PROGRESS_MAP_JSON] = serializedJson
            }
        }
    }

    suspend fun clearProgress(video: VideoItem) {
        val uriString = video.uri.toString()
        val canonicalPath = video.effectiveCanonicalPath()
        val primaryKey = canonicalStorageKey(uriString, canonicalPath)
        val uriKey = uriStorageKey(uriString)

        val current = _progressStateFlow.value
        val currentMap = current.progressByKey.toMutableMap()
        currentMap.remove(primaryKey)
        currentMap.remove(uriKey)
        val keysToRemove = currentMap.entries.filter { (_, entry) ->
            (canonicalPath != null && entry.filePath == canonicalPath) ||
                entry.videoUri == uriString ||
                (video.id > 0L && entry.videoId == video.id)
        }.map { it.key }
        keysToRemove.forEach { currentMap.remove(it) }

        val lastMatchesUri = current.lastPlayedVideoUri == uriString
        val lastMatchesPath = canonicalPath != null && current.lastPlayedFilePath == canonicalPath
        val lastMatchesId = video.id > 0L && current.lastPlayedVideoId == video.id
        val updatedSnapshot = PlaybackProgressSnapshot(
            lastPlayedVideoUri = if (lastMatchesUri || lastMatchesPath || lastMatchesId) null else current.lastPlayedVideoUri,
            lastPlayedFilePath = if (lastMatchesUri || lastMatchesPath || lastMatchesId) null else current.lastPlayedFilePath,
            lastPlayedVideoId = if (lastMatchesUri || lastMatchesPath || lastMatchesId) -1L else current.lastPlayedVideoId,
            progressByKey = currentMap
        )
        _progressStateFlow.value = updatedSnapshot

        withContext(Dispatchers.IO) {
            val serializedJson = serializeProgressJson(updatedSnapshot.progressByKey)
            fastPrefs.edit()
                .putString(Keys.PREF_LAST_PLAYED_URI, updatedSnapshot.lastPlayedVideoUri ?: "")
                .putString(Keys.PREF_LAST_PLAYED_PATH, updatedSnapshot.lastPlayedFilePath ?: "")
                .putLong(Keys.PREF_LAST_PLAYED_ID, updatedSnapshot.lastPlayedVideoId)
                .putString(Keys.PREF_PROGRESS_MAP_JSON, serializedJson)
                .apply()

            context.playbackProgressDataStore.edit { prefs ->
                prefs[Keys.PROGRESS_MAP_JSON] = serializedJson
                if (lastMatchesUri || lastMatchesPath || lastMatchesId) {
                    prefs.remove(Keys.LAST_PLAYED_URI)
                    prefs.remove(Keys.LAST_PLAYED_PATH)
                    prefs.remove(Keys.LAST_PLAYED_ID)
                }
            }
        }
    }

    private fun parseProgressJson(rawJson: String?): Map<String, VideoPlaybackProgress> {
        if (rawJson.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(rawJson)
            val result = LinkedHashMap<String, VideoPlaybackProgress>(root.length())
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.optJSONObject(key) ?: continue
                val videoUri = obj.optString("videoUri", "")
                if (videoUri.isBlank()) continue
                val savedPosMs = obj.optLong("savedPositionMs", 0L)
                val totalDurMs = obj.optLong("totalDurationMs", 0L)
                val persistedWatched = if (obj.has("isWatched")) {
                    obj.optBoolean("isWatched", false)
                } else {
                    isVideoPositionWatched(savedPosMs, totalDurMs)
                }
                result[key] = VideoPlaybackProgress(
                    videoUri = videoUri,
                    filePath = obj.optString("filePath", "").takeIf { it.isNotBlank() },
                    videoId = obj.optLong("videoId", -1L),
                    savedPositionMs = savedPosMs,
                    totalDurationMs = totalDurMs,
                    updatedAtMs = obj.optLong("updatedAtMs", 0L),
                    isWatched = persistedWatched
                )
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun serializeProgressJson(map: Map<String, VideoPlaybackProgress>): String {
        val root = JSONObject()
        map.forEach { (key, entry) ->
            val obj = JSONObject().apply {
                put("videoUri", entry.videoUri)
                put("filePath", entry.filePath ?: "")
                put("videoId", entry.videoId)
                put("savedPositionMs", entry.savedPositionMs)
                put("totalDurationMs", entry.totalDurationMs)
                put("updatedAtMs", entry.updatedAtMs)
                put("isWatched", entry.isWatched)
            }
            root.put(key, obj)
        }
        return root.toString()
    }

    companion object {
        fun uriStorageKey(videoUri: String): String = "uri:$videoUri"

        fun canonicalStorageKey(videoUri: String, canonicalFilePath: String?): String {
            return if (!canonicalFilePath.isNullOrBlank()) {
                "path:$canonicalFilePath"
            } else {
                uriStorageKey(videoUri)
            }
        }
    }
}
