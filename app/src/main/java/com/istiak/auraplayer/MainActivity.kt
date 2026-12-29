package com.istiak.auraplayer

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Patterns
import android.util.Rational
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.rememberGraphicsLayer
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import com.istiak.auraplayer.ui.components.FrostedBackdropState
import com.istiak.auraplayer.ui.components.LocalToggleMotionStyle
import com.istiak.auraplayer.ui.components.LocalFrostedBackdropState
import com.istiak.auraplayer.ui.components.isAndroidTvMode
import com.istiak.auraplayer.ui.theme.AuraPlayerTheme
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

enum class ActiveOverlayScreen {
    NONE,
    VAULT,
    SETTINGS,
    APPEARANCE_SETTINGS,
    LIQUID_GLASS_SETTINGS,
    FOLDER_SETTINGS,
    STORAGE_ANALYTICS,
    PLAYER_SETTINGS,
    GESTURE_SETTINGS,
    PRIVATE_FOLDER_SETTINGS,
    ABOUT,
    CHANGELOG,
    CODEC_DIAGNOSTICS,
    MEDIA_INFO,
    MOVIE_DETAIL
}

enum class FolderPickerMode {
    MOVE,
    COPY
}

private data class FileTransferProgressState(
    val isMove: Boolean,
    val destinationFolderName: String,
    val completedCount: Int,
    val totalCount: Int,
    val currentFileName: String,
    val progressFraction: Float
)

data class IncomingVideoRequest(
    val uris: List<Uri>,
    val explicitTitle: String? = null,
    val explicitMimeType: String? = null,
    val requestId: Long = System.nanoTime()
)

private val PLAYABLE_EXTERNAL_SCHEMES = setOf("content", "file", "http", "https", "rtsp", "rtmp", "udp")
private val NETWORK_STREAM_SCHEMES = setOf("http", "https", "rtsp", "rtmp", "udp")
private val HTTP_VIDEO_URL_REGEX = Regex("""(?:https?|rtsp|rtmp|udp)://[^\s<>"']+""", RegexOption.IGNORE_CASE)

private fun isSupportedPlayableUri(uri: Uri?): Boolean {
    if (uri == null) return false
    val scheme = uri.scheme?.lowercase() ?: return false
    return scheme in PLAYABLE_EXTERNAL_SCHEMES
}

internal fun isValidNetworkStreamUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
    val schemeEnd = trimmed.indexOf("://")
    if (schemeEnd <= 0) return false
    val scheme = trimmed.substring(0, schemeEnd).lowercase(Locale.US)
    if (scheme !in NETWORK_STREAM_SCHEMES) return false
    val remainder = trimmed.substring(schemeEnd + 3)
    if (remainder.isBlank()) return false
    return runCatching { Uri.parse(trimmed) }.getOrNull()?.scheme?.lowercase(Locale.US) == scheme
}

internal fun extractSharedHttpVideoUri(rawText: String?): Uri? {
    val trimmed = rawText?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val candidate = HTTP_VIDEO_URL_REGEX.find(trimmed)?.value?.trimEnd('.', ',', ';', ')', ']')
        ?: trimmed.takeIf {
            (it.startsWith("http://", ignoreCase = true) ||
                it.startsWith("https://", ignoreCase = true) ||
                it.startsWith("rtsp://", ignoreCase = true) ||
                it.startsWith("rtmp://", ignoreCase = true)) &&
                Patterns.WEB_URL.matcher(it).matches()
        }
        ?: return null
    return runCatching {
        val parsed = Uri.parse(candidate)
        val scheme = parsed.scheme?.lowercase()
        if (scheme in NETWORK_STREAM_SCHEMES) parsed else null
    }.getOrNull()
}

internal fun extractIncomingVideoTitle(intent: Intent?): String? {
    if (intent == null) return null
    val candidates = listOf(
        runCatching { intent.getStringExtra(Intent.EXTRA_TITLE) }.getOrNull(),
        runCatching { intent.getStringExtra("title") }.getOrNull(),
        runCatching { intent.getStringExtra("name") }.getOrNull(),
        runCatching { intent.getStringExtra(Intent.EXTRA_SUBJECT) }.getOrNull()
    )
    return candidates
        .firstOrNull { !it.isNullOrBlank() }
        ?.trim()
        ?.take(200)
}

internal fun extractIncomingVideoUris(intent: Intent?): List<Uri> {
    if (intent == null) return emptyList()
    val collected = LinkedHashSet<Uri>()

    fun addIfPlayable(uri: Uri?) {
        if (isSupportedPlayableUri(uri) && uri != null) {
            collected.add(uri)
        }
    }

    fun collectClipDataUris() {
        val clip = runCatching { intent.clipData }.getOrNull() ?: return
        for (i in 0 until clip.itemCount) {
            val item = runCatching { clip.getItemAt(i) }.getOrNull() ?: continue
            val itemUri = runCatching { item.uri }.getOrNull()
            if (isSupportedPlayableUri(itemUri)) {
                addIfPlayable(itemUri)
            } else {
                extractSharedHttpVideoUri(runCatching { item.text?.toString() }.getOrNull())
                    ?.let { addIfPlayable(it) }
            }
        }
    }

    when (intent.action) {
        Intent.ACTION_VIEW -> {
            addIfPlayable(intent.data)
            if (collected.isEmpty()) {
                addIfPlayable(
                    runCatching {
                        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    }.getOrNull()
                )
            }
            if (collected.isEmpty()) {
                collectClipDataUris()
            }
            if (collected.isEmpty()) {
                extractSharedHttpVideoUri(
                    runCatching { intent.getStringExtra(Intent.EXTRA_TEXT) }.getOrNull()
                )?.let { addIfPlayable(it) }
            }
        }
        Intent.ACTION_SEND -> {
            addIfPlayable(
                runCatching {
                    IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                }.getOrNull()
            )
            if (collected.isEmpty()) {
                addIfPlayable(intent.data)
            }
            if (collected.isEmpty()) {
                collectClipDataUris()
            }
            if (collected.isEmpty()) {
                extractSharedHttpVideoUri(
                    runCatching { intent.getStringExtra(Intent.EXTRA_TEXT) }.getOrNull()
                )?.let { addIfPlayable(it) }
            }
        }
        Intent.ACTION_SEND_MULTIPLE -> {
            runCatching {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            }.getOrNull()
                ?.filterNotNull()
                ?.forEach { addIfPlayable(it) }
            if (collected.isEmpty()) {
                collectClipDataUris()
            }
        }
        else -> {
            // Fallback for external launchers supplying a direct playable URI without a standard action
            addIfPlayable(intent.data)
        }
    }
    return collected.toList()
}

/**
 * MainActivity extends FragmentActivity to support androidx.biometric.BiometricPrompt
 * alongside Jetpack Compose, DataStore Settings, hierarchical MediaStore Tree View, and Media3 ExoPlayer.
 */
class MainActivity : FragmentActivity() {

    private var isActivelyPlayingVideo: Boolean = false
    private var lastResolvedRootBgColor: Int? = null

    fun updateResolvedRootBackgroundColor(argb: Int) {
        lastResolvedRootBgColor = argb
    }
    private var pipAspectRatio: Rational = Rational(16, 9)
    private val isInPipModeState = mutableStateOf(false)
    private val showUpdateSheetRequestState = mutableStateOf(false)
    private val showAuraShareRequestState = mutableStateOf(false)
    private val incomingVideoRequestState = mutableStateOf<IncomingVideoRequest?>(null)
    private var playerVolumeKeyHandler: ((KeyEvent) -> Boolean)? = null
    private var playerRemoteKeyHandler: ((KeyEvent) -> Boolean)? = null

    fun setPlayerVolumeKeyHandler(handler: ((KeyEvent) -> Boolean)?) {
        playerVolumeKeyHandler = handler
    }

