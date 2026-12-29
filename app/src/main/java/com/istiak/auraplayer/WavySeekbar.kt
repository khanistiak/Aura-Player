package com.istiak.auraplayer

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.istiak.auraplayer.ui.theme.PlayerSeekPeriwinkle
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SeekThumbRequest(
    val uri: Uri,
    val bucketMs: Long,
    val immediate: Boolean = false
)

private sealed interface SeekFrameExtractOutcome {
    data class Frame(val bitmap: Bitmap?) : SeekFrameExtractOutcome
    data object Unsupported : SeekFrameExtractOutcome
}

/**
 * Crash-safe asynchronous scrub frame extractor backed by a single reusable per-video
 * [MediaMetadataRetriever] running on a dedicated single-thread IO executor and a 64-entry
 * `LruCache<Long, Bitmap>` keyed by 2-second buckets (`timeMs / 2000L`).
 * - Eagerly initializes the retriever `dataSource` once per video (supporting local paths,
 *   `content://` URIs, and `ParcelFileDescriptor` fallback) and releases it in [release].
 * - Debounces scrub requests (~100ms) while keeping the last successfully decoded preview
 *   visible (never resetting back to the empty placeholder during active scrubbing).
 * - Handles H.265/HEVC/HDR/Dolby Vision containers via `getScaledFrameAtTime(OPTION_CLOSEST_SYNC)`
 *   with safe fallback to `getFrameAtTime(OPTION_CLOSEST_SYNC)`, `OPTION_CLOSEST`, and
 *   software `ARGB_8888` conversion for `HARDWARE` bitmaps.
 */
