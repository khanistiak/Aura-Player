package com.istiak.auraplayer

import android.content.Context
import android.os.StatFs
import coil.Coil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class StorageVolumeStat(
    val id: String,
    val label: String,
    val rootPath: String,
    val kind: StorageVolumeKind,
    val totalBytes: Long,
    val freeBytes: Long
) {
    val usedBytes: Long
        get() = (totalBytes - freeBytes).coerceAtLeast(0L)

    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f

    val usedPercent: Int
        get() = (usedFraction * 100f).toInt().coerceIn(0, 100)
}

data class DuplicateVideoGroup(
    val key: String,
    val representativeTitle: String,
    val fileSizeBytes: Long,
    val videos: List<VideoItem>
) {
    val reclaimableBytes: Long
        get() = if (videos.size > 1) fileSizeBytes * (videos.size - 1) else 0L
}

data class StorageAnalyticsSnapshot(
    val volumes: List<StorageVolumeStat> = emptyList(),
    val indexedLibraryBytes: Long = 0L,
    val indexedVideoCount: Int = 0,
    val offlineDownloadsBytes: Long = 0L,
    val offlineDownloadsCount: Int = 0,
    val vaultBytes: Long = 0L,
    val vaultCount: Int = 0,
    val thumbnailCacheBytes: Long = 0L,
    val duplicateGroups: List<DuplicateVideoGroup> = emptyList(),
    val downloadVideos: List<VideoItem> = emptyList(),
    val largestFolders: List<VideoFolder> = emptyList(),
    val largestVideos: List<VideoItem> = emptyList(),
    val computedAtMs: Long = 0L
) {
    val duplicateReclaimableBytes: Long
        get() = duplicateGroups.sumOf { it.reclaimableBytes }

    val totalAuraTrackedBytes: Long
        get() = indexedLibraryBytes + vaultBytes + thumbnailCacheBytes
}

/**
 * Formats byte sizes accurately including `"0 B"` when empty/unused, matching
 * Storage Analytics breakdown expectations.
 */
