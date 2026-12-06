package com.istiak.auraplayer

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max

enum class WifiTransferServerStatus {
    STOPPED,
    STARTING,
    ACTIVE,
    NO_WIFI,
    ERROR
}

data class ReceivedTransferFile(
    val id: Long,
    val displayName: String,
    val sizeBytes: Long,
    val uri: Uri,
    val mimeType: String,
    val receivedAtMs: Long,
    val videoItem: VideoItem
)

data class SandboxedMovieEntry(
    val relativePathFromMovies: String,
    val displayName: String,
    val folderLabel: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateModifiedSec: Long,
    val mimeType: String,
    val contentUri: Uri? = null
) {
    val resolutionLabel: String
        get() {
            val maxDim = maxOf(width, height)
            val minDim = minOf(width, height)
            return when {
                maxDim >= 3840 || minDim >= 2160 -> "4K"
                maxDim >= 2560 || minDim >= 1440 -> "1440p"
                maxDim >= 1920 || minDim >= 1080 -> "1080p"
                maxDim >= 1280 || minDim >= 720 -> "720p"
                width > 0 && height > 0 -> "${minDim}p"
                else -> ""
            }
        }
}

data class WifiTransferUiState(
    val status: WifiTransferServerStatus = WifiTransferServerStatus.STOPPED,
    val ipAddress: String? = null,
    val port: Int = 0,
    val serverUrl: String = "",
    val activeUploadName: String? = null,
    val activeUploadBytes: Long = 0L,
    val receivedFiles: List<ReceivedTransferFile> = emptyList(),
    val errorMessage: String? = null
)

/**
 * Lightweight, zero-dependency embedded HTTP/1.1 Two-Way Transfer Server using [ServerSocket] on
 * [Dispatchers.IO].
 * - Strictly sandboxed to the primary public `Movies` directory only (`Environment.DIRECTORY_MOVIES`
 *   / `MediaStore.Video.Media` filtered to `RELATIVE_PATH LIKE 'Movies%'`). Never exposes `DCIM`,
 *   `Download`, root storage, hidden dot-folders, or `.private` vault.
 * - Supports `GET /` (Two-Way responsive HTML5 UI), `GET /api/movies` (live sandboxed list),
 *   `GET /download?file=<encodedRelativePath>` (chunked streaming + HTTP `Range` / `206`),
 *   and `POST /upload` (chunked multipart streaming into `Movies/Aura Player/`).
 * - Runs while [WifiTransferSheet] is open (including when the display turns off, protected by
 *   `PARTIAL_WAKE_LOCK` + `WifiLock`) and stops only when explicitly closed by the user.
 */
