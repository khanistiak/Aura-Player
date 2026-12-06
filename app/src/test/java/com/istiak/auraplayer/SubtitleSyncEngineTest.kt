package com.istiak.auraplayer

import androidx.media3.common.MimeTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleSyncEngineTest {

    @Test
    fun `stepOffsetMs increments and decrements in 500ms steps and clamps bounds`() {
        assertEquals(500L, SubtitleSyncEngine.stepOffsetMs(0L, +1))
        assertEquals(1000L, SubtitleSyncEngine.stepOffsetMs(500L, +1))
        assertEquals(-500L, SubtitleSyncEngine.stepOffsetMs(0L, -1))
        assertEquals(-1500L, SubtitleSyncEngine.stepOffsetMs(-500L, -2))

        assertEquals(
            SubtitleSyncEngine.MAX_OFFSET_MS,
            SubtitleSyncEngine.stepOffsetMs(SubtitleSyncEngine.MAX_OFFSET_MS, +1)
        )
        assertEquals(
            SubtitleSyncEngine.MIN_OFFSET_MS,
            SubtitleSyncEngine.stepOffsetMs(SubtitleSyncEngine.MIN_OFFSET_MS, -1)
        )
    }

    @Test
    fun `formatSyncOffset formats signed seconds and ms badges accurately`() {
        assertEquals("0.0s", SubtitleSyncEngine.formatSyncOffset(0L))
        assertEquals("+0.5s", SubtitleSyncEngine.formatSyncOffset(500L))
        assertEquals("-0.5s", SubtitleSyncEngine.formatSyncOffset(-500L))
        assertEquals("+1.5s", SubtitleSyncEngine.formatSyncOffset(1500L))
        assertEquals("-10.0s", SubtitleSyncEngine.formatSyncOffset(-10_000L))
        assertEquals("-0.25s", SubtitleSyncEngine.formatSyncOffset(-250L))

        assertEquals("0 ms", SubtitleSyncEngine.formatSyncOffsetMillisBadge(0L))
        assertEquals("+500ms", SubtitleSyncEngine.formatSyncOffsetMillisBadge(500L))
        assertEquals("-500ms", SubtitleSyncEngine.formatSyncOffsetMillisBadge(-500L))
    }

    @Test
    fun `parseSubtitleText parses SRT and applies plus or minus 500ms real-time sync offset`() {
        val srt = """
            1
            00:00:05,000 --> 00:00:07,000
            <i>Hello</i> world!
            Second line.

            2
            00:00:10,500 --> 00:00:12,000
            Next dialogue
        """.trimIndent()

        val cues = SubtitleSyncEngine.parseSubtitleText(srt, MimeTypes.APPLICATION_SUBRIP)
        assertEquals(2, cues.size)
        assertEquals(listOf("Hello world!", "Second line."), cues[0].lines)

        // Baseline (0ms offset): cue 1 active in [5000, 7000)
        assertEquals(emptyList<String>(), SubtitleSyncEngine.activeCueLinesAt(cues, 4900L, 0L))
        assertEquals(listOf("Hello world!", "Second line."), SubtitleSyncEngine.activeCueLinesAt(cues, 5200L, 0L))
        assertEquals(emptyList<String>(), SubtitleSyncEngine.activeCueLinesAt(cues, 7100L, 0L))

        // Positive offset (+500ms) delays subtitle to [5500, 7500)
        assertEquals(emptyList<String>(), SubtitleSyncEngine.activeCueLinesAt(cues, 5200L, +500L))
        assertEquals(listOf("Hello world!", "Second line."), SubtitleSyncEngine.activeCueLinesAt(cues, 5500L, +500L))
        assertEquals(listOf("Hello world!", "Second line."), SubtitleSyncEngine.activeCueLinesAt(cues, 7200L, +500L))
        assertEquals(emptyList<String>(), SubtitleSyncEngine.activeCueLinesAt(cues, 7500L, +500L))

        // Negative offset (-500ms) advances subtitle to [4500, 6500)
        assertEquals(listOf("Hello world!", "Second line."), SubtitleSyncEngine.activeCueLinesAt(cues, 4600L, -500L))
        assertEquals(emptyList<String>(), SubtitleSyncEngine.activeCueLinesAt(cues, 6600L, -500L))
    }

    @Test
    fun `parseSubtitleText parses WebVTT with short timestamps and ASS dialogue`() {
        val vtt = """
            WEBVTT

            NOTE comment block

            01:02.500 --> 01:04.500 align:start position:10%
            <v Alice>WebVTT line
        """.trimIndent()

        val vttCues = SubtitleSyncEngine.parseSubtitleText(vtt, MimeTypes.TEXT_VTT)
        assertEquals(1, vttCues.size)
        assertEquals(62_500L, vttCues.first().startTimeMs)
        assertEquals(64_500L, vttCues.first().endTimeMs)
        assertEquals(listOf("WebVTT line"), vttCues.first().lines)

        val ass = """
            [Script Info]
            Title: Demo

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:03.50,0:00:05.00,Default,,0,0,0,,{\i1}Line 1\NLine 2{\i0}
        """.trimIndent()

        val assCues = SubtitleSyncEngine.parseSubtitleText(ass, MimeTypes.TEXT_SSA)
        assertEquals(1, assCues.size)
        assertEquals(3_500L, assCues.first().startTimeMs)
        assertEquals(5_000L, assCues.first().endTimeMs)
        assertEquals(listOf("Line 1", "Line 2"), assCues.first().lines)
    }

    @Test
    fun `embedded subtitle cue cache stores and queries shifted cues cleanly`() {
        val cache = EmbeddedSubtitleCueCache()
        cache.add(TimedSubtitleCue(10_000L, 12_000L, listOf("Embedded cue")))
        assertTrue(cache.isNotEmpty())

        assertEquals(
            listOf("Embedded cue"),
            SubtitleSyncEngine.activeCueLinesAt(cache.snapshot(), 12_200L, +500L)
        )
        assertEquals(
            emptyList<String>(),
            SubtitleSyncEngine.activeCueLinesAt(cache.snapshot(), 10_200L, +500L)
        )

        cache.clear()
        assertTrue(!cache.isNotEmpty())
    }
}
