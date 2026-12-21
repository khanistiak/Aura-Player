package com.istiak.auraplayer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.VideoFrameDecoder
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.memory.MemoryCache
import coil.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Cache-aware model for fast video thumbnail extraction across large 2GB+ 4K/60fps files,
 * portrait recordings, and custom folders.
 */
data class VideoThumbnailKey(
    val uri: Uri,
    val filePath: String? = null,
    val durationMs: Long = 0L,
    val dateModifiedSec: Long = 0L,
    val isVaultItem: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val orientationDegrees: Int = 0,
    val videoId: Long = 0L,
    val fileSizeBytes: Long = 0L
) {
    /**
     * Stable cache key combining video ID / path + file size + last-modified timestamp
     * so unchanged videos load instantaneously across app launches.
     */
    val stableDiskKey: String
        get() {
            val identity = filePath?.takeIf { it.isNotBlank() } ?: uri.toString()
            val idPart = if (videoId > 0L) "${videoId}_" else ""
            return "${idPart}${identity}_${fileSizeBytes}_${dateModifiedSec}_v3"
        }
}

data class ThumbnailFetchOutput(
    val bitmap: Bitmap,
    val dataSource: DataSource
)

/**
 * Two-tier (Memory `LruCache` + persistent WebP/JPEG disk cache in `cacheDir/thumbnails`)
 * video thumbnail extractor optimized for large 2GB+ / 4K / 60fps files:
 * - Primary (API 29+): `ContentResolver.loadThumbnail(uri, Size(400, 225), cancellationSignal)`
 * - Fallback: `MediaMetadataRetriever.getScaledFrameAtTime(..., OPTION_CLOSEST_SYNC, w, h)`
 *   capped at `maxWidth = 400px`.
 * - Bounded 3-thread extraction pool prevents I/O thrashing during fast scrolling, with
 *   lifecycle-aware cancellation via `CancellationSignal`.
 */
object ThumbnailCacheManager {
    internal const val LANDSCAPE_TARGET_WIDTH = 400
    internal const val LANDSCAPE_TARGET_HEIGHT = 225
    internal const val PORTRAIT_TARGET_WIDTH = 225
    internal const val PORTRAIT_TARGET_HEIGHT = 400
    internal const val MAX_THUMBNAIL_WIDTH = 400
    private const val DISK_CACHE_DIR = "thumbnails"
    private const val DEFAULT_SEEK_US = 3_000_000L
    private const val EXTRACTION_POOL_SIZE = 3
    private const val WEBP_QUALITY = 82

    private val threadCounter = AtomicInteger(1)
    private val extractionDispatcher = Executors.newFixedThreadPool(EXTRACTION_POOL_SIZE) { runnable ->
        Thread(runnable, "aura-thumb-worker-${threadCounter.getAndIncrement()}").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }.asCoroutineDispatcher()

    @Volatile
    private var sharedImageLoader: ImageLoader? = null

