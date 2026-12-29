package com.istiak.auraplayer.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.istiak.auraplayer.VideoItem
import com.istiak.auraplayer.VideoThumbnailKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight, zero-dependency dominant accent color extractor for video thumbnails.
 * Samples a cached 48x48 software bitmap via Coil on [Dispatchers.IO] and caches results
 * in an in-memory [LruCache] keyed by thumbnail identity.
 */
object AmbientColorExtractor {
    private val colorCache = LruCache<String, Int>(96)

    fun getCachedColor(cacheKey: String): Color? {
        val cached = colorCache.get(cacheKey) ?: return null
        return Color(cached)
    }

    fun buildCacheKey(video: VideoItem): String {
        val key = VideoThumbnailKey(
            uri = video.uri,
            filePath = video.filePath ?: video.vaultFilePath,
            durationMs = video.durationMs,
            dateModifiedSec = video.dateModifiedSec,
            isVaultItem = video.isVaultItem,
            width = video.width,
            height = video.height,
            orientationDegrees = video.rotationDegrees,
            videoId = video.id,
            fileSizeBytes = video.sizeBytes
        )
        return "${video.id}_${key.stableDiskKey}"
    }

    suspend fun extractAccentColor(
        context: Context,
        imageLoader: ImageLoader,
        video: VideoItem,
        fallbackColor: Color
    ): Color = withContext(Dispatchers.IO) {
        val key = VideoThumbnailKey(
            uri = video.uri,
            filePath = video.filePath ?: video.vaultFilePath,
            durationMs = video.durationMs,
            dateModifiedSec = video.dateModifiedSec,
            isVaultItem = video.isVaultItem,
            width = video.width,
            height = video.height,
            orientationDegrees = video.rotationDegrees,
            videoId = video.id,
            fileSizeBytes = video.sizeBytes
        )
        val cacheKey = "${video.id}_${key.stableDiskKey}"
        colorCache.get(cacheKey)?.let { return@withContext Color(it) }

        val extracted = runCatching {
            val request = ImageRequest.Builder(context.applicationContext)
                .data(key)
                .size(48, 48)
                .allowHardware(false)
                .diskCacheKey(key.stableDiskKey)
                .build()
            val result = imageLoader.execute(request)
            val drawable = (result as? SuccessResult)?.drawable
            val bitmap = (drawable as? BitmapDrawable)?.bitmap
            if (bitmap != null && !bitmap.isRecycled) {
                computeWeightedAccentArgb(bitmap)
            } else {
                null
            }
        }.getOrNull()

        if (extracted != null) {
            colorCache.put(cacheKey, extracted)
            Color(extracted)
        } else {
            fallbackColor
        }
    }

    private fun computeWeightedAccentArgb(bitmap: Bitmap): Int? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val hsv = FloatArray(3)
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var totalWeight = 0.0

        var fallbackR = 0.0
        var fallbackG = 0.0
        var fallbackB = 0.0
        var fallbackCount = 0

        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 180) continue
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF

            fallbackR += r
            fallbackG += g
            fallbackB += b
            fallbackCount++

            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            val sat = hsv[1]
            val value = hsv[2]
            // Skip near-black letterbox bars and blown-out white pixels
            if (value < 0.14f || (value > 0.94f && sat < 0.12f)) continue

            // Strongly favor vibrant, mid-bright tones for an ambient glow
            val satWeight = 0.25 + (sat * sat * 3.0)
            val valueWeight = 1.0 - kotlin.math.abs(value - 0.58f).coerceAtMost(0.55f)
            val weight = satWeight * valueWeight
            if (weight > 0.05) {
                sumR += r * weight
                sumG += g * weight
                sumB += b * weight
                totalWeight += weight
            }
        }

        val finalR: Int
        val finalG: Int
        val finalB: Int
        if (totalWeight > 0.1) {
            finalR = (sumR / totalWeight).toInt().coerceIn(0, 255)
            finalG = (sumG / totalWeight).toInt().coerceIn(0, 255)
            finalB = (sumB / totalWeight).toInt().coerceIn(0, 255)
        } else if (fallbackCount > 0) {
            finalR = (fallbackR / fallbackCount).toInt().coerceIn(0, 255)
            finalG = (fallbackG / fallbackCount).toInt().coerceIn(0, 255)
            finalB = (fallbackB / fallbackCount).toInt().coerceIn(0, 255)
        } else {
            return null
        }

        // Gently balance saturation & brightness so the glow always stays refined
        android.graphics.Color.RGBToHSV(finalR, finalG, finalB, hsv)
        hsv[1] = max(min(hsv[1] * 1.15f, 0.78f), 0.24f)
        hsv[2] = max(min(hsv[2], 0.88f), 0.42f)
        return android.graphics.Color.HSVToColor(255, hsv)
    }
}

@Composable
fun rememberAmbientAccentColor(
    video: VideoItem?,
    imageLoader: ImageLoader,
    enabled: Boolean = true,
    fallbackColor: Color = Color(0xFF2563EB)
): Color {
    val context = LocalContext.current
    val cacheKey = remember(video?.id, video?.dateModifiedSec, video?.sizeBytes) {
        video?.let { AmbientColorExtractor.buildCacheKey(it) }
    }
    var accentColor by remember(cacheKey) {
        val cached = cacheKey?.let { AmbientColorExtractor.getCachedColor(it) }
        mutableStateOf(cached ?: fallbackColor)
    }

    LaunchedEffect(cacheKey, enabled) {
        if (!enabled || video == null || cacheKey == null) {
            accentColor = fallbackColor
            return@LaunchedEffect
        }
        val cached = AmbientColorExtractor.getCachedColor(cacheKey)
        if (cached != null) {
            accentColor = cached
            return@LaunchedEffect
        }
        accentColor = AmbientColorExtractor.extractAccentColor(
            context = context,
            imageLoader = imageLoader,
            video = video,
            fallbackColor = fallbackColor
        )
    }
    return accentColor
}
