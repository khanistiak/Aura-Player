package com.istiak.auraplayer

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

private val Context.playbackMemoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_playback_memory"
)

private val inMemoryPlaybackCache = ConcurrentHashMap<String, VideoPlaybackMemory>()

data class VideoPlaybackMemory(
    val videoId: Long,
    val videoUri: String,
    val resumePositionMs: Long = 0L,
    val selectedAudioGroupIndex: Int = -1,
    val selectedAudioTrackIndex: Int = -1,
    val selectedSubtitleGroupIndex: Int = -1,
    val selectedSubtitleTrackIndex: Int = -1,
    val areSubtitlesEnabled: Boolean = true,
    val subtitleSyncOffsetMs: Long = 0L,
    val scaleMode: PlayerScaleMode = PlayerScaleMode.FIT,
    val externalSubtitlePath: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Persists smart per-video playback memory in memory + SharedPreferences + Jetpack DataStore:
 * - Exact resume timestamp (`resumePositionMs`)
 * - Selected audio track (`selectedAudioGroupIndex`, `selectedAudioTrackIndex`)
 * - Selected subtitle track (`selectedSubtitleGroupIndex`, `selectedSubtitleTrackIndex`, `areSubtitlesEnabled`)
 * - Subtitle synchronization offset (`subtitleSyncOffsetMs`)
 * - Aspect ratio / scale mode (`scaleMode`)
 * - Downloaded or external subtitle file path (`externalSubtitlePath`)
 */
class PlaybackMemoryRepository(private val context: Context) {

    private val fastPrefs = context.applicationContext.getSharedPreferences(
        "aura_playback_memory_fast_cache",
        Context.MODE_PRIVATE
    )

    private fun rawKeyForVideo(videoId: Long, videoUri: String): String {
        val stableId = if (videoId > 0L) "vid_$videoId" else "uri_${videoUri.hashCode()}"
        return "memory_$stableId"
    }

    private fun keyForVideo(videoId: Long, videoUri: String): Preferences.Key<String> {
        return stringPreferencesKey(rawKeyForVideo(videoId, videoUri))
    }

    fun updateMemoryInMemory(memory: VideoPlaybackMemory) {
        val rawKey = rawKeyForVideo(memory.videoId, memory.videoUri)
        inMemoryPlaybackCache[rawKey] = memory
    }

    fun observeMemory(videoId: Long, videoUri: String): Flow<VideoPlaybackMemory?> {
        val prefKey = keyForVideo(videoId, videoUri)
        val rawKey = rawKeyForVideo(videoId, videoUri)
        return context.playbackMemoryDataStore.data.map { prefs ->
            inMemoryPlaybackCache[rawKey]
                ?: prefs[prefKey]?.let { rawJson -> parseJson(videoId, videoUri, rawJson) }
        }
    }

    suspend fun getMemory(videoId: Long, videoUri: String): VideoPlaybackMemory? {
        val rawKey = rawKeyForVideo(videoId, videoUri)
        inMemoryPlaybackCache[rawKey]?.let { return it }
        return withContext(Dispatchers.IO) {
            fastPrefs.getString(rawKey, null)?.let { fastJson ->
                parseJson(videoId, videoUri, fastJson)?.also { inMemoryPlaybackCache[rawKey] = it }
            } ?: run {
                val prefKey = keyForVideo(videoId, videoUri)
                val prefs = context.playbackMemoryDataStore.data.first()
                prefs[prefKey]?.let { rawJson ->
                    parseJson(videoId, videoUri, rawJson)?.also { inMemoryPlaybackCache[rawKey] = it }
                }
            }
        }
    }

    suspend fun saveMemory(memory: VideoPlaybackMemory) {
        val rawKey = rawKeyForVideo(memory.videoId, memory.videoUri)
        inMemoryPlaybackCache[rawKey] = memory
        withContext(Dispatchers.IO) {
            val prefKey = keyForVideo(memory.videoId, memory.videoUri)
            val json = JSONObject().apply {
                put("videoId", memory.videoId)
                put("videoUri", memory.videoUri)
                put("resumePositionMs", memory.resumePositionMs)
                put("selectedAudioGroupIndex", memory.selectedAudioGroupIndex)
                put("selectedAudioTrackIndex", memory.selectedAudioTrackIndex)
                put("selectedSubtitleGroupIndex", memory.selectedSubtitleGroupIndex)
                put("selectedSubtitleTrackIndex", memory.selectedSubtitleTrackIndex)
                put("areSubtitlesEnabled", memory.areSubtitlesEnabled)
                put("subtitleSyncOffsetMs", memory.subtitleSyncOffsetMs)
                put("scaleMode", memory.scaleMode.name)
                put("externalSubtitlePath", memory.externalSubtitlePath ?: "")
                put("updatedAtMs", System.currentTimeMillis())
            }.toString()

            fastPrefs.edit()
                .putString(rawKey, json)
                .apply()

            context.playbackMemoryDataStore.edit { prefs ->
                prefs[prefKey] = json
            }
        }
    }

    suspend fun clearResumePosition(videoId: Long, videoUri: String) = withContext(Dispatchers.IO) {
        val existing = getMemory(videoId, videoUri)
        if (existing != null) {
            saveMemory(existing.copy(resumePositionMs = 0L))
        }
    }

    private fun parseJson(
        fallbackId: Long,
        fallbackUri: String,
        rawJson: String
    ): VideoPlaybackMemory? {
        return try {
            val obj = JSONObject(rawJson)
            val scaleName = obj.optString("scaleMode", PlayerScaleMode.FIT.name)
            val resolvedScale = runCatching { PlayerScaleMode.valueOf(scaleName) }
                .getOrDefault(PlayerScaleMode.FIT)
            val extSub = obj.optString("externalSubtitlePath", "").takeIf { it.isNotBlank() }
            VideoPlaybackMemory(
                videoId = obj.optLong("videoId", fallbackId),
                videoUri = obj.optString("videoUri", fallbackUri),
                resumePositionMs = obj.optLong("resumePositionMs", 0L),
                selectedAudioGroupIndex = obj.optInt("selectedAudioGroupIndex", -1),
                selectedAudioTrackIndex = obj.optInt("selectedAudioTrackIndex", -1),
                selectedSubtitleGroupIndex = obj.optInt("selectedSubtitleGroupIndex", -1),
                selectedSubtitleTrackIndex = obj.optInt("selectedSubtitleTrackIndex", -1),
                areSubtitlesEnabled = obj.optBoolean("areSubtitlesEnabled", true),
                subtitleSyncOffsetMs = obj.optLong("subtitleSyncOffsetMs", 0L),
                scaleMode = resolvedScale,
                externalSubtitlePath = extSub,
                updatedAtMs = obj.optLong("updatedAtMs", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }
}
