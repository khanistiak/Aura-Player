package com.istiak.auraplayer

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

data class SavedStreamEntry(
    val url: String,
    val title: String,
    val isPinned: Boolean = false,
    val lastPlayedMs: Long = 0L
)

/**
 * Lightweight persistent repository for recent & bookmarked network streams.
 * Backed by [android.content.SharedPreferences] with crash-safe JSON serialization.
 */
class StreamHistoryRepository(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun loadStreams(): List<SavedStreamEntry> {
        val raw = runCatching { prefs.getString(KEY_SAVED_STREAMS, null) }.getOrNull()
        if (raw.isNullOrBlank()) return emptyList()

        return runCatching {
            val array = JSONArray(raw)
            val parsed = ArrayList<SavedStreamEntry>(array.length())
            val seenUrls = HashSet<String>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val url = obj.optString("url", "").trim()
                if (!isValidNetworkStreamUrl(url) || !seenUrls.add(url)) continue
                val rawTitle = obj.optString("title", "").trim()
                val title = rawTitle.ifBlank { extractDefaultStreamTitle(url) }
                val isPinned = obj.optBoolean("isPinned", false)
                val lastPlayedMs = obj.optLong("lastPlayedMs", 0L).coerceAtLeast(0L)
                parsed.add(
                    SavedStreamEntry(
                        url = url,
                        title = title,
                        isPinned = isPinned,
                        lastPlayedMs = lastPlayedMs
                    )
                )
            }
            normalizeOrderAndCap(parsed)
        }.getOrDefault(emptyList())
    }

    fun findByUrl(rawUrl: String): SavedStreamEntry? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        return loadStreams().firstOrNull { it.url == trimmed }
    }

    fun recordPlayed(rawUrl: String): List<SavedStreamEntry> {
        val trimmed = rawUrl.trim()
        if (!isValidNetworkStreamUrl(trimmed)) return loadStreams()

        val now = System.currentTimeMillis()
        val current = loadStreams().toMutableList()
        val existingIdx = current.indexOfFirst { it.url == trimmed }
        if (existingIdx >= 0) {
            val existing = current.removeAt(existingIdx)
            current.add(
                existing.copy(
                    title = existing.title.ifBlank { extractDefaultStreamTitle(trimmed) },
                    lastPlayedMs = now
                )
            )
        } else {
            current.add(
                SavedStreamEntry(
                    url = trimmed,
                    title = extractDefaultStreamTitle(trimmed),
                    isPinned = false,
                    lastPlayedMs = now
                )
            )
        }
        val normalized = normalizeOrderAndCap(current)
        saveStreams(normalized)
        return normalized
    }

    fun togglePin(url: String): List<SavedStreamEntry> {
        val trimmed = url.trim()
        val updated = loadStreams().map { entry ->
            if (entry.url == trimmed) entry.copy(isPinned = !entry.isPinned) else entry
        }
        val normalized = normalizeOrderAndCap(updated)
        saveStreams(normalized)
        return normalized
    }

    fun rename(url: String, newTitle: String): List<SavedStreamEntry> {
        val trimmedUrl = url.trim()
        val cleanTitle = newTitle.trim().ifBlank { extractDefaultStreamTitle(trimmedUrl) }
        val updated = loadStreams().map { entry ->
            if (entry.url == trimmedUrl) entry.copy(title = cleanTitle) else entry
        }
        val normalized = normalizeOrderAndCap(updated)
        saveStreams(normalized)
        return normalized
    }

    fun delete(url: String): List<SavedStreamEntry> {
        val trimmedUrl = url.trim()
        val updated = loadStreams().filterNot { it.url == trimmedUrl }
        val normalized = normalizeOrderAndCap(updated)
        saveStreams(normalized)
        return normalized
    }

    private fun normalizeOrderAndCap(entries: List<SavedStreamEntry>): List<SavedStreamEntry> {
        val deduped = entries.distinctBy { it.url }
        val pinned = deduped
            .filter { it.isPinned }
            .sortedByDescending { it.lastPlayedMs }
        val unpinned = deduped
            .filterNot { it.isPinned }
            .sortedByDescending { it.lastPlayedMs }
            .take(MAX_UNPINNED_HISTORY)
        return pinned + unpinned
    }

    private fun saveStreams(entries: List<SavedStreamEntry>) {
        runCatching {
            val array = JSONArray()
            entries.forEach { entry ->
                array.put(
                    JSONObject().apply {
                        put("url", entry.url)
                        put("title", entry.title)
                        put("isPinned", entry.isPinned)
                        put("lastPlayedMs", entry.lastPlayedMs)
                    }
                )
            }
            prefs.edit().putString(KEY_SAVED_STREAMS, array.toString()).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "aura_stream_history"
        private const val KEY_SAVED_STREAMS = "saved_streams_json"
        private const val MAX_UNPINNED_HISTORY = 10

        fun extractDefaultStreamTitle(rawUrl: String): String {
            val parsed = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull()
                ?: return "Network Stream"
            val decodedSegment = runCatching {
                Uri.decode(parsed.lastPathSegment ?: "")
            }.getOrDefault(parsed.lastPathSegment ?: "")
                .substringAfterLast('/')
                .substringBefore('?')
                .substringBefore('#')
                .trim()
            if (decodedSegment.isNotBlank()) {
                val stem = decodedSegment.substringBeforeLast('.')
                return if (stem.isNotBlank() && decodedSegment.contains('.')) stem else decodedSegment
            }
            val host = parsed.host?.trim()
            if (!host.isNullOrBlank()) return host
            return "Network Stream"
        }
    }
}