    fun setPlayerRemoteKeyHandler(handler: ((KeyEvent) -> Boolean)?) {
        playerRemoteKeyHandler = handler
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyCode = event.keyCode
        if ((keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            playerVolumeKeyHandler?.invoke(event) == true
        ) {
            return true
        }
        val isPlayerRemoteKey = keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER ||
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
            keyCode == KeyEvent.KEYCODE_DPAD_UP ||
            keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
            keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
            keyCode == KeyEvent.KEYCODE_MEDIA_PLAY ||
            keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE ||
            keyCode == KeyEvent.KEYCODE_MEDIA_REWIND ||
            keyCode == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD
        if (isPlayerRemoteKey && playerRemoteKeyHandler?.invoke(event) == true) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if ((keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            event != null &&
            playerVolumeKeyHandler?.invoke(event) == true
        ) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if ((keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            event != null &&
            playerVolumeKeyHandler?.invoke(event) == true
        ) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun processIncomingIntent(incomingIntent: Intent?) {
        if (incomingIntent == null) return

        val openUpdate = incomingIntent.getBooleanExtra(EXTRA_SHOW_UPDATE_DIALOG, false) ||
            incomingIntent.getBooleanExtra(EXTRA_SHOW_UPDATE_SHEET, false)
        if (openUpdate) {
            showUpdateSheetRequestState.value = true
            incomingIntent.removeExtra(EXTRA_SHOW_UPDATE_DIALOG)
            incomingIntent.removeExtra(EXTRA_SHOW_UPDATE_SHEET)
        }

        if (incomingIntent.getBooleanExtra(AuraShareService.EXTRA_OPEN_AURA_SHARE, false)) {
            showAuraShareRequestState.value = true
            incomingIntent.removeExtra(AuraShareService.EXTRA_OPEN_AURA_SHARE)
        }

        val sharedUris = extractIncomingVideoUris(incomingIntent)
        if (sharedUris.isNotEmpty()) {
            val hasReadGrant = (incomingIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0
            sharedUris.forEach { uri ->
                if (uri.scheme.equals("content", ignoreCase = true) && hasReadGrant) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                }
            }
            incomingVideoRequestState.value = IncomingVideoRequest(
                uris = sharedUris,
                explicitTitle = extractIncomingVideoTitle(incomingIntent),
                explicitMimeType = incomingIntent.type?.takeIf { it.isNotBlank() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        val currentlyInPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode
        isInPipModeState.value = currentlyInPip
        if (currentlyInPip) {
            window.decorView.setBackgroundColor(android.graphics.Color.BLACK)
        } else {
            val fallbackBg = lastResolvedRootBgColor ?: run {
                val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
                if (isNight) android.graphics.Color.parseColor("#0A1124")
                else android.graphics.Color.parseColor("#F2F6FD")
            }
            window.decorView.setBackgroundColor(fallbackBg)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isActivelyPlayingVideo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            window.decorView.setBackgroundColor(android.graphics.Color.BLACK)
            isInPipModeState.value = true
            val entered = runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(pipAspectRatio)
                    .build()
                enterPictureInPictureMode(params)
            }.getOrDefault(false)
            if (!entered) {
                isInPipModeState.value = isInPictureInPictureMode
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processIncomingIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_AuraPlayer_Starting)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }
        enableEdgeToEdge()
        addOnPictureInPictureModeChangedListener { info ->
            isInPipModeState.value = info.isInPictureInPictureMode
            if (info.isInPictureInPictureMode) {
                window.decorView.setBackgroundColor(android.graphics.Color.BLACK)
            }
        }
        lifecycleScope.launch(Dispatchers.IO) {
            UpdateCheckWorker.schedulePeriodicCheck(applicationContext)
        }
        processIncomingIntent(intent)

        setContent {
            val settingsStore = remember { SettingsDataStore(applicationContext) }
            val liquidGlassPrefs = remember { LiquidGlassPreferences(applicationContext) }
            val settings by settingsStore.settingsFlow.collectAsState(initial = AppSettingsState())
            val persistedGlassConfig by liquidGlassPrefs.configFlow.collectAsState(initial = LiquidGlassConfig.Default)
            var optimisticGlassConfig by remember { mutableStateOf<LiquidGlassConfig?>(null) }
            LaunchedEffect(persistedGlassConfig) {
                optimisticGlassConfig = null
            }
            val liveGlassConfig = optimisticGlassConfig ?: persistedGlassConfig
            val openUpdateSheetFromNotification by showUpdateSheetRequestState
            val openAuraShareFromNotification by showAuraShareRequestState
            val incomingVideoRequest by incomingVideoRequestState
            val isInPipMode by isInPipModeState

            val useDarkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val contentGraphicsLayer = rememberGraphicsLayer()
            val backgroundGraphicsLayer = rememberGraphicsLayer()
            val frostedBackdropState = remember(contentGraphicsLayer, backgroundGraphicsLayer) {
                FrostedBackdropState(
                    contentGraphicsLayer = contentGraphicsLayer,
                    backgroundGraphicsLayer = backgroundGraphicsLayer
                )
            }

            CompositionLocalProvider(
                LocalFrostedBackdropState provides frostedBackdropState,
                LocalLiquidGlassConfig provides liveGlassConfig,
                LocalToggleMotionStyle provides settings.toggleMotionStyle
            ) {
                AuraPlayerTheme(
                    darkTheme = useDarkTheme,
                    themePalette = settings.appThemePalette
                ) {
                    AuraPlayerApp(
                        activity = this,
                        settings = settings,
                        settingsStore = settingsStore,
                        liquidGlassPrefs = liquidGlassPrefs,
                        liquidGlassConfig = liveGlassConfig,
                        onOptimisticGlassConfig = { optimisticGlassConfig = it },
                        incomingVideoRequest = incomingVideoRequest,
                        onConsumeIncomingVideoRequest = {
                            incomingVideoRequestState.value = null
                        },
                        openUpdateSheetFromNotification = openUpdateSheetFromNotification,
                        onConsumeUpdateSheetNotificationIntent = {
                            showUpdateSheetRequestState.value = false
                        },
                        openAuraShareFromNotification = openAuraShareFromNotification,
                        onConsumeAuraShareNotificationIntent = {
                            showAuraShareRequestState.value = false
                        },
                        isInPictureInPictureMode = isInPipMode,
                        onUpdatePipState = { activeForPip, ratio ->
                            isActivelyPlayingVideo = activeForPip
                            pipAspectRatio = ratio
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AuraPlayerApp(
    activity: FragmentActivity,
    settings: AppSettingsState,
    settingsStore: SettingsDataStore,
    liquidGlassPrefs: LiquidGlassPreferences = remember(activity) { LiquidGlassPreferences(activity.applicationContext) },
    liquidGlassConfig: LiquidGlassConfig = LocalLiquidGlassConfig.current,
    onOptimisticGlassConfig: (LiquidGlassConfig) -> Unit = {},
    initialExternalVideoUri: Uri? = null,
    incomingVideoRequest: IncomingVideoRequest? = null,
    onConsumeIncomingVideoRequest: () -> Unit = {},
    openUpdateSheetFromNotification: Boolean = false,
    onConsumeUpdateSheetNotificationIntent: () -> Unit = {},
    openAuraShareFromNotification: Boolean = false,
    onConsumeAuraShareNotificationIntent: () -> Unit = {},
    isInPictureInPictureMode: Boolean = false,
    onUpdatePipState: (Boolean, Rational) -> Unit = { _, _ -> }
) {
    val palette = LocalExtendedPalette.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val videoRepository = remember(activity) { VideoRepository(activity.applicationContext) }
    val vaultManager = remember(activity) { PrivateVaultManager(activity.applicationContext) }
    val playlistRepository = remember(activity) { PlaylistRepository(activity.applicationContext) }
    val playbackProgressStore = remember(activity) { PlaybackProgressStore(activity.applicationContext) }
    val playbackMemoryRepository = remember(activity) { PlaybackMemoryRepository(activity.applicationContext) }
    val streamHistoryRepository = remember(activity) { StreamHistoryRepository(activity.applicationContext) }
    val appUpdateManager = remember(activity) { AppUpdateManager(activity.applicationContext) }
    val whatsNewRepository = remember(activity) { WhatsNewRepository(activity.applicationContext) }
    val playlists by playlistRepository.playlistsFlow.collectAsState(initial = emptyList())
    val playbackProgress by playbackProgressStore.progressFlow.collectAsState()
    var startupUpdateRelease by remember { mutableStateOf<ReleaseUpdateInfo?>(null) }
    var showUpdateBottomSheet by rememberSaveable { mutableStateOf(false) }
    var hasCompletedStartupUpdateCheck by rememberSaveable { mutableStateOf(false) }
    var showWhatsNewDialog by rememberSaveable { mutableStateOf(false) }
    var hasCheckedStartupWhatsNew by rememberSaveable { mutableStateOf(false) }

    val requiredPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    fun isAllFilesAccessGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun checkEffectiveMediaPermission(): Boolean {
        val standardGranted = ContextCompat.checkSelfPermission(
            activity,
            requiredPermission
        ) == PackageManager.PERMISSION_GRANTED
        val allFilesGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            isAllFilesAccessGranted()
        } else {
            false
        }
        return standardGranted || allFilesGranted
    }

    var hasMediaPermission by remember {
        mutableStateOf(checkEffectiveMediaPermission())
    }
    var hasAllFilesAccess by remember {
        mutableStateOf(isAllFilesAccessGranted())
    }
    var showAllFilesAccessDialog by rememberSaveable { mutableStateOf(false) }
    var hasPromptedAllFilesOnce by rememberSaveable { mutableStateOf(false) }
    var pendingStartupAllFilesReturn by rememberSaveable { mutableStateOf(false) }

    var showSplash by rememberSaveable {
        mutableStateOf(initialExternalVideoUri == null && incomingVideoRequest == null)
    }
    var selectedTab by rememberSaveable { mutableStateOf(MainNavTab.HOME) }
    var currentTreePath by rememberSaveable { mutableStateOf("") }
    var selectedFlatFolderPath by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedQuickFilter by rememberSaveable { mutableStateOf(LibraryQuickFilter.ALL) }
    var showSortOptionsSheet by rememberSaveable { mutableStateOf(false) }
    var showNetworkStreamDialog by rememberSaveable { mutableStateOf(false) }
    var showWifiTransferSheet by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(openAuraShareFromNotification) {
        if (openAuraShareFromNotification) {
            showWifiTransferSheet = true
            onConsumeAuraShareNotificationIntent()
        }
    }
    var overlayScreen by rememberSaveable { mutableStateOf(ActiveOverlayScreen.NONE) }
    var settingsReturnScreen by rememberSaveable { mutableStateOf(ActiveOverlayScreen.NONE) }
    var privateFolderReturnScreen by rememberSaveable { mutableStateOf(ActiveOverlayScreen.SETTINGS) }
    var liquidGlassReturnScreen by rememberSaveable { mutableStateOf(ActiveOverlayScreen.SETTINGS) }
    var mediaInfoTargetVideo by remember { mutableStateOf<VideoItem?>(null) }
    var mediaInfoReturnScreen by rememberSaveable { mutableStateOf(ActiveOverlayScreen.NONE) }
    var movieDetailTargetVideo by remember { mutableStateOf<VideoItem?>(null) }
    var movieDetailPlaylist by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var movieDetailReturnScreen by rememberSaveable { mutableStateOf(ActiveOverlayScreen.NONE) }
    var folderReturnOverlayScreen by rememberSaveable { mutableStateOf(ActiveOverlayScreen.NONE) }
    var libraryReturnOverlayScreen by rememberSaveable { mutableStateOf(ActiveOverlayScreen.NONE) }
    var openedAnalyticsTreePath by rememberSaveable { mutableStateOf<String?>(null) }
    var vaultReturnScreen by rememberSaveable { mutableStateOf(ActiveOverlayScreen.NONE) }
    var pendingAnalyticsReturnCleanup by remember { mutableStateOf(false) }

    var allVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var vaultVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var mountedStorageVolumes by remember { mutableStateOf(discoverMountedStorageVolumes(activity)) }
    var selectedStorageVolumeId by rememberSaveable { mutableStateOf(PRIMARY_STORAGE_VOLUME_ID) }
    var isScanning by remember { mutableStateOf(true) }
    var hasLoadedOnce by rememberSaveable { mutableStateOf(false) }
    var hasAutoSeededOnce by rememberSaveable { mutableStateOf(false) }
    var pendingRenameRequest by remember { mutableStateOf<Pair<VideoItem, String>?>(null) }
    var pendingVaultMoveVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var vaultToastEvent by remember { mutableStateOf<VaultToastEvent?>(null) }

    // Multi-Select & File Action Dialog State
    var selectedVideoIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var folderPickerMode by remember { mutableStateOf<FolderPickerMode?>(null) }
    var fileTransferProgress by remember { mutableStateOf<FileTransferProgressState?>(null) }
    var showFileTransferProgressUi by remember { mutableStateOf(false) }
    var extraCreatedFolders by remember { mutableStateOf<Set<String>>(emptySet()) }
    var multiRenameTargetVideo by remember { mutableStateOf<VideoItem?>(null) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    var pendingDeleteVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var pendingVaultConfirmationVideos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }

    // Vault security state
    var isVaultUnlocked by rememberSaveable { mutableStateOf(false) }
    var showFallbackPinSheet by rememberSaveable { mutableStateOf(false) }
    var isBiometricPromptShowing by remember { mutableStateOf(false) }
    var vaultAuthError by remember { mutableStateOf<String?>(null) }

    val currentSettings by rememberUpdatedState(settings)

    // Currently playing video & playlist
    var pendingExternalVideoRequest by remember {
        mutableStateOf(
            incomingVideoRequest ?: initialExternalVideoUri?.let { IncomingVideoRequest(listOf(it)) }
        )
    }
    var activePlayingVideo by remember { mutableStateOf<VideoItem?>(null) }
    var activePlaylist by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var forceResumeOnPlayerStart by remember { mutableStateOf(false) }
    var pendingPlaybackTrackParams by remember { mutableStateOf(MovieDetailPlaybackParams()) }

    // Capture incoming Share / View intents delivered both on cold launch and via onNewIntent
    LaunchedEffect(incomingVideoRequest) {
        val request = incomingVideoRequest ?: return@LaunchedEffect
        if (request.uris.isNotEmpty()) {
            showSplash = false
            overlayScreen = ActiveOverlayScreen.NONE
            pendingExternalVideoRequest = request
        }
        onConsumeIncomingVideoRequest()
    }

    // Enforce FLAG_SECURE while viewing the Private Vault, Private Folder Settings, or playing a vault video
    val isPrivateVaultSurfaceActive = overlayScreen == ActiveOverlayScreen.VAULT ||
        overlayScreen == ActiveOverlayScreen.PRIVATE_FOLDER_SETTINGS ||
        activePlayingVideo?.isVaultItem == true
    DisposableEffect(activity, isPrivateVaultSurfaceActive) {
        if (isPrivateVaultSurfaceActive) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    fun isSettingsOverlay(screen: ActiveOverlayScreen): Boolean {
        return screen == ActiveOverlayScreen.SETTINGS ||
            screen == ActiveOverlayScreen.PRIVATE_FOLDER_SETTINGS ||
            screen == ActiveOverlayScreen.APPEARANCE_SETTINGS ||
            screen == ActiveOverlayScreen.LIQUID_GLASS_SETTINGS ||
            screen == ActiveOverlayScreen.FOLDER_SETTINGS ||
            screen == ActiveOverlayScreen.STORAGE_ANALYTICS ||
            screen == ActiveOverlayScreen.PLAYER_SETTINGS ||
            screen == ActiveOverlayScreen.GESTURE_SETTINGS ||
            screen == ActiveOverlayScreen.CODEC_DIAGNOSTICS ||
            screen == ActiveOverlayScreen.ABOUT ||
            screen == ActiveOverlayScreen.CHANGELOG
    }

    // Automatically migrate any legacy plaintext Vault PIN and sync encrypted PBKDF2 record with DataStore
    LaunchedEffect(settings.encryptedVaultPinRecord) {
        withContext(Dispatchers.IO) {
            BiometricAuth.syncEncryptedPinRecordFromDataStore(
                activity.applicationContext,
                settings.encryptedVaultPinRecord
            )
            val hardenedRecord = BiometricAuth.migrateLegacyPinIfNeeded(activity.applicationContext)
            if (!hardenedRecord.isNullOrBlank() && hardenedRecord != settings.encryptedVaultPinRecord) {
                settingsStore.saveEncryptedVaultPinRecord(hardenedRecord)
            }
        }
    }

    LaunchedEffect(pendingExternalVideoRequest) {
        val request = pendingExternalVideoRequest ?: return@LaunchedEffect
        val uris = request.uris
        if (uris.isEmpty()) {
            pendingExternalVideoRequest = null
            return@LaunchedEffect
        }

        val nowSec = System.currentTimeMillis() / 1000L
        val stubs = withContext(Dispatchers.IO) {
            uris.mapIndexed { index, extUri ->
                val scheme = extUri.scheme?.lowercase()
                val isNetworkUri = scheme in NETWORK_STREAM_SCHEMES
                val decodedSegment = runCatching {
                    Uri.decode(extUri.lastPathSegment ?: "")
                }.getOrDefault(extUri.lastPathSegment ?: "")
                    .substringAfterLast('/')
                    .substringBefore('?')
                    .trim()

                var displayName = decodedSegment.takeIf { it.isNotBlank() }
                    ?: if (isNetworkUri) "Video Stream" else "Shared Video ${index + 1}.mp4"
                var fileSize = 0L

                if (scheme == "content") {
                    runCatching {
                        activity.contentResolver.query(
                            extUri,
                            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (nameIdx >= 0) {
                                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let {
                                        displayName = it
                                    }
                                }
                                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                    fileSize = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                                }
                            }
                        }
                    }
                }

                // Prefer explicit title extra (Intent.EXTRA_TITLE / "title") when provided by sender app
                val explicitTitle = request.explicitTitle?.takeIf { it.isNotBlank() && (index == 0 || uris.size == 1) }
                if (explicitTitle != null) {
                    displayName = explicitTitle
                }

                val inferredMimeFromPath = when {
                    decodedSegment.endsWith(".m3u8", ignoreCase = true) -> "application/x-mpegURL"
                    decodedSegment.endsWith(".mpd", ignoreCase = true) -> "application/dash+xml"
                    decodedSegment.endsWith(".mp4", ignoreCase = true) -> "video/mp4"
                    decodedSegment.endsWith(".mkv", ignoreCase = true) -> "video/x-matroska"
                    decodedSegment.endsWith(".webm", ignoreCase = true) -> "video/webm"
                    decodedSegment.endsWith(".ts", ignoreCase = true) -> "video/mp2t"
                    else -> null
                }
                val mimeType = runCatching {
                    activity.contentResolver.getType(extUri)
                }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: request.explicitMimeType?.takeIf { it.isNotBlank() && !it.equals("text/plain", ignoreCase = true) }
                    ?: inferredMimeFromPath
                    ?: "video/*"
                val cleanTitle = if (explicitTitle != null) {
                    explicitTitle
                } else {
                    displayName.substringBeforeLast('.').ifBlank { displayName }
                }

                VideoItem(
                    id = -1000L - (request.requestId and 0xFFFFL) - index.toLong(),
                    uri = extUri,
                    title = cleanTitle,
                    displayName = displayName,
                    durationMs = 0L,
                    sizeBytes = fileSize,
                    width = 0,
                    height = 0,
                    folderName = if (isNetworkUri) "Stream" else "Shared",
                    dateAddedSec = nowSec,
                    mimeType = mimeType
                )
            }
        }

        val firstStub = stubs.first()
        val isNetworkStream = firstStub.uri.scheme?.lowercase() in NETWORK_STREAM_SCHEMES
        val resolvedFirst = if (isNetworkStream) {
            firstStub
        } else {
            runCatching { videoRepository.resolveDimensionsBeforePlayback(firstStub) }
                .getOrDefault(firstStub)
        }
        val playlist = listOf(resolvedFirst) + stubs.drop(1)

        forceResumeOnPlayerStart = false
        activePlaylist = playlist
        activePlayingVideo = resolvedFirst
        val externalTargetOrientation = resolveTargetActivityOrientation(
            mode = settings.videoOrientationMode,
            width = resolvedFirst.width,
            height = resolvedFirst.height,
            rotationDegrees = resolvedFirst.rotationDegrees
        )
        if (activity.requestedOrientation != externalTargetOrientation) {
            activity.requestedOrientation = externalTargetOrientation
        }
        pendingExternalVideoRequest = null
    }

    fun launchPlayer(
        video: VideoItem,
        playlist: List<VideoItem>,
        forceResumeOnStart: Boolean = false,
        trackParams: MovieDetailPlaybackParams = MovieDetailPlaybackParams(),
        launchSource: String = "direct_launchPlayer"
    ) {
        val latestSettings = currentSettings
        val inMoviesFolder = MovieDetectionEngine.isInsidePriorityMovieFolder(video)
        if (inMoviesFolder) {
            val isIgnored = video.id in latestSettings.ignoredMetadataVideoIds &&
                video.id !in latestSettings.manualMovieVideoIds
            val callerTrace = Throwable().stackTrace
                .drop(1)
                .filter { it.className.startsWith("com.istiak.auraplayer") }
                .take(8)
                .joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
            android.util.Log.i(
                "AuraMovieRoute",
                "videoId=${video.id} title=${video.displayName.ifBlank { video.title }} source=$launchSource durationMs=${video.durationMs} folder=${video.folderName} rel=${video.relativePath} inMovies=true hardExcluded=false ignored=$isIgnored excluded=false mode=${latestSettings.movieMetadataMode.name} target=VideoPlayerScreen caller=[$callerTrace]"
            )
        }
        // Set activePlayingVideo FIRST so the dark player surface mounts immediately on frame 1,
        // and synchronously request the target orientation so landscape videos open straight into
        // landscape without rendering a portrait player frame first.
        forceResumeOnPlayerStart = forceResumeOnStart
        pendingPlaybackTrackParams = trackParams
        activePlaylist = playlist
        activePlayingVideo = video

        val targetOrientation = resolveTargetActivityOrientation(
            mode = settings.videoOrientationMode,
            width = video.width,
            height = video.height,
            rotationDegrees = video.rotationDegrees
        )
        if (activity.requestedOrientation != targetOrientation) {
            activity.requestedOrientation = targetOrientation
        }

        val isNetworkStream = video.uri.scheme?.lowercase() in NETWORK_STREAM_SCHEMES
        val needsResolution = !isNetworkStream && (
            video.width <= 0 || video.height <= 0 ||
                Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                video.isVaultItem
            )
        if (needsResolution) {
            coroutineScope.launch(Dispatchers.IO) {
                val resolved = runCatching {
                    videoRepository.resolveDimensionsBeforePlayback(video)
                }.getOrDefault(video)
                val updatedPlaylist = playlist.map { item ->
                    if (item.id == resolved.id && item.uri == resolved.uri) resolved else item
                }
                withContext(Dispatchers.Main.immediate) {
                    if (activePlayingVideo?.id == video.id && activePlayingVideo?.uri == video.uri) {
                        activePlaylist = updatedPlaylist
                        if ((video.width <= 0 || video.height <= 0) &&
                            resolved.width > 0 && resolved.height > 0
                        ) {
                            val resolvedOrientation = resolveTargetActivityOrientation(
                                mode = settings.videoOrientationMode,
                                width = resolved.width,
                                height = resolved.height,
                                rotationDegrees = resolved.rotationDegrees
                            )
                            if (activity.requestedOrientation != resolvedOrientation) {
                                activity.requestedOrientation = resolvedOrientation
                            }
                        }
                    }
                }
            }
        }
    }

    fun openVideoOrMovieDetail(
        video: VideoItem,
        playlist: List<VideoItem>,
        returnScreen: ActiveOverlayScreen = ActiveOverlayScreen.NONE,
        forceResumeIfPlayer: Boolean = false,
        source: String = "folder_tap"
    ) {
        val latestSettings = currentSettings
        val detection = runCatching { MovieDetectionEngine.evaluate(video, latestSettings) }.getOrNull()
        val isHardExcluded = MovieDetectionEngine.isHardExcludedCapture(video)
        val isInPriorityMovieFolder = MovieDetectionEngine.isInsidePriorityMovieFolder(video)
        val isExplicitlyIgnored = video.id in latestSettings.ignoredMetadataVideoIds &&
            video.id !in latestSettings.manualMovieVideoIds
        val isExplicitlyExcludedFolder = detection?.isExcluded == true
        val shouldOpenDetail = detection?.isEligible == true
        val routeTarget = if (shouldOpenDetail) "MovieDetailScreen" else "VideoPlayerScreen"
        val callerSuffix = if (!shouldOpenDetail && isInPriorityMovieFolder && !isHardExcluded) {
            val callerTrace = Throwable().stackTrace
                .drop(1)
                .filter { it.className.startsWith("com.istiak.auraplayer") }
                .take(8)
                .joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
            " caller=[$callerTrace]"
        } else {
            ""
        }
        android.util.Log.i(
            "AuraMovieRoute",
            "videoId=${video.id} title=${video.displayName.ifBlank { video.title }} source=$source durationMs=${video.durationMs} folder=${video.folderName} rel=${video.relativePath} inMovies=$isInPriorityMovieFolder hardExcluded=$isHardExcluded ignored=$isExplicitlyIgnored excluded=$isExplicitlyExcludedFolder mode=${latestSettings.movieMetadataMode.name} reason=\"${detection?.reason.orEmpty()}\" target=$routeTarget$callerSuffix"
        )
        if (shouldOpenDetail) {
            activePlayingVideo = null
            movieDetailTargetVideo = video
            movieDetailPlaylist = playlist
            movieDetailReturnScreen = returnScreen
            overlayScreen = ActiveOverlayScreen.MOVIE_DETAIL
        } else {
            launchPlayer(
                video = video,
                playlist = playlist,
                forceResumeOnStart = forceResumeIfPlayer,
                launchSource = "openVideoOrMovieDetail:$source"
            )
        }
    }

    fun launchNetworkStream(rawUrl: String) {
        val trimmedUrl = rawUrl.trim()
        if (!isValidNetworkStreamUrl(trimmedUrl)) return
        val parsedUri = runCatching { Uri.parse(trimmedUrl) }.getOrNull() ?: return
        val savedEntry = streamHistoryRepository.findByUrl(trimmedUrl)
        streamHistoryRepository.recordPlayed(trimmedUrl)
        val decodedSegment = runCatching {
            Uri.decode(parsedUri.lastPathSegment ?: "")
        }.getOrDefault(parsedUri.lastPathSegment ?: "")
            .substringAfterLast('/')
            .substringBefore('?')
            .trim()
        val displayName = decodedSegment.takeIf { it.isNotBlank() }
            ?: parsedUri.host?.takeIf { it.isNotBlank() }
            ?: "Network Stream"
        val defaultTitle = StreamHistoryRepository.extractDefaultStreamTitle(trimmedUrl)
        val cleanTitle = savedEntry?.title?.takeIf { it.isNotBlank() } ?: defaultTitle
        val inferredMime = when {
            decodedSegment.endsWith(".m3u8", ignoreCase = true) -> "application/x-mpegURL"
            decodedSegment.endsWith(".mpd", ignoreCase = true) -> "application/dash+xml"
            decodedSegment.endsWith(".mp4", ignoreCase = true) -> "video/mp4"
            decodedSegment.endsWith(".mkv", ignoreCase = true) -> "video/x-matroska"
            decodedSegment.endsWith(".webm", ignoreCase = true) -> "video/webm"
            decodedSegment.endsWith(".ts", ignoreCase = true) -> "video/mp2t"
            else -> "video/*"
        }
        val uniqueSuffix = (System.nanoTime() and 0x7FFFFFFFL).coerceAtLeast(1L)
        val streamItem = VideoItem(
            id = -20000L - uniqueSuffix,
            uri = parsedUri,
            title = cleanTitle,
            displayName = displayName,
            durationMs = 0L,
            sizeBytes = 0L,
            width = 0,
            height = 0,
            folderName = "Stream",
            dateAddedSec = System.currentTimeMillis() / 1000L,
            mimeType = inferredMime
        )
        showNetworkStreamDialog = false
        launchPlayer(streamItem, listOf(streamItem), forceResumeOnStart = false)
    }

    fun markAllVideosAsSeen() {
        val baselineEpochSec = System.currentTimeMillis() / 1000L
        val currentIds = allVideos.map { it.id }
        allVideos = allVideos.map { it.copy(isNew = false) }
        coroutineScope.launch {
            settingsStore.markAllVideosAsSeen(currentIds, baselineEpochSec)
        }
        vaultToastEvent = VaultToastEvent(
            message = "All videos marked as seen",
            type = VaultToastType.INFO
        )
    }

    fun effectiveShowHiddenForCurrentView(): Boolean {
        return settings.showHiddenFolders && when (settings.viewMode) {
            LibraryViewMode.LIBRARY -> settings.hiddenFolderScanLibrary
            LibraryViewMode.TREE -> settings.hiddenFolderScanTree
            LibraryViewMode.FOLDER -> settings.hiddenFolderScanFolders
        }
    }

    fun refreshAllVideos(autoSeedIfEmpty: Boolean = false) {
        coroutineScope.launch {
            isScanning = true
            val showHiddenEffective = effectiveShowHiddenForCurrentView()
            var scanned = videoRepository.scanDeviceVideos(
                sortField = settings.sortField,
                sortAscending = settings.sortAscending,
                searchQuery = searchQuery,
                showHiddenFolders = showHiddenEffective,
                cachedDurationsMs = settings.cachedDurationsMs,
                scanDotFolders = settings.scanDotFolders,
                recognizeNoMedia = settings.recognizeNoMedia,
                markerFiles = settings.markerFiles,
                minVideoDurationSec = settings.minVideoDurationSec,
                minFileSizeMb = settings.minFileSizeMb,
                blacklistedFolders = settings.blacklistedFolders,
                whitelistedFolders = settings.whitelistedFolders,
                whitelistEnabled = settings.whitelistEnabled,
                watchedVideoIds = currentSettings.watchedVideoIds,
                seenBaselineEpochSec = currentSettings.seenBaselineEpochSec
            )
            if (scanned.isEmpty() && autoSeedIfEmpty && !hasAutoSeededOnce) {
                hasAutoSeededOnce = true
                val seededCount = videoRepository.generateSampleVideosInMediaStore()
                if (seededCount > 0) {
                    scanned = videoRepository.scanDeviceVideos(
                        sortField = settings.sortField,
                        sortAscending = settings.sortAscending,
                        searchQuery = searchQuery,
                        showHiddenFolders = showHiddenEffective,
                        cachedDurationsMs = settings.cachedDurationsMs,
                        scanDotFolders = settings.scanDotFolders,
                        recognizeNoMedia = settings.recognizeNoMedia,
                        markerFiles = settings.markerFiles,
                        minVideoDurationSec = settings.minVideoDurationSec,
                        minFileSizeMb = settings.minFileSizeMb,
                        blacklistedFolders = settings.blacklistedFolders,
                        whitelistedFolders = settings.whitelistedFolders,
                        whitelistEnabled = settings.whitelistEnabled,
                        watchedVideoIds = currentSettings.watchedVideoIds,
                        seenBaselineEpochSec = currentSettings.seenBaselineEpochSec
                    )
                }
            }
            mountedStorageVolumes = discoverMountedStorageVolumes(activity)
            if (mountedStorageVolumes.none { it.id.equals(selectedStorageVolumeId, ignoreCase = true) }) {
                selectedStorageVolumeId = mountedStorageVolumes.firstOrNull()?.id ?: PRIMARY_STORAGE_VOLUME_ID
            }
            allVideos = scanned
            vaultVideos = vaultManager.getVaultVideos()
            hasLoadedOnce = true
            isScanning = false

            // Asynchronously extract exact durations & dimensions via MediaMetadataRetriever when missing
            if (scanned.any { it.durationMs <= 0L || it.width <= 0 || it.height <= 0 }) {
                val enriched = videoRepository.resolveMissingDurations(scanned) { newlyResolved ->
                    settingsStore.putCachedDurations(newlyResolved)
                }
                allVideos = enriched
            }
        }
    }

    /**
     * Lightweight background library reconciliation after a fast zero-copy move/copy:
     * preserves optimistically moved items if MediaScanner is still indexing the new path so
     * opening the destination folder immediately never flickers or appears stale.
     */
    fun syncLibraryAfterFileTransfer(
        optimisticMovesByOriginalId: Map<Long, VideoItem> = emptyMap(),
        movedOldPaths: Set<String> = emptySet()
    ) {
        coroutineScope.launch {
            val showHiddenEffective = effectiveShowHiddenForCurrentView()
            val scanned = videoRepository.scanDeviceVideos(
                sortField = settings.sortField,
                sortAscending = settings.sortAscending,
                searchQuery = searchQuery,
                showHiddenFolders = showHiddenEffective,
                cachedDurationsMs = settings.cachedDurationsMs,
                scanDotFolders = settings.scanDotFolders,
                recognizeNoMedia = settings.recognizeNoMedia,
                markerFiles = settings.markerFiles,
                minVideoDurationSec = settings.minVideoDurationSec,
                minFileSizeMb = settings.minFileSizeMb,
                blacklistedFolders = settings.blacklistedFolders,
                whitelistedFolders = settings.whitelistedFolders,
                whitelistEnabled = settings.whitelistEnabled,
                watchedVideoIds = currentSettings.watchedVideoIds,
                seenBaselineEpochSec = currentSettings.seenBaselineEpochSec
            )

            val normalizedOldPaths = movedOldPaths.map { it.lowercase(Locale.US) }.toSet()
            val reconciled = scanned.filterNot { item ->
                val p = item.filePath?.takeIf { it.isNotBlank() } ?: return@filterNot false
                p.lowercase(Locale.US) in normalizedOldPaths && !File(p).exists()
            }.toMutableList()

            val scannedPathsLower = reconciled.mapNotNull {
                it.filePath?.takeIf { p -> p.isNotBlank() }?.lowercase(Locale.US)
            }.toSet()

            for (moved in optimisticMovesByOriginalId.values) {
                val movedPath = moved.filePath?.takeIf { it.isNotBlank() }
                val alreadyIndexedByPath = movedPath != null &&
                    movedPath.lowercase(Locale.US) in scannedPathsLower
                val alreadyIndexedAtDest = reconciled.any {
                    it.id == moved.id && it.relativePath.equals(moved.relativePath, ignoreCase = true)
                }
                val existsOnDisk = movedPath == null || File(movedPath).exists()
                if (!alreadyIndexedByPath && !alreadyIndexedAtDest && existsOnDisk) {
                    reconciled.removeAll { it.id == moved.id }
                    reconciled.add(moved)
                }
            }

            allVideos = videoRepository.filterAndSortVideos(
                videos = reconciled,
                sortField = settings.sortField,
                sortAscending = settings.sortAscending,
                searchQuery = searchQuery
            )
        }
    }

    fun destroySecureFolder() {
        coroutineScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    vaultManager.vaultDir.listFiles()?.forEach { it.deleteRecursively() }
                    File(vaultManager.vaultDir, ".nomedia").createNewFile()
                }
                runCatching {
                    File(activity.filesDir, "vault_thumbs").deleteRecursively()
                }
                runCatching {
                    File(activity.filesDir, "vault_meta_cache.json").delete()
                }
                BiometricAuth.clearVaultCredentials(activity.applicationContext)
            }
            settingsStore.clearVaultSecurityRecords()
            settingsStore.setHideSecureFolderSettings(false)
            vaultVideos = emptyList()
            isVaultUnlocked = false
            showFallbackPinSheet = false
            vaultToastEvent = VaultToastEvent(
                message = "Private Vault destroyed",
                type = VaultToastType.INFO
            )
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    fun clearMetadataCache() {
        coroutineScope.launch {
            settingsStore.clearCachedDurations()
            withContext(Dispatchers.IO) {
                runCatching {
                    val loader = Coil.imageLoader(activity.applicationContext)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
                runCatching {
                    ThumbnailCacheManager.clearMemoryCache()
                    ThumbnailCacheManager.getDiskCacheDir(activity).deleteRecursively()
                }
                runCatching {
                    File(activity.cacheDir, "image_cache").deleteRecursively()
                }
                runCatching {
                    MovieMetadataCacheStore(activity.applicationContext).clearAll()
                }
            }
            refreshAllVideos(autoSeedIfEmpty = false)
            vaultToastEvent = VaultToastEvent(
                message = "Metadata & thumbnail cache cleared",
                type = VaultToastType.INFO
            )
        }
    }

    val currentRefreshAllVideos by rememberUpdatedState { autoSeed: Boolean ->
        refreshAllVideos(autoSeedIfEmpty = autoSeed)
    }

    // Auto-lock Vault when app is minimized and sync storage permissions on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                isVaultUnlocked = false
                showFallbackPinSheet = false
                isBiometricPromptShowing = false
            } else if (event == Lifecycle.Event.ON_RESUME) {
                val wasAllFilesGranted = hasAllFilesAccess
                val nowAllFilesGranted = isAllFilesAccessGranted()
                hasAllFilesAccess = nowAllFilesGranted
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && nowAllFilesGranted) {
                    showAllFilesAccessDialog = false
                    pendingStartupAllFilesReturn = false
                    val wasMediaGranted = hasMediaPermission
                    hasMediaPermission = true
                    if (!wasAllFilesGranted && wasMediaGranted) {
                        currentRefreshAllVideos(searchQuery.isBlank())
                    }
                } else {
                    val nowMediaGranted = checkEffectiveMediaPermission()
                    if (nowMediaGranted != hasMediaPermission) {
                        hasMediaPermission = nowMediaGranted
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val deleteRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            coroutineScope.launch {
                runCatching {
                    snackbarHostState.showSnackbar("Updated device media library")
                }
            }
        }
        coroutineScope.launch {
            withContext(Dispatchers.Main) {
                selectedVideoIds = emptySet()
                pendingDeleteVideos = emptyList()
            }
            runCatching {
                refreshAllVideos(autoSeedIfEmpty = false)
            }
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    suspend fun handleVideoRenameSuccess(originalVideo: VideoItem, updatedVideo: VideoItem) {
        withContext(Dispatchers.IO) {
            runCatching {
                val loader = Coil.imageLoader(activity.applicationContext)
                loader.memoryCache?.clear()
                loader.diskCache?.remove(originalVideo.uri.toString())
                loader.diskCache?.remove(updatedVideo.uri.toString())
            }
            runCatching {
                ThumbnailCacheManager.clearMemoryCache()
                val oldIdToken = originalVideo.id.toString()
                val newIdToken = updatedVideo.id.toString()
                ThumbnailCacheManager.getDiskCacheDir(activity)
                    .listFiles()
                    ?.filter { file ->
                        file.name.contains(oldIdToken) || file.name.contains(newIdToken)
                    }
                    ?.forEach { it.delete() }
            }
        }

        withContext(Dispatchers.Main) {
            val matchesTarget: (VideoItem) -> Boolean = { item ->
                item.id == originalVideo.id || item.uri == originalVideo.uri
            }
            fun applyUpdatedFields(item: VideoItem): VideoItem {
                return item.copy(
                    id = updatedVideo.id,
                    uri = updatedVideo.uri,
                    title = updatedVideo.title,
                    displayName = updatedVideo.displayName,
                    filePath = updatedVideo.filePath,
                    dateModifiedSec = updatedVideo.dateModifiedSec
                )
            }
            allVideos = allVideos.map { item ->
                if (matchesTarget(item)) applyUpdatedFields(item) else item
            }
            if (originalVideo.id in selectedVideoIds && updatedVideo.id != originalVideo.id) {
                selectedVideoIds = (selectedVideoIds - originalVideo.id) + updatedVideo.id
            }
            activePlayingVideo = activePlayingVideo?.let { playing ->
                if (matchesTarget(playing)) applyUpdatedFields(playing) else playing
            }
            activePlaylist = activePlaylist.map { item ->
                if (matchesTarget(item)) applyUpdatedFields(item) else item
            }
            mediaInfoTargetVideo = mediaInfoTargetVideo?.let { target ->
                if (matchesTarget(target)) applyUpdatedFields(target) else target
            }
        }

        refreshAllVideos(autoSeedIfEmpty = false)
        snackbarHostState.showSnackbar("Renamed video")
    }

    val renameRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val pending = pendingRenameRequest
        pendingRenameRequest = null
        if (result.resultCode == Activity.RESULT_OK && pending != null) {
            coroutineScope.launch {
                when (val res = videoRepository.renameVideoDetailed(pending.first, pending.second)) {
                    is RenameVideoDetailedResult.Success -> {
                        handleVideoRenameSuccess(pending.first, res.updatedVideo)
                    }
                    is RenameVideoDetailedResult.Error -> {
                        snackbarHostState.showSnackbar(res.message)
                    }
                    is RenameVideoDetailedResult.RequiresWritePermission -> {
                        snackbarHostState.showSnackbar("Write permission required to rename")
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val effectiveGranted = granted || checkEffectiveMediaPermission()
        val wasGranted = hasMediaPermission
        hasMediaPermission = effectiveGranted
        if (effectiveGranted && wasGranted) {
            refreshAllVideos(autoSeedIfEmpty = true)
        }
    }

    var isPlayerPlaybackActive by remember { mutableStateOf(false) }
    var pipVideoWidth by remember { mutableStateOf(0) }
    var pipVideoHeight by remember { mutableStateOf(0) }
    var pipVideoRotation by remember { mutableStateOf(0) }

    val isActivelyPlayingVideo = activePlayingVideo != null &&
        overlayScreen == ActiveOverlayScreen.NONE &&
        isPlayerPlaybackActive

    LaunchedEffect(
        isActivelyPlayingVideo,
        settings.backgroundAudioOrPipOnHome,
        pipVideoWidth,
        pipVideoHeight,
        pipVideoRotation
    ) {
        val ratio = computePipAspectRatio(pipVideoWidth, pipVideoHeight, pipVideoRotation)
        val allowAutoPip = isActivelyPlayingVideo && settings.backgroundAudioOrPipOnHome
        onUpdatePipState(allowAutoPip, ratio)
        if (!allowAutoPip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                activity.setPictureInPictureParams(
                    PictureInPictureParams.Builder()
                        .setAutoEnterEnabled(false)
                        .build()
                )
            }
        }
    }

    LaunchedEffect(
        hasMediaPermission,
        settings.sortField,
        settings.sortAscending,
        settings.showHiddenFolders,
        settings.hiddenFolderScanLibrary,
        settings.hiddenFolderScanTree,
        settings.hiddenFolderScanFolders,
        settings.viewMode,
        settings.scanDotFolders,
        settings.recognizeNoMedia,
        settings.markerFiles,
        settings.minVideoDurationSec,
        settings.minFileSizeMb,
        settings.blacklistedFolders,
        settings.whitelistedFolders,
        settings.whitelistEnabled,
        searchQuery
    ) {
        vaultVideos = vaultManager.getVaultVideos()
        if (hasMediaPermission) {
            refreshAllVideos(autoSeedIfEmpty = searchQuery.isBlank())
        }
    }

    val startupAllFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val nowAllFilesGranted = isAllFilesAccessGranted()
        hasAllFilesAccess = nowAllFilesGranted
        val wasWaitingForStartupReturn = pendingStartupAllFilesReturn
        pendingStartupAllFilesReturn = false
        if (nowAllFilesGranted) {
            showAllFilesAccessDialog = false
            val wasMediaGranted = hasMediaPermission
            hasMediaPermission = true
            if (wasMediaGranted && allVideos.isEmpty() && !isScanning) {
                refreshAllVideos(autoSeedIfEmpty = searchQuery.isBlank())
            }
        } else {
            val effectiveGranted = checkEffectiveMediaPermission()
            hasMediaPermission = effectiveGranted
            if (wasWaitingForStartupReturn && !effectiveGranted) {
                permissionLauncher.launch(requiredPermission)
            }
        }
    }

    fun dismissAllFilesDialogAndFallbackToMediaPermission() {
        showAllFilesAccessDialog = false
        pendingStartupAllFilesReturn = false
        val effectiveGranted = checkEffectiveMediaPermission()
        hasMediaPermission = effectiveGranted
        if (!effectiveGranted) {
            permissionLauncher.launch(requiredPermission)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            appUpdateManager.ensureUpdateNotificationChannel()
        }
    }

    LaunchedEffect(showSplash, activePlayingVideo, pendingExternalVideoRequest) {
        if (!showSplash && activePlayingVideo == null && pendingExternalVideoRequest == null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val allFilesGranted = isAllFilesAccessGranted()
                hasAllFilesAccess = allFilesGranted
                if (!allFilesGranted) {
                    if (!hasPromptedAllFilesOnce) {
                        hasPromptedAllFilesOnce = true
                        showAllFilesAccessDialog = true
                    }
                } else {
                    hasMediaPermission = true
                }
            } else {
                if (!hasMediaPermission) {
                    permissionLauncher.launch(requiredPermission)
                }
            }
        }
    }

    // Pre-warm the process-wide TMDb metadata LruCache from disk so MovieDetailScreen renders instantly.
    LaunchedEffect(Unit) {
        MovieMetadataCacheStore(activity.applicationContext).warmUp()
    }

    // One-time post-update "What's New" auto-popup when BuildConfig.VERSION_NAME changes
    LaunchedEffect(Unit) {
        snapshotFlow {
            !showSplash &&
                !showAllFilesAccessDialog &&
                activePlayingVideo == null &&
                pendingExternalVideoRequest == null
        }.first { it }
        if (!hasCheckedStartupWhatsNew) {
            hasCheckedStartupWhatsNew = true
            if (whatsNewRepository.shouldShowAutoChangelog(BuildConfig.VERSION_NAME)) {
                showWhatsNewDialog = true
            }
        }
    }

    // Automatic silent startup update check on Dispatchers.IO after splash settles
    LaunchedEffect(Unit) {
        snapshotFlow { !showSplash && !showAllFilesAccessDialog && activePlayingVideo == null && pendingExternalVideoRequest == null }
            .first { it }
        if (!hasCompletedStartupUpdateCheck) {
            hasCompletedStartupUpdateCheck = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val notifGranted = ContextCompat.checkSelfPermission(
                    activity,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!notifGranted) {
                    runCatching {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            val release = appUpdateManager.checkForForegroundUpdate(
                settingsStore = settingsStore,
                ignoreDismissed = false
            )
            if (release != null) {
                startupUpdateRelease = release
                showUpdateBottomSheet = true
            } else {
                startupUpdateRelease = null
                showUpdateBottomSheet = false
            }
        }
    }

    // Handle tapping the system update notification (EXTRA_SHOW_UPDATE_DIALOG = true)
    LaunchedEffect(openUpdateSheetFromNotification) {
        if (openUpdateSheetFromNotification) {
            onConsumeUpdateSheetNotificationIntent()
            val installedVersion = appUpdateManager.getInstalledVersionName()
            val release = startupUpdateRelease?.takeIf {
                AppUpdateManager.isNewerVersion(it.tagName, installedVersion)
            } ?: appUpdateManager.checkForForegroundUpdate(
                settingsStore = settingsStore,
                localVersion = installedVersion,
                ignoreDismissed = true
            )
            if (release != null && AppUpdateManager.isNewerVersion(release.tagName, installedVersion)) {
                startupUpdateRelease = release
                showUpdateBottomSheet = true
            } else {
                startupUpdateRelease = null
                showUpdateBottomSheet = false
                appUpdateManager.cancelUpdateNotification()
            }
        }
    }

    fun triggerVaultAuthentication() {
        if (!settings.biometricVaultLockEnabled) {
            isBiometricPromptShowing = false
            return
        }
        vaultAuthError = null
        if (!BiometricAuth.canUseSystemBiometricOrCredential(activity)) {
            isBiometricPromptShowing = false
            showFallbackPinSheet = true
            return
        }
        isBiometricPromptShowing = true
        BiometricAuth.authenticate(
            activity = activity,
            onSuccess = {
                isBiometricPromptShowing = false
                isVaultUnlocked = true
                showFallbackPinSheet = false
                vaultAuthError = null
            },
            onFallbackPinRequired = {
                isBiometricPromptShowing = false
                showFallbackPinSheet = true
            },
            onError = { errMsg ->
                isBiometricPromptShowing = false
                vaultAuthError = errMsg
            },
            onPromptFinished = {
                isBiometricPromptShowing = false
            }
        )
    }

    fun deletePublicVideos(videosToDelete: List<VideoItem>) {
        if (videosToDelete.isEmpty()) return
        coroutineScope.launch {
            var directDeletedCount = 0
            val pendingUris = mutableListOf<Uri>()
            for (video in videosToDelete) {
                var deleted = false
                runCatching {
                    deleted = activity.contentResolver.delete(video.uri, null, null) > 0
                }
                if (deleted) directDeletedCount++ else pendingUris.add(video.uri)
            }

            if (pendingUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    val pi: PendingIntent = MediaStore.createDeleteRequest(
                        activity.contentResolver,
                        pendingUris
                    )
                    deleteRequestLauncher.launch(
                        IntentSenderRequest.Builder(pi.intentSender).build()
                    )
                }
            } else if (directDeletedCount > 0) {
                withContext(Dispatchers.Main) {
                    selectedVideoIds = emptySet()
                    pendingDeleteVideos = emptyList()
                }
                runCatching {
                    refreshAllVideos(autoSeedIfEmpty = false)
                }
                val msg = if (directDeletedCount == 1) "Deleted \"${videosToDelete.first().displayName}\""
                else "Deleted $directDeletedCount videos"
                runCatching {
                    snackbarHostState.showSnackbar(msg)
                }
            }
        }
    }

    fun deletePublicVideo(video: VideoItem) {
        deletePublicVideos(listOf(video))
    }

    fun renamePublicVideo(video: VideoItem, newBaseName: String) {
        coroutineScope.launch {
            when (val res = videoRepository.renameVideoDetailed(video, newBaseName)) {
                is RenameVideoDetailedResult.Success -> {
                    handleVideoRenameSuccess(video, res.updatedVideo)
                }
                is RenameVideoDetailedResult.RequiresWritePermission -> {
                    pendingRenameRequest = video to newBaseName
                    renameRequestLauncher.launch(
                        IntentSenderRequest.Builder(res.intentSender).build()
                    )
                }
                is RenameVideoDetailedResult.Error -> {
                    snackbarHostState.showSnackbar(res.message)
                }
            }
        }
    }

    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hasAllFilesAccess = vaultManager.hasAllFilesAccessPermission()
        if (hasAllFilesAccess) {
            showAllFilesAccessDialog = false
        }
        val pending = pendingVaultMoveVideos
        pendingVaultMoveVideos = emptyList()
        if (pending.isNotEmpty()) {
            if (hasAllFilesAccess) {
                coroutineScope.launch {
                    if (pending.size == 1) {
                        val target = pending.first()
                        when (val res = vaultManager.lockVideo(target)) {
                            is MoveToVaultResult.Completed -> {
                                allVideos = allVideos.filterNot { it.id == target.id }
                                vaultVideos = vaultManager.getVaultVideos()
                                refreshAllVideos(autoSeedIfEmpty = false)
                                vaultToastEvent = VaultToastEvent(
                                    message = "Locked in Private Vault",
                                    type = VaultToastType.LOCK
                                )
                            }
                            is MoveToVaultResult.RequiresAllFilesAccess -> {
                                snackbarHostState.showSnackbar("All files access permission is required to lock videos.")
                            }
                            is MoveToVaultResult.Error -> {
                                snackbarHostState.showSnackbar(res.message)
                            }
                        }
                    } else {
                        when (val res = vaultManager.moveVideosToVault(pending)) {
                            is BatchMoveToVaultResult.Completed -> {
                                allVideos = allVideos.filterNot { it.id in res.movedVideoIds }
                                vaultVideos = vaultManager.getVaultVideos()
                                refreshAllVideos(autoSeedIfEmpty = false)
                                val msg = if (res.movedCount <= 1) {
                                    "Locked in Private Vault"
                                } else {
                                    "Locked ${res.movedCount} videos in Private Vault"
                                }
                                vaultToastEvent = VaultToastEvent(
                                    message = msg,
                                    type = VaultToastType.LOCK
                                )
                            }
                            is BatchMoveToVaultResult.RequiresAllFilesAccess -> {
                                snackbarHostState.showSnackbar("All files access permission is required to lock videos.")
                            }
                            is BatchMoveToVaultResult.Error -> {
                                snackbarHostState.showSnackbar(res.message)
                            }
                        }
                    }
                }
            } else {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Grant All files access to lock videos instantly.")
                }
            }
        }
    }

    fun moveVideoToVault(video: VideoItem) {
        coroutineScope.launch {
            when (val res = vaultManager.lockVideo(video)) {
                is MoveToVaultResult.Completed -> {
                    allVideos = allVideos.filterNot { it.id == video.id }
                    vaultVideos = vaultManager.getVaultVideos()
                    refreshAllVideos(autoSeedIfEmpty = false)
                    vaultToastEvent = VaultToastEvent(
                        message = "Locked in Private Vault",
                        type = VaultToastType.LOCK
                    )
                }
                is MoveToVaultResult.RequiresAllFilesAccess -> {
                    pendingVaultMoveVideos = listOf(video)
                    allFilesAccessLauncher.launch(res.settingsIntent)
                }
                is MoveToVaultResult.Error -> {
                    snackbarHostState.showSnackbar(res.message)
                }
            }
        }
    }

    fun moveVideosToVaultBatch(videosToMove: List<VideoItem>) {
        if (videosToMove.isEmpty()) return
        coroutineScope.launch {
            when (val res = vaultManager.moveVideosToVault(videosToMove)) {
                is BatchMoveToVaultResult.Completed -> {
                    allVideos = allVideos.filterNot { it.id in res.movedVideoIds }
                    vaultVideos = vaultManager.getVaultVideos()
                    refreshAllVideos(autoSeedIfEmpty = false)
                    val msg = if (res.movedCount <= 1) {
                        "Locked in Private Vault"
                    } else {
                        "Locked ${res.movedCount} videos in Private Vault"
                    }
                    vaultToastEvent = VaultToastEvent(
                        message = msg,
                        type = VaultToastType.LOCK
                    )
                }
                is BatchMoveToVaultResult.RequiresAllFilesAccess -> {
                    pendingVaultMoveVideos = videosToMove
                    allFilesAccessLauncher.launch(res.settingsIntent)
                }
                is BatchMoveToVaultResult.Error -> {
                    snackbarHostState.showSnackbar(res.message)
                }
            }
        }
    }

    fun shareVideos(videosToShare: List<VideoItem>) {
        if (videosToShare.isEmpty()) return
        if (videosToShare.size == 1) {
            val vid = videosToShare.first()
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = vid.mimeType.ifBlank { "video/*" }
                putExtra(Intent.EXTRA_STREAM, vid.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(shareIntent, "Share Video"))
        } else {
            val uris = ArrayList<Uri>(videosToShare.map { it.uri })
            val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(shareIntent, "Share ${videosToShare.size} Videos"))
        }
    }

    var folders by remember {
        mutableStateOf(
            videoRepository.groupVideosByFolder(
                videos = allVideos,
                sortField = settings.sortField,
                sortAscending = settings.sortAscending
            )
        )
    }
    LaunchedEffect(allVideos, settings.sortField, settings.sortAscending) {
        folders = withContext(Dispatchers.Default) {
            videoRepository.groupVideosByFolder(
                videos = allVideos,
                sortField = settings.sortField,
                sortAscending = settings.sortAscending
            )
        }
    }

    var directoryRoot by remember {
        val initialTreeVideos = filterVideosByStorageVolume(allVideos, selectedStorageVolumeId, mountedStorageVolumes)
        mutableStateOf(
            DirectoryTreeBuilder.buildTree(
                videos = initialTreeVideos,
                sortField = settings.sortField,
                sortAscending = settings.sortAscending
            )
        )
    }
    LaunchedEffect(allVideos, selectedStorageVolumeId, mountedStorageVolumes, settings.sortField, settings.sortAscending) {
        directoryRoot = withContext(Dispatchers.Default) {
            val filteredTreeVideos = filterVideosByStorageVolume(allVideos, selectedStorageVolumeId, mountedStorageVolumes)
            DirectoryTreeBuilder.buildTree(
                videos = filteredTreeVideos,
                sortField = settings.sortField,
                sortAscending = settings.sortAscending
            )
        }
    }

    val selectedVideos = remember(allVideos, selectedVideoIds) {
        allVideos.filter { it.id in selectedVideoIds }
    }

    val availableStorageDirs = remember(allVideos, extraCreatedFolders) {
        videoRepository.collectAvailableStorageDirectories(allVideos, extraCreatedFolders)
    }

    val usePitchBlackRoot = isInPictureInPictureMode || pendingExternalVideoRequest != null
    val rootBaseColor = when {
        usePitchBlackRoot -> Color.Black
        palette.isDark -> Color(0xFF0A1124)
        else -> Color(0xFFF2F6FD)
    }
    LaunchedEffect(rootBaseColor) {
        val resolvedArgb = android.graphics.Color.rgb(
            (rootBaseColor.red * 255f).toInt(),
            (rootBaseColor.green * 255f).toInt(),
            (rootBaseColor.blue * 255f).toInt()
        )
        (activity as? MainActivity)?.updateResolvedRootBackgroundColor(resolvedArgb)
        activity.window.decorView.setBackgroundColor(resolvedArgb)
    }
    LaunchedEffect(overlayScreen, pendingAnalyticsReturnCleanup) {
        if (overlayScreen == ActiveOverlayScreen.STORAGE_ANALYTICS && pendingAnalyticsReturnCleanup) {
            kotlinx.coroutines.delay(200L)
            if (overlayScreen == ActiveOverlayScreen.STORAGE_ANALYTICS && pendingAnalyticsReturnCleanup) {
                currentTreePath = ""
                selectedFlatFolderPath = null
                openedAnalyticsTreePath = null
                folderReturnOverlayScreen = ActiveOverlayScreen.NONE
                libraryReturnOverlayScreen = ActiveOverlayScreen.NONE
                selectedTab = MainNavTab.HOME
                pendingAnalyticsReturnCleanup = false
            }
        }
    }
    var lastActivePlayingVideo by remember { mutableStateOf<VideoItem?>(null) }
    if (activePlayingVideo != null) {
        lastActivePlayingVideo = activePlayingVideo
    }
    var lastMovieDetailTargetVideo by remember { mutableStateOf<VideoItem?>(null) }
    if (movieDetailTargetVideo != null) {
        lastMovieDetailTargetVideo = movieDetailTargetVideo
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(rootBaseColor)
    ) {
        AnimatedContent(
            targetState = when {
                pendingExternalVideoRequest != null -> "PREPARING_EXTERNAL"
                activePlayingVideo != null -> "PLAYER"
                overlayScreen == ActiveOverlayScreen.MEDIA_INFO && mediaInfoTargetVideo != null -> "MEDIA_INFO"
                overlayScreen == ActiveOverlayScreen.MOVIE_DETAIL && movieDetailTargetVideo != null -> "MOVIE_DETAIL"
                overlayScreen == ActiveOverlayScreen.CODEC_DIAGNOSTICS -> "CODECS"
                overlayScreen == ActiveOverlayScreen.APPEARANCE_SETTINGS -> "APPEARANCE_SETTINGS"
                overlayScreen == ActiveOverlayScreen.LIQUID_GLASS_SETTINGS -> "LIQUID_GLASS_SETTINGS"
                overlayScreen == ActiveOverlayScreen.PRIVATE_FOLDER_SETTINGS -> "PRIVATE_FOLDER_SETTINGS"
                overlayScreen == ActiveOverlayScreen.FOLDER_SETTINGS -> "FOLDER_SETTINGS"
                overlayScreen == ActiveOverlayScreen.STORAGE_ANALYTICS -> "STORAGE_ANALYTICS"
                overlayScreen == ActiveOverlayScreen.PLAYER_SETTINGS -> "PLAYER_SETTINGS"
                overlayScreen == ActiveOverlayScreen.GESTURE_SETTINGS -> "GESTURE_SETTINGS"
                overlayScreen == ActiveOverlayScreen.ABOUT -> "ABOUT"
                overlayScreen == ActiveOverlayScreen.CHANGELOG -> "CHANGELOG"
                overlayScreen == ActiveOverlayScreen.SETTINGS -> "SETTINGS"
                overlayScreen == ActiveOverlayScreen.VAULT -> "VAULT"
                else -> "MAIN"
            },
            transitionSpec = {
                when {
                    targetState == "PREPARING_EXTERNAL" || initialState == "PREPARING_EXTERNAL" -> {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    }
                    targetState == "PLAYER" -> {
                        ContentTransform(
                            targetContentEnter = fadeIn(tween(durationMillis = 140, easing = FastOutSlowInEasing)),
                            initialContentExit = fadeOut(snap(delayMillis = 140)),
                            targetContentZIndex = 1f
                        )
                    }
                    initialState == "PLAYER" -> {
                        ContentTransform(
                            targetContentEnter = fadeIn(snap()),
                            initialContentExit = fadeOut(tween(durationMillis = 100, easing = FastOutSlowInEasing)),
                            targetContentZIndex = -1f
                        )
                    }
                    targetState == "STORAGE_ANALYTICS" && initialState != "SETTINGS" -> {
                        fadeIn(tween(durationMillis = 150, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(snap(delayMillis = 150))
                    }
                    targetState == "MOVIE_DETAIL" && initialState != "PLAYER" && initialState != "MEDIA_INFO" -> {
                        val reduceMotion = runCatching {
                            android.provider.Settings.Global.getFloat(
                                activity.contentResolver,
                                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                                1f
                            ) <= 0f
                        }.getOrDefault(false)
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            ContentTransform(
                                targetContentEnter = fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(durationMillis = 210, easing = FastOutSlowInEasing)) { fullWidth ->
                                        (fullWidth * 0.04f).toInt()
                                    },
                                initialContentExit = fadeOut(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
                                targetContentZIndex = 1f
                            )
                        }
                    }
                    initialState == "MOVIE_DETAIL" && targetState != "PLAYER" && targetState != "MEDIA_INFO" -> {
                        val reduceMotion = runCatching {
                            android.provider.Settings.Global.getFloat(
                                activity.contentResolver,
                                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                                1f
                            ) <= 0f
                        }.getOrDefault(false)
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            ContentTransform(
                                targetContentEnter = fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing)),
                                initialContentExit = fadeOut(tween(durationMillis = 190, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(tween(durationMillis = 200, easing = FastOutSlowInEasing)) { fullWidth ->
                                        (fullWidth * 0.04f).toInt()
                                    },
                                targetContentZIndex = -1f
                            )
                        }
                    }
                    else -> {
                        fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(snap(delayMillis = 180))
                    }
                }
            },
            label = "root_navigation"
        ) { state ->
        when (state) {
            "PREPARING_EXTERNAL" -> {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black))
            }
            "PLAYER" -> {
                (activePlayingVideo ?: lastActivePlayingVideo)?.let { playing ->
                    androidx.compose.runtime.key(playing.id, playing.uri.toString()) {
                        VideoPlayerScreen(
                            initialVideo = playing,
                            playlist = activePlaylist,
                            settings = settings,
                            initialSavedPositionMs = playbackProgress.savedPositionMsFor(
                                video = playing,
                                fallbackSavedPosMs = settings.playbackPositionsMs[playing.id] ?: 0L
                            ),
                            forceResumeOnStart = forceResumeOnPlayerStart,
                            initialPreferredAudioLang = pendingPlaybackTrackParams.preferredAudioLang,
                            initialPreferredSubtitleLang = pendingPlaybackTrackParams.preferredSubtitleLang,
                            initialSubtitlesDisabled = pendingPlaybackTrackParams.disableSubtitles,
                            isInPictureInPictureMode = isInPictureInPictureMode,
                            onSavePlaybackProgress = { vid, posMs, totalDurationMs, isPlaybackEnded ->
                                val effectiveDur = totalDurationMs.takeIf { it > 0L } ?: vid.durationMs.coerceAtLeast(0L)
                                val isWatched = isVideoPositionWatched(posMs, effectiveDur, isPlaybackEnded)
                                // Immediately update the in-memory Continue Watching progress state on the spot (first frame)
                                playbackProgressStore.updateProgressOptimistically(
                                    video = vid,
                                    savedPositionMs = posMs,
                                    totalDurationMs = effectiveDur,
                                    isPlaybackEnded = isPlaybackEnded
                                )
                                // Persist asynchronously on Dispatchers.IO without blocking UI navigation
                                coroutineScope.launch(Dispatchers.IO) {
                                    playbackProgressStore.saveProgress(vid, posMs, effectiveDur, isPlaybackEnded)
                                    settingsStore.recordVideoPlayback(vid.id, vid.uri.toString(), posMs, isWatched)
                                }
                            },
                            onSaveBrightnessPreference = { videoUriKey, brightness ->
                                coroutineScope.launch(Dispatchers.IO) {
                                    settingsStore.savePlayerBrightness(videoUriKey, brightness)
                                }
                            },
                            onOpenSettingsFromPlayer = {
                                settingsReturnScreen = if (playing.isVaultItem) {
                                    ActiveOverlayScreen.VAULT
                                } else {
                                    ActiveOverlayScreen.NONE
                                }
                                overlayScreen = ActiveOverlayScreen.SETTINGS
                            },
                            onShareVideo = { vid ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = vid.mimeType.ifBlank { "video/*" }
                                    putExtra(Intent.EXTRA_STREAM, vid.uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                activity.startActivity(Intent.createChooser(shareIntent, "Share Video"))
                            },
                            onRenameVideoFromPlayer = { vid, newBase ->
                                renamePublicVideo(vid, newBase)
                            },
                            onDeleteVideoFromPlayer = { vid ->
                                pendingDeleteVideos = listOf(vid)
                            },
                            onPipMetadataChanged = { w, h, rot, activelyPlaying ->
                                pipVideoWidth = w
                                pipVideoHeight = h
                                pipVideoRotation = rot
                                isPlayerPlaybackActive = activelyPlaying
                            },
                            onClosePlayer = {
                                isPlayerPlaybackActive = false
                                forceResumeOnPlayerStart = false
                                pendingPlaybackTrackParams = MovieDetailPlaybackParams()
                                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                activePlayingVideo = null
                            }
                        )
                    }
                }
            }
            "MEDIA_INFO" -> {
                mediaInfoTargetVideo?.let { target ->
                    PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                        ) { paddingValues ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(paddingValues)
                            ) {
                                MediaInfoScreen(
                                    video = target,
                                    onBack = {
                                        overlayScreen = mediaInfoReturnScreen
                                        mediaInfoReturnScreen = ActiveOverlayScreen.NONE
                                        mediaInfoTargetVideo = null
                                    },
                                    onShowMessage = { msg ->
                                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
            "MOVIE_DETAIL" -> {
                val detailSurfaceColor = if (palette.isDark) Color(0xFF0A1124) else Color(0xFFF2F6FD)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(detailSurfaceColor)
                ) {
                (movieDetailTargetVideo ?: lastMovieDetailTargetVideo)?.let { target ->
                    val favoritesPlaylist = playlists.find { it.id == PlaylistRepository.FAVORITES_ID }
                    val sourceQueue = movieDetailPlaylist.ifEmpty { allVideos }
                    val eligibleQueue = remember(
                        sourceQueue,
                        settings.movieMetadataMode,
                        settings.ignoredMetadataVideoIds,
                        settings.manualMovieVideoIds,
                        settings.movieMetadataExcludedFolders,
                        settings.userMarkedMovieFolders
                    ) {
                        val filtered = sourceQueue.filter { item ->
                            item.id == target.id ||
                                runCatching { MovieDetectionEngine.evaluate(item, settings).isEligible }.getOrDefault(false)
                        }.distinctBy { it.id }
                        if (filtered.isEmpty()) listOf(target) else filtered
                    }
                    val initialMovieIndex = remember(eligibleQueue, target.id) {
                        eligibleQueue.indexOfFirst { it.id == target.id }.coerceAtLeast(0)
                    }
                    val isFav = favoritesPlaylist?.videoIds?.contains(target.id) == true
                    val isWatched = target.id in settings.watchedVideoIds
                    val savedPos = playbackProgress.savedPositionMsFor(
                        video = target,
                        fallbackSavedPosMs = settings.playbackPositionsMs[target.id] ?: 0L
                    )
                    MovieDetailScreen(
                        video = target,
                        playlist = sourceQueue,
                        movieQueue = eligibleQueue,
                        initialIndex = initialMovieIndex,
                        settings = settings,
                        savedPositionMs = savedPos,
                        isFavorite = isFav,
                        isWatched = isWatched,
                        savedPositionMsFor = { vid ->
                            playbackProgress.savedPositionMsFor(
                                video = vid,
                                fallbackSavedPosMs = settings.playbackPositionsMs[vid.id] ?: 0L
                            )
                        },
                        isFavoriteFor = { vid ->
                            favoritesPlaylist?.videoIds?.contains(vid.id) == true
                        },
                        isWatchedFor = { vid ->
                            vid.id in settings.watchedVideoIds
                        },
                        onCurrentMovieChanged = { settledVideo ->
                            if (overlayScreen == ActiveOverlayScreen.MOVIE_DETAIL &&
                                movieDetailTargetVideo?.id != settledVideo.id
                            ) {
                                movieDetailTargetVideo = settledVideo
                            }
                        },
                        onPlayMovie = { vid, list, forceResume, trackParams ->
                            movieDetailTargetVideo = vid
                            launchPlayer(
                                video = vid,
                                playlist = list,
                                forceResumeOnStart = forceResume,
                                trackParams = trackParams,
                                launchSource = "MovieDetailScreen.onPlayMovie"
                            )
                        },
                        onToggleFavorite = { vid ->
                            val currentlyFav = favoritesPlaylist?.videoIds?.contains(vid.id) == true
                            coroutineScope.launch {
                                if (currentlyFav) {
                                    playlistRepository.removeVideoFromPlaylist(
                                        PlaylistRepository.FAVORITES_ID,
                                        vid.id
                                    )
                                    vaultToastEvent = VaultToastEvent("Removed from Favorites", VaultToastType.INFO)
                                } else {
                                    playlistRepository.addVideosToPlaylists(
                                        setOf(PlaylistRepository.FAVORITES_ID),
                                        listOf(vid.id)
                                    )
                                    vaultToastEvent = VaultToastEvent("Added to Favorites", VaultToastType.INFO)
                                }
                            }
                        },
                        onToggleWatched = { vid ->
                            val currentlyWatched = vid.id in settings.watchedVideoIds
                            coroutineScope.launch {
                                settingsStore.setVideoWatched(vid.id, !currentlyWatched)
                                vaultToastEvent = VaultToastEvent(
                                    if (!currentlyWatched) "Marked as watched" else "Marked as unwatched",
                                    VaultToastType.INFO
                                )
                            }
                        },
                        onToggleIgnoreMetadata = { vid, ignore ->
                            coroutineScope.launch {
                                settingsStore.setVideoMetadataIgnored(vid.id, ignore)
                                vaultToastEvent = VaultToastEvent(
                                    if (ignore) "Metadata lookup disabled for this video"
                                    else "Metadata lookup re-enabled",
                                    VaultToastType.INFO
                                )
                            }
                        },
                        onOpenTechnicalInfo = { vid ->
                            mediaInfoTargetVideo = vid
                            mediaInfoReturnScreen = ActiveOverlayScreen.MOVIE_DETAIL
                            overlayScreen = ActiveOverlayScreen.MEDIA_INFO
                        },
                        onShareVideo = { vid ->
                            shareVideos(listOf(vid))
                        },
                        onMoveToVault = { vid ->
                            pendingVaultConfirmationVideos = listOf(vid)
                        },
                        onBack = {
                            overlayScreen = movieDetailReturnScreen
                            movieDetailReturnScreen = ActiveOverlayScreen.NONE
                            movieDetailTargetVideo = null
                        },
                        onShowCapsuleToast = { msg ->
                            vaultToastEvent = VaultToastEvent(msg, VaultToastType.INFO)
                        }
                    )
                }
                }
            }
            "CODECS" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            CodecDiagnosticsScreen(
                                onBack = { overlayScreen = ActiveOverlayScreen.SETTINGS },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                    }
                }
            }
            "PRIVATE_FOLDER_SETTINGS" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            PrivateFolderSettingsScreen(
                                settings = settings,
                                onUpdateBiometricUnlock = {
                                    coroutineScope.launch { settingsStore.setBiometricVaultLockEnabled(it) }
                                },
                                onUpdateHideSecureFolderSettings = { hidden ->
                                    coroutineScope.launch { settingsStore.setHideSecureFolderSettings(hidden) }
                                },
                                onSaveSecurityQuestion = { q, a ->
                                    coroutineScope.launch { settingsStore.setVaultSecurityQuestion(q, a) }
                                },
                                onDestroySecureFolder = { destroySecureFolder() },
                                onBack = { overlayScreen = privateFolderReturnScreen },
                                onShowToast = { msg ->
                                    vaultToastEvent = VaultToastEvent(msg, VaultToastType.INFO)
                                },
                                onPinRecordSaved = { encryptedRecord ->
                                    coroutineScope.launch {
                                        settingsStore.saveEncryptedVaultPinRecord(encryptedRecord)
                                    }
                                }
                            )
                        }
                    }
                }
            }
            "FOLDER_SETTINGS" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            FolderSettingsScreen(
                                settings = settings,
                                availableFolders = availableStorageDirs,
                                onUpdateShowHiddenFolders = {
                                    coroutineScope.launch { settingsStore.setShowHiddenFolders(it) }
                                },
                                onUpdateHiddenScanTargets = { lib, tree, foldersFlag ->
                                    coroutineScope.launch {
                                        settingsStore.setHiddenFolderScanTarget(lib, tree, foldersFlag)
                                    }
                                },
                                onUpdateRecognizeNoMedia = {
                                    coroutineScope.launch { settingsStore.setRecognizeNoMedia(it) }
                                },
                                onUpdateScanDotFolders = {
                                    coroutineScope.launch { settingsStore.setScanDotFolders(it) }
                                },
                                onUpdateMarkerFiles = {
                                    coroutineScope.launch { settingsStore.setMarkerFiles(it) }
                                },
                                onUpdateMinVideoDurationSec = {
                                    coroutineScope.launch { settingsStore.setMinVideoDurationSec(it) }
                                },
                                onUpdateMinFileSizeMb = {
                                    coroutineScope.launch { settingsStore.setMinFileSizeMb(it) }
                                },
                                onUpdateBlacklistedFolders = {
                                    coroutineScope.launch { settingsStore.setBlacklistedFolders(it) }
                                },
                                onUpdateWhitelistedFolders = { foldersSet, enabled ->
                                    coroutineScope.launch {
                                        settingsStore.setWhitelistedFolders(foldersSet, enabled)
                                    }
                                },
                                onForceRescanLibrary = {
                                    coroutineScope.launch {
                                        videoRepository.triggerMediaScannerOnPrimaryStorage()
                                        refreshAllVideos(autoSeedIfEmpty = true)
                                    }
                                },
                                onClearMetadataCache = { clearMetadataCache() },
                                onMarkAllAsSeen = { markAllVideosAsSeen() },
                                onUpdateMovieMetadataMode = { mode ->
                                    coroutineScope.launch { settingsStore.setMovieMetadataMode(mode) }
                                },
                                onUpdateMovieMetadataExcludedFolders = { excluded ->
                                    coroutineScope.launch { settingsStore.setMovieMetadataExcludedFolders(excluded) }
                                },
                                onUpdateCustomTmdbApiKey = { key ->
                                    coroutineScope.launch { settingsStore.setCustomTmdbApiKey(key) }
                                },
                                onBack = { overlayScreen = ActiveOverlayScreen.SETTINGS },
                                onShowCapsuleToast = { msg ->
                                    vaultToastEvent = VaultToastEvent(msg, VaultToastType.RESCAN)
                                }
                            )
                        }
                    }
                }
            }
            "STORAGE_ANALYTICS" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                            LiquidGlassCapsuleSnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            )
                        }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            StorageAnalyticsScreen(
                                videos = allVideos,
                                folders = folders,
                                mountedStorageVolumes = mountedStorageVolumes,
                                vaultManager = vaultManager,
                                hapticFeedbackEnabled = settings.hapticFeedbackEnabled,
                                onOpenFolder = { folder ->
                                    val volId = folder.videos.firstOrNull()?.storageVolumeId
                                    if (!volId.isNullOrBlank()) {
                                        selectedStorageVolumeId = volId
                                    }
                                    pendingAnalyticsReturnCleanup = false
                                    libraryReturnOverlayScreen = ActiveOverlayScreen.NONE
                                    selectedTab = MainNavTab.HOME
                                    folderReturnOverlayScreen = ActiveOverlayScreen.STORAGE_ANALYTICS
                                    if (settings.viewMode == LibraryViewMode.TREE) {
                                        val norm = folder.path.trim('/')
                                        currentTreePath = norm
                                        openedAnalyticsTreePath = norm
                                        selectedFlatFolderPath = null
                                    } else {
                                        selectedFlatFolderPath = folder.path
                                        openedAnalyticsTreePath = folder.path
                                        currentTreePath = ""
                                    }
                                    overlayScreen = ActiveOverlayScreen.NONE
                                },
                                onOpenLibrary = {
                                    pendingAnalyticsReturnCleanup = false
                                    folderReturnOverlayScreen = ActiveOverlayScreen.NONE
                                    openedAnalyticsTreePath = null
                                    libraryReturnOverlayScreen = ActiveOverlayScreen.STORAGE_ANALYTICS
                                    selectedTab = MainNavTab.ALL_VIDEOS
                                    overlayScreen = ActiveOverlayScreen.NONE
                                },
                                onOpenVault = {
                                    pendingAnalyticsReturnCleanup = false
                                    vaultReturnScreen = ActiveOverlayScreen.STORAGE_ANALYTICS
                                    overlayScreen = ActiveOverlayScreen.VAULT
                                    if (!isVaultUnlocked &&
                                        settings.biometricVaultLockEnabled &&
                                        BiometricAuth.hasCustomVaultPin(activity)
                                    ) {
                                        triggerVaultAuthentication()
                                    }
                                },
                                onPlayVideo = { vid, list ->
                                    launchPlayer(vid, list)
                                },
                                onRequestDeleteVideos = { targets ->
                                    if (targets.isNotEmpty()) {
                                        pendingDeleteVideos = targets
                                    }
                                },
                                onConfirmDeleteVideos = { targets ->
                                    if (targets.isNotEmpty()) {
                                        deletePublicVideos(targets)
                                    }
                                },
                                onClearThumbnailCache = {
                                    withContext(Dispatchers.IO) {
                                        runCatching {
                                            val loader = Coil.imageLoader(activity.applicationContext)
                                            loader.memoryCache?.clear()
                                            loader.diskCache?.clear()
                                        }
                                        runCatching {
                                            ThumbnailCacheManager.clearMemoryCache()
                                            ThumbnailCacheManager.getDiskCacheDir(activity).deleteRecursively()
                                        }
                                        runCatching {
                                            File(activity.cacheDir, "image_cache").deleteRecursively()
                                        }
                                    }
                                    ThumbnailCacheManager.invalidateFailedAndMemoryCache(activity.applicationContext)
                                },
                                onRescanLibrary = {
                                    coroutineScope.launch {
                                        videoRepository.triggerMediaScannerOnPrimaryStorage()
                                        refreshAllVideos(autoSeedIfEmpty = false)
                                    }
                                },
                                onBack = { overlayScreen = ActiveOverlayScreen.SETTINGS },
                                onShowCapsuleToast = { msg ->
                                    vaultToastEvent = VaultToastEvent(msg, VaultToastType.INFO)
                                }
                            )
                        }
                    }
                }
            }
            "GESTURE_SETTINGS" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            GestureSettingsScreen(
                                settings = settings,
                                onUpdateHapticFeedback = { coroutineScope.launch { settingsStore.setHapticFeedbackEnabled(it) } },
                                onUpdateConfirmBeforeLeaving = { coroutineScope.launch { settingsStore.setConfirmBeforeLeavingPlayback(it) } },
                                onUpdateBrightnessGestures = { coroutineScope.launch { settingsStore.setBrightnessSwipeEnabled(it) } },
                                onUpdateVolumeGestures = { coroutineScope.launch { settingsStore.setVolumeSwipeEnabled(it) } },
                                onUpdatePinchToZoom = { coroutineScope.launch { settingsStore.setPinchToZoomEnabled(it) } },
                                onUpdatePinchToZoomSubtitles = { coroutineScope.launch { settingsStore.setPinchToZoomSubtitlesEnabled(it) } },
                                onUpdateTwoFingerSpeed = { coroutineScope.launch { settingsStore.setTwoFingerSwipeForSpeedEnabled(it) } },
                                onUpdateSwipeSubtitlesToSeek = { coroutineScope.launch { settingsStore.setSwipeSubtitlesToSeekEnabled(it) } },
                                onUpdateInvertSwipeSubtitles = { coroutineScope.launch { settingsStore.setInvertSwipeSubtitlesDirection(it) } },
                                onUpdateHorizontalSwipeToSeek = { coroutineScope.launch { settingsStore.setHorizontalSeekSwipeEnabled(it) } },
                                onUpdateShowSeekbarHidden = { coroutineScope.launch { settingsStore.setShowSeekbarWhenControlsHidden(it) } },
                                onUpdateSwipeUpCenterPlaylist = { coroutineScope.launch { settingsStore.setSwipeUpCenterForPlaylistEnabled(it) } },
                                onUpdateHorizontalSwipeSensitivity = { coroutineScope.launch { settingsStore.setHorizontalSwipeSensitivity(it) } },
                                onUpdateHoldForSpeedMultiplier = { coroutineScope.launch { settingsStore.setHoldForSpeedMultiplier(it) } },
                                onUpdateDoubleTapSeekSeconds = { coroutineScope.launch { settingsStore.setDoubleTapSeekSeconds(it) } },
                                onUpdateDoubleTapSeekAreaWidth = { coroutineScope.launch { settingsStore.setDoubleTapSeekAreaWidthPercent(it) } },
                                onUpdateDoubleTapLeftAction = { coroutineScope.launch { settingsStore.setDoubleTapLeftAction(it) } },
                                onUpdateDoubleTapCenterAction = { coroutineScope.launch { settingsStore.setDoubleTapCenterAction(it) } },
                                onUpdateDoubleTapRightAction = { coroutineScope.launch { settingsStore.setDoubleTapRightAction(it) } },
                                onUpdateSingleTapCenterGesture = { coroutineScope.launch { settingsStore.setUseSingleTapForCenterGesture(it) } },
                                onUpdateHoldAndDragSubtitles = { coroutineScope.launch { settingsStore.setHoldAndDragSubtitlesEnabled(it) } },
                                onUpdateMediaPreviousAction = { coroutineScope.launch { settingsStore.setMediaControlPreviousAction(it) } },
                                onUpdateMediaPlayPauseAction = { coroutineScope.launch { settingsStore.setMediaControlPlayPauseAction(it) } },
                                onUpdateMediaNextAction = { coroutineScope.launch { settingsStore.setMediaControlNextAction(it) } },
                                onBack = { overlayScreen = ActiveOverlayScreen.SETTINGS }
                            )
                        }
                    }
                }
            }
            "ABOUT" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            AboutScreen(
                                onBack = { overlayScreen = ActiveOverlayScreen.SETTINGS },
                                onShowCapsuleToast = { msg ->
                                    vaultToastEvent = VaultToastEvent(msg, VaultToastType.INFO)
                                }
                            )
                        }
                    }
                }
            }
            "CHANGELOG" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            ChangelogScreen(
                                repository = whatsNewRepository,
                                currentVersion = BuildConfig.VERSION_NAME,
                                onBack = { overlayScreen = ActiveOverlayScreen.SETTINGS }
                            )
                        }
                    }
                }
            }
            "APPEARANCE_SETTINGS" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            AppearanceSettingsScreen(
                                settings = settings,
                                onUpdateThemeMode = {
                                    coroutineScope.launch { settingsStore.setThemeMode(it) }
                                },
                                onUpdateThemePalette = {
                                    coroutineScope.launch { settingsStore.setAppThemePalette(it) }
                                },
                                onUpdateShowFullNames = {
                                    coroutineScope.launch { settingsStore.setShowFullNames(it) }
                                },
                                onUpdateShowNewVideoLabel = {
                                    coroutineScope.launch { settingsStore.setShowNewVideoLabel(it) }
                                },
                                onUpdateNewVideoLabelDaysThreshold = {
                                    coroutineScope.launch { settingsStore.setNewVideoLabelDaysThreshold(it) }
                                },
                                onUpdateShowVideoThumbnails = {
                                    coroutineScope.launch { settingsStore.setShowVideoThumbnails(it) }
                                },
                                onUpdateAppDisguiseMode = { mode ->
                                    coroutineScope.launch { settingsStore.setAppDisguiseMode(mode) }
                                },
                                onShowCapsuleToast = { msg ->
                                    vaultToastEvent = VaultToastEvent(msg, VaultToastType.INFO)
                                },
                                onBack = { overlayScreen = ActiveOverlayScreen.SETTINGS }
                            )
                        }
                    }
                }
            }
            "LIQUID_GLASS_SETTINGS" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            LiquidGlassSettingsScreen(
                                config = liquidGlassConfig,
                                toggleMotionStyle = settings.toggleMotionStyle,
                                onUpdateToggleMotionStyle = { style ->
                                    coroutineScope.launch { settingsStore.setToggleMotionStyle(style) }
                                },
                                onUpdateEnabled = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(enabled = v))
                                    coroutineScope.launch { liquidGlassPrefs.setEnabled(v) }
                                },
                                onUpdateHeaderLiquidGlassEnabled = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(headerLiquidGlassEnabled = v))
                                    coroutineScope.launch { liquidGlassPrefs.setHeaderLiquidGlassEnabled(v) }
                                },
                                onUpdateHdrModeEnabled = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(hdrModeEnabled = v))
                                    coroutineScope.launch { liquidGlassPrefs.setHdrModeEnabled(v) }
                                },
                                onUpdateFrostPercent = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(frostPercent = v))
                                    coroutineScope.launch { liquidGlassPrefs.setFrostPercent(v) }
                                },
                                onUpdateBackdropOpacity = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(backdropOpacity = v))
                                    coroutineScope.launch { liquidGlassPrefs.setBackdropOpacity(v) }
                                },
                                onUpdateRefractionEdgeWidth = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(refractionEdgeWidth = v))
                                    coroutineScope.launch { liquidGlassPrefs.setRefractionEdgeWidth(v) }
                                },
                                onUpdateRefractionStrength = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(refractionStrength = v))
                                    coroutineScope.launch { liquidGlassPrefs.setRefractionStrength(v) }
                                },
                                onUpdateDepthEffect = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(depthEffect = v))
                                    coroutineScope.launch { liquidGlassPrefs.setDepthEffect(v) }
                                },
                                onUpdateChromaticAberration = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(chromaticAberration = v))
                                    coroutineScope.launch { liquidGlassPrefs.setChromaticAberration(v) }
                                },
                                onUpdateVibrancyEnabled = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(vibrancyEnabled = v))
                                    coroutineScope.launch { liquidGlassPrefs.setVibrancyEnabled(v) }
                                },
                                onUpdateSaturation = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(saturation = v))
                                    coroutineScope.launch { liquidGlassPrefs.setSaturation(v) }
                                },
                                onUpdateBrightness = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(brightness = v))
                                    coroutineScope.launch { liquidGlassPrefs.setBrightness(v) }
                                },
                                onUpdateContrast = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(contrast = v))
                                    coroutineScope.launch { liquidGlassPrefs.setContrast(v) }
                                },
                                onUpdateHighlightStyle = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(highlightStyle = v))
                                    coroutineScope.launch { liquidGlassPrefs.setHighlightStyle(v) }
                                },
                                onUpdateHighlightStrength = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(highlightStrength = v))
                                    coroutineScope.launch { liquidGlassPrefs.setHighlightStrength(v) }
                                },
                                onUpdateHighlightWidth = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(highlightWidth = v))
                                    coroutineScope.launch { liquidGlassPrefs.setHighlightWidth(v) }
                                },
                                onUpdateHighlightSoftness = { v ->
                                    onOptimisticGlassConfig(liquidGlassConfig.copy(highlightSoftness = v))
                                    coroutineScope.launch { liquidGlassPrefs.setHighlightSoftness(v) }
                                },
                                onResetToDefault = {
                                    onOptimisticGlassConfig(LiquidGlassConfig.Default)
                                    coroutineScope.launch { liquidGlassPrefs.resetToDefaults() }
                                },
                                onShowCapsuleToast = { msg ->
                                    vaultToastEvent = VaultToastEvent(msg, VaultToastType.INFO)
                                },
                                onBack = { overlayScreen = liquidGlassReturnScreen }
                            )
                        }
                    }
                }
            }
            "PLAYER_SETTINGS" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            PlayerSettingsScreen(
                                settings = settings,
                                onUpdateVideoOrientationMode = {
                                    coroutineScope.launch { settingsStore.setVideoOrientationMode(it) }
                                },
                                onUpdateDecoderPriority = {
                                    coroutineScope.launch { settingsStore.setDecoderPriority(it) }
                                },
                                onUpdateDefaultPlaybackSpeed = {
                                    coroutineScope.launch { settingsStore.setDefaultPlaybackSpeed(it) }
                                },
                                onUpdateResumePlaybackMode = {
                                    coroutineScope.launch { settingsStore.setResumePlaybackMode(it) }
                                },
                                onUpdateBackgroundAudioOrPip = {
                                    coroutineScope.launch { settingsStore.setBackgroundAudioOrPipOnHome(it) }
                                },
                                onUpdateAutoPlayNextEpisode = {
                                    coroutineScope.launch { settingsStore.setAutoPlayNextEpisode(it) }
                                },
                                onUpdateAutoSkipIntro = {
                                    coroutineScope.launch { settingsStore.setAutoSkipIntro(it) }
                                },
                                onUpdateAutoSkipOutro = {
                                    coroutineScope.launch { settingsStore.setAutoSkipOutro(it) }
                                },
                                onUpdateBrightnessMemoryMode = {
                                    coroutineScope.launch { settingsStore.setBrightnessMemoryMode(it) }
                                },
                                onUpdateConfirmBeforeLeaving = {
                                    coroutineScope.launch { settingsStore.setConfirmBeforeLeavingPlayback(it) }
                                },
                                onBack = { overlayScreen = ActiveOverlayScreen.SETTINGS }
                            )
                        }
                    }
                }
            }
            "SETTINGS" -> {
                PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                    ) { paddingValues ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                        ) {
                            SettingsScreen(
                                settings = settings,
                                onOpenAppearanceSettings = { overlayScreen = ActiveOverlayScreen.APPEARANCE_SETTINGS },
                                onOpenLiquidGlassSettings = {
                                    liquidGlassReturnScreen = ActiveOverlayScreen.SETTINGS
                                    overlayScreen = ActiveOverlayScreen.LIQUID_GLASS_SETTINGS
                                },
                                onOpenFolderSettings = { overlayScreen = ActiveOverlayScreen.FOLDER_SETTINGS },
                                onOpenStorageAnalytics = { overlayScreen = ActiveOverlayScreen.STORAGE_ANALYTICS },
                                onOpenPlayerSettings = { overlayScreen = ActiveOverlayScreen.PLAYER_SETTINGS },
                                onOpenGestureSettings = { overlayScreen = ActiveOverlayScreen.GESTURE_SETTINGS },
                                onOpenPrivateFolderSettings = {
                                    privateFolderReturnScreen = ActiveOverlayScreen.SETTINGS
                                    overlayScreen = ActiveOverlayScreen.PRIVATE_FOLDER_SETTINGS
                                },
                                onOpenCodecDiagnostics = { overlayScreen = ActiveOverlayScreen.CODEC_DIAGNOSTICS },
                                onOpenAbout = { overlayScreen = ActiveOverlayScreen.ABOUT },
                                onOpenWhatsNew = { overlayScreen = ActiveOverlayScreen.CHANGELOG },
                                onBack = { overlayScreen = settingsReturnScreen }
                            )
                        }
                    }
                }
            }
            "VAULT" -> {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                )
                            }
                ) { paddingValues ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                    ) {
                        VaultScreen(
                            isUnlocked = isVaultUnlocked,
                            showFallbackPinSheet = showFallbackPinSheet,
                            vaultVideos = vaultVideos,
                            authErrorMessage = vaultAuthError,
                            onRequestBiometricUnlock = { triggerVaultAuthentication() },
                            onFallbackPinAuthenticated = {
                                isVaultUnlocked = true
                                showFallbackPinSheet = false
                                vaultAuthError = null
                            },
                            onDismissFallbackPin = { showFallbackPinSheet = false },
                            onLockVault = {
                                isVaultUnlocked = false
                                showFallbackPinSheet = false
                                isBiometricPromptShowing = false
                            },
                            onOpenSettings = {
                                settingsReturnScreen = ActiveOverlayScreen.VAULT
                                overlayScreen = ActiveOverlayScreen.SETTINGS
                            },
                            onPlayVaultVideo = { vid, list ->
                                launchPlayer(vid, list)
                            },
                            onRestoreToGallery = { vaultVid ->
                                coroutineScope.launch {
                                    val ok = vaultManager.unlockVideo(vaultVid)
                                    if (ok) {
                                        vaultVideos = vaultVideos.filterNot { it.id == vaultVid.id }
                                        refreshAllVideos(autoSeedIfEmpty = false)
                                        vaultToastEvent = VaultToastEvent(
                                            message = "Restored to ${vaultVid.folderName}",
                                            type = VaultToastType.RESTORE
                                        )
                                    } else {
                                        snackbarHostState.showSnackbar("Unable to restore video from Private Vault")
                                    }
                                }
                            },
                            onDeletePermanently = { vaultVid ->
                                coroutineScope.launch {
                                    if (vaultManager.deleteVaultVideoPermanently(vaultVid)) {
                                        vaultVideos = vaultManager.getVaultVideos()
                                        snackbarHostState.showSnackbar("Deleted from Private Vault")
                                    }
                                }
                            },
                            onRestoreVideosBatch = { targets, onProgress, onComplete ->
                                coroutineScope.launch {
                                    val total = targets.size
                                    var restoredCount = 0
                                    withContext(Dispatchers.IO) {
                                        targets.forEachIndexed { index, vaultVid ->
                                            if (vaultManager.unlockVideo(vaultVid)) {
                                                restoredCount++
                                            }
                                            val done = index + 1
                                            withContext(Dispatchers.Main) {
                                                onProgress(done, total)
                                            }
                                        }
                                    }
                                    vaultVideos = vaultManager.getVaultVideos()
                                    if (restoredCount > 0) {
                                        refreshAllVideos(autoSeedIfEmpty = false)
                                        val msg = if (restoredCount == 1 && total == 1) {
                                            "Restored to ${targets.first().folderName}"
                                        } else {
                                            "Restored $restoredCount of $total videos"
                                        }
                                        vaultToastEvent = VaultToastEvent(
                                            message = msg,
                                            type = VaultToastType.RESTORE
                                        )
                                    } else {
                                        snackbarHostState.showSnackbar("Unable to restore selected videos")
                                    }
                                    onComplete()
                                }
                            },
                            onDeleteVideosBatch = { targets, onProgress, onComplete ->
                                coroutineScope.launch {
                                    val total = targets.size
                                    var deletedCount = 0
                                    withContext(Dispatchers.IO) {
                                        targets.forEachIndexed { index, vaultVid ->
                                            if (vaultManager.deleteVaultVideoPermanently(vaultVid)) {
                                                deletedCount++
                                            }
                                            val done = index + 1
                                            withContext(Dispatchers.Main) {
                                                onProgress(done, total)
                                            }
                                        }
                                    }
                                    vaultVideos = vaultManager.getVaultVideos()
                                    val msg = if (deletedCount == 1 && total == 1) {
                                        "Deleted 1 video permanently"
                                    } else if (deletedCount > 0) {
                                        "Deleted $deletedCount of $total videos permanently"
                                    } else {
                                        "Unable to delete selected videos"
                                    }
                                    snackbarHostState.showSnackbar(msg)
                                    onComplete()
                                }
                            },
                            isBiometricPromptShowing = isBiometricPromptShowing,
                            isBiometricUnlockEnabled = settings.biometricVaultLockEnabled,
                            onVaultPinSavedRecord = { encryptedRecord ->
                                coroutineScope.launch {
                                    settingsStore.saveEncryptedVaultPinRecord(encryptedRecord)
                                }
                            },
                            onLeaveVault = {
                                val stayingInVaultSession = activePlayingVideo?.isVaultItem == true ||
                                    isSettingsOverlay(overlayScreen)
                                if (!stayingInVaultSession) {
                                    isVaultUnlocked = false
                                    showFallbackPinSheet = false
                                    isBiometricPromptShowing = false
                                }
                            },
                            isSecureFolderSettingsHidden = settings.hideSecureFolderSettings,
                            onOpenPrivateFolderSettings = {
                                privateFolderReturnScreen = ActiveOverlayScreen.VAULT
                                overlayScreen = ActiveOverlayScreen.PRIVATE_FOLDER_SETTINGS
                            },
                            onUnhideSecureFolderSettings = {
                                coroutineScope.launch {
                                    settingsStore.setHideSecureFolderSettings(false)
                                    vaultToastEvent = VaultToastEvent(
                                        message = "Private Vault Settings restored",
                                        type = VaultToastType.INFO
                                    )
                                }
                            },
                            availableLibraryVideos = allVideos.filterNot { it.isVaultItem },
                            onImportVideosToVault = { selectedVideos ->
                                moveVideosToVaultBatch(selectedVideos)
                            },
                            onBack = {
                                val target = vaultReturnScreen
                                vaultReturnScreen = ActiveOverlayScreen.NONE
                                overlayScreen = target
                            }
                        )
                    }
                }
            }
            else -> {
                val isTvMode = remember(activity) { isAndroidTvMode(activity) }
                if (isTvMode) {
                    TvHomeScreen(
                        videos = allVideos,
                        folders = folders,
                        settings = settings,
                        playbackProgress = playbackProgress,
                        searchQuery = searchQuery,
                        hasMediaPermission = hasMediaPermission,
                        isLoading = isScanning,
                        hasLoadedOnce = hasLoadedOnce,
                        onRequestPermission = { permissionLauncher.launch(requiredPermission) },
                        onSearchQueryChange = { searchQuery = it },
                        onOpenSettings = {
                            settingsReturnScreen = ActiveOverlayScreen.NONE
                            overlayScreen = ActiveOverlayScreen.SETTINGS
                        },
                        onOpenWifiTransfer = {
                            showWifiTransferSheet = true
                        },
                        onPlayVideo = { vid, list ->
                            openVideoOrMovieDetail(
                                video = vid,
                                playlist = list,
                                returnScreen = ActiveOverlayScreen.NONE,
                                source = "tv_home"
                            )
                        },
                        onOpenMovieDetails = { vid, list ->
                            movieDetailTargetVideo = vid
                            movieDetailPlaylist = list
                            movieDetailReturnScreen = ActiveOverlayScreen.NONE
                            overlayScreen = ActiveOverlayScreen.MOVIE_DETAIL
                        },
                        onResumeContinueWatching = { vid ->
                            openVideoOrMovieDetail(
                                video = vid,
                                playlist = allVideos,
                                returnScreen = ActiveOverlayScreen.NONE,
                                forceResumeIfPlayer = true,
                                source = "tv_continue_watching"
                            )
                        }
                    )
                } else {
                val mainSurfaceColor = if (palette.isDark) Color(0xFF0A1124) else Color(0xFFF2F6FD)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(mainSurfaceColor)
                ) {
                    PastelMeshBackground(modifier = Modifier.fillMaxSize()) {
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            snackbarHost = {
                                LiquidGlassCapsuleSnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier
                                        .windowInsetsPadding(WindowInsets.navigationBars)
                                        .padding(bottom = 112.dp)
                                )
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                            val isDrilledInSubFolder = selectedTab == MainNavTab.HOME && (
                                (settings.viewMode == LibraryViewMode.TREE && currentTreePath.trim('/').isNotEmpty()) ||
                                    (settings.viewMode == LibraryViewMode.FOLDER && selectedFlatFolderPath != null)
                                )
                            BackHandler(enabled = selectedVideoIds.isEmpty() && isDrilledInSubFolder) {
                                if (settings.viewMode == LibraryViewMode.TREE && currentTreePath.trim('/').isNotEmpty()) {
                                    val cur = currentTreePath.trim('/')
                                    if (folderReturnOverlayScreen == ActiveOverlayScreen.STORAGE_ANALYTICS &&
                                        cur == openedAnalyticsTreePath
                                    ) {
                                        pendingAnalyticsReturnCleanup = true
                                        overlayScreen = ActiveOverlayScreen.STORAGE_ANALYTICS
                                    } else {
                                        currentTreePath = DirectoryTreeBuilder.getParentPath(currentTreePath)
                                    }
                                } else if (settings.viewMode == LibraryViewMode.FOLDER && selectedFlatFolderPath != null) {
                                    val cur = selectedFlatFolderPath
                                    if (folderReturnOverlayScreen == ActiveOverlayScreen.STORAGE_ANALYTICS &&
                                        cur == openedAnalyticsTreePath
                                    ) {
                                        pendingAnalyticsReturnCleanup = true
                                        overlayScreen = ActiveOverlayScreen.STORAGE_ANALYTICS
                                    } else {
                                        selectedFlatFolderPath = null
                                    }
                                }
                            }
                            BackHandler(enabled = selectedVideoIds.isEmpty() && !isDrilledInSubFolder && selectedTab != MainNavTab.HOME) {
                                if (selectedTab == MainNavTab.ALL_VIDEOS &&
                                    libraryReturnOverlayScreen == ActiveOverlayScreen.STORAGE_ANALYTICS
                                ) {
                                    pendingAnalyticsReturnCleanup = true
                                    overlayScreen = ActiveOverlayScreen.STORAGE_ANALYTICS
                                } else {
                                    selectedTab = MainNavTab.HOME
                                }
                            }

                            HomeScreen(
                                selectedTab = selectedTab,
                                videos = allVideos,
                                folders = folders,
                                directoryRoot = directoryRoot,
                                currentTreePath = currentTreePath,
                                selectedFlatFolderPath = selectedFlatFolderPath,
                                settings = settings,
                                playbackProgress = playbackProgress,
                                searchQuery = searchQuery,
                                hasMediaPermission = hasMediaPermission,
                                isLoading = isScanning,
                                hasLoadedOnce = hasLoadedOnce,
                                selectedIds = selectedVideoIds,
                                onToggleVideoSelection = { video ->
                                    selectedVideoIds = if (video.id in selectedVideoIds) {
                                        selectedVideoIds - video.id
                                    } else {
                                        selectedVideoIds + video.id
                                    }
                                },
                                onToggleFolderSelection = { folderVideos ->
                                    val folderVideoIds = folderVideos.map { it.id }.toSet()
                                    if (folderVideoIds.isNotEmpty()) {
                                        val allSelected = folderVideoIds.all { it in selectedVideoIds }
                                        selectedVideoIds = if (allSelected) {
                                            selectedVideoIds - folderVideoIds
                                        } else {
                                            selectedVideoIds + folderVideoIds
                                        }
                                    }
                                },
                                onClearSelection = { selectedVideoIds = emptySet() },
                                onSelectAllInView = { viewVideos ->
                                    selectedVideoIds = selectedVideoIds + viewVideos.map { it.id }
                                },
                                onInvertSelectionInView = { viewVideos ->
                                    val viewIds = viewVideos.map { it.id }.toSet()
                                    val keptOutside = selectedVideoIds - viewIds
                                    val invertedInView = viewIds - selectedVideoIds
                                    selectedVideoIds = keptOutside + invertedInView
                                },
                                onPlaySelected = {
                                    if (selectedVideos.isNotEmpty()) {
                                        val batch = selectedVideos
                                        selectedVideoIds = emptySet()
                                        launchPlayer(batch.first(), batch)
                                    }
                                },
                                onOpenMediaInfo = { target ->
                                    mediaInfoTargetVideo = target
                                    mediaInfoReturnScreen = ActiveOverlayScreen.NONE
                                    overlayScreen = ActiveOverlayScreen.MEDIA_INFO
                                },
                                onOpenMovieDetails = { target ->
                                    movieDetailTargetVideo = target
                                    movieDetailPlaylist = allVideos
                                    movieDetailReturnScreen = ActiveOverlayScreen.NONE
                                    overlayScreen = ActiveOverlayScreen.MOVIE_DETAIL
                                },
                                onToggleIgnoreMetadata = { target, ignore ->
                                    coroutineScope.launch {
                                        settingsStore.setVideoMetadataIgnored(target.id, ignore)
                                        vaultToastEvent = VaultToastEvent(
                                            if (ignore) "Metadata lookup ignored for video"
                                            else "Video treated as movie for metadata",
                                            VaultToastType.INFO
                                        )
                                    }
                                },
                                onShareSelected = {
                                    shareVideos(selectedVideos)
                                },
                                onRequestPermission = { permissionLauncher.launch(requiredPermission) },
                                onSearchQueryChange = { searchQuery = it },
                                onOpenSortSheet = { showSortOptionsSheet = true },
                                onOpenVault = {
                                    vaultReturnScreen = ActiveOverlayScreen.NONE
                                    overlayScreen = ActiveOverlayScreen.VAULT
                                    if (!isVaultUnlocked &&
                                        settings.biometricVaultLockEnabled &&
                                        BiometricAuth.hasCustomVaultPin(activity)
                                    ) {
                                        triggerVaultAuthentication()
                                    }
                                },
                                onOpenSettings = {
                                    settingsReturnScreen = ActiveOverlayScreen.NONE
                                    overlayScreen = ActiveOverlayScreen.SETTINGS
                                },
                                onMarkAllAsSeen = { markAllVideosAsSeen() },
                                onNavigateToTreePath = { path -> currentTreePath = path.trim('/') },
                                onNavigateUpTree = {
                                    val cur = currentTreePath.trim('/')
                                    if (cur.isNotEmpty() &&
                                        folderReturnOverlayScreen == ActiveOverlayScreen.STORAGE_ANALYTICS &&
                                        cur == openedAnalyticsTreePath
                                    ) {
                                        pendingAnalyticsReturnCleanup = true
                                        overlayScreen = ActiveOverlayScreen.STORAGE_ANALYTICS
                                    } else {
                                        currentTreePath = if (cur.isNotEmpty()) {
                                            DirectoryTreeBuilder.getParentPath(currentTreePath)
                                        } else {
                                            ""
                                        }
                                    }
                                },
                                onSelectFlatFolder = { path ->
                                    val prev = selectedFlatFolderPath
                                    if (path == null &&
                                        folderReturnOverlayScreen == ActiveOverlayScreen.STORAGE_ANALYTICS &&
                                        prev == openedAnalyticsTreePath
                                    ) {
                                        pendingAnalyticsReturnCleanup = true
                                        overlayScreen = ActiveOverlayScreen.STORAGE_ANALYTICS
                                    } else {
                                        selectedFlatFolderPath = path
                                    }
                                },
                                canNavigateBackToParent = libraryReturnOverlayScreen == ActiveOverlayScreen.STORAGE_ANALYTICS,
                                onNavigateBackToParent = {
                                    if (libraryReturnOverlayScreen == ActiveOverlayScreen.STORAGE_ANALYTICS) {
                                        pendingAnalyticsReturnCleanup = true
                                        overlayScreen = ActiveOverlayScreen.STORAGE_ANALYTICS
                                    }
                                },
                                onPlayVideo = { vid, list ->
                                    openVideoOrMovieDetail(
                                        video = vid,
                                        playlist = list,
                                        returnScreen = ActiveOverlayScreen.NONE,
                                        source = "folder_or_list"
                                    )
                                },
                                onPlayVideoNow = { vid, list ->
                                    launchPlayer(vid, list)
                                },
                                onResumeLastPlayed = {
                                    val lastUri = settings.lastPlayedVideoUri
                                    val target = playbackProgress.findLastPlayedVideo(allVideos)
                                        ?: allVideos.find { it.uri.toString() == lastUri }
                                        ?: allVideos.firstOrNull()
                                    if (target != null) {
                                        launchPlayer(target, allVideos, forceResumeOnStart = true)
                                    }
                                },
                                onMoveToVault = { vid ->
                                    pendingVaultConfirmationVideos = listOf(vid)
                                },
                                onRenameVideo = { vid, newBase -> renamePublicVideo(vid, newBase) },
                                onDeleteVideo = { vid ->
                                    pendingDeleteVideos = listOf(vid)
                                },
                                onGenerateSampleVideos = {
                                    coroutineScope.launch {
                                        isScanning = true
                                        val count = videoRepository.generateSampleVideosInMediaStore()
                                        refreshAllVideos(autoSeedIfEmpty = false)
                                        if (count > 0) {
                                            snackbarHostState.showSnackbar("Loaded $count sample videos")
                                        }
                                    }
                                },
                                onRefreshLibrary = {
                                    ThumbnailCacheManager.invalidateFailedAndMemoryCache(activity.applicationContext)
                                    refreshAllVideos(autoSeedIfEmpty = false)
                                },
                                onVideosUpdatedFromPullRefresh = { refreshedList ->
                                    mountedStorageVolumes = discoverMountedStorageVolumes(activity)
                                    allVideos = refreshedList
                                    coroutineScope.launch {
                                        vaultVideos = vaultManager.getVaultVideos()
                                    }
                                },
                                mountedStorageVolumes = mountedStorageVolumes,
                                selectedStorageVolumeId = selectedStorageVolumeId,
                                onSelectStorageVolume = { volId ->
                                    selectedStorageVolumeId = volId
                                    currentTreePath = ""
                                },
                                selectedQuickFilter = selectedQuickFilter,
                                onSelectQuickFilter = { selectedQuickFilter = it },
                                onResumeContinueWatching = { vid ->
                                    openVideoOrMovieDetail(
                                        video = vid,
                                        playlist = allVideos,
                                        returnScreen = ActiveOverlayScreen.NONE,
                                        forceResumeIfPlayer = true,
                                        source = "continue_watching"
                                    )
                                },
                                onDismissContinueWatching = { vid ->
                                    coroutineScope.launch {
                                        playbackProgressStore.clearProgress(vid)
                                        settingsStore.clearVideoPlaybackPosition(vid.id)
                                        playbackMemoryRepository.clearResumePosition(vid.id, vid.uri.toString())
                                    }
                                },
                                onToggleGroupSeries = { enabled ->
                                    coroutineScope.launch {
                                        settingsStore.setGroupSeriesEnabled(enabled)
                                    }
                                },
                                onOpenNetworkStream = {
                                    showNetworkStreamDialog = true
                                },
                                onOpenWifiTransfer = {
                                    showWifiTransferSheet = true
                                },
                                onPlayEpisodeWithResume = { vid, list, forceResume ->
                                    val latestSettings = currentSettings
                                    val detection = runCatching { MovieDetectionEngine.evaluate(vid, latestSettings) }.getOrNull()
                                    val isHardExcluded = MovieDetectionEngine.isHardExcludedCapture(vid)
                                    val isInPriorityMovieFolder = MovieDetectionEngine.isInsidePriorityMovieFolder(vid)
                                    val isExplicitlyIgnored = vid.id in latestSettings.ignoredMetadataVideoIds &&
                                        vid.id !in latestSettings.manualMovieVideoIds
                                    val isExplicitlyExcludedFolder = detection?.isExcluded == true
                                    val shouldOpenDetail = detection?.isEligible == true &&
                                        (detection.isDirectPriorityFolder || detection.isManuallyOverridden)
                                    val routeTarget = if (shouldOpenDetail) "MovieDetailScreen" else "VideoPlayerScreen"
                                    val callerSuffix = if (!shouldOpenDetail && isInPriorityMovieFolder && !isHardExcluded) {
                                        val callerTrace = Throwable().stackTrace
                                            .drop(1)
                                            .filter { it.className.startsWith("com.istiak.auraplayer") }
                                            .take(8)
                                            .joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                                        " caller=[$callerTrace]"
                                    } else {
                                        ""
                                    }
                                    android.util.Log.i(
                                        "AuraMovieRoute",
                                        "videoId=${vid.id} title=${vid.displayName.ifBlank { vid.title }} source=series_sheet durationMs=${vid.durationMs} folder=${vid.folderName} rel=${vid.relativePath} inMovies=$isInPriorityMovieFolder hardExcluded=$isHardExcluded ignored=$isExplicitlyIgnored excluded=$isExplicitlyExcludedFolder mode=${latestSettings.movieMetadataMode.name} reason=\"${detection?.reason.orEmpty()}\" target=$routeTarget$callerSuffix"
                                    )
                                    if (shouldOpenDetail) {
                                        activePlayingVideo = null
                                        movieDetailTargetVideo = vid
                                        movieDetailPlaylist = list
                                        movieDetailReturnScreen = ActiveOverlayScreen.NONE
                                        overlayScreen = ActiveOverlayScreen.MOVIE_DETAIL
                                    } else {
                                        launchPlayer(
                                            video = vid,
                                            playlist = list,
                                            forceResumeOnStart = forceResume,
                                            launchSource = "onPlayEpisodeWithResume"
                                        )
                                    }
                                }
                            )

                            // Innermost root BackHandler for multi-select priority
                            BackHandler(enabled = selectedVideoIds.isNotEmpty()) {
                                selectedVideoIds = emptySet()
                            }

                            // Ultra-soft bottom ambient edge scrim behind the floating pill & Play FAB
                            val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(navBarBottomPadding + 28.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                MaterialTheme.colorScheme.background.copy(alpha = 0.72f)
                                            )
                                        )
                                    )
                            )

                            // Swap bottom bar: FloatingSelectionActionDock during multi-select, else LiquidGlassBottomNavPill
                            if (selectedVideoIds.isNotEmpty()) {
                                FloatingSelectionActionDock(
                                    selectedCount = selectedVideoIds.size,
                                    onMoveClick = { folderPickerMode = FolderPickerMode.MOVE },
                                    onCopyClick = { folderPickerMode = FolderPickerMode.COPY },
                                    onRenameClick = {
                                        val single = selectedVideos.firstOrNull()
                                        if (single != null && selectedVideos.size == 1) {
                                            multiRenameTargetVideo = single
                                        }
                                    },
                                    onAddToPlaylistClick = { showAddToPlaylistSheet = true },
                                    onMoveToVaultClick = {
                                        val batch = selectedVideos
                                        if (batch.isNotEmpty()) {
                                            pendingVaultConfirmationVideos = batch
                                        }
                                    },
                                    onDeleteClick = {
                                        val batch = selectedVideos
                                        if (batch.isNotEmpty()) {
                                            pendingDeleteVideos = batch
                                        }
                                    },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            } else {
                                LiquidGlassBottomNavPill(
                                    selectedTab = selectedTab,
                                    onSelectTab = { tab ->
                                        libraryReturnOverlayScreen = ActiveOverlayScreen.NONE
                                        folderReturnOverlayScreen = ActiveOverlayScreen.NONE
                                        openedAnalyticsTreePath = null
                                        pendingAnalyticsReturnCleanup = false
                                        if (tab == MainNavTab.HOME && selectedTab == MainNavTab.HOME) {
                                            currentTreePath = ""
                                            selectedFlatFolderPath = null
                                        }
                                        selectedTab = tab
                                        if (tab != MainNavTab.HOME) {
                                            currentTreePath = ""
                                            selectedFlatFolderPath = null
                                        }
                                    },
                                    showResumeButton = allVideos.isNotEmpty(),
                                    onResumeLastPlayed = {
                                        val lastUri = settings.lastPlayedVideoUri
                                        val target = playbackProgress.findLastPlayedVideo(allVideos)
                                            ?: allVideos.find { it.uri.toString() == lastUri }
                                            ?: allVideos.firstOrNull()
                                        if (target != null) {
                                            launchPlayer(target, allVideos, forceResumeOnStart = true)
                                        }
                                    },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }

                    if (showSortOptionsSheet) {
                        SortOptionsDialog(
                            settings = settings,
                            onApplyOptions = { sortField, sortAsc, viewMode, layoutMode, fields, lengthOverThumb, showHidden, recognizeNoMedia ->
                                val viewModeChanged = viewMode != settings.viewMode
                                coroutineScope.launch {
                                    settingsStore.applySortViewOptions(
                                        sortField = sortField,
                                        sortAscending = sortAsc,
                                        viewMode = viewMode,
                                        layoutMode = layoutMode,
                                        enabledFields = fields,
                                        displayLengthOverThumbnail = lengthOverThumb,
                                        showHiddenFolders = showHidden,
                                        recognizeNoMedia = recognizeNoMedia
                                    )
                                }
                                if (viewModeChanged) {
                                    currentTreePath = ""
                                    selectedFlatFolderPath = null
                                }
                            },
                            onDismiss = { showSortOptionsSheet = false }
                        )
                    }

                    if (folderPickerMode != null) {
                        val mode = folderPickerMode!!
                        val targetVideos = selectedVideos
                        SelectFolderDialog(
                            actionLabel = if (mode == FolderPickerMode.MOVE) "Move" else "Copy",
                            itemCount = targetVideos.size.coerceAtLeast(1),
                            allDirectories = availableStorageDirs,
                            sourceRelativePaths = if (mode == FolderPickerMode.MOVE) {
                                targetVideos.map { it.relativePath }.toSet()
                            } else {
                                emptySet()
                            },
                            onCreateFolder = { createdPath ->
                                extraCreatedFolders = extraCreatedFolders + createdPath
                            },
                            onSelectFolder = { destinationPath ->
                                val cleanDestPath = destinationPath.trim().trim('/')
                                val destFolderName = cleanDestPath.substringAfterLast('/', cleanDestPath)
                                val isMove = mode == FolderPickerMode.MOVE
                                val targetVolumeId = selectedStorageVolumeId
                                folderPickerMode = null
                                selectedVideoIds = emptySet()

                                coroutineScope.launch {
                                    fileTransferProgress = FileTransferProgressState(
                                        isMove = isMove,
                                        destinationFolderName = destFolderName,
                                        completedCount = 0,
                                        totalCount = targetVideos.size.coerceAtLeast(1),
                                        currentFileName = targetVideos.firstOrNull()?.displayName.orEmpty(),
                                        progressFraction = 0f
                                    )
                                    showFileTransferProgressUi = false
                                    val revealProgressJob = launch {
                                        delay(300L)
                                        if (fileTransferProgress != null) {
                                            showFileTransferProgressUi = true
                                        }
                                    }

                                    val result = try {
                                        val progressCallback: (Int, Int, String, Float) -> Unit =
                                            { done, total, fileName, fraction ->
                                                coroutineScope.launch(Dispatchers.Main) {
                                                    fileTransferProgress = FileTransferProgressState(
                                                        isMove = isMove,
                                                        destinationFolderName = destFolderName,
                                                        completedCount = done,
                                                        totalCount = total,
                                                        currentFileName = fileName,
                                                        progressFraction = fraction
                                                    )
                                                }
                                            }
                                        if (isMove) {
                                            videoRepository.moveVideosToFolder(
                                                videos = targetVideos,
                                                targetRelativePath = cleanDestPath,
                                                targetVolumeId = targetVolumeId,
                                                onProgress = progressCallback
                                            )
                                        } else {
                                            videoRepository.copyVideosToFolder(
                                                videos = targetVideos,
                                                targetRelativePath = cleanDestPath,
                                                targetVolumeId = targetVolumeId,
                                                onProgress = progressCallback
                                            )
                                        }
                                    } finally {
                                        revealProgressJob.cancel()
                                        showFileTransferProgressUi = false
                                        fileTransferProgress = null
                                    }

                                    when (result) {
                                        is BatchFileOperationResult.Completed -> {
                                            if (cleanDestPath.isNotEmpty()) {
                                                extraCreatedFolders = extraCreatedFolders + cleanDestPath
                                            }
                                            // Immediate optimistic in-memory update so destination folder
                                            // displays the moved/copied videos with zero delay
                                            if (isMove && result.updatedVideosByOriginalId.isNotEmpty()) {
                                                val optimisticList = allVideos.map { existing ->
                                                    result.updatedVideosByOriginalId[existing.id] ?: existing
                                                }
                                                allVideos = videoRepository.filterAndSortVideos(
                                                    videos = optimisticList,
                                                    sortField = settings.sortField,
                                                    sortAscending = settings.sortAscending,
                                                    searchQuery = searchQuery
                                                )
                                            } else if (!isMove && result.createdVideos.isNotEmpty()) {
                                                val existingIds = allVideos.map { it.id }.toSet()
                                                val newItems = result.createdVideos.filterNot { it.id in existingIds }
                                                if (newItems.isNotEmpty()) {
                                                    allVideos = videoRepository.filterAndSortVideos(
                                                        videos = allVideos + newItems,
                                                        sortField = settings.sortField,
                                                        sortAscending = settings.sortAscending,
                                                        searchQuery = searchQuery
                                                    )
                                                }
                                            }

                                            val verb = if (isMove) "Moved" else "Copied"
                                            vaultToastEvent = VaultToastEvent(
                                                message = "$verb to $destFolderName",
                                                type = VaultToastType.INFO
                                            )

                                            // Lightweight background MediaStore sync after MediaScanner settles
                                            val movedOldPaths = if (isMove) {
                                                targetVideos.mapNotNull { it.filePath?.takeIf { p -> p.isNotBlank() } }.toSet()
                                            } else {
                                                emptySet()
                                            }
                                            launch {
                                                delay(450L)
                                                syncLibraryAfterFileTransfer(
                                                    optimisticMovesByOriginalId = if (isMove) result.updatedVideosByOriginalId else emptyMap(),
                                                    movedOldPaths = movedOldPaths
                                                )
                                            }
                                        }
                                        is BatchFileOperationResult.RequiresDeleteConfirmation -> {
                                            if (cleanDestPath.isNotEmpty()) {
                                                extraCreatedFolders = extraCreatedFolders + cleanDestPath
                                            }
                                            if (isMove && result.updatedVideosByOriginalId.isNotEmpty()) {
                                                val optimisticList = allVideos.map { existing ->
                                                    result.updatedVideosByOriginalId[existing.id] ?: existing
                                                }
                                                allVideos = videoRepository.filterAndSortVideos(
                                                    videos = optimisticList,
                                                    sortField = settings.sortField,
                                                    sortAscending = settings.sortAscending,
                                                    searchQuery = searchQuery
                                                )
                                            }
                                            deleteRequestLauncher.launch(
                                                IntentSenderRequest.Builder(result.deleteIntentSender).build()
                                            )
                                        }
                                        is BatchFileOperationResult.Error -> {
                                            snackbarHostState.showSnackbar(result.message)
                                        }
                                    }
                                }
                            },
                            onDismiss = { folderPickerMode = null }
                        )
                    }

                    if (multiRenameTargetVideo != null) {
                        val target = multiRenameTargetVideo!!
                        RenameFileDialog(
                            video = target,
                            onDismiss = { multiRenameTargetVideo = null },
                            onConfirmRename = { newBaseName ->
                                multiRenameTargetVideo = null
                                selectedVideoIds = emptySet()
                                renamePublicVideo(target, newBaseName)
                            }
                        )
                    }

                    if (showAddToPlaylistSheet) {
                        val targetIds = selectedVideoIds.toList()
                        AddToPlaylistSheet(
                            videoCount = targetIds.size,
                            playlists = playlists,
                            onCreatePlaylist = { name ->
                                coroutineScope.launch {
                                    playlistRepository.createPlaylist(name)
                                }
                            },
                            onAddVideosToPlaylists = { chosenPlaylistIds ->
                                showAddToPlaylistSheet = false
                                selectedVideoIds = emptySet()
                                coroutineScope.launch {
                                    playlistRepository.addVideosToPlaylists(chosenPlaylistIds, targetIds)
                                    snackbarHostState.showSnackbar(
                                        "Added ${targetIds.size} video(s) to ${chosenPlaylistIds.size} playlist(s)"
                                    )
                                }
                            },
                            onDismiss = { showAddToPlaylistSheet = false }
                        )
                    }
                    }
                }
                }
            }
        }
    }

        // Floating Liquid Glass Progress Indicator (shown only when cross-volume move/copy > 300ms)
        LiquidGlassFileTransferProgressPill(
            visible = showFileTransferProgressUi && fileTransferProgress != null,
            state = fileTransferProgress,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 22.dp)
        )

        // Floating Capsule Toast Pill for Private Vault & File Move/Copy Confirmations
        VaultNotificationPill(
            event = vaultToastEvent,
            onDismiss = { vaultToastEvent = null },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        if (pendingDeleteVideos.isNotEmpty()) {
            val targets = pendingDeleteVideos
            DeleteConfirmationDialog(
                videos = targets,
                onConfirm = {
                    coroutineScope.launch {
                        withContext(Dispatchers.Main) {
                            pendingDeleteVideos = emptyList()
                            val targetIds = targets.map { it.id }.toSet()
                            selectedVideoIds = selectedVideoIds - targetIds
                        }
                        runCatching {
                            deletePublicVideos(targets)
                        }
                    }
                },
                onDismiss = { pendingDeleteVideos = emptyList() }
            )
        }

        if (pendingVaultConfirmationVideos.isNotEmpty()) {
            val targets = pendingVaultConfirmationVideos
            MoveToVaultConfirmationDialog(
                videos = targets,
                onConfirm = {
                    pendingVaultConfirmationVideos = emptyList()
                    val targetIds = targets.map { it.id }.toSet()
                    selectedVideoIds = selectedVideoIds - targetIds
                    if (targets.size == 1) {
                        moveVideoToVault(targets.first())
                    } else {
                        moveVideosToVaultBatch(targets)
                    }
                },
                onDismiss = { pendingVaultConfirmationVideos = emptyList() }
            )
        }

        if (showAllFilesAccessDialog) {
            AlertDialog(
                onDismissRequest = { dismissAllFilesDialogAndFallbackToMediaPermission() },
                shape = RoundedCornerShape(24.dp),
                containerColor = palette.sheetBackground,
                titleContentColor = palette.primaryText,
                textContentColor = palette.secondaryText,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                },
                title = {
                    Text(
                        text = "Allow All Files Access",
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "All files access is required for instant Private Vault locking and folder operations (Move, Copy, Rename) without system prompts.",
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showAllFilesAccessDialog = false
                            pendingStartupAllFilesReturn = true
                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:${activity.packageName}")
                                )
                            } else {
                                vaultManager.createManageAllFilesAccessIntent()
                            }
                            startupAllFilesAccessLauncher.launch(intent)
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("grant_all_files_access_button")
                    ) {
                        Text(
                            text = "Grant Permission",
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { dismissAllFilesDialogAndFallbackToMediaPermission() },
                        modifier = Modifier.testTag("dismiss_all_files_access_button")
                    ) {
                        Text("Not Now", color = palette.secondaryText)
                    }
                },
                modifier = Modifier.testTag("all_files_access_dialog")
            )
        }

        if (showNetworkStreamDialog) {
            NetworkStreamDialog(
                streamHistoryRepository = streamHistoryRepository,
                onDismiss = { showNetworkStreamDialog = false },
                onPlayStream = { streamUrl -> launchNetworkStream(streamUrl) }
            )
        }

        if (showWifiTransferSheet) {
            WifiTransferSheet(
                onDismiss = {
                    showWifiTransferSheet = false
                    refreshAllVideos(autoSeedIfEmpty = false)
                },
                onPlayReceivedVideo = { video ->
                    showWifiTransferSheet = false
                    refreshAllVideos(autoSeedIfEmpty = false)
                    launchPlayer(video, listOf(video) + allVideos, forceResumeOnStart = false)
                },
                onServerStopped = {
                    refreshAllVideos(autoSeedIfEmpty = false)
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("Wi-Fi Transfer server stopped")
                    }
                }
            )
        }

        if (showWhatsNewDialog) {
            WhatsNewDialog(
                repository = whatsNewRepository,
                currentVersion = BuildConfig.VERSION_NAME,
                onDismiss = {
                    whatsNewRepository.markChangelogSeen(BuildConfig.VERSION_NAME)
                    showWhatsNewDialog = false
                }
            )
        }

        if (!showWhatsNewDialog && showUpdateBottomSheet && startupUpdateRelease != null) {
            val activeRelease = startupUpdateRelease!!
            LiquidGlassUpdateDialog(
                release = activeRelease,
                updateManager = appUpdateManager,
                onLater = {
                    showUpdateBottomSheet = false
                    startupUpdateRelease = null
                    appUpdateManager.cancelUpdateNotification()
                    coroutineScope.launch {
                        settingsStore.setDismissedUpdateVersion(activeRelease.tagName)
                    }
                },
                onDownloadStarted = {
                    appUpdateManager.cancelUpdateNotification()
                }
            )
        }

        AnimatedVisibility(
            visible = showSplash,
            enter = fadeIn(animationSpec = snap()),
            exit = fadeOut(animationSpec = tween(durationMillis = 280)) +
                scaleOut(targetScale = 1.03f, animationSpec = tween(durationMillis = 280))
        ) {
            SplashScreen(
                isReadyToDismiss = hasLoadedOnce || !hasMediaPermission,
                onSplashFinished = { showSplash = false }
            )
        }
    }
}

