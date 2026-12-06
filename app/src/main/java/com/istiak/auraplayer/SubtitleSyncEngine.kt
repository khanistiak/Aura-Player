package com.istiak.auraplayer

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.DecoderInputBuffer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.FormatHolder
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RendererConfiguration
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.SampleStream
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.extractor.text.CueDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs

/**
 * Single parsed or decoded subtitle cue on the original unshifted media timeline (milliseconds).
 */
data class TimedSubtitleCue(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val lines: List<String>,
    val media3Cues: List<Cue> = emptyList()
)

/**
 * Core timing math, multi-format subtitle parser (.srt, .vtt, .ass/.ssa), and O(log N) cue lookup
 * for real-time subtitle synchronization with +/- 500ms step adjustments.
 *
 * Timing semantics (matching MX Player / VLC):
 * - Positive offset (+500ms, +1.0s): delays subtitles (they appear later relative to video/audio).
 * - Negative offset (-500ms, -1.0s): advances subtitles (they appear earlier relative to video/audio).
 * - Therefore, at playback position `P`, we look up unshifted cues at `P - syncOffsetMs`.
 */
object SubtitleSyncEngine {

    const val STEP_MS: Long = 500L
    const val MIN_OFFSET_MS: Long = -60_000L
    const val MAX_OFFSET_MS: Long = 60_000L

    private val ASS_OVERRIDE_REGEX = Regex("\\{[^}]*\\}")
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val SRT_OR_VTT_ARROW_REGEX = Regex("-->")
    private val TIMESTAMP_TOKEN_REGEX = Regex("(?:(\\d+):)?(\\d{1,2}):(\\d{2})[.,](\\d{1,3})")