fun formatStorageBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    val tb = gb / 1024.0
    return when {
        tb >= 1.0 -> String.format(Locale.US, "%.2f TB", tb)
        gb >= 100.0 -> String.format(Locale.US, "%.0f GB", gb)
        gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
        mb >= 10.0 -> String.format(Locale.US, "%.1f MB", mb)
        mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

private fun computeDirectorySizeBytes(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    if (dir.isFile) return dir.length().coerceAtLeast(0L)
    var total = 0L
    val stack = ArrayDeque<File>()
    stack.add(dir)
    while (stack.isNotEmpty()) {
        val current = stack.removeLast()
        val children = runCatching { current.listFiles() }.getOrNull() ?: continue
        for (child in children) {
            if (child.isDirectory) {
                stack.add(child)
            } else {
                total += child.length().coerceAtLeast(0L)
            }
        }
    }
    return total
}

private fun computeVaultStorageStats(vaultManager: PrivateVaultManager): Pair<Long, Int> {
    val kvEntries = runCatching {
        val kvFile = vaultManager.vaultKvFile
        if (!kvFile.exists()) emptyList()
        else kvFile.readLines().mapNotNull { line ->
            val sep = line.indexOf('>')
            if (sep <= 0) null else File(line.substring(0, sep).trim())
        }
    }.getOrDefault(emptyList())

    if (kvEntries.isNotEmpty()) {
        var bytes = 0L
        var count = 0
        for (file in kvEntries) {
            if (file.exists() && file.isFile) {
                val len = file.length()
                if (len > 0L) {
                    bytes += len
                    count++
                }
            }
        }
        val thumbsBytes = computeDirectorySizeBytes(vaultManager.vaultThumbsDir)
        return (bytes + thumbsBytes) to count
    }

    // Fallback scan of `.private` folder files if kv index is missing or empty
    val dir = runCatching { vaultManager.vaultDir }.getOrNull()
    val privateFiles = runCatching {
        dir?.listFiles()?.filter { it.isFile && it.name.endsWith(".private", ignoreCase = true) }
    }.getOrNull().orEmpty()
    val dataBytes = privateFiles.sumOf { it.length().coerceAtLeast(0L) }
    val thumbsBytes = computeDirectorySizeBytes(runCatching { vaultManager.vaultThumbsDir }.getOrNull())
    return (dataBytes + thumbsBytes) to privateFiles.size
}

private fun isInDownloadFolder(video: VideoItem): Boolean {
    val rel = video.relativePath.lowercase(Locale.US).replace('\\', '/').trim('/')
    val folder = video.folderName.lowercase(Locale.US).trim()
    return folder == "download" ||
        folder == "downloads" ||
        rel == "download" ||
        rel == "downloads" ||
        rel.startsWith("download/") ||
        rel.startsWith("downloads/") ||
        rel.contains("/download/") ||
        rel.contains("/downloads/")
}

private fun detectDuplicateGroups(videos: List<VideoItem>): List<DuplicateVideoGroup> {
    if (videos.size < 2) return emptyList()

    // Group by exact positive byte size first (O(n) fast path)
    val bySize = videos
        .filter { it.sizeBytes > 0L }
        .groupBy { it.sizeBytes }
        .filterValues { it.size >= 2 }

    val groups = mutableListOf<DuplicateVideoGroup>()
    for ((sizeBytes, candidates) in bySize) {
        val uniqueByIdentity = candidates.distinctBy { it.filePath?.takeIf { p -> p.isNotBlank() } ?: it.uri.toString() }
        if (uniqueByIdentity.size < 2) continue

        // Further cluster by matching normalized base name OR matching positive duration within 1.5s
        val clustered = mutableMapOf<String, MutableList<VideoItem>>()
        for (vid in uniqueByIdentity) {
            val normalizedName = vid.displayName
                .substringBeforeLast('.', vid.displayName)
                .lowercase(Locale.US)
                .replace(Regex("""\s*\(\d+\)\s*$"""), "")
                .replace(Regex("""[\s._-]+"""), " ")
                .trim()
            val durBucket = if (vid.durationMs > 0L) (vid.durationMs / 1500L) else -1L
            val clusterKey = "${sizeBytes}_${if (durBucket >= 0L) "d$durBucket" else "n$normalizedName"}"
            clustered.getOrPut(clusterKey) { mutableListOf() }.add(vid)
        }

        for ((clusterKey, matches) in clustered) {
            if (matches.size >= 2) {
                val sortedMatches = matches.sortedBy { it.dateAddedSec }
                groups.add(
                    DuplicateVideoGroup(
                        key = clusterKey,
                        representativeTitle = sortedMatches.first().displayName.ifBlank { sortedMatches.first().title },
                        fileSizeBytes = sizeBytes,
                        videos = sortedMatches
                    )
                )
            }
        }
    }

    return groups.sortedByDescending { it.reclaimableBytes }
}

suspend fun computeStorageAnalytics(
    context: Context,
    videos: List<VideoItem>,
    folders: List<VideoFolder>,
    mountedVolumes: List<StorageVolumeOption>,
    vaultManager: PrivateVaultManager
): StorageAnalyticsSnapshot = withContext(Dispatchers.IO) {
    val appContext = context.applicationContext

    // 1. Storage Volumes via StatFs
    val volumeList = mountedVolumes.ifEmpty { discoverMountedStorageVolumes(appContext) }
    val volumeStats = volumeList.mapNotNull { vol ->
        runCatching {
            val stat = StatFs(vol.rootPath)
            val total = stat.totalBytes
            val free = stat.availableBytes
            if (total <= 0L) null
            else StorageVolumeStat(
                id = vol.id,
                label = vol.label,
                rootPath = vol.rootPath,
                kind = vol.kind,
                totalBytes = total,
                freeBytes = free
            )
        }.getOrNull()
    }

    // 2. Indexed Video Library
    val indexedBytes = videos.sumOf { it.sizeBytes.coerceAtLeast(0L) }

    // 3. Offline Downloads (app-specific offline dir if present + video items in Download/Downloads)
    val offlineDirBytes = computeDirectorySizeBytes(File(appContext.filesDir, "offline_downloads"))
    val downloadVideos = videos
        .filter { isInDownloadFolder(it) }
        .sortedByDescending { it.sizeBytes }
    val downloadsTotalBytes = offlineDirBytes + downloadVideos.sumOf { it.sizeBytes.coerceAtLeast(0L) }

    // 4. Private Vault (fast inode length sum without MediaMetadataRetriever)
    val (vaultBytes, vaultCount) = computeVaultStorageStats(vaultManager)

    // 5. Thumbnail Cache (disk cache + legacy image_cache + Coil disk cache)
    val thumbDirBytes = computeDirectorySizeBytes(ThumbnailCacheManager.getDiskCacheDir(appContext))
    val legacyImageCacheBytes = computeDirectorySizeBytes(File(appContext.cacheDir, "image_cache"))
    val coilDiskCacheBytes = runCatching {
        Coil.imageLoader(appContext).diskCache?.size ?: 0L
    }.getOrDefault(0L)
    val totalThumbCacheBytes = thumbDirBytes + legacyImageCacheBytes + coilDiskCacheBytes

    // 6. Duplicates
    val duplicates = detectDuplicateGroups(videos)

    // 7. Ranked Largest Folders
    val rankedFolders = folders
        .filter { it.totalSizeBytes > 0L || it.videoCount > 0 }
        .sortedByDescending { it.totalSizeBytes }
        .take(12)

    // 8. Ranked Largest Videos
    val rankedVideos = videos
        .sortedByDescending { it.sizeBytes }
        .take(15)

    StorageAnalyticsSnapshot(
        volumes = volumeStats,
        indexedLibraryBytes = indexedBytes,
        indexedVideoCount = videos.size,
        offlineDownloadsBytes = downloadsTotalBytes,
        offlineDownloadsCount = downloadVideos.size,
        vaultBytes = vaultBytes,
        vaultCount = vaultCount,
        thumbnailCacheBytes = totalThumbCacheBytes,
        duplicateGroups = duplicates,
        downloadVideos = downloadVideos,
        largestFolders = rankedFolders,
        largestVideos = rankedVideos,
        computedAtMs = System.currentTimeMillis()
    )
}