class WifiTransferServer(
    private val context: Context
) {
    private val appContext = context.applicationContext
    private val _uiState = MutableStateFlow(WifiTransferUiState())
    val uiState: StateFlow<WifiTransferUiState> = _uiState.asStateFlow()

    private val isRunning = AtomicBoolean(false)
    private val idGenerator = AtomicLong(1L)
    @Volatile
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var serverScope: CoroutineScope? = null
    @Volatile
    private var wakeLock: PowerManager.WakeLock? = null
    @Volatile
    private var wifiLock: WifiManager.WifiLock? = null
    private val activeClientSockets = java.util.Collections.synchronizedSet(mutableSetOf<Socket>())

    fun start(forceRestart: Boolean = false) {
        // Keep active server & ongoing transfers intact across screen lock / sheet recomposition
        if (!forceRestart && isRunning.get() && serverSocket?.isClosed == false) {
            acquireTransferLocks()
            return
        }

        stop(clearSessionHistory = false)
        acquireTransferLocks()
        _uiState.update {
            it.copy(
                status = WifiTransferServerStatus.STARTING,
                ipAddress = null,
                port = 0,
                serverUrl = "",
                activeUploadName = null,
                activeUploadBytes = 0L,
                errorMessage = null
            )
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serverScope = scope
        isRunning.set(true)

        scope.launch {
            val localIp = detectLocalWifiIpv4Address()
            if (localIp.isNullOrBlank()) {
                isRunning.set(false)
                releaseTransferLocks()
                _uiState.update {
                    it.copy(
                        status = WifiTransferServerStatus.NO_WIFI,
                        ipAddress = null,
                        port = 0,
                        serverUrl = "",
                        errorMessage = null
                    )
                }
                return@launch
            }

            val boundSocket = openServerSocketSafely()
            if (boundSocket == null) {
                isRunning.set(false)
                releaseTransferLocks()
                _uiState.update {
                    it.copy(
                        status = WifiTransferServerStatus.ERROR,
                        errorMessage = "Could not bind a local transfer port. Try again."
                    )
                }
                return@launch
            }

            serverSocket = boundSocket
            val boundPort = boundSocket.localPort
            val url = "http://$localIp:$boundPort"
            _uiState.update {
                it.copy(
                    status = WifiTransferServerStatus.ACTIVE,
                    ipAddress = localIp,
                    port = boundPort,
                    serverUrl = url,
                    errorMessage = null
                )
            }

            while (isActive && isRunning.get() && !boundSocket.isClosed) {
                val clientSocket = try {
                    boundSocket.accept()
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (_: IOException) {
                    break
                } catch (_: Throwable) {
                    break
                }

                activeClientSockets.add(clientSocket)
                scope.launch {
                    try {
                        handleClient(clientSocket)
                    } catch (_: Throwable) {
                        // Never crash on malformed client traffic
                    } finally {
                        activeClientSockets.remove(clientSocket)
                        runCatching { clientSocket.close() }
                    }
                }
            }
        }
    }

    fun stop(clearSessionHistory: Boolean = true) {
        isRunning.set(false)
        releaseTransferLocks()
        runCatching { serverSocket?.close() }
        serverSocket = null
        synchronized(activeClientSockets) {
            activeClientSockets.toList().forEach { socket ->
                runCatching { socket.close() }
            }
            activeClientSockets.clear()
        }
        serverScope?.cancel()
        serverScope = null
        _uiState.update {
            it.copy(
                status = WifiTransferServerStatus.STOPPED,
                ipAddress = null,
                port = 0,
                serverUrl = "",
                activeUploadName = null,
                activeUploadBytes = 0L,
                errorMessage = null,
                receivedFiles = if (clearSessionHistory) emptyList() else it.receivedFiles
            )
        }
    }

    private fun acquireTransferLocks() {
        runCatching {
            val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (powerManager != null) {
                val lock = wakeLock ?: powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    WAKE_LOCK_TAG
                ).apply {
                    setReferenceCounted(false)
                }.also { wakeLock = it }
                if (!lock.isHeld) {
                    lock.acquire(WAKE_LOCK_TIMEOUT_MS)
                }
            }
        }
        runCatching {
            val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (wifiManager != null) {
                val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                val lock = wifiLock ?: wifiManager.createWifiLock(lockMode, WIFI_LOCK_TAG).apply {
                    setReferenceCounted(false)
                }.also { wifiLock = it }
                if (!lock.isHeld) {
                    lock.acquire()
                }
            }
        }
    }

    private fun releaseTransferLocks() {
        runCatching {
            wakeLock?.let { lock ->
                if (lock.isHeld) {
                    lock.release()
                }
            }
        }
        wakeLock = null
        runCatching {
            wifiLock?.let { lock ->
                if (lock.isHeld) {
                    lock.release()
                }
            }
        }
        wifiLock = null
    }

    private fun openServerSocketSafely(): ServerSocket? {
        val preferred = runCatching {
            ServerSocket(8080).apply {
                reuseAddress = true
                soTimeout = 1000
            }
        }.getOrNull()
        if (preferred != null) return preferred

        return runCatching {
            ServerSocket(0).apply {
                reuseAddress = true
                soTimeout = 1000
            }
        }.getOrNull()
    }

    private fun getCanonicalMoviesRoot(): File? {
        return runCatching {
            @Suppress("DEPRECATION")
            val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            moviesDir?.canonicalFile
        }.getOrNull()
    }

    private fun handleClient(socket: Socket) {
        socket.soTimeout = 60_000
        runCatching { socket.tcpNoDelay = true }
        val input = socket.getInputStream()
        val output = socket.getOutputStream()

        val window = HttpStreamWindow(input)
        val requestLine = window.readHeaderLine() ?: return
        val requestParts = requestLine.trim().split(' ')
        if (requestParts.size < 2) {
            writeSimpleResponse(output, 400, "Bad Request", "text/plain", "Bad Request")
            return
        }

        val method = requestParts[0].uppercase(Locale.US)
        val rawPath = requestParts[1]
        val path = rawPath.substringBefore('?')

        val headers = LinkedHashMap<String, String>()
        var headerBytesCount = 0
        while (true) {
            val line = window.readHeaderLine() ?: break
            headerBytesCount += line.length + 2
            if (headerBytesCount > 32 * 1024) {
                writeSimpleResponse(output, 431, "Request Header Fields Too Large", "text/plain", "Headers too large")
                return
            }
            if (line.isEmpty()) break
            val colonIdx = line.indexOf(':')
            if (colonIdx > 0) {
                val key = line.substring(0, colonIdx).trim().lowercase(Locale.US)
                val value = line.substring(colonIdx + 1).trim()
                headers[key] = value
            }
        }

        if (headers["expect"]?.contains("100-continue", ignoreCase = true) == true) {
            runCatching {
                output.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
                output.flush()
            }
        }

        when {
            method == "OPTIONS" -> {
                writeOptionsPreflightResponse(output)
            }
            method == "GET" && (path == "/" || path == "/index.html") -> {
                val html = buildTwoWayTransferPageHtml()
                writeSimpleResponse(output, 200, "OK", "text/html; charset=utf-8", html)
            }
            method == "GET" && path == "/api/movies" -> {
                handleListMoviesRequest(output)
            }
            (method == "GET" || method == "HEAD") && path == "/download" -> {
                handleDownloadRequest(
                    rawPath = rawPath,
                    headers = headers,
                    output = output,
                    headOnly = (method == "HEAD")
                )
            }
            method == "POST" && path == "/upload" -> {
                handleUploadRequest(window, headers, rawPath, output)
            }
            else -> {
                writeSimpleResponse(output, 404, "Not Found", "text/plain", "Not Found")
            }
        }
    }

    /**
     * Lists ONLY non-hidden video files strictly inside the primary public `Movies` directory.
     */
    private fun handleListMoviesRequest(output: OutputStream) {
        val entries = listSandboxedMovies()
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject().apply {
                put("relativePath", entry.relativePathFromMovies)
                put("name", entry.displayName)
                put("folder", entry.folderLabel)
                put("sizeBytes", entry.sizeBytes)
                put("sizeFormatted", formatTransferSize(entry.sizeBytes))
                put("resolution", entry.resolutionLabel)
                put("mimeType", entry.mimeType)
                put("dateModifiedSec", entry.dateModifiedSec)
            }
            array.put(obj)
        }
        val payload = JSONObject().apply {
            put("folder", "Movies")
            put("count", entries.size)
            put("files", array)
        }.toString()
        writeSimpleResponse(output, 200, "OK", "application/json; charset=utf-8", payload)
    }

    /**
     * Strictly sandboxed file download endpoint (`GET /download?file=<encodedRelativePath>`):
     * - Validates canonical path confinement strictly within `Movies` (`canonicalPath.startsWith(moviesRoot.canonicalPath + File.separator)`),
     *   `!canonicalFile.isHidden`, and `!canonicalPath.contains("/.")`, returning `HTTP 403 Forbidden`
     *   for any path traversal or access outside `Movies`.
     * - Streams in chunks with RFC-compliant `Content-Disposition: attachment`, Chrome CORS/PNA
     *   headers, and HTTP `Range` (`206 Partial Content`) resume support.
     */
    private fun handleDownloadRequest(
        rawPath: String,
        headers: Map<String, String>,
        output: OutputStream,
        headOnly: Boolean
    ) {
        val requestedFile = extractQueryParam(rawPath, "file")
        if (requestedFile.isNullOrBlank()) {
            writeSimpleResponse(output, 403, "Forbidden", "text/plain; charset=utf-8", "Forbidden")
            return
        }

        val moviesRoot = getCanonicalMoviesRoot()
        if (moviesRoot == null) {
            writeSimpleResponse(output, 403, "Forbidden", "text/plain; charset=utf-8", "Forbidden")
            return
        }

        val validatedTarget = resolveValidatedMovieTarget(moviesRoot, requestedFile)
        if (validatedTarget == null) {
            writeSimpleResponse(output, 403, "Forbidden", "text/plain; charset=utf-8", "Forbidden: Access restricted to Movies folder")
            return
        }

        val canonicalFile = validatedTarget.canonicalFile
        val directReadable = canonicalFile.exists() && canonicalFile.isFile && canonicalFile.canRead()
        val fallbackMediaUri = if (!directReadable) {
            findSandboxedMediaStoreUriForCanonicalPath(moviesRoot, canonicalFile.canonicalPath)
        } else {
            null
        }

        if (!directReadable && fallbackMediaUri == null) {
            writeSimpleResponse(output, 404, "Not Found", "text/plain; charset=utf-8", "File not found")
            return
        }

        val fileLength = if (directReadable) {
            canonicalFile.length()
        } else {
            queryContentLengthForUri(fallbackMediaUri!!)
        }
        if (fileLength < 0L) {
            writeSimpleResponse(output, 404, "Not Found", "text/plain; charset=utf-8", "File not found")
            return
        }

        val rangeHeader = headers["range"]
        val parsedRange = if (!rangeHeader.isNullOrBlank()) {
            parseHttpByteRange(rangeHeader, fileLength)
        } else {
            HttpByteRange(start = 0L, end = (fileLength - 1L).coerceAtLeast(0L), isPartial = false)
        }

        if (parsedRange == null) {
            val headerBytes = buildString {
                append("HTTP/1.1 416 Range Not Satisfiable\r\n")
                appendCorsAndPnaHeaders(this)
                append("Content-Range: bytes */").append(fileLength).append("\r\n")
                append("Content-Length: 0\r\n")
                append("X-Content-Type-Options: nosniff\r\n")
                append("Connection: close\r\n\r\n")
            }.toByteArray(Charsets.ISO_8859_1)
            runCatching {
                output.write(headerBytes)
                output.flush()
            }
            return
        }

        val exactByteCountToSend = if (fileLength == 0L) 0L else (parsedRange.end - parsedRange.start + 1L)
        val safeUtf8Name = sanitizeHeaderFilename(canonicalFile.name)
        val safeAsciiName = sanitizeAsciiHeaderFilename(safeUtf8Name)
        val rfc5987EncodedName = encodeRfc5987Filename(safeUtf8Name)

        val statusCode = if (parsedRange.isPartial) 206 else 200
        val statusText = if (parsedRange.isPartial) "Partial Content" else "OK"

        val responseHeader = buildString {
            append("HTTP/1.1 ").append(statusCode).append(' ').append(statusText).append("\r\n")
            appendCorsAndPnaHeaders(this)
            append("Content-Type: application/octet-stream\r\n")
            append("Content-Length: ").append(exactByteCountToSend).append("\r\n")
            append("Accept-Ranges: bytes\r\n")
            append("Content-Disposition: attachment; filename=\"").append(safeAsciiName)
                .append("\"; filename*=UTF-8''").append(rfc5987EncodedName).append("\r\n")
            if (parsedRange.isPartial) {
                append("Content-Range: bytes ").append(parsedRange.start)
                    .append('-').append(parsedRange.end)
                    .append('/').append(fileLength).append("\r\n")
            }
            append("X-Content-Type-Options: nosniff\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(Charsets.ISO_8859_1)

        runCatching {
            // Flush HTTP headers immediately so Chrome registers the download bar right away
            output.write(responseHeader)
            output.flush()

            if (headOnly || exactByteCountToSend <= 0L) return@runCatching

            if (directReadable) {
                RandomAccessFile(canonicalFile, "r").use { raf ->
                    raf.seek(parsedRange.start)
                    streamRangeFromRandomAccessFile(raf, output, exactByteCountToSend)
                }
            } else if (fallbackMediaUri != null) {
                appContext.contentResolver.openFileDescriptor(fallbackMediaUri, "r")?.use { pfd ->
                    FileInputStream(pfd.fileDescriptor).use { fis ->
                        if (parsedRange.start > 0L) {
                            fis.channel.position(parsedRange.start)
                        }
                        streamRangeFromInputStream(fis, output, exactByteCountToSend)
                    }
                }
            }
            output.flush()
        }
    }

    private fun streamRangeFromRandomAccessFile(
        raf: RandomAccessFile,
        output: OutputStream,
        bytesToSend: Long
    ) {
        val buffer = ByteArray(DOWNLOAD_CHUNK_BUFFER_BYTES)
        var remaining = bytesToSend
        while (remaining > 0L && isRunning.get()) {
            val toRead = minOf(buffer.size.toLong(), remaining).toInt()
            val read = raf.read(buffer, 0, toRead)
            if (read <= 0) break
            output.write(buffer, 0, read)
            remaining -= read
        }
    }

    private fun streamRangeFromInputStream(
        input: InputStream,
        output: OutputStream,
        bytesToSend: Long
    ) {
        val buffer = ByteArray(DOWNLOAD_CHUNK_BUFFER_BYTES)
        var remaining = bytesToSend
        while (remaining > 0L && isRunning.get()) {
            val toRead = minOf(buffer.size.toLong(), remaining).toInt()
            val read = input.read(buffer, 0, toRead)
            if (read <= 0) break
            output.write(buffer, 0, read)
            remaining -= read
        }
    }

    /**
     * Validates that [requestedRelativePath] resolves strictly inside [moviesRoot] with zero
     * path traversal, zero hidden dot-segments, and an allowed video file extension.
     */
    private fun resolveValidatedMovieTarget(
        moviesRoot: File,
        requestedRelativePath: String
    ): ValidatedMovieTarget? {
        val trimmed = requestedRelativePath.trim()
        if (trimmed.isEmpty() || trimmed.contains('\u0000') || trimmed.contains('\\')) {
            return null
        }

        // Normalize optional leading "Movies/" prefix if passed, rejecting absolute paths
        if (trimmed.startsWith("/")) return null
        val normalizedRel = trimmed
            .removePrefix("Movies/")
            .removePrefix("movies/")
            .trimStart('/')
        if (normalizedRel.isEmpty()) return null

        // Reject any traversal segment ("..", ".") or hidden dot-segment (".private", ".hidden")
        val segments = normalizedRel.split('/')
        if (segments.any { it.isBlank() || it == "." || it == ".." || it.startsWith(".") }) {
            return null
        }

        val rootCanonicalPath = runCatching { moviesRoot.canonicalPath }.getOrNull() ?: return null
        val requiredPrefix = rootCanonicalPath.trimEnd(File.separatorChar) + File.separator
        val candidateFile = File(moviesRoot, normalizedRel)
        val canonicalFile = runCatching { candidateFile.canonicalFile }.getOrNull() ?: return null
        val canonicalPath = runCatching { canonicalFile.canonicalPath }.getOrNull() ?: return null

        // Strict canonical confinement check
        if (!canonicalPath.startsWith(requiredPrefix)) return null
        if (canonicalFile.isHidden) return null
        if (canonicalPath.contains("/.")) return null

        // Verify no ancestor directory between canonicalFile and moviesRoot is hidden
        var cursor: File? = canonicalFile.parentFile
        while (cursor != null && cursor.canonicalPath != rootCanonicalPath) {
            if (cursor.isHidden || cursor.name.startsWith(".")) return null
            if (!cursor.canonicalPath.startsWith(requiredPrefix) && cursor.canonicalPath != rootCanonicalPath) {
                return null
            }
            cursor = cursor.parentFile
        }

        if (!isAllowedVideoExtension(canonicalFile.name)) return null
        return ValidatedMovieTarget(canonicalFile = canonicalFile, relativePath = normalizedRel)
    }

    private fun listSandboxedMovies(): List<SandboxedMovieEntry> {
        val moviesRoot = getCanonicalMoviesRoot() ?: return emptyList()
        val rootCanonicalPath = runCatching { moviesRoot.canonicalPath }.getOrNull() ?: return emptyList()
        val requiredPrefix = rootCanonicalPath.trimEnd(File.separatorChar) + File.separator

        val entriesByRelPath = LinkedHashMap<String, SandboxedMovieEntry>()

        // 1. Query MediaStore strictly filtered to primary public Movies (RELATIVE_PATH LIKE 'Movies%')
        runCatching {
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            val projection = buildList {
                add(MediaStore.Video.Media._ID)
                add(MediaStore.Video.Media.DISPLAY_NAME)
                add(MediaStore.Video.Media.SIZE)
                add(MediaStore.Video.Media.WIDTH)
                add(MediaStore.Video.Media.HEIGHT)
                add(MediaStore.Video.Media.DATE_MODIFIED)
                add(MediaStore.Video.Media.MIME_TYPE)
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Video.Media.RELATIVE_PATH)
                }
            }.toTypedArray()

            val selection: String
            val selectionArgs: Array<String>
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
                selectionArgs = arrayOf("Movies%")
            } else {
                @Suppress("DEPRECATION")
                selection = "${MediaStore.Video.Media.DATA} LIKE ?"
                selectionArgs = arrayOf("$requiredPrefix%")
            }

            appContext.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val dateCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = if (idCol >= 0) cursor.getLong(idCol) else continue
                    val displayName = if (nameCol >= 0) cursor.getString(nameCol)?.trim().orEmpty() else ""
                    if (displayName.isEmpty() || displayName.startsWith(".") || !isAllowedVideoExtension(displayName)) {
                        continue
                    }

                    val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (sizeBytes <= 0L) continue

                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol)?.trim() else null
                    val rawRelPath = if (relCol >= 0) cursor.getString(relCol)?.trim() else null

                    // Strict boundary verification: ensure item lives strictly inside Movies (not Movies2, DCIM, etc.)
                    val relativeFromMovies = deriveValidatedRelativeFromMovies(
                        moviesRoot = moviesRoot,
                        requiredPrefix = requiredPrefix,
                        dataPath = dataPath,
                        mediaStoreRelativePath = rawRelPath,
                        displayName = displayName
                    ) ?: continue

                    val width = if (widthCol >= 0) cursor.getInt(widthCol) else 0
                    val height = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                    val dateMod = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol)?.takeIf { it.isNotBlank() } else null
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val subFolder = relativeFromMovies.substringBeforeLast('/', "")
                    val folderLabel = if (subFolder.isEmpty()) "Movies" else "Movies/$subFolder"

                    entriesByRelPath[relativeFromMovies.lowercase(Locale.US)] = SandboxedMovieEntry(
                        relativePathFromMovies = relativeFromMovies,
                        displayName = displayName,
                        folderLabel = folderLabel,
                        sizeBytes = sizeBytes,
                        width = width,
                        height = height,
                        dateModifiedSec = dateMod,
                        mimeType = mime ?: resolveVideoMimeType(displayName, ""),
                        contentUri = contentUri
                    )
                }
            }
        }

        // 2. Supplement with direct filesystem walk strictly under Movies (skips hidden dot-folders/files)
        if (moviesRoot.exists() && moviesRoot.isDirectory) {
            scanMoviesDirectoryRecursively(
                dir = moviesRoot,
                moviesRoot = moviesRoot,
                requiredPrefix = requiredPrefix,
                depth = 0,
                entriesByRelPath = entriesByRelPath
            )
        }

        return entriesByRelPath.values.sortedByDescending { it.dateModifiedSec }
    }

    private fun scanMoviesDirectoryRecursively(
        dir: File,
        moviesRoot: File,
        requiredPrefix: String,
        depth: Int,
        entriesByRelPath: MutableMap<String, SandboxedMovieEntry>
    ) {
        if (depth > 6) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            if (child.isHidden || child.name.startsWith(".")) continue
            val canonical = runCatching { child.canonicalFile }.getOrNull() ?: continue
            val canonicalPath = runCatching { canonical.canonicalPath }.getOrNull() ?: continue
            if (!canonicalPath.startsWith(requiredPrefix) || canonicalPath.contains("/.")) continue

            if (canonical.isDirectory) {
                scanMoviesDirectoryRecursively(
                    dir = canonical,
                    moviesRoot = moviesRoot,
                    requiredPrefix = requiredPrefix,
                    depth = depth + 1,
                    entriesByRelPath = entriesByRelPath
                )
            } else if (canonical.isFile && canonical.length() > 0L && isAllowedVideoExtension(canonical.name)) {
                val relPath = canonicalPath.removePrefix(requiredPrefix).replace(File.separatorChar, '/')
                val key = relPath.lowercase(Locale.US)
                if (key !in entriesByRelPath) {
                    val subFolder = relPath.substringBeforeLast('/', "")
                    val folderLabel = if (subFolder.isEmpty()) "Movies" else "Movies/$subFolder"
                    entriesByRelPath[key] = SandboxedMovieEntry(
                        relativePathFromMovies = relPath,
                        displayName = canonical.name,
                        folderLabel = folderLabel,
                        sizeBytes = canonical.length(),
                        width = 0,
                        height = 0,
                        dateModifiedSec = canonical.lastModified() / 1000L,
                        mimeType = resolveVideoMimeType(canonical.name, ""),
                        contentUri = null
                    )
                }
            }
        }
    }

    private fun deriveValidatedRelativeFromMovies(
        moviesRoot: File,
        requiredPrefix: String,
        dataPath: String?,
        mediaStoreRelativePath: String?,
        displayName: String
    ): String? {
        if (!dataPath.isNullOrBlank()) {
            val file = File(dataPath)
            val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return null
            val canonicalPath = runCatching { canonical.canonicalPath }.getOrNull() ?: return null
            if (!canonicalPath.startsWith(requiredPrefix) || canonical.isHidden || canonicalPath.contains("/.")) {
                return null
            }
            return canonicalPath.removePrefix(requiredPrefix).replace(File.separatorChar, '/')
        }

        if (!mediaStoreRelativePath.isNullOrBlank()) {
            val normalizedDir = mediaStoreRelativePath.trim().replace('\\', '/').trim('/')
            val isExactlyMoviesOrChild = normalizedDir.equals("Movies", ignoreCase = true) ||
                normalizedDir.startsWith("Movies/", ignoreCase = true)
            if (!isExactlyMoviesOrChild) return null
            val subDir = normalizedDir.removePrefix("Movies").removePrefix("movies").trim('/')
            val candidateRel = if (subDir.isEmpty()) displayName else "$subDir/$displayName"
            val validated = resolveValidatedMovieTarget(moviesRoot, candidateRel) ?: return null
            return validated.relativePath
        }

        return null
    }

    private fun findSandboxedMediaStoreUriForCanonicalPath(
        moviesRoot: File,
        expectedCanonicalPath: String
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val requiredPrefix = moviesRoot.canonicalPath.trimEnd(File.separatorChar) + File.separator
        if (!expectedCanonicalPath.startsWith(requiredPrefix) || expectedCanonicalPath.contains("/.")) {
            return null
        }
        return runCatching {
            val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            @Suppress("DEPRECATION")
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.RELATIVE_PATH,
                MediaStore.Video.Media.DISPLAY_NAME
            )
            val fileName = File(expectedCanonicalPath).name
            appContext.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? AND ${MediaStore.Video.Media.DISPLAY_NAME} = ?",
                arrayOf("Movies%", fileName),
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                while (cursor.moveToNext()) {
                    val id = if (idCol >= 0) cursor.getLong(idCol) else continue
                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                    if (!dataPath.isNullOrBlank()) {
                        val rowCanonical = runCatching { File(dataPath).canonicalPath }.getOrNull()
                        if (rowCanonical == expectedCanonicalPath) {
                            return@use ContentUris.withAppendedId(collection, id)
                        }
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun queryContentLengthForUri(uri: Uri): Long {
        return runCatching {
            appContext.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                pfd.statSize
            } ?: -1L
        }.getOrDefault(-1L)
    }

    private fun handleUploadRequest(
        window: HttpStreamWindow,
        headers: Map<String, String>,
        rawPath: String,
        output: OutputStream
    ) {
        val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
        val contentType = headers["content-type"].orEmpty()
        window.setRemainingBodyLimit(if (contentLength >= 0L) contentLength else Long.MAX_VALUE)

        val boundary = extractMultipartBoundary(contentType)
        if (boundary == null) {
            val fallbackName = extractQueryParam(rawPath, "filename")
                ?: headers["x-file-name"]
                ?: "Aura_Transfer_${System.currentTimeMillis()}.mp4"
            val saved = saveRawStreamToStorage(
                displayNameRaw = fallbackName,
                contentTypeHint = contentType.substringBefore(';').trim(),
                writer = { dest -> window.copyAllRemaining(dest) }
            )
            _uiState.update { it.copy(activeUploadName = null, activeUploadBytes = 0L) }
            if (saved != null) {
                recordReceivedFile(saved)
                writeSimpleResponse(
                    output,
                    200,
                    "OK",
                    "application/json; charset=utf-8",
                    """{"ok":true,"count":1}"""
                )
            } else {
                writeSimpleResponse(
                    output,
                    500,
                    "Internal Server Error",
                    "application/json; charset=utf-8",
                    """{"ok":false,"error":"Failed to save file"}"""
                )
            }
            return
        }

        val savedFiles = mutableListOf<ReceivedTransferFile>()
        val result = runCatching {
            val firstBoundary = "--$boundary"
            var line: String?
            var foundInitial = false
            while (true) {
                line = window.readHeaderLine() ?: break
                if (line == "$firstBoundary--") {
                    foundInitial = false
                    break
                }
                if (line == firstBoundary) {
                    foundInitial = true
                    break
                }
            }

            val partMarker = "\r\n--$boundary".toByteArray(Charsets.ISO_8859_1)
            while (foundInitial && window.hasBodyRemaining()) {
                val partHeaders = LinkedHashMap<String, String>()
                while (true) {
                    val hLine = window.readHeaderLine() ?: break
                    if (hLine.isEmpty()) break
                    val colon = hLine.indexOf(':')
                    if (colon > 0) {
                        partHeaders[hLine.substring(0, colon).trim().lowercase(Locale.US)] =
                            hLine.substring(colon + 1).trim()
                    }
                }

                val disposition = partHeaders["content-disposition"].orEmpty()
                val rawFileName = extractDispositionFilename(disposition)
                val partContentType = partHeaders["content-type"].orEmpty()

                val isLastPart = if (!rawFileName.isNullOrBlank()) {
                    var reachedEnd = false
                    val saved = saveRawStreamToStorage(
                        displayNameRaw = rawFileName,
                        contentTypeHint = partContentType,
                        writer = { dest ->
                            val streamRes = window.streamUntilBoundary(partMarker, dest) { bytesSoFar ->
                                _uiState.update { state ->
                                    state.copy(
                                        activeUploadName = sanitizeFileName(rawFileName),
                                        activeUploadBytes = bytesSoFar
                                    )
                                }
                            }
                            reachedEnd = streamRes.isFinalBoundary
                            streamRes.bytesWritten
                        }
                    )
                    if (saved != null) {
                        savedFiles.add(saved)
                        recordReceivedFile(saved)
                    }
                    reachedEnd
                } else {
                    window.streamUntilBoundary(partMarker, NullOutputStream).isFinalBoundary
                }

                if (isLastPart) break
            }
        }

        _uiState.update { it.copy(activeUploadName = null, activeUploadBytes = 0L) }

        if (result.isSuccess && savedFiles.isNotEmpty()) {
            writeSimpleResponse(
                output,
                200,
                "OK",
                "application/json; charset=utf-8",
                """{"ok":true,"count":${savedFiles.size}}"""
            )
        } else {
            val errObj = JSONObject().apply {
                put("ok", false)
                put("error", result.exceptionOrNull()?.message ?: "Upload failed")
            }
            writeSimpleResponse(
                output,
                500,
                "Internal Server Error",
                "application/json; charset=utf-8",
                errObj.toString()
            )
        }
    }

    private fun recordReceivedFile(item: ReceivedTransferFile) {
        _uiState.update { state ->
            state.copy(receivedFiles = listOf(item) + state.receivedFiles)
        }
    }

    /**
     * Streams uploaded video bytes strictly into public `Movies/Aura Player/` using constant
     * chunked memory so 4GB+ movies never cause `OutOfMemoryError`.
     */
    private fun saveRawStreamToStorage(
        displayNameRaw: String,
        contentTypeHint: String,
        writer: (OutputStream) -> Long
    ): ReceivedTransferFile? {
        val cleanName = sanitizeFileName(displayNameRaw)
        val mime = resolveVideoMimeType(cleanName, contentTypeHint)
        val nowSec = System.currentTimeMillis() / 1000L

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mediaStoreResult = runCatching {
                val resolver = appContext.contentResolver
                val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, cleanName)
                    put(MediaStore.Video.Media.MIME_TYPE, mime)
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MOVIES}/Aura Player/"
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(collection, values) ?: return@runCatching null
                var bytesWritten = 0L
                val writeOutcome = runCatching {
                    resolver.openOutputStream(itemUri, "w")?.use { out ->
                        bytesWritten = writer(out)
                        out.flush()
                    } ?: error("Cannot open MediaStore OutputStream")
                }
                if (writeOutcome.isFailure || bytesWritten <= 0L) {
                    runCatching { resolver.delete(itemUri, null, null) }
                    return@runCatching null
                }
                val finishValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                    put(MediaStore.Video.Media.SIZE, bytesWritten)
                }
                runCatching { resolver.update(itemUri, finishValues, null, null) }
                val mediaId = runCatching { ContentUris.parseId(itemUri) }
                    .getOrElse { -10000L - idGenerator.getAndIncrement() }
                val moviesRoot = getCanonicalMoviesRoot()
                val expectedFilePath = moviesRoot?.let { File(File(it, "Aura Player"), cleanName).absolutePath }
                val videoItem = VideoItem(
                    id = mediaId,
                    uri = itemUri,
                    title = cleanName.substringBeforeLast('.').ifBlank { cleanName },
                    displayName = cleanName,
                    durationMs = 0L,
                    sizeBytes = bytesWritten,
                    width = 0,
                    height = 0,
                    folderName = "Aura Player",
                    relativePath = "${Environment.DIRECTORY_MOVIES}/Aura Player",
                    dateAddedSec = nowSec,
                    mimeType = mime,
                    filePath = expectedFilePath
                )
                ReceivedTransferFile(
                    id = idGenerator.getAndIncrement(),
                    displayName = cleanName,
                    sizeBytes = bytesWritten,
                    uri = itemUri,
                    mimeType = mime,
                    receivedAtMs = System.currentTimeMillis(),
                    videoItem = videoItem
                )
            }.getOrNull()
            if (mediaStoreResult != null) return mediaStoreResult
        }

        // Strict public Movies/Aura Player fallback on Android 9 and below (never outside Movies)
        return runCatching {
            val moviesRoot = getCanonicalMoviesRoot() ?: return@runCatching null
            val targetDir = File(moviesRoot, "Aura Player").canonicalFile
            val requiredPrefix = moviesRoot.canonicalPath.trimEnd(File.separatorChar) + File.separator
            if (!targetDir.canonicalPath.startsWith(requiredPrefix)) return@runCatching null
            if (!targetDir.exists() && !targetDir.mkdirs()) return@runCatching null

            val outFile = createUniqueFile(targetDir, cleanName).canonicalFile
            if (!outFile.canonicalPath.startsWith(requiredPrefix) || outFile.canonicalPath.contains("/.")) {
                return@runCatching null
            }

            var bytesWritten = 0L
            val writeOutcome = runCatching {
                FileOutputStream(outFile).use { fos ->
                    bytesWritten = writer(fos)
                    fos.flush()
                }
            }
            if (writeOutcome.isFailure || bytesWritten <= 0L) {
                runCatching { outFile.delete() }
                return@runCatching null
            }
            runCatching {
                MediaScannerConnection.scanFile(
                    appContext,
                    arrayOf(outFile.absolutePath),
                    arrayOf(mime),
                    null
                )
            }
            val fileUri = Uri.fromFile(outFile)
            val generatedId = -10000L - idGenerator.getAndIncrement()
            val videoItem = VideoItem(
                id = generatedId,
                uri = fileUri,
                title = outFile.nameWithoutExtension.ifBlank { outFile.name },
                displayName = outFile.name,
                durationMs = 0L,
                sizeBytes = bytesWritten,
                width = 0,
                height = 0,
                folderName = "Aura Player",
                relativePath = "${Environment.DIRECTORY_MOVIES}/Aura Player",
                dateAddedSec = nowSec,
                mimeType = mime,
                filePath = outFile.absolutePath
            )
            ReceivedTransferFile(
                id = generatedId,
                displayName = outFile.name,
                sizeBytes = bytesWritten,
                uri = fileUri,
                mimeType = mime,
                receivedAtMs = System.currentTimeMillis(),
                videoItem = videoItem
            )
        }.getOrNull()
    }

    private fun createUniqueFile(directory: File, desiredName: String): File {
        val candidate = File(directory, desiredName)
        if (!candidate.exists()) return candidate
        val base = desiredName.substringBeforeLast('.', desiredName)
        val ext = desiredName.substringAfterLast('.', "")
        for (i in 1..999) {
            val altName = if (ext.isNotEmpty()) "$base ($i).$ext" else "$base ($i)"
            val alt = File(directory, altName)
            if (!alt.exists()) return alt
        }
        return File(directory, "${System.currentTimeMillis()}_$desiredName")
    }

    private fun appendCorsAndPnaHeaders(sb: StringBuilder) {
        sb.append("Access-Control-Allow-Origin: *\r\n")
        sb.append("Access-Control-Allow-Private-Network: true\r\n")
        sb.append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
        sb.append("Access-Control-Allow-Headers: *\r\n")
    }

    private fun writeOptionsPreflightResponse(output: OutputStream) {
        runCatching {
            val header = buildString {
                append("HTTP/1.1 204 No Content\r\n")
                appendCorsAndPnaHeaders(this)
                append("Content-Length: 0\r\n")
                append("X-Content-Type-Options: nosniff\r\n")
                append("Connection: close\r\n\r\n")
            }.toByteArray(Charsets.ISO_8859_1)
            output.write(header)
            output.flush()
        }
    }

    private fun writeSimpleResponse(
        output: OutputStream,
        code: Int,
        statusText: String,
        contentType: String,
        body: String
    ) {
        runCatching {
            val bodyBytes = body.toByteArray(Charsets.UTF_8)
            val header = buildString {
                append("HTTP/1.1 ").append(code).append(' ').append(statusText).append("\r\n")
                appendCorsAndPnaHeaders(this)
                append("Content-Type: ").append(contentType).append("\r\n")
                append("Content-Length: ").append(bodyBytes.size).append("\r\n")
                append("X-Content-Type-Options: nosniff\r\n")
                append("Cache-Control: no-store\r\n")
                append("Connection: close\r\n\r\n")
            }.toByteArray(Charsets.ISO_8859_1)
            output.write(header)
            if (bodyBytes.isNotEmpty()) {
                output.write(bodyBytes)
            }
            output.flush()
        }
    }

    private fun buildTwoWayTransferPageHtml(): String = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1" />
