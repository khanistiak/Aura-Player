package com.istiak.auraplayer

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mkv.MatroskaExtractor
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Locale
import java.util.TreeMap
import kotlin.math.abs

private const val TAG = "AuraMkvSeek"

// EBML / Matroska Element IDs
private const val ID_SEGMENT = 0x18538067
private const val ID_INFO = 0x1549A966
private const val ID_TIMECODE_SCALE = 0x2AD7B1
private const val ID_DURATION = 0x4489
private const val ID_CLUSTER = 0x1F43B675
private const val ID_CLUSTER_TIMECODE = 0xE7

private const val DEFAULT_TIMECODE_SCALE_NS = 1_000_000L // 1 ms
private const val HEADER_SCAN_LIMIT_BYTES = 512 * 1024
private const val FIRST_CLUSTER_FALLBACK_SCAN_BYTES = 4 * 1024 * 1024
private const val PRIMARY_CLUSTER_SCAN_BYTES = 4 * 1024 * 1024
private const val EXPANDED_CLUSTER_SCAN_BYTES = 16 * 1024 * 1024
private const val SCAN_CHUNK_BYTES = 512 * 1024
private const val MAX_SEARCH_PROBES = 7
private const val EARLY_STOP_TOLERANCE_US = 5_000_000L
private const val MAX_CACHED_CLUSTERS = 192

/**
 * Builds an [ExtractorsFactory] tuned for reliable seeking across both standard and
 * unindexed/malformed WEB-DL MKV files:
 * - Enables constant-bitrate seeking (`setConstantBitrateSeekingEnabled(true)` and
 *   `setConstantBitrateSeekingAlwaysEnabled(true)`).
 * - Optionally applies [MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES] on fallback reloads
 *   when broken or end-of-file `Cues` cause seek resets.
 * - Wraps [MatroskaExtractor] so that when `MatroskaExtractor` emits [SeekMap.Unseekable]
 *   (due to missing/malformed/skipped `Cues`), a genuine EBML Cluster-aligned [SeekMap]
 *   takes over using direct random-access probing of `0x1F43B675` Cluster boundaries.
 * - Indexed MKV files (`seekMap.isSeekable == true`) pass through untouched with zero overhead.
 */
@OptIn(UnstableApi::class)
fun createAuraExtractorsFactory(
    context: Context,
    disableMatroskaCues: Boolean,
    fallbackDurationMsProvider: () -> Long = { 0L }
): ExtractorsFactory {
    val appContext = context.applicationContext
    val baseFactory = DefaultExtractorsFactory()
        .setConstantBitrateSeekingEnabled(true)
        .setConstantBitrateSeekingAlwaysEnabled(true)
        .apply {
            if (disableMatroskaCues) {
                setMatroskaExtractorFlags(MatroskaExtractor.FLAG_DISABLE_SEEK_FOR_CUES)
            }
        }

    return object : ExtractorsFactory {
        override fun createExtractors(): Array<Extractor> = baseFactory.createExtractors()

        override fun createExtractors(
            uri: Uri,
            responseHeaders: Map<String, List<String>>
        ): Array<Extractor> {
            val rawExtractors = baseFactory.createExtractors(uri, responseHeaders)
            if (!isSeekableLocalUri(uri)) {
                return rawExtractors
            }
            return Array(rawExtractors.size) { index ->
                val extractor = rawExtractors[index]
                if (extractor is MatroskaExtractor) {
                    SeekableMatroskaExtractor(
                        delegate = extractor,
                        context = appContext,
                        uri = uri,
                        fallbackDurationMsProvider = fallbackDurationMsProvider
                    )
                } else {
                    extractor
                }
            }
        }
    }
}

private fun isSeekableLocalUri(uri: Uri): Boolean {
    val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
    return scheme == "file" || scheme == "content"
}