@Stable
class SeekThumbnailProvider(context: Context) {
    private val appContext = context.applicationContext
    private val cache = object : LruCache<Long, Bitmap>(64) {}
    private val imageCache = object : LruCache<Long, ImageBitmap>(64) {}
    private val workerExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "aura-seek-thumb").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }
    private val workerDispatcher = workerExecutor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + workerDispatcher)
    private val requestChannel = Channel<SeekThumbRequest>(Channel.CONFLATED)

    @Volatile
    private var activeVideoKeyStr: String? = null

    @Volatile
    private var activeFilePath: String? = null

    @Volatile
    private var latestRequestedUri: Uri? = null

    @Volatile
    private var latestRequestedBucketMs: Long = -1L

    @Volatile
    private var isUnsupportedUri: Boolean = false

    @Volatile
    private var retrieverInitFailures: Int = 0

    @Volatile
    private var isReleased: Boolean = false

    @Volatile
    private var activeVideoIsPortrait: Boolean = false

    @Volatile
    private var hasDetectedMetadataOrientation: Boolean = false

    private val retrieverLock = Any()
    private var sessionRetriever: MediaMetadataRetriever? = null
    private var sessionPfd: ParcelFileDescriptor? = null
    private var sessionRetrieverUriKey: String? = null

    private var currentScrubPreview by mutableStateOf<ImageBitmap?>(null)
    private var cacheRevision by mutableIntStateOf(0)
    var isPortraitVideo by mutableStateOf(false)
        private set

    init {
        scope.launch {
            var lastDecodeStartMs = 0L
            try {
                for (initialReq in requestChannel) {
                    if (!isActive || isReleased) break
                    var req = initialReq
                    while (true) {
                        val newer = requestChannel.tryReceive().getOrNull() ?: break
                        req = newer
                    }

                    if (!req.immediate) {
                        val nowMs = System.nanoTime() / 1_000_000L
                        val elapsedMs = (nowMs - lastDecodeStartMs).coerceAtLeast(0L)
                        val throttleWaitMs = (SCRUB_DEBOUNCE_MS - elapsedMs).coerceAtLeast(SCRUB_DEBOUNCE_MS / 2L)
                        if (throttleWaitMs > 0L) {
                            delay(throttleWaitMs)
                            if (!isActive || isReleased) break
                            while (true) {
                                val newer = requestChannel.tryReceive().getOrNull() ?: break
                                req = newer
                            }
                            val newestUri = latestRequestedUri
                            val newestBucket = latestRequestedBucketMs
                            if (newestUri != null && newestBucket >= 0L && newestUri.toString() == activeVideoKeyStr) {
                                req = SeekThumbRequest(
                                    uri = newestUri,
                                    bucketMs = newestBucket,
                                    immediate = req.immediate
                                )
                            }
                        }
                    }

                    val uri = req.uri
                    val bucketMs = req.bucketMs
                    val uriStr = uri.toString()
                    if (uriStr != activeVideoKeyStr || isUnsupportedUri || isRemoteStreamUri(uri)) {
                        continue
                    }

                    // bucketMs < 0 is a pre-warm request when player opens the video
                    if (bucketMs < 0L) {
                        synchronized(retrieverLock) {
                            ensureSessionRetrieverLocked(uri, activeFilePath)
                        }
                        continue
                    }

                    val bucketKey = cacheKeyFor(bucketMs)
                    val cachedImage = resolveCachedImageBitmap(bucketKey)
                    if (cachedImage != null) {
                        withContext(Dispatchers.Main.immediate) {
                            if (!isReleased && uriStr == activeVideoKeyStr) {
                                currentScrubPreview = cachedImage
                            }
                        }
                        continue
                    }

                    lastDecodeStartMs = System.nanoTime() / 1_000_000L
                    val outcome = extractFrameBitmap(uri, activeFilePath, bucketMs)
                    if (!isActive || isReleased || uriStr != activeVideoKeyStr) {
                        continue
                    }

                    withContext(Dispatchers.Main.immediate) {
                        if (!isReleased && uriStr == activeVideoKeyStr) {
                            when (outcome) {
                                SeekFrameExtractOutcome.Unsupported -> {
                                    retrieverInitFailures++
                                    if (retrieverInitFailures >= 3) {
                                        isUnsupportedUri = true
                                    }
                                }
                                is SeekFrameExtractOutcome.Frame -> {
                                    retrieverInitFailures = 0
                                    val extracted = outcome.bitmap
                                    if (extracted != null && !extracted.isRecycled) {
                                        val img = extracted.asImageBitmap()
                                        cache.put(bucketKey, extracted)
                                        imageCache.put(bucketKey, img)
                                        cacheRevision++
                                        currentScrubPreview = img
                                    }
                                }
                            }
                        }
                    }

                    // If the user scrubbed further while the decode was running, queue the latest target.
                    val newestUri = latestRequestedUri
                    val newestBucket = latestRequestedBucketMs
                    if (
                        newestUri != null &&
                        newestBucket >= 0L &&
                        newestBucket != bucketMs &&
                        newestUri.toString() == activeVideoKeyStr &&
                        cache.get(cacheKeyFor(newestBucket)) == null
                    ) {
                        requestChannel.trySend(
                            SeekThumbRequest(uri = newestUri, bucketMs = newestBucket, immediate = false)
                        )
                    }
                }
            } finally {
                closeRetrieverSafely()
                runCatching { workerExecutor.shutdown() }
            }
        }
    }

    fun bucketFor(targetMs: Long): Long = (targetMs.coerceAtLeast(0L) / BUCKET_DURATION_MS) * BUCKET_DURATION_MS

    private fun cacheKeyFor(targetMs: Long): Long = targetMs.coerceAtLeast(0L) / BUCKET_DURATION_MS

    private fun resolveCachedImageBitmap(bucketKey: Long): ImageBitmap? {
        imageCache.get(bucketKey)?.let { return it }
        val bmp = cache.get(bucketKey) ?: return null
        if (bmp.isRecycled) {
            cache.remove(bucketKey)
            return null
        }
        return bmp.asImageBitmap().also { imageCache.put(bucketKey, it) }
    }

    fun setVideoUri(
        videoUri: Uri?,
        initialIsPortrait: Boolean = false,
        filePath: String? = null
    ) {
        val nextKey = videoUri?.toString()
        if (!filePath.isNullOrBlank()) {
            activeFilePath = filePath
        }
        if (nextKey == activeVideoKeyStr) {
            if (!hasDetectedMetadataOrientation && initialIsPortrait != activeVideoIsPortrait) {
                activeVideoIsPortrait = initialIsPortrait
                isPortraitVideo = initialIsPortrait
            }
            return
        }
        activeVideoKeyStr = nextKey
        activeFilePath = filePath
        latestRequestedUri = videoUri
        latestRequestedBucketMs = -1L
        retrieverInitFailures = 0
        isUnsupportedUri = videoUri == null || isRemoteStreamUri(videoUri)
        activeVideoIsPortrait = initialIsPortrait
        hasDetectedMetadataOrientation = false
        isPortraitVideo = initialIsPortrait
        runCatching { cache.evictAll() }
        runCatching { imageCache.evictAll() }
        currentScrubPreview = null
        cacheRevision++

        if (videoUri != null && !isUnsupportedUri && !isReleased) {
            // Pre-initialize single reusable MediaMetadataRetriever once when player opens video
            requestChannel.trySend(SeekThumbRequest(uri = videoUri, bucketMs = -1L, immediate = true))
        }
    }

    fun onScrubEnded(videoUri: Uri? = null, finalTargetMs: Long? = null) {
        if (
            videoUri != null &&
            finalTargetMs != null &&
            !isReleased &&
            !isRemoteStreamUri(videoUri) &&
            !isUnsupportedUri &&
            videoUri.toString() == activeVideoKeyStr
        ) {
            val finalBucketMs = bucketFor(finalTargetMs)
            latestRequestedUri = videoUri
            latestRequestedBucketMs = finalBucketMs
            val cached = resolveCachedImageBitmap(cacheKeyFor(finalBucketMs))
            if (cached != null) {
                currentScrubPreview = cached
            } else {
                requestChannel.trySend(
                    SeekThumbRequest(uri = videoUri, bucketMs = finalBucketMs, immediate = true)
                )
            }
        }
    }

    fun getThumbnailFor(videoUri: Uri?, targetMs: Long): ImageBitmap? {
        if (isReleased || videoUri == null || isRemoteStreamUri(videoUri)) return null
        if (videoUri.toString() != activeVideoKeyStr) return null
        @Suppress("UNUSED_VARIABLE")
        val rev = cacheRevision
        val targetKey = cacheKeyFor(targetMs)
        resolveCachedImageBitmap(targetKey)?.let { return it }

        val snapshot = runCatching { cache.snapshot() }.getOrNull()
        if (!snapshot.isNullOrEmpty()) {
            var nearestKey: Long? = null
            var smallestDistance = Long.MAX_VALUE
            for ((cachedKey, bitmap) in snapshot) {
                if (!bitmap.isRecycled) {
                    val distance = abs(cachedKey - targetKey)
                    if (distance < smallestDistance) {
                        smallestDistance = distance
                        nearestKey = cachedKey
                    }
                }
            }
            if (nearestKey != null) {
                resolveCachedImageBitmap(nearestKey)?.let { return it }
            }
        }
        return currentScrubPreview
    }

    fun requestThumbnail(videoUri: Uri?, targetMs: Long) {
        if (isReleased || videoUri == null || isRemoteStreamUri(videoUri)) return
        val uriStr = videoUri.toString()
        if (uriStr != activeVideoKeyStr) {
            setVideoUri(videoUri)
        }
        if (isUnsupportedUri) return

        val bucketMs = bucketFor(targetMs)
        latestRequestedUri = videoUri
        latestRequestedBucketMs = bucketMs
        val cached = resolveCachedImageBitmap(cacheKeyFor(bucketMs))
        if (cached != null) {
            currentScrubPreview = cached
            return
        }
        requestChannel.trySend(SeekThumbRequest(uri = videoUri, bucketMs = bucketMs, immediate = false))
    }

    fun release() {
        isReleased = true
        latestRequestedUri = null
        latestRequestedBucketMs = -1L
        runCatching { requestChannel.close() }
        runCatching { scope.cancel() }
        runCatching {
            workerExecutor.execute {
                closeRetrieverSafely()
                runCatching { workerExecutor.shutdown() }
            }
        }
        runCatching { cache.evictAll() }
        runCatching { imageCache.evictAll() }
        currentScrubPreview = null
        cacheRevision++
    }

    private fun isRemoteStreamUri(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
        return scheme == "http" || scheme == "https" || scheme == "rtsp" || scheme == "rtmp" || scheme == "udp"
    }

    private fun closeRetrieverSafely() {
        synchronized(retrieverLock) {
            val existing = sessionRetriever
            val existingPfd = sessionPfd
            sessionRetriever = null
            sessionPfd = null
            sessionRetrieverUriKey = null
            if (existing != null) {
                runCatching { existing.release() }
            }
            if (existingPfd != null) {
                runCatching { existingPfd.close() }
            }
        }
    }

    private fun detectVideoIsPortrait(retriever: MediaMetadataRetriever): Boolean? {
        return runCatching {
            val rawWidth = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.trim()
                ?.toIntOrNull()
                ?: return@runCatching null
            val rawHeight = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.trim()
                ?.toIntOrNull()
                ?: return@runCatching null
            if (rawWidth <= 0 || rawHeight <= 0) return@runCatching null

            val rotation = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.trim()
                ?.toIntOrNull()
                ?: 0
            val normalizedRotation = ((rotation % 360) + 360) % 360
            val isRotated = normalizedRotation == 90 || normalizedRotation == 270
            val effectiveWidth = if (isRotated) rawHeight else rawWidth
            val effectiveHeight = if (isRotated) rawWidth else rawHeight
            effectiveHeight > effectiveWidth
        }.getOrNull()
    }

    private fun ensureSessionRetrieverLocked(videoUri: Uri, filePath: String?): MediaMetadataRetriever? {
        if (isReleased) return null
        val key = videoUri.toString()
        val existing = sessionRetriever
        if (existing != null && sessionRetrieverUriKey == key) {
            return existing
        }
        val prev = sessionRetriever
        val prevPfd = sessionPfd
        sessionRetriever = null
        sessionPfd = null
        sessionRetrieverUriKey = null
        if (prev != null) {
            runCatching { prev.release() }
        }
        if (prevPfd != null) {
            runCatching { prevPfd.close() }
        }

        var activeRetriever: MediaMetadataRetriever? = null
        var openedPfd: ParcelFileDescriptor? = null

        fun tryBindRetriever(block: (MediaMetadataRetriever) -> ParcelFileDescriptor?): Boolean {
            val candidate = MediaMetadataRetriever()
            return try {
                val pfd = block(candidate)
                if (isReleased) {
                    runCatching { candidate.release() }
                    runCatching { pfd?.close() }
                    false
                } else {
                    activeRetriever = candidate
                    openedPfd = pfd
                    true
                }
            } catch (_: Throwable) {
                runCatching { candidate.release() }
                false
            }
        }

        // 1. For content:// URIs, try setDataSource(context, uri) first, then fresh-retriever ParcelFileDescriptor fallback
        if (videoUri.scheme.equals("content", ignoreCase = true)) {
            if (!tryBindRetriever { r ->
                    r.setDataSource(appContext, videoUri)
                    null
                }
            ) {
                tryBindRetriever { r ->
                    val pfd = appContext.contentResolver.openFileDescriptor(videoUri, "r")
                        ?: throw IllegalStateException("Unable to open PFD")
                    try {
                        r.setDataSource(pfd.fileDescriptor)
                        pfd
                    } catch (t: Throwable) {
                        runCatching { pfd.close() }
                        throw t
                    }
                }
            }
        }

        // 2. Direct file path fallback (or primary for file:// / path URIs)
        if (activeRetriever == null) {
            val candidatePath = filePath?.takeIf { it.isNotBlank() }
                ?: videoUri.takeIf { it.scheme.equals("file", ignoreCase = true) || it.scheme == null }?.path
            val localFile = candidatePath?.let { File(it) }
            if (localFile != null && localFile.exists() && localFile.canRead()) {
                tryBindRetriever { r ->
                    r.setDataSource(localFile.absolutePath)
                    null
                }
            }
        }

        // 3. Generic setDataSource(context, uri) fallback for non-content schemes
        if (activeRetriever == null && !videoUri.scheme.equals("content", ignoreCase = true)) {
            tryBindRetriever { r ->
                r.setDataSource(appContext, videoUri)
                null
            }
        }

        val created = activeRetriever
        if (created == null || isReleased) {
            runCatching { created?.release() }
            runCatching { openedPfd?.close() }
            return null
        }

        val detectedPortrait = detectVideoIsPortrait(created)
        if (detectedPortrait != null) {
            activeVideoIsPortrait = detectedPortrait
            hasDetectedMetadataOrientation = true
            scope.launch(Dispatchers.Main.immediate) {
                if (!isReleased && key == activeVideoKeyStr) {
                    isPortraitVideo = detectedPortrait
                }
            }
        }

        sessionRetriever = created
        sessionPfd = openedPfd
        sessionRetrieverUriKey = key
        return created
    }

    private fun extractFrameBitmap(videoUri: Uri, filePath: String?, bucketMs: Long): SeekFrameExtractOutcome {
        if (isReleased || videoUri.toString() != activeVideoKeyStr) {
            return SeekFrameExtractOutcome.Frame(null)
        }
        return try {
            val finalBitmap = synchronized(retrieverLock) {
                if (isReleased || videoUri.toString() != activeVideoKeyStr) {
                    return@synchronized null
                }
                val retriever = ensureSessionRetrieverLocked(videoUri, filePath)
                    ?: return SeekFrameExtractOutcome.Unsupported
                val isPortrait = activeVideoIsPortrait
                val targetWidth = if (isPortrait) PORTRAIT_THUMB_WIDTH else LANDSCAPE_THUMB_WIDTH
                val targetHeight = if (isPortrait) PORTRAIT_THUMB_HEIGHT else LANDSCAPE_THUMB_HEIGHT
                val timeUs = bucketMs.coerceAtLeast(0L) * 1000L

                val decoded = extractCandidateFrame(retriever, timeUs, targetWidth, targetHeight)
                    ?: if (timeUs == 0L) {
                        extractCandidateFrame(retriever, 1_000_000L, targetWidth, targetHeight)
                    } else {
                        null
                    }
                decoded
            }

            if (
                finalBitmap != null &&
                !finalBitmap.isRecycled &&
                finalBitmap.width > 0 &&
                finalBitmap.height > 0 &&
                !isReleased &&
                videoUri.toString() == activeVideoKeyStr
            ) {
                val frameIsPortrait = finalBitmap.height > finalBitmap.width
                if (!hasDetectedMetadataOrientation && frameIsPortrait != activeVideoIsPortrait) {
                    activeVideoIsPortrait = frameIsPortrait
                    val key = videoUri.toString()
                    scope.launch(Dispatchers.Main.immediate) {
                        if (!isReleased && key == activeVideoKeyStr) {
                            isPortraitVideo = frameIsPortrait
                        }
                    }
                }
                SeekFrameExtractOutcome.Frame(finalBitmap)
            } else {
                SeekFrameExtractOutcome.Frame(null)
            }
        } catch (_: Throwable) {
            SeekFrameExtractOutcome.Frame(null)
        }
    }

    private fun extractCandidateFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        // 1. Primary: fast scaled keyframe extraction (API 27+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val scaledSync = try {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    targetWidth,
                    targetHeight
                )
            } catch (_: Throwable) {
                null
            }
            if (scaledSync != null && !scaledSync.isRecycled && scaledSync.width > 0 && scaledSync.height > 0) {
                return toSoftwareBitmapIfNeeded(scaledSync)
            }
        }

        // 2. Fallback 1: full sync keyframe + manual software scaling (for HDR/DV containers where getScaledFrameAtTime fails)
        val rawSync = try {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Throwable) {
            null
        }
        if (rawSync != null && !rawSync.isRecycled && rawSync.width > 0 && rawSync.height > 0) {
            return scaleBitmapSafely(toSoftwareBitmapIfNeeded(rawSync), targetWidth, targetHeight)
        }

        // 3. Fallback 2: OPTION_CLOSEST scaled/full decode for sparse keyframes or Cues-less MKV files
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val scaledClosest = try {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    targetWidth,
                    targetHeight
                )
            } catch (_: Throwable) {
                null
            }
            if (scaledClosest != null && !scaledClosest.isRecycled && scaledClosest.width > 0 && scaledClosest.height > 0) {
                return toSoftwareBitmapIfNeeded(scaledClosest)
            }
        }

        val rawClosest = try {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
        } catch (_: Throwable) {
            null
        }
        if (rawClosest != null && !rawClosest.isRecycled && rawClosest.width > 0 && rawClosest.height > 0) {
            return scaleBitmapSafely(toSoftwareBitmapIfNeeded(rawClosest), targetWidth, targetHeight)
        }

        return null
    }

    private fun toSoftwareBitmapIfNeeded(bitmap: Bitmap): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            val copy = runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
            if (copy != null) {
                runCatching { bitmap.recycle() }
                return copy
            }
        }
        return bitmap
    }

    companion object {
        private const val BUCKET_DURATION_MS = 2000L
        private const val SCRUB_DEBOUNCE_MS = 100L
        private const val PORTRAIT_THUMB_WIDTH = 180
        private const val PORTRAIT_THUMB_HEIGHT = 320
        private const val LANDSCAPE_THUMB_WIDTH = 320
        private const val LANDSCAPE_THUMB_HEIGHT = 180
    }

    private fun scaleBitmapSafely(source: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val srcW = source.width.coerceAtLeast(1)
        val srcH = source.height.coerceAtLeast(1)
        val scale = minOf(maxWidth.toFloat() / srcW, maxHeight.toFloat() / srcH, 1f)
        val dstW = (srcW * scale).roundToInt().coerceAtLeast(1)
        val dstH = (srcH * scale).roundToInt().coerceAtLeast(1)
        if (dstW == srcW && dstH == srcH) return source
        return runCatching {
            Bitmap.createScaledBitmap(source, dstW, dstH, true).also { scaled ->
                if (scaled !== source && !source.isRecycled) {
                    source.recycle()
                }
            }
        }.getOrDefault(source)
    }
}