<title>Aura Share — Two-Way Wi-Fi Transfer</title>
<style>
  :root {
    --bg: #0b0e17;
    --card: rgba(255,255,255,0.055);
    --card-2: rgba(255,255,255,0.035);
    --border: rgba(255,255,255,0.13);
    --text: #f3f5fc;
    --muted: #98a3bf;
    --accent: #7c8cff;
    --accent2: #59d0ff;
    --ok: #34d399;
    --err: #f87171;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0; min-height: 100vh;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: radial-gradient(circle at 14% 10%, rgba(124,140,255,0.22), transparent 44%),
                radial-gradient(circle at 86% 85%, rgba(89,208,255,0.16), transparent 48%),
                var(--bg);
    color: var(--text);
    display: flex; justify-content: center; padding: 20px 16px 40px;
  }
  .wrap { width: 100%; max-width: 760px; display: flex; flex-direction: column; gap: 18px; }
  .shell {
    background: var(--card); border: 1px solid var(--border);
    backdrop-filter: blur(22px); border-radius: 24px; padding: 22px;
    box-shadow: 0 22px 54px rgba(0,0,0,0.42);
  }
  .head { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
  .brand-wrap { display: flex; flex-direction: column; gap: 3px; }
  .brand { font-size: 21px; font-weight: 700; letter-spacing: -0.02em; }
  .sub { font-size: 12.5px; color: var(--muted); }
  .pill {
    display: inline-flex; align-items: center; gap: 7px; font-size: 12px; font-weight: 600;
    padding: 6px 12px; border-radius: 999px; background: rgba(124,140,255,0.16);
    border: 1px solid rgba(124,140,255,0.38); color: #d3dbff;
  }
  .dot { width: 7px; height: 7px; border-radius: 50%; background: var(--ok); }
  .sandbox-banner {
    margin-top: 14px; padding: 10px 13px; border-radius: 14px; font-size: 12px; color: #c7d1eb;
    background: rgba(124,140,255,0.09); border: 1px solid rgba(124,140,255,0.22);
    display: flex; align-items: center; gap: 8px;
  }
  .section-head {
    display: flex; align-items: center; justify-content: space-between; gap: 10px;
    margin-bottom: 14px; flex-wrap: wrap;
  }
  .section-title { font-size: 16px; font-weight: 700; margin: 0; letter-spacing: -0.01em; }
  .section-sub { font-size: 12.5px; color: var(--muted); margin: 3px 0 0; }
  .drop {
    border: 1.5px dashed rgba(124,140,255,0.55); border-radius: 18px; padding: 30px 18px;
    text-align: center; background: var(--card-2); cursor: pointer;
    transition: transform .15s ease, border-color .15s ease, background .15s ease;
  }
  .drop.drag { transform: scale(1.01); border-color: var(--accent2); background: rgba(124,140,255,0.12); }
  .drop h3 { margin: 0 0 6px; font-size: 16px; }
  .drop p { margin: 0 0 15px; color: var(--muted); font-size: 13px; }
  .btn {
    display: inline-flex; align-items: center; justify-content: center; gap: 6px;
    padding: 10px 18px; border-radius: 999px; border: 0; text-decoration: none;
    background: linear-gradient(135deg, var(--accent), #5b6dff); color: #fff;
    font-weight: 600; font-size: 13.5px; cursor: pointer;
  }
  .btn-ghost {
    padding: 7px 13px; border-radius: 999px; border: 1px solid var(--border);
    background: rgba(255,255,255,0.06); color: var(--text); font-size: 12.5px;
    font-weight: 600; cursor: pointer;
  }
  .btn-dl {
    padding: 8px 15px; border-radius: 999px; border: 0; text-decoration: none;
    background: linear-gradient(135deg, var(--accent), #5b6dff); color: #fff;
    font-weight: 600; font-size: 12.5px; white-space: nowrap; flex-shrink: 0;
  }
  .list { margin-top: 14px; display: flex; flex-direction: column; gap: 10px; }
  .item {
    padding: 12px 14px; border-radius: 15px; background: rgba(255,255,255,0.045);
    border: 1px solid rgba(255,255,255,0.09);
  }
  .movie-item {
    display: flex; align-items: center; justify-content: space-between; gap: 12px;
    padding: 12px 14px; border-radius: 15px; background: rgba(255,255,255,0.045);
    border: 1px solid rgba(255,255,255,0.09);
  }
  .movie-info { min-width: 0; flex: 1; }
  .row { display: flex; justify-content: space-between; gap: 10px; font-size: 13px; font-weight: 600; }
  .name { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 13.5px; font-weight: 600; }
  .meta { color: var(--muted); font-size: 12px; margin-top: 4px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
  .tag {
    display: inline-block; padding: 2px 7px; border-radius: 999px; font-size: 11px; font-weight: 600;
    background: rgba(89,208,255,0.14); color: #9de4ff; border: 1px solid rgba(89,208,255,0.28);
  }
  .bar { height: 5px; background: rgba(255,255,255,0.1); border-radius: 999px; overflow: hidden; margin-top: 8px; }
  .fill { height: 100%; width: 0%; background: linear-gradient(90deg, var(--accent), var(--accent2)); transition: width .1s linear; }
  .empty {
    padding: 20px; text-align: center; border-radius: 15px; font-size: 13px; color: var(--muted);
    background: var(--card-2); border: 1px solid rgba(255,255,255,0.07);
  }
  @media (max-width: 520px) {
    .shell { padding: 18px; border-radius: 20px; }
    .movie-item { flex-direction: column; align-items: stretch; }
    .btn-dl { text-align: center; }
  }
</style>
</head>
<body>
<div class="wrap">
  <div class="shell">
    <div class="head">
      <div class="brand-wrap">
        <div class="brand">Aura Share</div>
        <div class="sub">Two-Way Local Wi-Fi Transfer Hub</div>
      </div>
      <div class="pill"><span class="dot"></span>Connected • Movies Only</div>
    </div>
    <div class="sandbox-banner">
      <span>&#128274;</span>
      <span>Sandboxed strictly to the public <strong>Movies</strong> folder. Private Vault and other folders are never exposed.</span>
    </div>
  </div>

  <div class="shell">
    <div class="section-head">
      <div>
        <h2 class="section-title">Send to Aura Player</h2>
        <p class="section-sub">Chunked streaming upload directly into Movies / Aura Player</p>
      </div>
    </div>
    <div class="drop" id="dropZone">
      <h3>Drop videos here to upload</h3>
      <p>Supports multi-GB movies over local Wi-Fi without browser limits</p>
      <button class="btn" type="button" id="pickBtn">Choose Video Files</button>
      <input id="fileInput" type="file" multiple accept="video/*,.mkv,.mp4,.mov,.avi,.webm,.m4v,.ts,.flv,.3gp" hidden />
    </div>
    <div class="list" id="queue"></div>
  </div>

  <div class="shell">
    <div class="section-head">
      <div>
        <h2 class="section-title">Movies on This Device</h2>
        <p class="section-sub" id="moviesCount">Loading public Movies folder...</p>
      </div>
      <button class="btn-ghost" type="button" id="refreshBtn">Refresh</button>
    </div>
    <div class="list" id="moviesList"></div>
  </div>
</div>

<script>
const dropZone = document.getElementById('dropZone');
const fileInput = document.getElementById('fileInput');
const pickBtn = document.getElementById('pickBtn');
const queueEl = document.getElementById('queue');
const moviesListEl = document.getElementById('moviesList');
const moviesCountEl = document.getElementById('moviesCount');
const refreshBtn = document.getElementById('refreshBtn');
const pending = [];
let busy = false;

pickBtn.onclick = (e) => { e.stopPropagation(); fileInput.click(); };
dropZone.onclick = () => fileInput.click();
dropZone.ondragover = (e) => { e.preventDefault(); dropZone.classList.add('drag'); };
dropZone.ondragleave = () => dropZone.classList.remove('drag');
dropZone.ondrop = (e) => {
  e.preventDefault(); dropZone.classList.remove('drag');
  enqueue(e.dataTransfer.files);
};
fileInput.onchange = () => { enqueue(fileInput.files); fileInput.value = ''; };
refreshBtn.onclick = () => loadMovies();

function fmt(b) {
  if (b >= 1073741824) return (b / 1073741824).toFixed(2) + ' GB';
  if (b >= 1048576) return (b / 1048576).toFixed(1) + ' MB';
  if (b >= 1024) return (b / 1024).toFixed(0) + ' KB';
  return b + ' B';
}

function enqueue(files) {
  for (const f of files) {
    const row = document.createElement('div');
    row.className = 'item';

    const topRow = document.createElement('div');
    topRow.className = 'row';
    const nameSpan = document.createElement('span');
    nameSpan.className = 'name';
    nameSpan.textContent = f.name;
    const pctSpan = document.createElement('span');
    pctSpan.className = 'pct';
    pctSpan.textContent = 'Queued';
    topRow.appendChild(nameSpan);
    topRow.appendChild(pctSpan);

    const metaRow = document.createElement('div');
    metaRow.className = 'meta';
    const sizeSpan = document.createElement('span');
    sizeSpan.textContent = fmt(f.size);
    const spdSpan = document.createElement('span');
    spdSpan.className = 'spd';
    metaRow.appendChild(sizeSpan);
    metaRow.appendChild(spdSpan);

    const bar = document.createElement('div');
    bar.className = 'bar';
    const fill = document.createElement('div');
    fill.className = 'fill';
    bar.appendChild(fill);

    row.appendChild(topRow);
    row.appendChild(metaRow);
    row.appendChild(bar);
    queueEl.prepend(row);
    pending.push({ file: f, row, pct: pctSpan, spd: spdSpan, fill });
  }
  pump();
}

function pump() {
  if (busy || pending.length === 0) return;
  busy = true;
  const { file, pct, spd, fill } = pending.shift();
  const fd = new FormData();
  fd.append('file', file, file.name);
  const xhr = new XMLHttpRequest();
  const started = Date.now();
  xhr.open('POST', '/upload', true);
  xhr.upload.onprogress = (e) => {
    if (e.lengthComputable) {
      const p = Math.min(100, Math.round((e.loaded / e.total) * 100));
      pct.textContent = p + '%';
      fill.style.width = p + '%';
      const sec = Math.max(0.2, (Date.now() - started) / 1000);
      spd.textContent = fmt(Math.round(e.loaded / sec)) + '/s';
    }
  };
  xhr.onload = () => {
    if (xhr.status >= 200 && xhr.status < 300) {
      pct.textContent = 'Sent';
      pct.style.color = 'var(--ok)';
      fill.style.width = '100%';
      loadMovies();
    } else {
      pct.textContent = 'Failed';
      pct.style.color = 'var(--err)';
    }
    busy = false;
    pump();
  };
  xhr.onerror = () => {
    pct.textContent = 'Network Error';
    pct.style.color = 'var(--err)';
    busy = false;
    pump();
  };
  xhr.send(fd);
}

async function loadMovies() {
  try {
    const res = await fetch('/api/movies', { cache: 'no-store' });
    if (!res.ok) throw new Error('HTTP ' + res.status);
    const data = await res.json();
    const files = Array.isArray(data.files) ? data.files : [];
    moviesCountEl.textContent = files.length === 0
      ? 'No videos in public Movies folder yet'
      : files.length + ' video' + (files.length === 1 ? '' : 's') + ' available in Movies';

    moviesListEl.textContent = '';
    if (files.length === 0) {
      const empty = document.createElement('div');
      empty.className = 'empty';
      empty.textContent = 'Upload a video above or add files to your device Movies folder to download them here.';
      moviesListEl.appendChild(empty);
      return;
    }

    for (const item of files) {
      const card = document.createElement('div');
      card.className = 'movie-item';

      const info = document.createElement('div');
      info.className = 'movie-info';

      const name = document.createElement('div');
      name.className = 'name';
      name.textContent = item.name || '';

      const meta = document.createElement('div');
      meta.className = 'meta';

      if (item.resolution) {
        const resTag = document.createElement('span');
        resTag.className = 'tag';
        resTag.textContent = item.resolution;
        meta.appendChild(resTag);
      }

      const sizeSpan = document.createElement('span');
      sizeSpan.textContent = item.sizeFormatted || fmt(item.sizeBytes || 0);
      meta.appendChild(sizeSpan);

      if (item.folder && item.folder !== 'Movies') {
        const folderSpan = document.createElement('span');
        folderSpan.textContent = '• ' + item.folder;
        meta.appendChild(folderSpan);
      }

      info.appendChild(name);
      info.appendChild(meta);

      const dlLink = document.createElement('a');
      dlLink.className = 'btn-dl';
      dlLink.setAttribute('href', '/download?file=' + encodeURIComponent(item.relativePath || ''));
      dlLink.setAttribute('download', item.name || 'video.mp4');
      dlLink.rel = 'noopener';
      dlLink.textContent = 'Download';

      card.appendChild(info);
      card.appendChild(dlLink);
      moviesListEl.appendChild(card);
    }
  } catch (err) {
    moviesCountEl.textContent = 'Could not load Movies folder';
  }
}

loadMovies();
</script>
</body>
</html>
    """.trimIndent()

    companion object {
        private const val DOWNLOAD_CHUNK_BUFFER_BYTES = 512 * 1024
        private const val WAKE_LOCK_TAG = "AuraPlayer:AuraShareWakeLock"
        private const val WIFI_LOCK_TAG = "AuraPlayer:AuraShareWifiLock"
        private const val WAKE_LOCK_TIMEOUT_MS = 60L * 60L * 1000L

        @Volatile
        private var sharedInstance: WifiTransferServer? = null

        fun getSharedInstance(context: Context): WifiTransferServer {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: WifiTransferServer(context.applicationContext).also {
                    sharedInstance = it
                }
            }
        }

        private val ALLOWED_VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "mov", "avi", "webm", "m4v", "ts", "flv", "3gp", "wmv", "mpg", "mpeg"
        )

        internal fun isAllowedVideoExtension(fileName: String): Boolean {
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
            return ext.isNotEmpty() && ext in ALLOWED_VIDEO_EXTENSIONS
        }

        fun detectLocalWifiIpv4Address(): String? = runCatching {
            val candidates = mutableListOf<Pair<Int, String>>()
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            for (iface in interfaces) {
                val up = runCatching { iface.isUp && !iface.isLoopback }.getOrDefault(false)
                if (!up) continue
                val ifaceName = iface.name?.lowercase(Locale.US).orEmpty()
                val isWifiOrHotspot = ifaceName.startsWith("wlan") ||
                    ifaceName.startsWith("ap") ||
                    ifaceName.startsWith("softap") ||
                    ifaceName.startsWith("swlan") ||
                    ifaceName.startsWith("wifi") ||
                    ifaceName.startsWith("p2p")
                val isTunnelOrCell = ifaceName.startsWith("tun") ||
                    ifaceName.startsWith("rmnet") ||
                    ifaceName.startsWith("ccmni")
                if (isTunnelOrCell) continue

                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val host = addr.hostAddress ?: continue
                        val priority = when {
                            isWifiOrHotspot && addr.isSiteLocalAddress -> 0
                            isWifiOrHotspot -> 1
                            addr.isSiteLocalAddress -> 2
                            else -> 3
                        }
                        candidates.add(priority to host)
                    }
                }
            }
            candidates.minByOrNull { it.first }?.second
        }.getOrNull()

        fun formatTransferSize(bytes: Long): String {
            val safe = bytes.coerceAtLeast(0L)
            return when {
                safe >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", safe / 1_073_741_824.0)
                safe >= 1_048_576L -> String.format(Locale.US, "%.1f MB", safe / 1_048_576.0)
                safe >= 1024L -> String.format(Locale.US, "%d KB", safe / 1024L)
                else -> "$safe B"
            }
        }
    }
}

private data class ValidatedMovieTarget(
    val canonicalFile: File,
    val relativePath: String
)

private data class HttpByteRange(
    val start: Long,
    val end: Long,
    val isPartial: Boolean
)

private fun parseHttpByteRange(rangeHeader: String, fileLength: Long): HttpByteRange? {
    if (fileLength <= 0L) return null
    val trimmed = rangeHeader.trim()
    if (!trimmed.startsWith("bytes=", ignoreCase = true)) return null
    val spec = trimmed.substring(6).substringBefore(',').trim()
    val dashIdx = spec.indexOf('-')
    if (dashIdx < 0) return null

    val startPart = spec.substring(0, dashIdx).trim()
    val endPart = spec.substring(dashIdx + 1).trim()

    return when {
        startPart.isEmpty() && endPart.isNotEmpty() -> {
            // Suffix byte range: bytes=-500
            val suffixLen = endPart.toLongOrNull() ?: return null
            if (suffixLen <= 0L) return null
            val start = (fileLength - suffixLen).coerceAtLeast(0L)
            HttpByteRange(start = start, end = fileLength - 1L, isPartial = true)
        }
        startPart.isNotEmpty() -> {
            val start = startPart.toLongOrNull() ?: return null
            if (start < 0L || start >= fileLength) return null
            val end = if (endPart.isEmpty()) {
                fileLength - 1L
            } else {
                val parsedEnd = endPart.toLongOrNull() ?: return null
                parsedEnd.coerceAtMost(fileLength - 1L)
            }
            if (end < start) return null
            HttpByteRange(start = start, end = end, isPartial = true)
        }
        else -> null
    }
}

private fun sanitizeHeaderFilename(raw: String): String {
    val cleaned = raw.replace(Regex("""[\r\n"\\/\u0000-\u001F\u007F]"""), "_").trim()
    return cleaned.ifBlank { "video.mp4" }
}

/**
 * Produces a strictly printable ASCII filename safe for the legacy `filename="..."` parameter
 * of RFC 6266 `Content-Disposition` (eliminating non-ASCII, quotes, semicolons, and controls).
 */
private fun sanitizeAsciiHeaderFilename(raw: String): String {
    val sb = StringBuilder(raw.length)
    for (ch in raw) {
        val code = ch.code
        val isSafeAscii = code in 0x20..0x7E &&
            ch != '"' &&
            ch != '\\' &&
            ch != '/' &&
            ch != ';'
        sb.append(if (isSafeAscii) ch else '_')
    }
    return sb.toString().trim().ifBlank { "video.mp4" }
}

/**
 * Strict RFC 5987 percent-encoding for `filename*=UTF-8''...` so filenames with spaces, brackets,
 * parentheses, or Unicode characters download cleanly in Google Chrome.
 */
private fun encodeRfc5987Filename(raw: String): String {
    val bytes = raw.toByteArray(Charsets.UTF_8)
    val hex = "0123456789ABCDEF"
    val sb = StringBuilder(bytes.size * 2)
    for (b in bytes) {
        val v = b.toInt() and 0xFF
        val isAttrChar = (v in 'A'.code..'Z'.code) ||
            (v in 'a'.code..'z'.code) ||
            (v in '0'.code..'9'.code) ||
            v == '!'.code || v == '#'.code || v == '$'.code || v == '&'.code ||
            v == '+'.code || v == '-'.code || v == '.'.code || v == '^'.code ||
            v == '_'.code || v == '`'.code || v == '|'.code || v == '~'.code
        if (isAttrChar) {
            sb.append(v.toChar())
        } else {
            sb.append('%')
            sb.append(hex[v ushr 4])
            sb.append(hex[v and 0x0F])
        }
    }
    return sb.toString()
}

private data class BoundaryStreamResult(
    val bytesWritten: Long,
    val isFinalBoundary: Boolean
)

private object NullOutputStream : OutputStream() {
    override fun write(b: Int) = Unit
    override fun write(b: ByteArray, off: Int, len: Int) = Unit
}

/**
 * Single buffered byte window over the raw socket [InputStream] that cleanly handles
 * HTTP header line reading and fixed-chunk streaming boundary detection with zero OOM risk.
 */
private class HttpStreamWindow(
    private val input: InputStream
) {
    private var buf = ByteArray(64 * 1024 + 512)
    private var pos = 0
    private var limit = 0
    private var remainingBodyBytes = Long.MAX_VALUE

    fun setRemainingBodyLimit(limitBytes: Long) {
        val bufferedAlready = (limit - pos).toLong().coerceAtLeast(0L)
        remainingBodyBytes = (limitBytes - bufferedAlready).coerceAtLeast(0L)
    }

    fun hasBodyRemaining(): Boolean = (limit - pos) > 0 || remainingBodyBytes > 0L

    private fun readNextByteRaw(): Int {
        if (pos >= limit) {
            if (remainingBodyBytes <= 0L) return -1
            pos = 0
            limit = 0
            val maxRead = minOf(buf.size.toLong(), remainingBodyBytes).toInt()
            val n = input.read(buf, 0, maxRead)
            if (n <= 0) return -1
            limit = n
            if (remainingBodyBytes != Long.MAX_VALUE) {
                remainingBodyBytes -= n
            }
        }
        return buf[pos++].toInt() and 0xFF
    }

    fun readHeaderLine(maxChars: Int = 8192): String? {
        val sb = StringBuilder()
        var sawAny = false
        while (sb.length < maxChars) {
            val b = readNextByteRaw()
            if (b == -1) {
                return if (sawAny) sb.toString() else null
            }
            sawAny = true
            if (b == '\n'.code) {
                val len = sb.length
                if (len > 0 && sb[len - 1] == '\r') {
                    sb.setLength(len - 1)
                }
                return sb.toString()
            }
            sb.append(b.toChar())
        }
        return sb.toString()
    }

    fun copyAllRemaining(dest: OutputStream): Long {
        var total = 0L
        if (pos < limit) {
            val existing = limit - pos
            dest.write(buf, pos, existing)
            total += existing
            pos = 0
            limit = 0
        }
        val copyBuf = ByteArray(64 * 1024)
        while (remainingBodyBytes > 0L) {
            val toRead = minOf(copyBuf.size.toLong(), remainingBodyBytes).toInt()
            val n = input.read(copyBuf, 0, toRead)
            if (n <= 0) break
            dest.write(copyBuf, 0, n)
            total += n
            if (remainingBodyBytes != Long.MAX_VALUE) {
                remainingBodyBytes -= n
            }
        }
        return total
    }

    fun streamUntilBoundary(
        marker: ByteArray,
        dest: OutputStream,
        onProgress: (Long) -> Unit = {}
    ): BoundaryStreamResult {
        val markerLen = marker.size
        val minCapacity = max(64 * 1024 + markerLen + 64, markerLen * 4)
        if (buf.size < minCapacity) {
            val expanded = ByteArray(minCapacity)
            val available = limit - pos
            if (available > 0) {
                System.arraycopy(buf, pos, expanded, 0, available)
            }
            pos = 0
            limit = available
            buf = expanded
        }

        var totalWritten = 0L
        var lastReportedBytes = 0L
        val tailKeep = markerLen - 1

        while (true) {
            if (pos > 0) {
                val available = limit - pos
                if (available > 0) {
                    System.arraycopy(buf, pos, buf, 0, available)
                }
                pos = 0
                limit = available
            }

            if (limit < markerLen && remainingBodyBytes > 0L) {
                val freeSpace = buf.size - limit
                val toRead = minOf(freeSpace.toLong(), remainingBodyBytes).toInt()
                if (toRead > 0) {
                    val n = input.read(buf, limit, toRead)
                    if (n > 0) {
                        limit += n
                        if (remainingBodyBytes != Long.MAX_VALUE) {
                            remainingBodyBytes -= n
                        }
                    }
                }
            }

            val matchIdx = indexOfBytes(buf, limit, marker)
            if (matchIdx >= 0) {
                if (matchIdx > 0) {
                    dest.write(buf, 0, matchIdx)
                    totalWritten += matchIdx
                    onProgress(totalWritten)
                }
                pos = matchIdx + markerLen
                val c1 = readNextByteRaw()
                val c2 = readNextByteRaw()
                val isFinal = (c1 == '-'.code && c2 == '-'.code)
                if (isFinal) {
                    while (remainingBodyBytes > 0L) {
                        if (readNextByteRaw() == -1) break
                    }
                }
                return BoundaryStreamResult(bytesWritten = totalWritten, isFinalBoundary = isFinal)
            }

            val safeFlushLen = (limit - tailKeep).coerceAtLeast(0)
            if (safeFlushLen > 0) {
                dest.write(buf, 0, safeFlushLen)
                totalWritten += safeFlushLen
                pos = safeFlushLen
                if (totalWritten - lastReportedBytes >= 262_144L) {
                    lastReportedBytes = totalWritten
                    onProgress(totalWritten)
                }
            }

            if (remainingBodyBytes <= 0L) {
                val remaining = limit - pos
                if (remaining > 0) {
                    dest.write(buf, pos, remaining)
                    totalWritten += remaining
                    pos = limit
                }
                return BoundaryStreamResult(bytesWritten = totalWritten, isFinalBoundary = true)
            }

            val available = limit - pos
            if (pos > 0 && available > 0) {
                System.arraycopy(buf, pos, buf, 0, available)
                pos = 0
                limit = available
            } else if (pos == limit) {
                pos = 0
                limit = 0
            }

            val toRead = minOf((buf.size - limit).toLong(), remainingBodyBytes).toInt()
            val n = if (toRead > 0) input.read(buf, limit, toRead) else -1
            if (n <= 0) {
                throw IOException("Client disconnected mid-upload")
            }
            limit += n
            if (remainingBodyBytes != Long.MAX_VALUE) {
                remainingBodyBytes -= n
            }
        }
    }
}

private fun indexOfBytes(haystack: ByteArray, length: Int, needle: ByteArray): Int {
    if (needle.isEmpty() || length < needle.size) return -1
    val first = needle[0]
    val maxStart = length - needle.size
    var i = 0
    while (i <= maxStart) {
        if (haystack[i] == first) {
            var matched = true
            var j = 1
            while (j < needle.size) {
                if (haystack[i + j] != needle[j]) {
                    matched = false
                    break
                }
                j++
            }
            if (matched) return i
        }
        i++
    }
    return -1
}

private fun extractMultipartBoundary(contentType: String): String? {
    val match = Regex("""boundary=(?:"([^"]+)"|([^;\s]+))""", RegexOption.IGNORE_CASE)
        .find(contentType) ?: return null
    return (match.groupValues[1].ifEmpty { match.groupValues[2] }).takeIf { it.isNotBlank() }
}

private fun extractDispositionFilename(disposition: String): String? {
    val utf8Match = Regex("""filename\*=UTF-8''([^;\r\n]+)""", RegexOption.IGNORE_CASE)
        .find(disposition)
    if (utf8Match != null) {
        val decoded = runCatching { URLDecoder.decode(utf8Match.groupValues[1].trim(), "UTF-8") }
            .getOrNull()
        if (!decoded.isNullOrBlank()) return decoded
    }
    val plainMatch = Regex("""filename="([^"]+)"""", RegexOption.IGNORE_CASE)
        .find(disposition)
    if (plainMatch != null && plainMatch.groupValues[1].isNotBlank()) {
        return plainMatch.groupValues[1]
    }
    return null
}

private fun extractQueryParam(rawPath: String, key: String): String? {
    val query = rawPath.substringAfter('?', "")
    if (query.isBlank()) return null
    for (pair in query.split('&')) {
        val k = pair.substringBefore('=')
        if (k == key) {
            val v = pair.substringAfter('=', "")
            return runCatching { URLDecoder.decode(v, "UTF-8") }.getOrNull()?.takeIf { it.isNotBlank() }
        }
    }
    return null
}

private fun sanitizeFileName(raw: String): String {
    val stripped = raw.substringAfterLast('/').substringAfterLast('\\').trim()
    val safe = stripped.replace(Regex("""[<>:"/\\|?*\u0000-\u001F]"""), "_").trim('.')
    if (safe.isBlank()) return "Aura_Transfer_${System.currentTimeMillis()}.mp4"
    return if ('.' in safe) safe else "$safe.mp4"
}

private fun resolveVideoMimeType(fileName: String, hint: String): String {
    val lower = fileName.lowercase(Locale.US)
    return when {
        lower.endsWith(".mp4") || lower.endsWith(".m4v") -> "video/mp4"
        lower.endsWith(".mkv") -> "video/x-matroska"
        lower.endsWith(".mov") -> "video/quicktime"
        lower.endsWith(".webm") -> "video/webm"
        lower.endsWith(".avi") -> "video/x-msvideo"
        lower.endsWith(".ts") -> "video/mp2t"
        lower.endsWith(".flv") -> "video/x-flv"
        lower.endsWith(".3gp") -> "video/3gpp"
        lower.endsWith(".wmv") -> "video/x-ms-wmv"
        hint.startsWith("video/", ignoreCase = true) -> hint
        else -> "video/mp4"
    }
}