@OptIn(UnstableApi::class)
private class SeekableMatroskaExtractor(
    private val delegate: MatroskaExtractor,
    private val context: Context,
    private val uri: Uri,
    private val fallbackDurationMsProvider: () -> Long
) : Extractor {

    @Volatile
    private var knownInputLength: Long = C.LENGTH_UNSET.toLong()

    @Volatile
    private var activeClusterSeekMap: ClusterAlignedMkvSeekMap? = null

    override fun sniff(input: ExtractorInput): Boolean {
        val len = input.length
        if (len > 0L) knownInputLength = len
        return delegate.sniff(input)
    }

    override fun init(output: ExtractorOutput) {
        val interceptingOutput = object : ExtractorOutput {
            override fun track(id: Int, type: Int): TrackOutput = output.track(id, type)

            override fun endTracks() = output.endTracks()

            override fun seekMap(seekMap: SeekMap) {
                if (seekMap.isSeekable) {
                    // Valid native Cues seek map — pass through untouched.
                    output.seekMap(seekMap)
                    return
                }
                val fallbackDurationUs = fallbackDurationMsProvider()
                    .takeIf { it > 0L }
                    ?.times(1000L)
                    ?: C.TIME_UNSET
                val candidateDurationUs = seekMap.durationUs.takeIf {
                    it != C.TIME_UNSET && it > 0L
                } ?: fallbackDurationUs

                val clusterSeekMap = ClusterAlignedMkvSeekMap.createOrNull(
                    context = context,
                    uri = uri,
                    initialDurationUs = candidateDurationUs,
                    knownInputLength = knownInputLength
                )
                if (clusterSeekMap != null) {
                    activeClusterSeekMap?.close()
                    activeClusterSeekMap = clusterSeekMap
                    Log.i(
                        TAG,
                        "Activated Cluster-aligned seek fallback for unindexed MKV ($uri), " +
                            "durationUs=${clusterSeekMap.durationUs}"
                    )
                    output.seekMap(clusterSeekMap)
                } else {
                    output.seekMap(seekMap)
                }
            }
        }
        delegate.init(interceptingOutput)
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        val len = input.length
        if (len > 0L) knownInputLength = len
        return delegate.read(input, seekPosition)
    }

    override fun seek(position: Long, timeUs: Long) {
        delegate.seek(position, timeUs)
    }

    override fun release() {
        try {
            delegate.release()
        } finally {
            activeClusterSeekMap?.close()
            activeClusterSeekMap = null
        }
    }

    override fun getUnderlyingImplementation(): Extractor = delegate.underlyingImplementation
}

/**
 * Random-access Matroska [SeekMap] that locates real EBML Cluster boundaries
 * (`0x1F 0x43 0xB6 0x75`) and verifies their `Timestamp` (`0xE7`) child element
 * so Media3's [MatroskaExtractor] can seek cleanly into unindexed or broken-Cues MKV files.
 */