@Composable
private fun LiquidGlassFileTransferProgressPill(
    visible: Boolean,
    state: FileTransferProgressState?,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val primary = colorScheme.primary
    val pillShape = RoundedCornerShape(22.dp)

    AnimatedVisibility(
        visible = visible && state != null,
        enter = fadeIn(animationSpec = tween(180)) +
            slideInVertically(animationSpec = tween(220)) { it / 2 },
        exit = fadeOut(animationSpec = tween(160)) +
            slideOutVertically(animationSpec = tween(180)) { it / 2 },
        modifier = modifier
    ) {
        val current = state ?: return@AnimatedVisibility
        val actionVerb = if (current.isMove) "Moving" else "Copying"
        val pct = (current.progressFraction.coerceIn(0f, 1f) * 100f).toInt()

        Surface(
            shape = pillShape,
            color = colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = pillShape,
                    ambientColor = primary.copy(alpha = 0.22f),
                    spotColor = primary.copy(alpha = 0.26f)
                )
                .clip(pillShape)
                .border(
                    width = 1.dp,
                    color = primary.copy(alpha = 0.25f),
                    shape = pillShape
                )
                .testTag("file_transfer_progress_pill")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(primary.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DriveFileMove,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$actionVerb to ${current.destinationFolderName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (current.currentFileName.isNotBlank()) {
                            Text(
                                text = if (current.totalCount > 1) {
                                    "${(current.completedCount + 1).coerceAtMost(current.totalCount)}/${current.totalCount} • ${current.currentFileName}"
                                } else {
                                    current.currentFileName
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelMedium,
                        color = primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { current.progressFraction.coerceIn(0f, 1f) },
                    color = primary,
                    trackColor = primary.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassCapsuleSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val currentData = hostState.currentSnackbarData
    var lastVisibleData by remember { mutableStateOf<SnackbarData?>(null) }
    if (currentData != null) {
        lastVisibleData = currentData
    }

    LaunchedEffect(currentData) {
        if (currentData != null) {
            val timeoutMs = when (currentData.visuals.duration) {
                SnackbarDuration.Short -> 2600L
                SnackbarDuration.Long -> 5000L
                SnackbarDuration.Indefinite -> null
            }
            if (timeoutMs != null) {
                delay(timeoutMs)
                currentData.dismiss()
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        AnimatedVisibility(
            visible = currentData != null,
            enter = fadeIn(animationSpec = tween(durationMillis = 220)) +
                slideInVertically(
                    animationSpec = tween(durationMillis = 240),
                    initialOffsetY = { it / 2 }
                ) +
                scaleIn(
                    animationSpec = tween(durationMillis = 220),
                    initialScale = 0.92f
                ),
            exit = fadeOut(animationSpec = tween(durationMillis = 180)) +
                slideOutVertically(
                    animationSpec = tween(durationMillis = 200),
                    targetOffsetY = { it / 3 }
                ) +
                scaleOut(
                    animationSpec = tween(durationMillis = 180),
                    targetScale = 0.94f
                )
        ) {
            val dataToRender = currentData ?: lastVisibleData
            if (dataToRender != null) {
                LiquidGlassCapsuleToastPill(
                    message = dataToRender.visuals.message,
                    onDismiss = { dataToRender.dismiss() }
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassCapsuleToastPill(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalExtendedPalette.current.isDark
    val glassSurfaceColor = if (isDark) Color(0xE6222533) else Color(0xE6181A24)
    val isDeleteAction = message.startsWith("Deleted", ignoreCase = true) ||
        message.contains("delete", ignoreCase = true)
    val badgeIcon = if (isDeleteAction) Icons.Rounded.DeleteOutline else Icons.Rounded.CheckCircle
    val badgeAccent = if (isDeleteAction) Color(0xFFF87171) else Color(0xFF818CF8)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .widthIn(max = 380.dp)
            .shadow(
                elevation = 12.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.45f)
            )
            .clip(CircleShape)
            .background(glassSurfaceColor)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.16f),
                shape = CircleShape
            )
            .clickable(onClick = onDismiss)
            .padding(start = 8.dp, end = 16.dp, top = 7.dp, bottom = 7.dp)
            .testTag("liquid_glass_capsule_toast")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(badgeAccent.copy(alpha = 0.18f))
                .border(0.75.dp, badgeAccent.copy(alpha = 0.32f), CircleShape)
        ) {
            Icon(
                imageVector = badgeIcon,
                contentDescription = null,
                tint = badgeAccent,
                modifier = Modifier.size(16.dp)
            )
        }

        Text(
            text = message,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Suppress("DEPRECATION")
@Composable
private fun NetworkStreamDialog(
    streamHistoryRepository: StreamHistoryRepository,
    onDismiss: () -> Unit,
    onPlayStream: (String) -> Unit
) {
    val palette = LocalExtendedPalette.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var urlInput by rememberSaveable { mutableStateOf("") }
    var savedStreams by remember { mutableStateOf(streamHistoryRepository.loadStreams()) }
    var renamingTarget by remember { mutableStateOf<SavedStreamEntry?>(null) }
    var renameInput by remember { mutableStateOf("") }
    val trimmedUrl = urlInput.trim()
    val isValidStream = remember(trimmedUrl) { isValidNetworkStreamUrl(trimmedUrl) }
    val showValidationHint = trimmedUrl.isNotEmpty() && !isValidStream

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = palette.sheetBackground,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (palette.isDark) 0.35f else 0.55f)
            ),
            tonalElevation = 8.dp,
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 460.dp)
                .testTag("network_stream_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(primaryColor.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Network Stream",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primaryText
                        )
                        Text(
                            text = "HTTP, HTTPS, RTSP, RTMP, UDP, HLS (.m3u8)",
                            fontSize = 12.sp,
                            color = palette.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "https://example.com/stream.m3u8",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val pasted = runCatching {
                                    clipboardManager.getText()?.text
                                }.getOrNull()?.takeIf { it.isNotBlank() }
                                    ?: runCatching {
                                        val systemClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                            as? android.content.ClipboardManager
                                        systemClipboard?.primaryClip
                                            ?.takeIf { it.itemCount > 0 }
                                            ?.getItemAt(0)
                                            ?.coerceToText(context)
                                            ?.toString()
                                    }.getOrNull()
                                if (!pasted.isNullOrBlank()) {
                                    urlInput = pasted.trim()
                                }
                            },
                            modifier = Modifier.testTag("network_stream_paste_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = "Paste stream URL",
                                tint = primaryColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    isError = showValidationHint,
                    supportingText = if (showValidationHint) {
                        {
                            Text(
                                text = "Enter a valid stream URL starting with http://, https://, rtsp://, rtmp://, or udp://",
                                fontSize = 11.5.sp
                            )
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            if (isValidStream) {
                                onPlayStream(trimmedUrl)
                            }
                        }
                    ),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryColor,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedLabelColor = primaryColor,
                        cursorColor = primaryColor,
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("network_stream_url_input")
                )

                if (savedStreams.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Recent & Saved Streams",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.secondaryText,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .testTag("network_stream_history_list")
                    ) {
                        items(savedStreams, key = { it.url }) { entry ->
                            val rowShape = RoundedCornerShape(12.dp)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .background(
                                        if (entry.isPinned) {
                                            primaryColor.copy(alpha = if (palette.isDark) 0.12f else 0.08f)
                                        } else {
                                            palette.primaryText.copy(alpha = if (palette.isDark) 0.06f else 0.04f)
                                        }
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (entry.isPinned) {
                                            primaryColor.copy(alpha = 0.28f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(
                                                alpha = if (palette.isDark) 0.30f else 0.50f
                                            )
                                        },
                                        shape = rowShape
                                    )
                                    .clickable { onPlayStream(entry.url) }
                                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                                    .testTag("network_stream_history_item")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 6.dp)
                                ) {
                                    Text(
                                        text = entry.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.url,
                                        fontSize = 11.sp,
                                        color = palette.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                savedStreams = streamHistoryRepository.togglePin(entry.url)
                                            }
                                            .testTag("network_stream_pin_button")
                                    ) {
                                        Icon(
                                            imageVector = if (entry.isPinned) {
                                                Icons.Rounded.PushPin
                                            } else {
                                                Icons.Outlined.PushPin
                                            },
                                            contentDescription = if (entry.isPinned) "Unpin stream" else "Pin stream",
                                            tint = primaryColor,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                renamingTarget = entry
                                                renameInput = entry.title
                                            }
                                            .testTag("network_stream_rename_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Rename stream",
                                            tint = primaryColor,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }

                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                savedStreams = streamHistoryRepository.delete(entry.url)
                                            }
                                            .testTag("network_stream_delete_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove stream",
                                            tint = primaryColor,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("network_stream_cancel_button")
                    ) {
                        Text(
                            text = "Cancel",
                            color = palette.secondaryText,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onPlayStream(trimmedUrl) },
                        enabled = isValidStream,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryColor,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("network_stream_play_button")
                    ) {
                        Text(
                            text = "Play",
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }
            }
        }
    }

    val activeRenameTarget = renamingTarget
    if (activeRenameTarget != null) {
        AlertDialog(
            onDismissRequest = { renamingTarget = null },
            shape = RoundedCornerShape(22.dp),
            containerColor = palette.sheetBackground,
            titleContentColor = palette.primaryText,
            textContentColor = palette.primaryText,
            title = {
                Text(
                    text = "Rename Stream",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    placeholder = { Text("Live Sports HD") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            savedStreams = streamHistoryRepository.rename(
                                activeRenameTarget.url,
                                renameInput
                            )
                            renamingTarget = null
                        }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = primaryColor,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        cursorColor = primaryColor,
                        focusedTextColor = palette.primaryText,
                        unfocusedTextColor = palette.primaryText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("network_stream_rename_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        savedStreams = streamHistoryRepository.rename(
                            activeRenameTarget.url,
                            renameInput
                        )
                        renamingTarget = null
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("network_stream_rename_save_button")
                ) {
                    Text("Save", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingTarget = null }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }
}