    fun clampOffsetMs(offsetMs: Long): Long =
        offsetMs.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)

    fun stepOffsetMs(currentOffsetMs: Long, steps: Int): Long =
        clampOffsetMs(currentOffsetMs + steps * STEP_MS)

    fun formatSyncOffset(offsetMs: Long): String {
        if (offsetMs == 0L) return "0.0s"
        val sign = if (offsetMs > 0L) "+" else "-"
        val absMs = abs(offsetMs)
        val seconds = absMs / 1000.0
        return if (absMs % 100L != 0L) {
            String.format(Locale.US, "%s%.2fs", sign, seconds)
        } else {
            String.format(Locale.US, "%s%.1fs", sign, seconds)
        }
    }

    fun formatSyncOffsetMillisBadge(offsetMs: Long): String {
        if (offsetMs == 0L) return "0 ms"
        val sign = if (offsetMs > 0L) "+" else ""
        return "${sign}${offsetMs}ms"
    }

    /**
     * Returns all cues active at [playbackPositionMs] when shifted by [syncOffsetMs].
     */
    fun activeCuesAt(
        cues: List<TimedSubtitleCue>,
        playbackPositionMs: Long,
        syncOffsetMs: Long
    ): List<TimedSubtitleCue> {
        if (cues.isEmpty()) return emptyList()
        val targetTimeMs = playbackPositionMs - syncOffsetMs
        if (targetTimeMs < 0L) return emptyList()

        // Binary search for the last index with startTimeMs <= targetTimeMs
        var low = 0
        var high = cues.lastIndex
        var upperIdx = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (cues[mid].startTimeMs <= targetTimeMs) {
                upperIdx = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        if (upperIdx < 0) return emptyList()

        // Scan backwards to collect overlapping cues (bounded window for multi-minute cues)
        val active = ArrayList<TimedSubtitleCue>(2)
        val earliestReasonableStartMs = targetTimeMs - 120_000L
        var i = upperIdx
        while (i >= 0) {
            val cue = cues[i]
            if (targetTimeMs >= cue.startTimeMs && targetTimeMs < cue.endTimeMs) {
                active.add(cue)
            }
            if (cue.startTimeMs < earliestReasonableStartMs && targetTimeMs >= cue.endTimeMs) {
                break
            }
            i--
        }
        return if (active.size > 1) active.asReversed() else active
    }

    fun activeCueLinesAt(
        cues: List<TimedSubtitleCue>,
        playbackPositionMs: Long,
        syncOffsetMs: Long
    ): List<String> {
        val matches = activeCuesAt(cues, playbackPositionMs, syncOffsetMs)
        if (matches.isEmpty()) return emptyList()
        return matches.flatMap { it.lines }
    }

    suspend fun loadAndParseExternalSubtitle(
        context: Context,
        uri: Uri,
        mimeType: String?
    ): List<TimedSubtitleCue> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = when {
                uri.scheme.equals("file", ignoreCase = true) -> {
                    val path = uri.path ?: return@runCatching emptyList()
                    val f = File(path)
                    if (!f.exists()) return@runCatching emptyList()
                    f.readBytes()
                }
                else -> {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: return@runCatching emptyList()
                }
            }
            val cleanText = SubtitleUtils.decodeToCleanUtf8(bytes)
            val resolvedMime = mimeType
                ?: SubtitleUtils.detectMimeTypeFromContent(cleanText)
                ?: MimeTypes.APPLICATION_SUBRIP
            parseSubtitleText(cleanText, resolvedMime)
        }.getOrDefault(emptyList())
    }

    fun parseSubtitleText(rawContent: String, mimeType: String? = null): List<TimedSubtitleCue> {
        if (rawContent.isBlank()) return emptyList()
        val text = rawContent.trimStart('\uFEFF')
        val detectedMime = mimeType?.takeIf { it.isNotBlank() }
            ?: SubtitleUtils.detectMimeTypeFromContent(text)
            ?: MimeTypes.APPLICATION_SUBRIP

        val parsed = when (detectedMime) {
            MimeTypes.TEXT_SSA -> parseAssOrSsa(text)
            MimeTypes.TEXT_VTT -> parseSrtOrVtt(text, isVtt = true)
            else -> {
                if (text.trimStart().startsWith("WEBVTT", ignoreCase = true)) {
                    parseSrtOrVtt(text, isVtt = true)
                } else if (text.contains("Dialogue:", ignoreCase = false) &&
                    text.contains("[Events]", ignoreCase = true)
                ) {
                    parseAssOrSsa(text)
                } else {
                    parseSrtOrVtt(text, isVtt = false)
                }
            }
        }
        return parsed.sortedWith(compareBy<TimedSubtitleCue> { it.startTimeMs }.thenBy { it.endTimeMs })
    }

    private fun parseSrtOrVtt(content: String, isVtt: Boolean): List<TimedSubtitleCue> {
        val result = ArrayList<TimedSubtitleCue>()
        val lines = content.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var i = 0
        while (i < lines.size) {
            val trimmed = lines[i].trim()
            if (trimmed.isEmpty()) {
                i++
                continue
            }
            if (isVtt && (
                    trimmed.startsWith("WEBVTT", ignoreCase = true) ||
                        trimmed.startsWith("NOTE", ignoreCase = true) ||
                        trimmed.startsWith("STYLE", ignoreCase = true) ||
                        trimmed.startsWith("REGION", ignoreCase = true)
                    )
            ) {
                while (i < lines.size && lines[i].trim().isNotEmpty()) {
                    i++
                }
                continue
            }

            // Look for timing line (`start --> end`)
            var timingLineIndex = -1
            if (SRT_OR_VTT_ARROW_REGEX.containsMatchIn(trimmed)) {
                timingLineIndex = i
            } else if (i + 1 < lines.size && SRT_OR_VTT_ARROW_REGEX.containsMatchIn(lines[i + 1])) {
                // Sequence index or cue identifier line precedes timing line
                timingLineIndex = i + 1
            }

            if (timingLineIndex < 0) {
                i++
                continue
            }

            val timingRange = parseArrowTimingLine(lines[timingLineIndex])
            i = timingLineIndex + 1
            val cueLines = ArrayList<String>()
            while (i < lines.size && lines[i].trim().isNotEmpty()) {
                val cleaned = cleanSubtitleLine(lines[i], isAss = false)
                if (cleaned.isNotEmpty()) {
                    cueLines.add(cleaned)
                }
                i++
            }
            if (timingRange != null && cueLines.isNotEmpty()) {
                val (startMs, endMs) = timingRange
                if (endMs > startMs) {
                    result.add(TimedSubtitleCue(startTimeMs = startMs, endTimeMs = endMs, lines = cueLines))
                }
            }
        }
        return result
    }

    private fun parseAssOrSsa(content: String): List<TimedSubtitleCue> {
        val result = ArrayList<TimedSubtitleCue>()
        val lines = content.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var inEvents = false
        var startCol = 1
        var endCol = 2
        var textCol = 9
        var columnCount = 10

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith(";")) continue
            if (line.startsWith("[")) {
                inEvents = line.equals("[Events]", ignoreCase = true)
                continue
            }
            if (!inEvents && !line.startsWith("Dialogue:", ignoreCase = true)) {
                continue
            }
            if (line.startsWith("Format:", ignoreCase = true)) {
                val cols = line.substringAfter(':').split(',').map { it.trim().lowercase(Locale.US) }
                if (cols.isNotEmpty()) {
                    columnCount = cols.size
                    val sIdx = cols.indexOf("start")
                    val eIdx = cols.indexOf("end")
                    val tIdx = cols.indexOf("text")
                    if (sIdx >= 0) startCol = sIdx
                    if (eIdx >= 0) endCol = eIdx
                    if (tIdx >= 0) textCol = tIdx
                }
                continue
            }
            if (line.startsWith("Dialogue:", ignoreCase = true)) {
                val payload = line.substringAfter(':').trimStart()
                val fields = payload.split(',', limit = columnCount.coerceAtLeast(textCol + 1))
                if (fields.size <= maxOf(startCol, endCol, textCol)) continue
                val startMs = parseAssTimestampMs(fields[startCol].trim()) ?: continue
                val endMs = parseAssTimestampMs(fields[endCol].trim()) ?: continue
                if (endMs <= startMs) continue
                val rawText = fields[textCol]
                    .replace("\\N", "\n")
                    .replace("\\n", "\n")
                    .replace("\\h", " ")
                val cleanedLines = rawText
                    .split('\n')
                    .map { cleanSubtitleLine(it, isAss = true) }
                    .filter { it.isNotEmpty() }
                if (cleanedLines.isNotEmpty()) {
                    result.add(
                        TimedSubtitleCue(
                            startTimeMs = startMs,
                            endTimeMs = endMs,
                            lines = cleanedLines
                        )
                    )
                }
            }
        }
        return result
    }

    private fun parseArrowTimingLine(line: String): Pair<Long, Long>? {
        val parts = line.split("-->", limit = 2)
        if (parts.size != 2) return null
        val startMs = parseSrtOrVttTimestampMs(parts[0].trim()) ?: return null
        val endToken = parts[1].trim().split(Regex("\\s+"), limit = 2).firstOrNull() ?: return null
        val endMs = parseSrtOrVttTimestampMs(endToken) ?: return null
        return startMs to endMs
    }

    private fun parseSrtOrVttTimestampMs(token: String): Long? {
        val match = TIMESTAMP_TOKEN_REGEX.find(token) ?: return null
        val hours = match.groupValues[1].toLongOrNull() ?: 0L
        val minutes = match.groupValues[2].toLongOrNull() ?: return null
        val seconds = match.groupValues[3].toLongOrNull() ?: return null
        val fracRaw = match.groupValues[4]
        val millis = when (fracRaw.length) {
            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
            else -> fracRaw.take(3).toLongOrNull() ?: 0L
        }
        return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis
    }

    private fun parseAssTimestampMs(token: String): Long? {
        val match = TIMESTAMP_TOKEN_REGEX.find(token) ?: return null
        val hours = match.groupValues[1].toLongOrNull() ?: 0L
        val minutes = match.groupValues[2].toLongOrNull() ?: return null
        val seconds = match.groupValues[3].toLongOrNull() ?: return null
        val fracRaw = match.groupValues[4]
        val millis = when (fracRaw.length) {
            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L // ASS uses centiseconds (.cc)
            else -> fracRaw.take(3).toLongOrNull() ?: 0L
        }
        return ((hours * 3600L) + (minutes * 60L) + seconds) * 1000L + millis
    }

    private fun cleanSubtitleLine(rawLine: String, isAss: Boolean): String {
        var line = rawLine.replace(ASS_OVERRIDE_REGEX, "")
        if (!isAss) {
            line = line.replace(HTML_TAG_REGEX, "")
        } else {
            line = line.replace(HTML_TAG_REGEX, "")
        }
        return line
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .trim()
    }
}