@OptIn(UnstableApi::class)
private class ClusterAlignedMkvSeekMap(
    private val pfd: ParcelFileDescriptor?,
    private val inputStream: FileInputStream,
    private val channel: FileChannel,
    private val fileLength: Long,
    private val durationUsValue: Long,
    private val timecodeScaleNs: Long,
    private val firstClusterOffset: Long,
    private val firstClusterTimeUs: Long
) : SeekMap {

    private val lock = Any()
    private val clusterCache = TreeMap<Long, Long>().apply {
        put(firstClusterTimeUs, firstClusterOffset)
    }
    private val scanBuffer = ByteArray(SCAN_CHUNK_BYTES)
    private val scanByteBuffer = ByteBuffer.wrap(scanBuffer)

    @Volatile
    private var isClosed = false

    override fun isSeekable(): Boolean = true

    override fun getDurationUs(): Long = durationUsValue

    override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints {
        val targetUs = timeUs.coerceIn(0L, durationUsValue)
        if (targetUs <= firstClusterTimeUs) {
            return SeekMap.SeekPoints(SeekPoint(0L, firstClusterOffset))
        }

        synchronized(lock) {
            if (isClosed) {
                return SeekMap.SeekPoints(SeekPoint(0L, firstClusterOffset))
            }

            // Initialize bounds from any previously discovered clusters (instant cache hit/narrowing)
            val floorEntry = clusterCache.floorEntry(targetUs)
            val ceilingEntry = clusterCache.ceilingEntry(targetUs)

            if (floorEntry != null && abs(targetUs - floorEntry.key) <= EARLY_STOP_TOLERANCE_US) {
                val firstPoint = SeekPoint(floorEntry.key, floorEntry.value)
                return if (ceilingEntry != null && ceilingEntry.key > floorEntry.key) {
                    SeekMap.SeekPoints(firstPoint, SeekPoint(ceilingEntry.key, ceilingEntry.value))
                } else {
                    SeekMap.SeekPoints(firstPoint)
                }
            }
            if (ceilingEntry != null && abs(ceilingEntry.key - targetUs) <= EARLY_STOP_TOLERANCE_US) {
                val secondPoint = SeekPoint(ceilingEntry.key, ceilingEntry.value)
                return if (floorEntry != null && floorEntry.key < ceilingEntry.key) {
                    SeekMap.SeekPoints(SeekPoint(floorEntry.key, floorEntry.value), secondPoint)
                } else {
                    SeekMap.SeekPoints(secondPoint)
                }
            }

            var lowOffset = floorEntry?.value ?: firstClusterOffset
            var lowTimeUs = floorEntry?.key ?: firstClusterTimeUs
            var highOffset = ceilingEntry?.value ?: fileLength
            var highTimeUs = ceilingEntry?.key ?: durationUsValue

            var bestOffset = lowOffset
            var bestTimeUs = lowTimeUs
            var nextOffset = ceilingEntry?.value ?: -1L
            var nextTimeUs = ceilingEntry?.key ?: -1L

            var probes = 0
            while (probes < MAX_SEARCH_PROBES && highOffset - lowOffset > 64L * 1024L && highTimeUs > lowTimeUs) {
                probes++
                val ratio = ((targetUs - lowTimeUs).toDouble() / (highTimeUs - lowTimeUs).toDouble())
                    .coerceIn(0.02, 0.98)
                val rangeBytes = (highOffset - lowOffset).coerceAtLeast(1L)
                val estimatedOffset = (lowOffset + (rangeBytes * ratio).toLong())
                    .coerceIn(lowOffset, (fileLength - 64L).coerceAtLeast(firstClusterOffset))

                val found = findValidClusterNear(
                    startOffset = estimatedOffset,
                    upperBound = highOffset.coerceAtMost(fileLength),
                    maxScanBytes = PRIMARY_CLUSTER_SCAN_BYTES
                ) ?: findValidClusterNear(
                    startOffset = estimatedOffset,
                    upperBound = fileLength,
                    maxScanBytes = EXPANDED_CLUSTER_SCAN_BYTES
                ) ?: break

                val cOffset = found.offset
                val cTimeUs = found.timeUs
                cacheCluster(cTimeUs, cOffset)

                if (cOffset == lowOffset) break

                if (cTimeUs <= targetUs) {
                    bestOffset = cOffset
                    bestTimeUs = cTimeUs
                    lowOffset = cOffset + 4L
                    lowTimeUs = cTimeUs
                } else {
                    nextOffset = cOffset
                    nextTimeUs = cTimeUs
                    highOffset = cOffset
                    highTimeUs = cTimeUs
                }

                if (abs(targetUs - cTimeUs) <= EARLY_STOP_TOLERANCE_US) {
                    break
                }
            }

            val primaryPoint = SeekPoint(bestTimeUs.coerceAtLeast(0L), bestOffset.coerceAtLeast(0L))
            return if (nextOffset >= 0L && nextTimeUs > bestTimeUs) {
                SeekMap.SeekPoints(primaryPoint, SeekPoint(nextTimeUs, nextOffset))
            } else {
                SeekMap.SeekPoints(primaryPoint)
            }
        }
    }

    private fun cacheCluster(timeUs: Long, offset: Long) {
        if (clusterCache.size >= MAX_CACHED_CLUSTERS) {
            // Keep first cluster anchored; evict an entry near the middle to preserve spread.
            val keys = clusterCache.keys.toList()
            if (keys.size > 4) {
                clusterCache.remove(keys[keys.size / 2])
            }
        }
        clusterCache[timeUs] = offset
    }

    private fun findValidClusterNear(
        startOffset: Long,
        upperBound: Long,
        maxScanBytes: Int
    ): ClusterHit? {
        var cursor = startOffset.coerceAtLeast(firstClusterOffset)
        val scanEnd = (cursor + maxScanBytes).coerceAtMost(upperBound.coerceAtMost(fileLength))
        val overlap = 32

        while (cursor < scanEnd) {
            val remaining = (scanEnd - cursor).coerceAtMost(SCAN_CHUNK_BYTES.toLong()).toInt()
            if (remaining < 16) return null
            val readCount = readFullyAt(cursor, scanBuffer, remaining)
            if (readCount < 16) return null

            var i = 0
            val searchLimit = readCount - 12
            while (i <= searchLimit) {
                if (
                    scanBuffer[i] == 0x1F.toByte() &&
                    scanBuffer[i + 1] == 0x43.toByte() &&
                    scanBuffer[i + 2] == 0xB6.toByte() &&
                    scanBuffer[i + 3] == 0x75.toByte()
                ) {
                    val clusterOffset = cursor + i
                    val parsed = validateClusterHeader(
                        buf = scanBuffer,
                        bufLimit = readCount,
                        clusterStartIdx = i,
                        clusterFileOffset = clusterOffset,
                        fileLength = fileLength,
                        timecodeScaleNs = timecodeScaleNs,
                        maxDurationUs = durationUsValue
                    )
                    if (parsed != null) {
                        return parsed
                    }
                }
                i++
            }

            if (readCount < SCAN_CHUNK_BYTES) return null
            cursor += (readCount - overlap).coerceAtLeast(1)
        }
        return null
    }

    private fun readFullyAt(position: Long, dest: ByteArray, length: Int): Int {
        var totalRead = 0
        while (totalRead < length) {
            scanByteBuffer.position(totalRead)
            scanByteBuffer.limit(length)
            val n = runCatching { channel.read(scanByteBuffer, position + totalRead) }
                .getOrElse { return totalRead }
            if (n <= 0) break
            totalRead += n
        }
        return totalRead
    }

    fun close() {
        synchronized(lock) {
            if (isClosed) return
            isClosed = true
            runCatching { channel.close() }
            runCatching { inputStream.close() }
            runCatching { pfd?.close() }
        }
    }

    private data class ClusterHit(val offset: Long, val timeUs: Long)

    companion object {
        fun createOrNull(
            context: Context,
            uri: Uri,
            initialDurationUs: Long,
            knownInputLength: Long
        ): ClusterAlignedMkvSeekMap? {
            var pfd: ParcelFileDescriptor? = null
            var fis: FileInputStream? = null
            try {
                val scheme = uri.scheme?.lowercase(Locale.US)
                if (scheme == "file") {
                    val path = uri.path ?: return null
                    val file = File(path)
                    if (!file.exists() || !file.canRead()) return null
                    fis = FileInputStream(file)
                } else if (scheme == "content") {
                    pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
                    fis = FileInputStream(pfd.fileDescriptor)
                } else {
                    return null
                }

                val channel = fis.channel
                val channelSize = runCatching { channel.size() }.getOrElse { -1L }
                val fileLength = when {
                    channelSize > 0L -> channelSize
                    knownInputLength > 0L -> knownInputLength
                    else -> {
                        runCatching { channel.close() }
                        runCatching { fis.close() }
                        runCatching { pfd?.close() }
                        return null
                    }
                }
                if (fileLength < 1024L) {
                    runCatching { channel.close() }
                    runCatching { fis.close() }
                    runCatching { pfd?.close() }
                    return null
                }

                // Read initial 512 KB header to extract TimecodeScale, Info.Duration, and first Cluster offset
                val headerLen = fileLength.coerceAtMost(HEADER_SCAN_LIMIT_BYTES.toLong()).toInt()
                val headerBuf = ByteArray(headerLen)
                val headerBB = ByteBuffer.wrap(headerBuf)
                var headerRead = 0
                while (headerRead < headerLen) {
                    headerBB.position(headerRead)
                    headerBB.limit(headerLen)
                    val n = runCatching { channel.read(headerBB, headerRead.toLong()) }.getOrElse { break }
                    if (n <= 0) break
                    headerRead += n
                }
                if (headerRead < 32) {
                    runCatching { channel.close() }
                    runCatching { fis.close() }
                    runCatching { pfd?.close() }
                    return null
                }

                val headerInfo = parseMatroskaHeaderInfo(headerBuf, headerRead)
                val effectiveTimecodeScaleNs = headerInfo.timecodeScaleNs.coerceAtLeast(1_000L)
                val effectiveDurationUs = when {
                    initialDurationUs != C.TIME_UNSET && initialDurationUs > 0L -> initialDurationUs
                    headerInfo.durationUs > 0L -> headerInfo.durationUs
                    else -> {
                        runCatching { channel.close() }
                        runCatching { fis.close() }
                        runCatching { pfd?.close() }
                        return null
                    }
                }

                val firstCluster = findFirstCluster(
                    buf = headerBuf,
                    limit = headerRead,
                    fileLength = fileLength,
                    timecodeScaleNs = effectiveTimecodeScaleNs,
                    maxDurationUs = effectiveDurationUs
                ) ?: findFirstClusterInChannel(
                    channel = channel,
                    startOffset = (headerRead - 32).coerceAtLeast(0).toLong(),
                    maxOffset = fileLength.coerceAtMost(FIRST_CLUSTER_FALLBACK_SCAN_BYTES.toLong()),
                    fileLength = fileLength,
                    timecodeScaleNs = effectiveTimecodeScaleNs,
                    maxDurationUs = effectiveDurationUs
                )
                val firstClusterOffset = firstCluster?.offset ?: 0L
                val firstClusterTimeUs = firstCluster?.timeUs ?: 0L

                if (firstCluster == null) {
                    // Unable to confirm Matroska Cluster layout in header; don't risk corrupt seeks
                    runCatching { channel.close() }
                    runCatching { fis.close() }
                    runCatching { pfd?.close() }
                    return null
                }

                return ClusterAlignedMkvSeekMap(
                    pfd = pfd,
                    inputStream = fis,
                    channel = channel,
                    fileLength = fileLength,
                    durationUsValue = effectiveDurationUs,
                    timecodeScaleNs = effectiveTimecodeScaleNs,
                    firstClusterOffset = firstClusterOffset,
                    firstClusterTimeUs = firstClusterTimeUs
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to initialize ClusterAlignedMkvSeekMap for $uri", t)
                runCatching { fis?.close() }
                runCatching { pfd?.close() }
                return null
            }
        }

        private data class HeaderInfo(
            val timecodeScaleNs: Long = DEFAULT_TIMECODE_SCALE_NS,
            val durationUs: Long = -1L
        )

        private fun parseMatroskaHeaderInfo(buf: ByteArray, limit: Int): HeaderInfo {
            var timecodeScaleNs = DEFAULT_TIMECODE_SCALE_NS
            var rawDuration = -1.0

            // Find Segment (0x18538067), then scan for Info (0x1549A966) before the first Cluster
            var i = 0
            var segmentStart = -1
            while (i + 4 <= limit) {
                if (
                    buf[i] == 0x18.toByte() &&
                    buf[i + 1] == 0x53.toByte() &&
                    buf[i + 2] == 0x80.toByte() &&
                    buf[i + 3] == 0x67.toByte()
                ) {
                    segmentStart = i + 4
                    break
                }
                i++
            }
            if (segmentStart < 0) return HeaderInfo()

            val segSizeVint = readEbmlVint(buf, segmentStart, limit, maskLeadingBit = true)
                ?: return HeaderInfo()
            var pos = segmentStart + segSizeVint.length

            while (pos + 4 <= limit) {
                // Stop scanning header once Cluster data begins
                if (
                    buf[pos] == 0x1F.toByte() &&
                    buf[pos + 1] == 0x43.toByte() &&
                    buf[pos + 2] == 0xB6.toByte() &&
                    buf[pos + 3] == 0x75.toByte()
                ) {
                    break
                }
                val idVint = readEbmlVint(buf, pos, limit, maskLeadingBit = false) ?: break
                val sizeVint = readEbmlVint(buf, pos + idVint.length, limit, maskLeadingBit = true) ?: break
                val dataStart = pos + idVint.length + sizeVint.length
                val elemSize = sizeVint.value
                if (idVint.value == ID_INFO.toLong() && elemSize > 0L) {
                    val infoEnd = (dataStart + elemSize).coerceAtMost(limit.toLong()).toInt()
                    var infoPos = dataStart
                    while (infoPos + 2 <= infoEnd) {
                        val childId = readEbmlVint(buf, infoPos, infoEnd, maskLeadingBit = false) ?: break
                        val childSize = readEbmlVint(buf, infoPos + childId.length, infoEnd, maskLeadingBit = true) ?: break
                        val childDataStart = infoPos + childId.length + childSize.length
                        val childLen = childSize.value.toInt()
                        if (childLen <= 0 || childDataStart + childLen > infoEnd) break

                        when (childId.value.toInt()) {
                            ID_TIMECODE_SCALE -> {
                                if (childLen in 1..8) {
                                    timecodeScaleNs = readUnsignedBigEndian(buf, childDataStart, childLen)
                                        .coerceAtLeast(1_000L)
                                }
                            }
                            ID_DURATION -> {
                                rawDuration = when (childLen) {
                                    4 -> java.lang.Float.intBitsToFloat(
                                        readUnsignedBigEndian(buf, childDataStart, 4).toInt()
                                    ).toDouble()
                                    8 -> java.lang.Double.longBitsToDouble(
                                        readUnsignedBigEndian(buf, childDataStart, 8)
                                    )
                                    else -> rawDuration
                                }
                            }
                        }
                        infoPos = childDataStart + childLen
                    }
                    break
                }

                if (elemSize < 0L) break
                val nextPos = dataStart + elemSize
                if (nextPos <= pos || nextPos > limit) break
                pos = nextPos.toInt()
            }

            val durationUs = if (rawDuration > 0.0) {
                ((rawDuration * timecodeScaleNs.toDouble()) / 1000.0).toLong()
            } else {
                -1L
            }
            return HeaderInfo(timecodeScaleNs = timecodeScaleNs, durationUs = durationUs)
        }

        private fun findFirstCluster(
            buf: ByteArray,
            limit: Int,
            fileLength: Long,
            timecodeScaleNs: Long,
            maxDurationUs: Long
        ): ClusterHit? {
            var i = 0
            val searchLimit = limit - 12
            while (i <= searchLimit) {
                if (
                    buf[i] == 0x1F.toByte() &&
                    buf[i + 1] == 0x43.toByte() &&
                    buf[i + 2] == 0xB6.toByte() &&
                    buf[i + 3] == 0x75.toByte()
                ) {
                    val hit = validateClusterHeader(
                        buf = buf,
                        bufLimit = limit,
                        clusterStartIdx = i,
                        clusterFileOffset = i.toLong(),
                        fileLength = fileLength,
                        timecodeScaleNs = timecodeScaleNs,
                        maxDurationUs = maxDurationUs
                    )
                    if (hit != null) return hit
                }
                i++
            }
            return null
        }

        private fun findFirstClusterInChannel(
            channel: FileChannel,
            startOffset: Long,
            maxOffset: Long,
            fileLength: Long,
            timecodeScaleNs: Long,
            maxDurationUs: Long
        ): ClusterHit? {
            if (startOffset >= maxOffset) return null
            val chunk = ByteArray(SCAN_CHUNK_BYTES)
            val bb = ByteBuffer.wrap(chunk)
            var cursor = startOffset
            val overlap = 32
            while (cursor < maxOffset) {
                val want = (maxOffset - cursor).coerceAtMost(SCAN_CHUNK_BYTES.toLong()).toInt()
                if (want < 16) return null
                var total = 0
                while (total < want) {
                    bb.position(total)
                    bb.limit(want)
                    val n = runCatching { channel.read(bb, cursor + total) }.getOrElse { break }
                    if (n <= 0) break
                    total += n
                }
                if (total < 16) return null
                var i = 0
                val limit = total - 12
                while (i <= limit) {
                    if (
                        chunk[i] == 0x1F.toByte() &&
                        chunk[i + 1] == 0x43.toByte() &&
                        chunk[i + 2] == 0xB6.toByte() &&
                        chunk[i + 3] == 0x75.toByte()
                    ) {
                        val hit = validateClusterHeader(
                            buf = chunk,
                            bufLimit = total,
                            clusterStartIdx = i,
                            clusterFileOffset = cursor + i,
                            fileLength = fileLength,
                            timecodeScaleNs = timecodeScaleNs,
                            maxDurationUs = maxDurationUs
                        )
                        if (hit != null) return hit
                    }
                    i++
                }
                if (total < SCAN_CHUNK_BYTES) return null
                cursor += (total - overlap).coerceAtLeast(1)
            }
            return null
        }

        private fun validateClusterHeader(
            buf: ByteArray,
            bufLimit: Int,
            clusterStartIdx: Int,
            clusterFileOffset: Long,
            fileLength: Long,
            timecodeScaleNs: Long,
            maxDurationUs: Long
        ): ClusterHit? {
            val sizeIdx = clusterStartIdx + 4
            if (sizeIdx >= bufLimit) return null
            val clusterSizeVint = readEbmlVint(buf, sizeIdx, bufLimit, maskLeadingBit = true) ?: return null
            val dataStartIdx = sizeIdx + clusterSizeVint.length
            val dataStartFileOffset = clusterFileOffset + 4L + clusterSizeVint.length

            // Reject obviously bogus sizes
            val clusterSize = clusterSizeVint.value
            if (clusterSize == 0L) return null
            if (clusterSize > 0L && (dataStartFileOffset + clusterSize > fileLength + 4096L)) {
                return null
            }

            // Inspect first child element — in Matroska it's Timestamp (0xE7),
            // occasionally preceded by Void (0xEC), CRC-32 (0xBF), or SilentTracks (0x5854).
            var childIdx = dataStartIdx
            var attempts = 0
            while (childIdx + 3 < bufLimit && attempts < 4) {
                attempts++
                val idByte = buf[childIdx].toInt() and 0xFF
                if (idByte == ID_CLUSTER_TIMECODE) {
                    val tsSizeVint = readEbmlVint(buf, childIdx + 1, bufLimit, maskLeadingBit = true)
                        ?: return null
                    val tsLen = tsSizeVint.value.toInt()
                    val tsDataStart = childIdx + 1 + tsSizeVint.length
                    if (tsLen !in 1..8 || tsDataStart + tsLen > bufLimit) return null
                    val nextChildIdx = tsDataStart + tsLen
                    if (nextChildIdx < bufLimit && !isPlausibleClusterChildId(buf, nextChildIdx, bufLimit)) {
                        return null
                    }
                    val rawTs = readUnsignedBigEndian(buf, tsDataStart, tsLen)
                    val timeUs = safeTicksToUs(rawTs, timecodeScaleNs)
                    if (timeUs < 0L || (maxDurationUs > 0L && timeUs > maxDurationUs + 60_000_000L)) {
                        return null
                    }
                    return ClusterHit(offset = clusterFileOffset, timeUs = timeUs)
                } else if (idByte == 0xEC || idByte == 0xBF || idByte == 0xA7 || idByte == 0xAB) {
                    val skipSize = readEbmlVint(buf, childIdx + 1, bufLimit, maskLeadingBit = true) ?: return null
                    if (skipSize.value < 0L || skipSize.value > 128_000L) return null
                    childIdx += 1 + skipSize.length + skipSize.value.toInt()
                } else if (idByte == 0x58 && childIdx + 1 < bufLimit && (buf[childIdx + 1].toInt() and 0xFF) == 0x54) {
                    val skipSize = readEbmlVint(buf, childIdx + 2, bufLimit, maskLeadingBit = true) ?: return null
                    if (skipSize.value < 0L || skipSize.value > 16_384L) return null
                    childIdx += 2 + skipSize.length + skipSize.value.toInt()
                } else {
                    return null
                }
            }
            return null
        }

        private fun isPlausibleClusterChildId(buf: ByteArray, idx: Int, limit: Int): Boolean {
            val b0 = buf[idx].toInt() and 0xFF
            return when (b0) {
                0xA3, // SimpleBlock
                0xA0, // BlockGroup
                0xA7, // Position
                0xAB, // PrevSize
                0xBF, // CRC-32
                0xEC -> true // Void
                0x58 -> idx + 1 < limit && (buf[idx + 1].toInt() and 0xFF) == 0x54 // SilentTracks
                else -> false
            }
        }

        private data class EbmlVint(val value: Long, val length: Int)

        private fun readEbmlVint(
            buf: ByteArray,
            offset: Int,
            limit: Int,
            maskLeadingBit: Boolean
        ): EbmlVint? {
            if (offset >= limit) return null
            val first = buf[offset].toInt() and 0xFF
            if (first == 0) return null

            var length = 1
            var mask = 0x80
            while (length <= 8 && (first and mask) == 0) {
                mask = mask shr 1
                length++
            }
            if (length > 8 || offset + length > limit) return null

            var value = if (maskLeadingBit) (first and (mask - 1)).toLong() else first.toLong()
            var isAllOnes = maskLeadingBit && (first and (mask - 1)) == (mask - 1)
            for (k in 1 until length) {
                val b = buf[offset + k].toInt() and 0xFF
                value = (value shl 8) or b.toLong()
                if (b != 0xFF) {
                    isAllOnes = false
                }
            }
            return EbmlVint(value = if (isAllOnes) -1L else value, length = length)
        }

        private fun readUnsignedBigEndian(buf: ByteArray, offset: Int, length: Int): Long {
            var result = 0L
            for (i in 0 until length) {
                result = (result shl 8) or (buf[offset + i].toLong() and 0xFFL)
            }
            return result
        }

        private fun safeTicksToUs(ticks: Long, timecodeScaleNs: Long): Long {
            if (ticks < 0L) return -1L
            return runCatching {
                val scaled = Math.multiplyExact(ticks, timecodeScaleNs)
                scaled / 1000L
            }.getOrElse {
                ((ticks.toDouble() * timecodeScaleNs.toDouble()) / 1000.0).toLong()
            }
        }
    }
}