    private val memoryCache: LruCache<String, Bitmap> by lazy {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxKb / 8).coerceIn(8 * 1024, 32 * 1024)
        object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                return (value.allocationByteCount / 1024).coerceAtLeast(1)
            }
        }
    }

    private val diskDecodeOptions: BitmapFactory.Options
        get() = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
        }

    fun getSharedImageLoader(context: Context): ImageLoader {
        val appContext = context.applicationContext
        return sharedImageLoader ?: synchronized(this) {
            sharedImageLoader ?: ImageLoader.Builder(appContext)
                .components {
                    add(VideoThumbnailFetcher.Factory(appContext))
                    add(VideoFrameDecoder.Factory())
                }
                .memoryCache {
                    MemoryCache.Builder(appContext)
                        .maxSizePercent(0.20)
                        .build()
                }
                .allowRgb565(true)
                .crossfade(200)
                .build()
                .also { sharedImageLoader = it }
        }
    }

    fun clearMemoryCache() {
        memoryCache.evictAll()
        sharedImageLoader?.memoryCache?.clear()
    }

    fun getDiskCacheDir(context: Context): File {
        return File(context.cacheDir, DISK_CACHE_DIR).apply {
            if (!exists()) mkdirs()
        }
    }

    /**
     * Computes aspect-preserving target extraction dimensions capped at `maxWidth = 400px`
     * (`400 × 225` for landscape/unknown videos, proportional with width `<= 400px` for portrait).
     */
    fun computeTargetDimensions(
        rawWidth: Int,
        rawHeight: Int,
        rotationDegrees: Int = 0
    ): Pair<Int, Int> {
        val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
        val swapAxes = normalizedRotation == 90 || normalizedRotation == 270
        val visualWidth = if (swapAxes) rawHeight else rawWidth
        val visualHeight = if (swapAxes) rawWidth else rawHeight

        if (visualWidth <= 0 || visualHeight <= 0) {
            return LANDSCAPE_TARGET_WIDTH to LANDSCAPE_TARGET_HEIGHT
        }
        return if (visualHeight > visualWidth) {
            val scaledW = PORTRAIT_TARGET_WIDTH
            val scaledH = ((visualHeight.toFloat() / visualWidth.toFloat()) * scaledW)
                .toInt()
                .coerceIn(PORTRAIT_TARGET_WIDTH, PORTRAIT_TARGET_HEIGHT)
            scaledW to scaledH
        } else {
            val scaledW = minOf(visualWidth, MAX_THUMBNAIL_WIDTH)
            val scaledH = ((visualHeight.toFloat() / visualWidth.toFloat()) * scaledW)
                .toInt()
                .coerceAtLeast(1)
            scaledW to scaledH
        }
    }

    private fun hashKey(rawKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(rawKey.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun getDiskCacheFile(context: Context, cacheKey: String): File {
        return File(getDiskCacheDir(context), "${hashKey(cacheKey)}.webp")
    }

    private fun getLegacyJpegDiskCacheFile(context: Context, cacheKey: String): File {
        return File(getDiskCacheDir(context), "${hashKey(cacheKey)}.jpg")
    }

    suspend fun getOrExtractThumbnail(
        context: Context,
        key: VideoThumbnailKey
    ): Bitmap? = getOrExtractThumbnailWithSource(context, key)?.bitmap

    suspend fun getOrExtractThumbnailWithSource(
        context: Context,
        key: VideoThumbnailKey
    ): ThumbnailFetchOutput? {
        val cacheKey = key.stableDiskKey

        // Stage 0a: Instant in-memory LruCache hit (no thread hop)
        memoryCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) {
                return ThumbnailFetchOutput(cached, DataSource.MEMORY_CACHE)
            }
        }

        // Stage 0b: Persistent disk cache hit on Dispatchers.IO (skipped for private vault items)
        val diskFile = if (!key.isVaultItem) getDiskCacheFile(context, cacheKey) else null
        if (diskFile != null) {
            val diskHit = withContext(Dispatchers.IO) {
                val candidate = when {
                    diskFile.exists() && diskFile.length() > 0L -> diskFile
                    else -> getLegacyJpegDiskCacheFile(context, cacheKey)
                        .takeIf { it.exists() && it.length() > 0L }
                } ?: return@withContext null

                val decoded = runCatching {
                    BitmapFactory.decodeFile(candidate.absolutePath, diskDecodeOptions)
                }.getOrNull()
                if (decoded != null && !decoded.isRecycled) {
                    memoryCache.put(cacheKey, decoded)
                    decoded
                } else {
                    null
                }
            }
            if (diskHit != null) {
                return ThumbnailFetchOutput(diskHit, DataSource.DISK)
            }
        }

        currentCoroutineContext().ensureActive()

        // Heavy extraction runs on a bounded 3-thread pool with CancellationSignal wired to Job cancellation
        val cancellationSignal = CancellationSignal()
        val cancelRegistration = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null) {
                runCatching { cancellationSignal.cancel() }
            }
        }

        val extracted = try {
            withContext(extractionDispatcher) {
                currentCoroutineContext().ensureActive()

                // Stage 1 (API 29+): Fast OS thumbnail loader with CancellationSignal
                var frame = extractViaContentResolver(context, key, cancellationSignal)

                // Stage 2: MediaMetadataRetriever scaled sync keyframe (max width 400px)
                if (frame == null) {
                    currentCoroutineContext().ensureActive()
                    frame = extractViaMediaMetadataRetriever(context, key)
                }

                // Stage 3: ThumbnailUtils fallback for edge-case containers / pre-API 29
                if (frame == null) {
                    currentCoroutineContext().ensureActive()
                    frame = extractViaLegacyThumbnailFallback(context, key, cancellationSignal)
                }

                frame
            }
        } finally {
            cancelRegistration?.dispose()
        }

        if (extracted != null && !extracted.isRecycled) {
            memoryCache.put(cacheKey, extracted)
            if (diskFile != null) {
                withContext(Dispatchers.IO) {
                    persistBitmapToDisk(diskFile, extracted)
                }
            }
            return ThumbnailFetchOutput(extracted, DataSource.DISK)
        }
        return null
    }

    private fun extractViaContentResolver(
        context: Context,
        key: VideoThumbnailKey,
        cancellationSignal: CancellationSignal
    ): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        if (key.isVaultItem) return null
        if (!key.uri.scheme.equals("content", ignoreCase = true)) return null
        if (cancellationSignal.isCanceled) return null

        val targetSize = Size(LANDSCAPE_TARGET_WIDTH, LANDSCAPE_TARGET_HEIGHT)
        val loaded = runCatching {
            context.contentResolver.loadThumbnail(key.uri, targetSize, cancellationSignal)
        }.getOrNull() ?: return null

        return scaleDownToMaxWidth(loaded)
    }

    private fun extractViaMediaMetadataRetriever(
        context: Context,
        key: VideoThumbnailKey
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val localFile = key.filePath?.takeIf { it.isNotBlank() }?.let { File(it) }
            val configured = if (localFile != null && localFile.exists() && localFile.canRead()) {
                runCatching {
                    retriever.setDataSource(localFile.absolutePath)
                    true
                }.getOrDefault(false)
            } else {
                false
            }
            if (!configured) {
                retriever.setDataSource(context, key.uri)
            }

            val resolvedDurationMs = if (key.durationMs > 0L) {
                key.durationMs
            } else {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?: 0L
            }

            val metaWidth = key.width.takeIf { it > 0 }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull()
                    ?: 0
            val metaHeight = key.height.takeIf { it > 0 }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull()
                    ?: 0
            val metaRotation = key.orientationDegrees.takeIf { it != 0 }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull()
                    ?: 0

            val (targetWidth, targetHeight) = computeTargetDimensions(
                rawWidth = metaWidth,
                rawHeight = metaHeight,
                rotationDegrees = metaRotation
            )

            // 10% of duration in microseconds (clamped to >= 1s), or 3s fallback
            val targetTimeUs = if (resolvedDurationMs > 0L) {
                (resolvedDurationMs * 100L).coerceAtLeast(1_000_000L)
            } else {
                DEFAULT_SEEK_US
            }

            extractScaledSyncFrame(retriever, targetTimeUs, targetWidth, targetHeight)
                ?: extractScaledSyncFrame(retriever, 0L, targetWidth, targetHeight)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractScaledSyncFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val scaled = runCatching {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    targetWidth,
                    targetHeight
                )
            }.getOrNull()
            if (scaled != null) return scaleDownToMaxWidth(scaled)
        }

        val raw = runCatching {
            retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }.getOrNull() ?: return null

        return scaleDownToMaxWidth(raw)
    }

    @Suppress("DEPRECATION")
    private fun extractViaLegacyThumbnailFallback(
        context: Context,
        key: VideoThumbnailKey,
        cancellationSignal: CancellationSignal
    ): Bitmap? {
        if (cancellationSignal.isCanceled) return null
        val localFile = key.filePath?.takeIf { it.isNotBlank() }?.let { File(it) } ?: return null
        if (!localFile.exists()) return null

        val fallbackBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                ThumbnailUtils.createVideoThumbnail(
                    localFile,
                    Size(LANDSCAPE_TARGET_WIDTH, LANDSCAPE_TARGET_HEIGHT),
                    cancellationSignal
                )
            }.getOrNull()
        } else {
            runCatching {
                ThumbnailUtils.createVideoThumbnail(
                    localFile.absolutePath,
                    MediaStore.Images.Thumbnails.MINI_KIND
                )
            }.getOrNull()
        } ?: return null

        return scaleDownToMaxWidth(fallbackBitmap)
    }

    private fun scaleDownToMaxWidth(bitmap: Bitmap): Bitmap {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        if (w <= MAX_THUMBNAIL_WIDTH) return bitmap

        val ratio = MAX_THUMBNAIL_WIDTH.toFloat() / w.toFloat()
        val targetW = MAX_THUMBNAIL_WIDTH
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled != bitmap) {
            bitmap.recycle()
        }
        return scaled
    }

    @Suppress("DEPRECATION")
    private fun persistBitmapToDisk(targetFile: File, bitmap: Bitmap) {
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        val savedWebp = runCatching {
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
            FileOutputStream(tempFile).use { out ->
                bitmap.compress(format, WEBP_QUALITY, out)
            }
        }.getOrDefault(false)

        if (savedWebp && tempFile.exists() && tempFile.length() > 0L) {
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            return
        }

        // Fallback to JPEG if WebP compression is unavailable
        runCatching { tempFile.delete() }
        val jpegTarget = File(targetFile.parentFile, "${targetFile.nameWithoutExtension}.jpg")
        val jpegTemp = File(targetFile.parentFile, "${jpegTarget.name}.tmp")
        val savedJpeg = runCatching {
            FileOutputStream(jpegTemp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
        }.getOrDefault(false)
        if (savedJpeg && jpegTemp.exists() && jpegTemp.length() > 0L) {
            if (!jpegTemp.renameTo(jpegTarget)) {
                jpegTemp.copyTo(jpegTarget, overwrite = true)
                jpegTemp.delete()
            }
        } else {
            runCatching { jpegTemp.delete() }
        }
    }
}

/**
 * Custom Coil [Fetcher] that resolves [VideoThumbnailKey] requests via [ThumbnailCacheManager].
 */
class VideoThumbnailFetcher(
    private val context: Context,
    private val data: VideoThumbnailKey
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val result = ThumbnailCacheManager.getOrExtractThumbnailWithSource(context, data)
            ?: return null
        return DrawableResult(
            drawable = BitmapDrawable(context.resources, result.bitmap),
            isSampled = true,
            dataSource = result.dataSource
        )
    }

    class Factory(private val context: Context) : Fetcher.Factory<VideoThumbnailKey> {
        override fun create(
            data: VideoThumbnailKey,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher {
            return VideoThumbnailFetcher(context.applicationContext, data)
        }
    }
}