/**
 * Thread-safe rolling cache of decoded embedded container cues on the unshifted media timeline.
 * Allows instant visual +/- 500ms adjustments for embedded tracks even before ExoPlayer flushes its sample queue.
 */
class EmbeddedSubtitleCueCache(
    private val maxEntries: Int = 2000
) {
    private val lock = Any()
    private val cuesByKey = LinkedHashMap<Long, TimedSubtitleCue>()
    @Volatile
    private var cachedSortedSnapshot: List<TimedSubtitleCue> = emptyList()

    fun add(cue: TimedSubtitleCue) {
        if (cue.lines.isEmpty()) return
        val key = (cue.startTimeMs shl 16) xor (cue.endTimeMs and 0xFFFFL)
        synchronized(lock) {
            val existing = cuesByKey[key]
            if (existing == cue) return
            cuesByKey[key] = cue
            if (cuesByKey.size > maxEntries) {
                val oldestKey = cuesByKey.entries.firstOrNull()?.key
                if (oldestKey != null) {
                    cuesByKey.remove(oldestKey)
                }
            }
            cachedSortedSnapshot = cuesByKey.values
                .sortedWith(compareBy<TimedSubtitleCue> { it.startTimeMs }.thenBy { it.endTimeMs })
        }
    }

    fun snapshot(): List<TimedSubtitleCue> = cachedSortedSnapshot

    fun isNotEmpty(): Boolean = cachedSortedSnapshot.isNotEmpty()

    fun clear() {
        synchronized(lock) {
            if (cuesByKey.isNotEmpty()) {
                cuesByKey.clear()
                cachedSortedSnapshot = emptyList()
            }
        }
    }
}