/**
 * High-FPS SeekBar Row with Thumb-Anchored Floating Preview Tooltip (`WavySeekbar.kt`):
 * - Uses lambda state reads (`positionProvider: () -> Long`) so 60/120fps playback interpolation
 *   only redraws the seekbar `Canvas` and 1-second-derived timestamp text without recomposing
 *   `VideoPlayerScreen` or the surrounding Liquid Glass HUD.
 * - Relative, non-jumping drag scrubbing (`detectHorizontalDragGestures`): anchors
 *   `dragStartPositionMs = positionProvider()` on finger down and advances/rewinds proportionally
 *   (`dragStartPositionMs + (cumulativeDragPx / usableWidth) * durationMs`) so touching the bar
 *   never snaps/jumps before dragging.
 * - Deferred `onSeekCommit`: updates lightweight preview state while dragging and commits
 *   `exoPlayer.seekTo()` once cleanly on finger lift (`onDragEnd` / `onDragCancel`).
 */
@Composable
fun SeekBarWithFloatingTooltip(
    positionProvider: () -> Long,
    durationMs: Long,
    isPlaying: Boolean,
    isScrubbing: Boolean,
    chapters: List<VideoChapter>,
    abLoopStartMs: Long?,
    abLoopEndMs: Long?,
    onSeekStartOrUpdate: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    seekBarTestTag: String,
    showTimestamps: Boolean,
    showRemainingTime: Boolean = false,
    onToggleRemainingTime: () -> Unit = {},
    seekThumbnailProvider: SeekThumbnailProvider? = null,
    videoUri: Uri? = null,
    hapticFeedbackEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var containerWidthPx by remember { mutableIntStateOf(0) }
    var containerRootX by remember { mutableFloatStateOf(0f) }
    var seekbarStartX by remember { mutableFloatStateOf(0f) }
    var seekbarWidthPx by remember { mutableFloatStateOf(0f) }
    var previewCardWidthPx by remember { mutableIntStateOf(with(density) { 172.dp.roundToPx() }) }
    var previewCardHeightPx by remember { mutableIntStateOf(with(density) { 126.dp.roundToPx() }) }
    var wasScrubbing by remember { mutableStateOf(false) }

    LaunchedEffect(seekThumbnailProvider, isScrubbing) {
        if (wasScrubbing && !isScrubbing) {
            seekThumbnailProvider?.onScrubEnded(videoUri, positionProvider())
        }
        wasScrubbing = isScrubbing
    }

    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            containerWidthPx = coords.size.width
            containerRootX = coords.positionInRoot().x
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (showTimestamps) {
                SeekTimestampLabel(positionProvider = positionProvider)
                Spacer(modifier = Modifier.width(12.dp))
            }

            WavyVideoSeekBar(
                positionProvider = positionProvider,
                durationMs = durationMs,
                isPlaying = isPlaying,
                chapters = chapters,
                abLoopStartMs = abLoopStartMs,
                abLoopEndMs = abLoopEndMs,
                onSeekStartOrUpdate = onSeekStartOrUpdate,
                onSeekCommit = onSeekCommit,
                hapticFeedbackEnabled = hapticFeedbackEnabled,
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { coords ->
                        seekbarStartX = coords.positionInParent().x
                        seekbarWidthPx = coords.size.width.toFloat()
                    }
                    .testTag(seekBarTestTag)
            )

            if (showTimestamps) {
                Spacer(modifier = Modifier.width(6.dp))
                SeekDurationOrRemainingLabel(
                    positionProvider = positionProvider,
                    durationMs = durationMs,
                    showRemainingTime = showRemainingTime,
                    onToggleRemainingTime = onToggleRemainingTime
                )
            }
        }

        if (isScrubbing && seekbarWidthPx > 0f) {
            val displayedPosMs = positionProvider()
            val safeDuration = durationMs.coerceAtLeast(1000L)
            val fraction = (displayedPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            val strokePx = with(density) { 4.dp.toPx() }
            val trackStart = strokePx / 2f
            val trackEnd = (seekbarWidthPx - strokePx / 2f).coerceAtLeast(trackStart + 1f)
            val usableWidth = (trackEnd - trackStart).coerceAtLeast(1f)
            val thumbCenterX = seekbarStartX + (trackStart + usableWidth * fraction).coerceIn(trackStart, trackEnd)

            val edgePaddingPx = with(density) { 16.dp.roundToPx() }
            val screenWidthPx = context.resources.displayMetrics.widthPixels.coerceAtLeast(containerWidthPx)
            val desiredPreviewX = (thumbCenterX - previewCardWidthPx / 2f).roundToInt()
            val minPreviewX = (edgePaddingPx - containerRootX).roundToInt()
            val maxScreenLocalX = (screenWidthPx - edgePaddingPx - containerRootX - previewCardWidthPx).roundToInt()
            val maxPreviewX = maxScreenLocalX.coerceAtLeast(minPreviewX)
            val clampedPreviewX = desiredPreviewX.coerceIn(minPreviewX, maxPreviewX)
            val gapPx = with(density) { 12.dp.roundToPx() }
            val previewY = -(previewCardHeightPx + gapPx)

            val activeChapter = remember(chapters, displayedPosMs / 500L) {
                findChapterForPosition(chapters, displayedPosMs)
            }
            val formattedTimestamp = formatDurationMillis(displayedPosMs)
            val activeChapterTitle = activeChapter?.title?.takeIf { it.isNotBlank() }

            if (seekThumbnailProvider != null && videoUri != null) {
                val bucketMs = seekThumbnailProvider.bucketFor(displayedPosMs)
                LaunchedEffect(seekThumbnailProvider, videoUri, bucketMs) {
                    seekThumbnailProvider.requestThumbnail(videoUri, bucketMs)
                }
            }

            val previewBitmap = if (seekThumbnailProvider != null && videoUri != null) {
                seekThumbnailProvider.getThumbnailFor(videoUri, displayedPosMs)
            } else {
                null
            }
            val isPortraitPreview = seekThumbnailProvider?.isPortraitVideo == true ||
                (previewBitmap != null && previewBitmap.height > previewBitmap.width)

            val cardShape = RoundedCornerShape(16.dp)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(11f)
                    .onSizeChanged {
                        previewCardWidthPx = it.width
                        previewCardHeightPx = it.height
                    }
                    .offset { IntOffset(x = clampedPreviewX, y = previewY) }
                    .shadow(
                        elevation = 14.dp,
                        shape = cardShape,
                        ambientColor = Color.Black.copy(alpha = 0.55f),
                        spotColor = Color.Black.copy(alpha = 0.70f)
                    )
                    .clip(cardShape)
                    .background(Color(0xFF0F172A).copy(alpha = 0.80f))
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.36f),
                                Color.White.copy(alpha = 0.14f)
                            )
                        ),
                        shape = cardShape
                    )
                    .padding(6.dp)
                    .testTag("seekbar_thumbnail_preview")
            ) {
                SeekThumbnailFrameBox(
                    previewBitmap = previewBitmap,
                    isPortrait = isPortraitPreview
                )

                Spacer(modifier = Modifier.height(6.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .widthIn(max = if (isPortraitPreview) 104.dp else 160.dp)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .testTag("seekbar_preview_tooltip")
                ) {
                    if (activeChapterTitle != null) {
                        Text(
                            text = activeChapterTitle,
                            color = PlayerSeekPeriwinkle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = formattedTimestamp,
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
internal fun SeekThumbnailFrameBox(
    previewBitmap: ImageBitmap?,
    isPortrait: Boolean = false,
    modifier: Modifier = Modifier
) {
    val effectivePortrait = isPortrait ||
        (previewBitmap != null && previewBitmap.height > previewBitmap.width)
    val thumbShape = RoundedCornerShape(12.dp)
    val boxWidth = if (effectivePortrait) 92.dp else 160.dp
    val boxHeight = if (effectivePortrait) 144.dp else 90.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = boxWidth, height = boxHeight)
            .clip(thumbShape)
            .background(Color(0xFF0B1020).copy(alpha = 0.88f))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.28f),
                shape = thumbShape
            )
    ) {
        Crossfade(
            targetState = previewBitmap,
            animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
            label = "seek_preview_frame_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { frame ->
            if (frame != null) {
                Image(
                    bitmap = frame,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.40f),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SeekTimestampLabel(
    positionProvider: () -> Long
) {
    val displayedSecond by remember(positionProvider) {
        derivedStateOf { (positionProvider().coerceAtLeast(0L)) / 1000L }
    }
    Text(
        text = formatDurationMillis(displayedSecond * 1000L),
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false
    )
}

@Composable
private fun SeekDurationOrRemainingLabel(
    positionProvider: () -> Long,
    durationMs: Long,
    showRemainingTime: Boolean,
    onToggleRemainingTime: () -> Unit
) {
    val remainingSecond by remember(positionProvider, durationMs) {
        derivedStateOf {
            ((durationMs - positionProvider().coerceAtLeast(0L)).coerceAtLeast(0L)) / 1000L
        }
    }
    val labelText = if (showRemainingTime) {
        "-${formatDurationMillis(remainingSecond * 1000L)}"
    } else {
        formatDurationMillis(durationMs)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onToggleRemainingTime)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag("player_duration_remaining_toggle")
    ) {
        Text(
            text = labelText,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * Material 3 / MX Player–Smooth Wavy Seekbar (`WavyVideoSeekBar`) drawn on Compose `Canvas`:
 * - Relative horizontal drag (`detectHorizontalDragGestures`): anchors `dragStartPositionMs = latestPositionProvider()`
 *   on initial drag start and scrubs proportionally (`dragStartPositionMs + (cumulativeDragPx / usableWidth) * durationMs`)
 *   with zero initial snap/jump.
 * - Point-to-point single tap (`detectTapGestures`) for direct tap seeking without interfering with drag gestures.
 * - Reads `positionProvider()` inside `Canvas` draw scope so 60/120fps frame interpolation never triggers
 *   parent Composable recompositions.
 */
@Composable
fun WavyVideoSeekBar(
    positionProvider: () -> Long,
    durationMs: Long,
    isPlaying: Boolean,
    chapters: List<VideoChapter>,
    abLoopStartMs: Long? = null,
    abLoopEndMs: Long? = null,
    onSeekStartOrUpdate: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    hapticFeedbackEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1000L)
    val latestDurationMs by rememberUpdatedState(safeDuration)
    val latestPositionProvider by rememberUpdatedState(positionProvider)
    val latestSeekUpdate by rememberUpdatedState(onSeekStartOrUpdate)
    val latestSeekCommit by rememberUpdatedState(onSeekCommit)
    val latestChapters by rememberUpdatedState(chapters)
    val latestHapticEnabled by rememberUpdatedState(hapticFeedbackEnabled)
    val hapticFeedback = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()

    val animatedAmplitudeFactor by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "wavy_seekbar_amplitude"
    )

    var wavePhaseRad by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val deltaSec = ((frameNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    wavePhaseRad = (wavePhaseRad + deltaSec * 4.2f) % (2f * PI.toFloat())
                }
                lastFrameNs = frameNs
            }
        }
    }

    val chapterColors = remember {
        listOf(
            Color(0xFFF59E0B), // amber
            Color(0xFF3B82F6), // blue
            Color(0xFFEF4444), // crimson
            Color(0xFF8B5CF6), // violet
            Color(0xFF14B8A6)  // teal
        )
    }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .height(48.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val strokePx = 4.dp.toPx()
                    val trackStart = strokePx / 2f
                    val trackEnd = (size.width - strokePx / 2f).coerceAtLeast(trackStart + 1f)
                    val usableWidth = (trackEnd - trackStart).coerceAtLeast(1f)
                    val tapFraction = ((offset.x - trackStart) / usableWidth).coerceIn(0f, 1f)
                    val targetMs = (tapFraction * latestDurationMs).toLong().coerceIn(0L, latestDurationMs)
                    latestSeekCommit(targetMs)
                }
            }
            .pointerInput(Unit) {
                var dragStartPositionMs = 0L
                var cumulativeDragPx = 0f
                var activeDragTargetMs = 0L
                detectHorizontalDragGestures(
                    onDragStart = {
                        // Anchor to current playback position without jumping to the touch X coordinate
                        dragStartPositionMs = latestPositionProvider().coerceIn(0L, latestDurationMs)
                        cumulativeDragPx = 0f
                        activeDragTargetMs = dragStartPositionMs
                        latestSeekUpdate(activeDragTargetMs)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val previousTargetMs = activeDragTargetMs
                        cumulativeDragPx += dragAmount
                        val strokePx = 4.dp.toPx()
                        val trackStart = strokePx / 2f
                        val trackEnd = (size.width - strokePx / 2f).coerceAtLeast(trackStart + 1f)
                        val usableWidth = (trackEnd - trackStart).coerceAtLeast(1f)
                        val deltaMs = ((cumulativeDragPx / usableWidth) * latestDurationMs.toDouble()).toLong()
                        activeDragTargetMs = (dragStartPositionMs + deltaMs).coerceIn(0L, latestDurationMs)
                        if (latestHapticEnabled && latestChapters.size >= 2 && activeDragTargetMs != previousTargetMs) {
                            val minPos = minOf(previousTargetMs, activeDragTargetMs)
                            val maxPos = maxOf(previousTargetMs, activeDragTargetMs)
                            val crossedChapter = latestChapters.any { ch ->
                                ch.startTimeMs > minPos && ch.startTimeMs <= maxPos
                            }
                            if (crossedChapter) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                        latestSeekUpdate(activeDragTargetMs)
                    },
                    onDragEnd = {
                        latestSeekCommit(activeDragTargetMs)
                    },
                    onDragCancel = {
                        latestSeekCommit(activeDragTargetMs)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val currentMs = positionProvider().coerceIn(0L, safeDuration)
            val fraction = (currentMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            val strokePx = 4.dp.toPx()
            val amplitudePx = 3.5.dp.toPx() * animatedAmplitudeFactor
            val wavelengthPx = 24.dp.toPx().coerceAtLeast(12f)
            val thumbWidthPx = 4.dp.toPx()
            val thumbHeightPx = 20.dp.toPx()
            val thumbGapPx = 5.dp.toPx()

            val centerY = size.height / 2f
            val trackStart = strokePx / 2f
            val trackEnd = (size.width - strokePx / 2f).coerceAtLeast(trackStart + 1f)
            val usableWidth = (trackEnd - trackStart).coerceAtLeast(1f)
            val thumbCenterX = (trackStart + usableWidth * fraction).coerceIn(trackStart, trackEnd)

            // 1. Subtle translucent chapter / bookmark highlight blocks (only when 2+ real chapters exist)
            if (chapters.size >= 2) {
                val sortedChapters = chapters.sortedBy { it.startTimeMs }
                sortedChapters.forEachIndexed { idx, chapter ->
                    val startFrac = (chapter.startTimeMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                    val endMs = sortedChapters.getOrNull(idx + 1)?.startTimeMs ?: safeDuration
                    val endFrac = (endMs.toFloat() / safeDuration.toFloat()).coerceIn(startFrac, 1f)
                    val segStartX = trackStart + usableWidth * startFrac
                    val segEndX = trackStart + usableWidth * endFrac
                    val segW = (segEndX - segStartX - 2.dp.toPx()).coerceAtLeast(2f)
                    val blockColor = chapterColors[idx % chapterColors.size].copy(alpha = 0.24f)
                    drawRoundRect(
                        color = blockColor,
                        topLeft = Offset(segStartX, centerY - 5.dp.toPx()),
                        size = Size(segW, 10.dp.toPx()),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }

            // 2. Unplayed straight track (right of thumb with clean gap)
            val unplayedStartX = (thumbCenterX + thumbGapPx).coerceAtMost(trackEnd)
            if (trackEnd - unplayedStartX > 2f) {
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(unplayedStartX, centerY),
                    end = Offset(trackEnd, centerY),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }

            // 3. Played sinusoidal wavy track (left of thumb with clean gap)
            val playedEndX = (thumbCenterX - thumbGapPx).coerceAtLeast(trackStart)
            if (playedEndX - trackStart > 1.5f) {
                val wavePath = Path()
                val stepPx = 2.5.dp.toPx().coerceAtLeast(2f)
                var x = trackStart
                var firstPoint = true
                while (x <= playedEndX) {
                    val distFromThumb = (playedEndX - x).coerceAtLeast(0f)
                    val edgeTaper = (distFromThumb / (wavelengthPx * 0.45f)).coerceIn(0f, 1f)
                    val startTaper = ((x - trackStart) / (wavelengthPx * 0.35f)).coerceIn(0f, 1f)
                    val angle = ((x - trackStart) / wavelengthPx) * (2f * PI.toFloat()) - wavePhaseRad
                    val y = centerY + sin(angle) * amplitudePx * edgeTaper * startTaper
                    if (firstPoint) {
                        wavePath.moveTo(x, y)
                        firstPoint = false
                    } else {
                        wavePath.lineTo(x, y)
                    }
                    x += stepPx
                }
                wavePath.lineTo(playedEndX, centerY)

                drawPath(
                    path = wavePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF58A6FF), Color(0xFF6366F1)),
                        startX = trackStart,
                        endX = playedEndX.coerceAtLeast(trackStart + 1f)
                    ),
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // 3b. Highlighted A-B Loop segment & glowing Cyan (A) / Coral (B) pin markers
            val cyanPinColor = Color(0xFF22D3EE)
            val coralPinColor = Color(0xFFFF6B6B)
            val aX = abLoopStartMs?.let {
                trackStart + usableWidth * (it.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            }
            val bX = abLoopEndMs?.let {
                trackStart + usableWidth * (it.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
            }

            if (aX != null && bX != null && bX > aX) {
                val segWidth = (bX - aX).coerceAtLeast(2f)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(cyanPinColor.copy(alpha = 0.28f), coralPinColor.copy(alpha = 0.28f)),
                        startX = aX,
                        endX = bX
                    ),
                    topLeft = Offset(aX, centerY - 6.dp.toPx()),
                    size = Size(segWidth, 12.dp.toPx()),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(cyanPinColor, coralPinColor),
                        startX = aX,
                        endX = bX
                    ),
                    start = Offset(aX, centerY),
                    end = Offset(bX, centerY),
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            fun drawLoopPin(pinX: Float, pinColor: Color, badgeText: String) {
                val badgeRadius = 6.5.dp.toPx()
                val badgeCenterY = (centerY - 12.dp.toPx()).coerceAtLeast(badgeRadius + 1f)
                drawCircle(
                    color = pinColor.copy(alpha = 0.35f),
                    radius = badgeRadius + 3.dp.toPx(),
                    center = Offset(pinX, badgeCenterY)
                )
                drawLine(
                    color = pinColor,
                    start = Offset(pinX, badgeCenterY + badgeRadius - 1f),
                    end = Offset(pinX, centerY + 6.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = pinColor,
                    radius = badgeRadius,
                    center = Offset(pinX, badgeCenterY)
                )
                val layout = textMeasurer.measure(
                    text = badgeText,
                    style = TextStyle(
                        color = Color.Black,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        x = pinX - layout.size.width / 2f,
                        y = badgeCenterY - layout.size.height / 2f
                    )
                )
            }

            if (aX != null) drawLoopPin(aX, cyanPinColor, "A")
            if (bX != null) drawLoopPin(bX, coralPinColor, "B")

            // 4. Chapter tick dividers
            if (chapters.size >= 2) {
                chapters.forEach { chapter ->
                    if (chapter.startTimeMs in 1L until safeDuration) {
                        val tickFrac = (chapter.startTimeMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                        val tickX = trackStart + usableWidth * tickFrac
                        if (abs(tickX - thumbCenterX) > thumbGapPx + 2.dp.toPx()) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.80f),
                                start = Offset(tickX, centerY - 4.5.dp.toPx()),
                                end = Offset(tickX, centerY + 4.5.dp.toPx()),
                                strokeWidth = 1.6.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            // 5. Vertical rounded pill thumb handle (#58A6FF outer glow + crisp white core)
            val thumbLeft = (thumbCenterX - thumbWidthPx / 2f).coerceIn(0f, size.width - thumbWidthPx)
            val thumbTop = centerY - thumbHeightPx / 2f
            drawRoundRect(
                color = Color(0xFF58A6FF).copy(alpha = 0.45f),
                topLeft = Offset(thumbLeft - 1.5.dp.toPx(), thumbTop - 1.5.dp.toPx()),
                size = Size(thumbWidthPx + 3.dp.toPx(), thumbHeightPx + 3.dp.toPx()),
                cornerRadius = CornerRadius(999f, 999f)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbWidthPx, thumbHeightPx),
                cornerRadius = CornerRadius(999f, 999f)
            )
        }
    }
}