/**
 * Custom [DefaultRenderersFactory] that wraps Media3's [C.TRACK_TYPE_TEXT] renderer in a
 * [SyncOffsetTextRenderer], applying `syncOffsetMsProvider()` directly to subtitle sample timestamps
 * and caching decoded embedded cues for zero-latency +/- 500ms real-time synchronization.
 */
@OptIn(UnstableApi::class)
class SyncOffsetRenderersFactory(
    context: Context,
    private val syncOffsetMsProvider: () -> Long,
    private val embeddedCueCache: EmbeddedSubtitleCueCache,
    private val onEmbeddedCueCached: () -> Unit
) : DefaultRenderersFactory(context) {

    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>
    ) {
        val baseOut = ArrayList<Renderer>()
        super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, baseOut)
        baseOut.forEach { renderer ->
            out.add(
                SyncOffsetTextRenderer(
                    delegate = renderer,
                    syncOffsetMsProvider = syncOffsetMsProvider,
                    embeddedCueCache = embeddedCueCache,
                    onEmbeddedCueCached = onEmbeddedCueCached
                )
            )
        }
    }
}

@OptIn(UnstableApi::class)
private class SyncOffsetTextRenderer(
    delegate: Renderer,
    private val syncOffsetMsProvider: () -> Long,
    private val embeddedCueCache: EmbeddedSubtitleCueCache,
    private val onEmbeddedCueCached: () -> Unit
) : ForwardingRenderer(delegate) {

    private val cueDecoder = CueDecoder()
    @Volatile
    private var currentStreamOffsetUs: Long = 0L
    @Volatile
    private var currentFormat: Format? = null
    private var wrappedStream: SampleStream? = null

    override fun enable(
        configuration: RendererConfiguration,
        formats: Array<Format>,
        stream: SampleStream,
        positionUs: Long,
        joining: Boolean,
        mayRenderStartOfStream: Boolean,
        startPositionUs: Long,
        offsetUs: Long,
        mediaPeriodId: MediaSource.MediaPeriodId
    ) {
        currentStreamOffsetUs = offsetUs
        currentFormat = formats.firstOrNull()
        val wrapped = wrapStream(stream)
        wrappedStream = wrapped
        super.enable(
            configuration,
            formats,
            wrapped,
            positionUs,
            joining,
            mayRenderStartOfStream,
            startPositionUs,
            offsetUs,
            mediaPeriodId
        )
    }

    override fun replaceStream(
        formats: Array<Format>,
        stream: SampleStream,
        startPositionUs: Long,
        offsetUs: Long,
        mediaPeriodId: MediaSource.MediaPeriodId
    ) {
        currentStreamOffsetUs = offsetUs
        currentFormat = formats.firstOrNull()
        val wrapped = wrapStream(stream)
        wrappedStream = wrapped
        super.replaceStream(formats, wrapped, startPositionUs, offsetUs, mediaPeriodId)
    }

    override fun getStream(): SampleStream? = wrappedStream

    override fun disable() {
        wrappedStream = null
        super.disable()
    }

    private fun wrapStream(delegateStream: SampleStream): SampleStream {
        return object : SampleStream {
            override fun isReady(): Boolean = delegateStream.isReady()

            override fun maybeThrowError() = delegateStream.maybeThrowError()

            override fun skipData(positionUs: Long): Int {
                val syncOffsetUs = syncOffsetMsProvider() * 1000L
                val adjustedSkipTargetUs = if (syncOffsetUs > 0L) {
                    (positionUs - syncOffsetUs).coerceAtLeast(currentStreamOffsetUs)
                } else {
                    positionUs
                }
                return delegateStream.skipData(adjustedSkipTargetUs)
            }

            override fun readData(
                formatHolder: FormatHolder,
                buffer: DecoderInputBuffer,
                readFlags: Int
            ): Int {
                val result = delegateStream.readData(formatHolder, buffer, readFlags)
                if (result == C.RESULT_FORMAT_READ) {
                    currentFormat = formatHolder.format
                } else if (result == C.RESULT_BUFFER_READ &&
                    !buffer.isEndOfStream &&
                    (readFlags and SampleStream.FLAG_PEEK) == 0 &&
                    (readFlags and SampleStream.FLAG_OMIT_SAMPLE_DATA) == 0 &&
                    buffer.timeUs != C.TIME_END_OF_SOURCE
                ) {
                    val originalTimeUs = buffer.timeUs
                    val mediaStartUs = (originalTimeUs - currentStreamOffsetUs).coerceAtLeast(0L)

                    val data = buffer.data
                    if (currentFormat?.sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES &&
                        data != null &&
                        data.hasArray() &&
                        data.position() > 0
                    ) {
                        val decoded = runCatching {
                            cueDecoder.decode(
                                mediaStartUs,
                                data.array(),
                                data.arrayOffset(),
                                data.position()
                            )
                        }.getOrNull()
                        if (decoded != null) {
                            val lines = decoded.cues
                                .mapNotNull { it.text?.toString()?.trim() }
                                .filter { it.isNotEmpty() }
                            if (lines.isNotEmpty()) {
                                val startMs = decoded.startTimeUs / 1000L
                                val durMs = if (decoded.durationUs > 0L && decoded.durationUs != C.TIME_UNSET) {
                                    decoded.durationUs / 1000L
                                } else {
                                    4000L
                                }
                                embeddedCueCache.add(
                                    TimedSubtitleCue(
                                        startTimeMs = startMs,
                                        endTimeMs = startMs + durMs,
                                        lines = lines,
                                        media3Cues = decoded.cues
                                    )
                                )
                                onEmbeddedCueCached()
                            }
                        }
                    }

                    val syncOffsetUs = syncOffsetMsProvider() * 1000L
                    if (syncOffsetUs != 0L) {
                        buffer.timeUs = (originalTimeUs + syncOffsetUs).coerceAtLeast(currentStreamOffsetUs)
                    }
                }
                return result
            }
        }
    }
}
