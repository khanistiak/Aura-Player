package com.istiak.auraplayer

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Typeface
import android.graphics.drawable.Icon as AndroidIcon
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.text.format.DateFormat
import android.util.Rational
import android.util.TypedValue
import android.view.KeyEvent
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.Window
import android.view.WindowManager
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ripple
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.istiak.auraplayer.ui.components.AuraLiquidBufferingRing
import com.istiak.auraplayer.ui.components.pressBounce
import com.istiak.auraplayer.ui.components.requestKeyboardModeSafely
import com.istiak.auraplayer.ui.components.tvFocusHighlight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.metadata.id3.ChapterFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.istiak.auraplayer.ui.theme.LocalExtendedPalette
import com.istiak.auraplayer.ui.theme.PlayerHudGlassBg
import com.istiak.auraplayer.ui.theme.PlayerHudGlassBorder
import com.istiak.auraplayer.ui.theme.PlayerSeekPeriwinkle
import com.istiak.auraplayer.ui.theme.PlayerVerticalSliderBg
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(UnstableApi::class)
enum class PlayerScaleMode(val label: String, val resizeMode: Int) {
    FIT("FIT TO SCREEN", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    STRETCH("STRETCH", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    CROP("CROP", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    ORIGINAL_100("100%", AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH)
}

data class VideoChapter(
    val title: String,
    val startTimeMs: Long
)

data class ChapterMarker(
    val title: String,
    val startMs: Long,
    val endMs: Long
)

sealed interface InteractivePlaybackPopup {
    val markerId: String
    val actionLabel: String
    val subtitleText: String?

    data class SkipIntro(
        override val markerId: String,
        val targetSeekMs: Long,
        override val subtitleText: String? = null
    ) : InteractivePlaybackPopup {
        override val actionLabel: String = "Skip Intro ›|"
    }

    data class SkipOutro(
        override val markerId: String,
        val targetSeekMs: Long,
        val hasPostCredits: Boolean,
        override val subtitleText: String? = null
    ) : InteractivePlaybackPopup {
        override val actionLabel: String = "Skip Outro ›|"
    }

    data class NextVideo(
        override val markerId: String,
        val nextVideoTitle: String
    ) : InteractivePlaybackPopup {
        override val actionLabel: String = "Next Video ›|"
        override val subtitleText: String = nextVideoTitle
    }
}

private enum class ActiveGestureType {
    NONE,
    BRIGHTNESS,
    VOLUME,
    SCRUB,
    PINCH,
    PAN
}

private sealed class CenterBannerState {
    data class Scrub(
        val targetTimeMs: Long,
        val deltaMs: Long,
        val chapterTitle: String? = null
    ) : CenterBannerState()
    data class Zoom(val percent: Int) : CenterBannerState()
    data class Toast(val message: String) : CenterBannerState()
}

const val ACTION_PIP_CONTROL = "com.istiak.auraplayer.ACTION_PIP_CONTROL"
const val EXTRA_PIP_CONTROL_TYPE = "pip_control_type"
const val PIP_CONTROL_REWIND = 1
const val PIP_CONTROL_PLAY_PAUSE = 2
const val PIP_CONTROL_FORWARD = 3

fun computePipAspectRatio(width: Int, height: Int, rotationDegrees: Int = 0): Rational {
    val normalizedRot = ((rotationDegrees % 360) + 360) % 360
    val isRotated90or270 = (normalizedRot == 90 || normalizedRot == 270)
    val effectiveW = if (isRotated90or270) height else width
    val effectiveH = if (isRotated90or270) width else height
    if (effectiveW <= 0 || effectiveH <= 0) {
        return Rational(16, 9)
    }
    // Android enforces PiP Rational ratios strictly between 1/2.39 and 2.39/1
    val clampedRatio = (effectiveW.toFloat() / effectiveH.toFloat()).coerceIn(0.42f, 2.38f)
    return Rational((clampedRatio * 1000f).roundToInt(), 1000)
}

@RequiresApi(Build.VERSION_CODES.O)
fun buildPlayerPictureInPictureParams(
    context: Context,
    width: Int,
    height: Int,
    rotationDegrees: Int,
    isPlaying: Boolean,
    autoEnterEnabled: Boolean
): PictureInPictureParams {
    fun actionPendingIntent(controlType: Int, requestCode: Int): PendingIntent {
        val intent = Intent(ACTION_PIP_CONTROL).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_PIP_CONTROL_TYPE, controlType)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    val rewindAction = RemoteAction(
        AndroidIcon.createWithResource(context, R.drawable.ic_pip_rewind_10),
        "Rewind 10s",
        "Rewind 10 seconds",
        actionPendingIntent(PIP_CONTROL_REWIND, 101)
    )
    val playPauseAction = RemoteAction(
        AndroidIcon.createWithResource(
            context,
            if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play
        ),
        if (isPlaying) "Pause" else "Play",
        if (isPlaying) "Pause playback" else "Resume playback",
        actionPendingIntent(PIP_CONTROL_PLAY_PAUSE, 102)
    )
    val forwardAction = RemoteAction(
        AndroidIcon.createWithResource(context, R.drawable.ic_pip_forward_10),
        "Forward 10s",
        "Forward 10 seconds",
        actionPendingIntent(PIP_CONTROL_FORWARD, 103)
    )

    val builder = PictureInPictureParams.Builder()
        .setAspectRatio(computePipAspectRatio(width, height, rotationDegrees))
        .setActions(listOf(rewindAction, playPauseAction, forwardAction))

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        builder.setAutoEnterEnabled(autoEnterEnabled && isPlaying)
        builder.setSeamlessResizeEnabled(true)
    }
    return builder.build()
}

/**
 * MX Player-Inspired Fullscreen Playback Interface (`VideoPlayerScreen.kt`):
 * - 2.0x Press-and-Hold Speed Boost (`2.0x ▶▶` floating top-center pill while holding finger down).
 * - 200% Software Volume Boost via `android.media.audiofx.LoudnessEnhancer(exoPlayer.audioSessionId)`
 *   from `0 mB` (100%) up to `+1500 mB` (200%) with amber/blue boost tint on the left-edge volume slider.
 * - Frame-by-Frame Stepping (`<|` Previous Frame and `|>` Next Frame) inside the expanded quick-action ribbon.
 * - Smart Per-Video Memory (`PlaybackMemoryRepository`) persisting resume timestamp, audio track, subtitle track,
 *   subtitle sync offset, and aspect ratio mode, plus floating "Next Episode" (final 30s) & "+85s Skip Intro" pills.
 * - Embedded Chapter Markers on the `#58A6FF` scrub bar with chapter title preview while scrubbing.
 * - Online Subtitle Search & Download (`OpenSubtitlesHelper`) inside the right-side Subtitle Drawer.
 * - Seamless Android 12+ Auto-PiP with RemoteActions (`Rewind 10s`, `Play/Pause`, `Forward 10s`).
 * - Predictive Back Gesture Animation (Android 14+) and Media3 `MediaSessionService` (`PlaybackService`) integration.
 */
@OptIn(UnstableApi::class, ExperimentalFoundationApi::class)
@Composable
fun VideoPlayerScreen(
    initialVideo: VideoItem,
    playlist: List<VideoItem>,
    settings: AppSettingsState,
    initialSavedPositionMs: Long = 0L,
    forceResumeOnStart: Boolean = false,
    initialPreferredAudioLang: String? = null,
    initialPreferredSubtitleLang: String? = null,
    initialSubtitlesDisabled: Boolean = false,
    isInPictureInPictureMode: Boolean = false,
    onSavePlaybackProgress: (VideoItem, Long, Long, Boolean) -> Unit,
    onSaveBrightnessPreference: (videoUriKey: String, brightness: Float) -> Unit = { _, _ -> },
    onOpenSettingsFromPlayer: () -> Unit = {},
    onShareVideo: (VideoItem) -> Unit = {},
    onRenameVideoFromPlayer: (VideoItem, String) -> Unit = { _, _ -> },
    onDeleteVideoFromPlayer: (VideoItem) -> Unit = {},
    onPipMetadataChanged: (width: Int, height: Int, rotationDegrees: Int, isPlaying: Boolean) -> Unit = { _, _, _, _ -> },
    onClosePlayer: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val activity = context as? Activity
    val componentActivity = activity as? ComponentActivity
    val hapticFeedback = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val playbackMemoryRepository = remember(context) {
        PlaybackMemoryRepository(context.applicationContext)
    }

    val effectivePlaylist = remember(playlist, initialVideo) {
        if (playlist.isEmpty()) listOf(initialVideo) else playlist
    }
    var currentIndex by remember(initialVideo, effectivePlaylist) {
        val idx = effectivePlaylist.indexOfFirst { it.id == initialVideo.id && it.uri == initialVideo.uri }
        mutableIntStateOf(if (idx >= 0) idx else 0)
    }
    val currentVideo = effectivePlaylist.getOrElse(currentIndex) { initialVideo }
    var hasConsumedForceResume by remember(initialVideo.id, initialVideo.uri) { mutableStateOf(false) }

    var activeDecoderMode by remember(settings.decoderPriority) { mutableStateOf(settings.decoderPriority) }
    var useSwAudioDecoder by remember(activeDecoderMode) {
        mutableStateOf(activeDecoderMode != DecoderPriority.HW)
    }
    var preservedReloadPositionMs by remember { mutableLongStateOf(-1L) }
    var preservedReloadPlayWhenReady by remember { mutableStateOf<Boolean?>(null) }
    var disableMatroskaCuesFallback by remember(currentVideo.id, currentVideo.uri) { mutableStateOf(false) }
    var hasAttemptedSeekSnapRecovery by remember(currentVideo.id, currentVideo.uri) { mutableStateOf(false) }
    var hasAttemptedSwDecoderRecovery by remember(currentVideo.id, currentVideo.uri) { mutableStateOf(false) }
    var hasAttemptedErrorRePrepare by remember(currentVideo.id, currentVideo.uri) { mutableStateOf(false) }
    val isLargeOrMkvVideo = remember(
        currentVideo.sizeBytes,
        currentVideo.displayName,
        currentVideo.filePath,
        currentVideo.mimeType,
        currentVideo.uri
    ) {
        currentVideo.sizeBytes >= 1_500_000_000L ||
            currentVideo.displayName.endsWith(".mkv", ignoreCase = true) ||
            currentVideo.filePath?.endsWith(".mkv", ignoreCase = true) == true ||
            currentVideo.uri.toString().endsWith(".mkv", ignoreCase = true) ||
            currentVideo.mimeType.contains("matroska", ignoreCase = true) ||
            currentVideo.mimeType.contains("mkv", ignoreCase = true)
    }
    val latestFallbackDurationMs = remember { AtomicLong(currentVideo.durationMs.coerceAtLeast(0L)) }
    SideEffect {
        latestFallbackDurationMs.set(currentVideo.durationMs.coerceAtLeast(0L))
    }

    val liveSubtitleSyncOffsetMs = remember { AtomicLong(0L) }
    val embeddedCueCache = remember { EmbeddedSubtitleCueCache() }
    var embeddedCueRevision by remember { mutableIntStateOf(0) }
    val subtitleMainHandler = remember { Handler(Looper.getMainLooper()) }
    val pendingEmbeddedCueNotify = remember { AtomicBoolean(false) }

    // Configure SyncOffsetRenderersFactory (DefaultRenderersFactory + live TextRenderer sync) + FFmpeg audio extension + AudioAttributes + AudioFocus
    val exoPlayer = remember(activeDecoderMode, disableMatroskaCuesFallback) {
        val extensionMode = when {
            activeDecoderMode == DecoderPriority.HW && !useSwAudioDecoder ->
                DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
            activeDecoderMode == DecoderPriority.SW || useSwAudioDecoder ->
                DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            else -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        }
        val renderersFactory = SyncOffsetRenderersFactory(
            context = context,
            syncOffsetMsProvider = { liveSubtitleSyncOffsetMs.get() },
            embeddedCueCache = embeddedCueCache,
            onEmbeddedCueCached = {
                if (pendingEmbeddedCueNotify.compareAndSet(false, true)) {
                    subtitleMainHandler.post {
                        pendingEmbeddedCueNotify.set(false)
                        embeddedCueRevision++
                    }
                }
            }
        ).apply {
            setMediaCodecSelector(MediaCodecSelector.DEFAULT)
            setEnableDecoderFallback(true)
            setExtensionRendererMode(extensionMode)
        }
        val extractorsFactory = createAuraExtractorsFactory(
            context = context,
            disableMatroskaCues = disableMatroskaCuesFallback,
            fallbackDurationMsProvider = { latestFallbackDurationMs.get() }
        )
        val mediaSourceFactory = DefaultMediaSourceFactory(context, extractorsFactory)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000, // minBufferMs
                45_000, // maxBufferMs
                1_500,  // bufferForPlaybackMs
                2_500   // bufferForPlaybackAfterRebufferMs
            )
            .setBackBuffer(15_000, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val seekIncrementMs = (settings.doubleTapSeekSeconds * 1000L).coerceAtLeast(5000L)
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekParameters(SeekParameters.CLOSEST_SYNC)
            .setSeekBackIncrementMs(seekIncrementMs)
            .setSeekForwardIncrementMs(seekIncrementMs)
            .build()
            .apply {
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                playbackParameters = PlaybackParameters(settings.defaultPlaybackSpeed)
                playWhenReady = true
            }
    }

    val playerHudPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("aura_player_hud_prefs", Context.MODE_PRIVATE)
    }

    var isPlaying by remember { mutableStateOf(true) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var pendingSeekPositionMs by remember(currentVideo.id) { mutableStateOf<Long?>(null) }
    var pendingSeekTimestampMs by remember(currentVideo.id) { mutableLongStateOf(0L) }
    var isSeekSettling by remember(currentVideo.id) { mutableStateOf(false) }
    var isHorizontalSwipeScrubbing by remember { mutableStateOf(false) }
    var isSeekbarScrubbing by remember { mutableStateOf(false) }
    val isScrubbing = isHorizontalSwipeScrubbing || isSeekbarScrubbing
    val isUserSeeking = isScrubbing || isSeekSettling
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var lastLiveScrubSeekMs by remember { mutableLongStateOf(0L) }
    var isExoBuffering by remember { mutableStateOf(false) }
    var showBufferingSpinner by remember { mutableStateOf(false) }
    var durationMs by remember { mutableLongStateOf(currentVideo.durationMs.coerceAtLeast(1000L)) }
    val seekThumbnailProvider = remember(context) {
        SeekThumbnailProvider(context.applicationContext)
    }
    LaunchedEffect(
        seekThumbnailProvider,
        currentVideo.uri,
        currentVideo.vaultFilePath,
        currentVideo.filePath,
        currentVideo.width,
        currentVideo.height,
        currentVideo.rotationDegrees
    ) {
        seekThumbnailProvider.setVideoUri(
            videoUri = currentVideo.uri,
            initialIsPortrait = currentVideo.isPortraitVideo,
            filePath = currentVideo.vaultFilePath?.takeIf { it.isNotBlank() } ?: currentVideo.filePath
        )
    }
    var hasScrubbedInSession by remember(currentVideo.uri) { mutableStateOf(false) }
    val activeScrubBucketMs = if (isScrubbing) seekThumbnailProvider.bucketFor(scrubPositionMs) else -1L
    LaunchedEffect(seekThumbnailProvider, currentVideo.uri, isScrubbing, activeScrubBucketMs) {
        if (isScrubbing && activeScrubBucketMs >= 0L) {
            hasScrubbedInSession = true
            seekThumbnailProvider.requestThumbnail(currentVideo.uri, activeScrubBucketMs)
        } else if (hasScrubbedInSession) {
            seekThumbnailProvider.onScrubEnded(currentVideo.uri, scrubPositionMs)
        }
    }
    DisposableEffect(seekThumbnailProvider) {
        onDispose {
            seekThumbnailProvider.release()
        }
    }
    var activePlayerView by remember { mutableStateOf<PlayerView?>(null) }
    var playbackSpeed by remember {
        val rememberSpeed = playerHudPrefs.getBoolean("rememberPlaybackSpeed", false)
        val initialSpeed = if (rememberSpeed) {
            playerHudPrefs.getFloat("savedGlobalPlaybackSpeed", settings.defaultPlaybackSpeed)
                .coerceIn(0.25f, 4.0f)
        } else {
            settings.defaultPlaybackSpeed.coerceIn(0.25f, 4.0f)
        }
        mutableFloatStateOf(initialSpeed)
    }
    var scaleMode by remember {
        val rememberRatio = playerHudPrefs.getBoolean("rememberAspectRatio", false)
        val initialMode = if (rememberRatio) {
            val savedName = playerHudPrefs.getString("savedGlobalAspectRatio", null)
            PlayerScaleMode.entries.firstOrNull { it.name == savedName } ?: PlayerScaleMode.FIT
        } else {
            PlayerScaleMode.FIT
        }
        mutableStateOf(initialMode)
    }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var playerSurfaceSizePx by remember { mutableStateOf(IntSize.Zero) }
    var isZoomOrPanGestureActive by remember { mutableStateOf(false) }
    var showZoomMiniMap by remember { mutableStateOf(false) }

    val animatedZoomScale by animateFloatAsState(
        targetValue = zoomScale,
        animationSpec = if (isZoomOrPanGestureActive) {
            snap()
        } else {
            spring(dampingRatio = 0.85f, stiffness = 420f)
        },
        label = "video_zoom_scale"
    )
    val animatedPanOffset by animateOffsetAsState(
        targetValue = panOffset,
        animationSpec = if (isZoomOrPanGestureActive) {
            snap()
        } else {
            spring(dampingRatio = 0.85f, stiffness = 420f)
        },
        label = "video_pan_offset"
    )

    LaunchedEffect(zoomScale, panOffset, isZoomOrPanGestureActive) {
        if (zoomScale <= 1.05f) {
            showZoomMiniMap = false
        } else if (isZoomOrPanGestureActive) {
            showZoomMiniMap = true
        } else if (showZoomMiniMap) {
            delay(1800L)
            showZoomMiniMap = false
        }
    }

    var isControlsVisible by remember { mutableStateOf(true) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var isLandscape by remember(currentVideo.id) {
        val initialOri = resolveTargetActivityOrientation(
            mode = settings.videoOrientationMode,
            width = currentVideo.width,
            height = currentVideo.height,
            rotationDegrees = currentVideo.rotationDegrees
        )
        mutableStateOf(
            initialOri == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE ||
                initialOri == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE ||
                initialOri == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        )
    }
    var manualOrientationOverridden by remember { mutableStateOf(false) }
    var activeVideoWidth by remember(currentVideo.id) { mutableIntStateOf(currentVideo.width) }
    var activeVideoHeight by remember(currentVideo.id) { mutableIntStateOf(currentVideo.height) }
    var activeVideoRotation by remember(currentVideo.id) { mutableIntStateOf(currentVideo.rotationDegrees) }
    var localIsInPipMode by remember {
        mutableStateOf(
            isInPictureInPictureMode ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                    componentActivity?.isInPictureInPictureMode == true)
        )
    }
    val isInPipMode = isInPictureInPictureMode || localIsInPipMode
    var detectedResolutionText by remember(currentVideo) {
        mutableStateOf(currentVideo.formattedResolution)
    }

    // Ribbon & drawer states
    var activeDrawer by remember { mutableStateOf(PlayerDrawerType.NONE) }
    var lastNonNoneDrawer by remember { mutableStateOf(PlayerDrawerType.AUDIO) }
    var showSpeedBar by remember { mutableStateOf(false) }
    var showSubtitleSyncBar by remember { mutableStateOf(false) }
    var showDecoderDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showOnlineSubtitleDialog by remember { mutableStateOf(false) }
    var showLeaveConfirmDialog by remember { mutableStateOf(false) }
    var showDisplayInPlaybackDialog by remember { mutableStateOf(false) }
    var showGesturesGuide by remember { mutableStateOf(false) }
    var wasPlayingBeforeGesturesGuide by remember { mutableStateOf(false) }
    var isExtraRibbonExpanded by remember { mutableStateOf(false) }

    // Playback tools
    var backgroundAudioActive by remember { mutableStateOf(settings.backgroundAudioOrPipOnHome) }
    var nightModeActive by remember { mutableStateOf(false) }
    var shuffleActive by remember { mutableStateOf(false) }
    var loopSingleActive by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var longPress2xEnabled by remember { mutableStateOf(true) }
    var isTemporary2xActive by remember { mutableStateOf(false) }
    var sleepTimerSelection by remember { mutableStateOf<SleepTimerSelection>(SleepTimerSelection.Off) }
    var sleepTimerRemainingSeconds by remember { mutableStateOf<Int?>(null) }
    var isSleepFadeOutRunning by remember { mutableStateOf(false) }
    var abRepeatStartMs by remember(currentVideo.id) { mutableStateOf<Long?>(null) }
    var abRepeatEndMs by remember(currentVideo.id) { mutableStateOf<Long?>(null) }
    var skipIntroDismissed by remember(currentVideo.id) { mutableStateOf(false) }
    var pendingResumePromptMs by remember(currentVideo.id) { mutableStateOf<Long?>(null) }
    var resumePromptCountdownSec by remember(currentVideo.id) { mutableIntStateOf(4) }

    // Track lists & per-video memory state
    var audioTracks by remember { mutableStateOf<List<AudioTrackUiModel>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<SubtitleTrackUiModel>>(emptyList()) }
    var externalSubtitleUris by remember(currentVideo.uri) {
        mutableStateOf<List<Triple<Uri, String, String>>>(emptyList())
    }
    var pendingExternalSubtitleLabel by remember(currentVideo.uri) { mutableStateOf<String?>(null) }
    var rememberedMemory by remember(currentVideo.id) { mutableStateOf<VideoPlaybackMemory?>(null) }
    var hasAppliedRememberedTracks by remember(currentVideo.id) { mutableStateOf(false) }
    var selectedAudioGroupIdx by remember(currentVideo.id) { mutableIntStateOf(-1) }
    var selectedAudioTrackIdx by remember(currentVideo.id) { mutableIntStateOf(-1) }
    var selectedSubtitleGroupIdx by remember(currentVideo.id) { mutableIntStateOf(-1) }
    var selectedSubtitleTrackIdx by remember(currentVideo.id) { mutableIntStateOf(-1) }
    var latestExternalSubPath by remember(currentVideo.id) { mutableStateOf<String?>(null) }

    var isAudioDisabled by remember { mutableStateOf(false) }
    var areSubtitlesEnabled by remember { mutableStateOf(true) }
    var audioSyncOffsetMs by remember { mutableIntStateOf(0) }
    var stereoMode by remember { mutableStateOf(StereoMode.STEREO) }
    var subtitleSyncOffsetMs by remember { mutableLongStateOf(0L) }
    var lastExoSyncedOffsetMs by remember(currentVideo.uri) { mutableLongStateOf(0L) }
    var subtitleSpeed by remember { mutableFloatStateOf(1.0f) }

    SideEffect {
        liveSubtitleSyncOffsetMs.set(subtitleSyncOffsetMs)
    }

    val subtitlePreferences = remember(context) {
        SubtitlePreferences(context.applicationContext)
    }
    val persistedSubtitleStyle by subtitlePreferences.styleConfigFlow.collectAsState(
        initial = SubtitleStyleConfig.Default
    )
    var subtitleStyleConfig by remember { mutableStateOf(SubtitleStyleConfig.Default) }
    LaunchedEffect(persistedSubtitleStyle) {
        subtitleStyleConfig = persistedSubtitleStyle
    }
    var activeCueLines by remember(currentVideo.id, currentVideo.uri) {
        mutableStateOf<List<String>>(emptyList())
    }
    var parsedExternalSubtitlesById by remember(currentVideo.uri) {
        mutableStateOf<Map<String, List<TimedSubtitleCue>>>(emptyMap())
    }
    LaunchedEffect(externalSubtitleUris) {
        val parsedMap = mutableMapOf<String, List<TimedSubtitleCue>>()
        externalSubtitleUris.forEachIndexed { idx, (subUri, subMime, _) ->
            val cues = SubtitleSyncEngine.loadAndParseExternalSubtitle(context, subUri, subMime)
            if (cues.isNotEmpty()) {
                parsedMap["ext_${idx + 1}"] = cues
            }
        }
        parsedExternalSubtitlesById = parsedMap
    }
    val selectedSubtitleTrack = remember(subtitleTracks, selectedSubtitleGroupIdx, selectedSubtitleTrackIdx) {
        subtitleTracks.firstOrNull { it.isSelected }
            ?: subtitleTracks.firstOrNull {
                it.groupIndex == selectedSubtitleGroupIdx && it.trackIndex == selectedSubtitleTrackIdx
            }
    }
    val activeExternalCues = remember(selectedSubtitleTrack, parsedExternalSubtitlesById) {
        val track = selectedSubtitleTrack
        val byId = track?.formatId?.let { parsedExternalSubtitlesById[it] }
        when {
            byId != null -> byId
            track?.isExternal == true && parsedExternalSubtitlesById.size == 1 ->
                parsedExternalSubtitlesById.values.firstOrNull()
            else -> null
        }
    }
    var bottomHudHeightPx by remember { mutableIntStateOf(0) }
    val bottomHudHeightDp = with(LocalDensity.current) {
        if (bottomHudHeightPx > 0) {
            // Subtract invisible top touch-box padding above the centered seekbar/timestamps row
            val seekbarVisualTopDp = bottomHudHeightPx.toDp() - 24.dp
            if (isPortrait) seekbarVisualTopDp.coerceIn(136.dp, 160.dp)
            else seekbarVisualTopDp.coerceIn(84.dp, 96.dp)
        } else {
            if (isPortrait) 144.dp else 94.dp
        }
    }

    // Chapters parsed dynamically from MediaMetadata / ExoPlayer ID3 / Container (MKV EBML / MP4 chpl)
    var id3Chapters by remember(currentVideo.id, currentVideo.uri) {
        mutableStateOf<List<VideoChapter>>(emptyList())
    }
    var containerChapters by remember(currentVideo.id, currentVideo.uri) {
        mutableStateOf<List<VideoChapter>>(emptyList())
    }
    val combinedRawChapters = remember(id3Chapters, containerChapters) {
        (id3Chapters + containerChapters)
            .distinctBy { it.startTimeMs }
            .sortedBy { it.startTimeMs }
    }
    var chapters by remember(currentVideo.id, currentVideo.uri, durationMs, combinedRawChapters) {
        mutableStateOf(buildVideoChapters(exoPlayer.mediaMetadata, durationMs, combinedRawChapters))
    }
    val chapterMarkers = remember(chapters, durationMs) {
        resolveChapterMarkers(chapters, durationMs)
    }
    val dismissedMarkerIds = remember(currentVideo.id, currentVideo.uri) {
        mutableStateListOf<String>()
    }
    var activeInteractivePopup by remember(currentVideo.id, currentVideo.uri) {
        mutableStateOf<InteractivePlaybackPopup?>(null)
    }
    var popupCountdownFraction by remember(currentVideo.id, currentVideo.uri) {
        mutableFloatStateOf(1f)
    }

    // Equalizer & Audio Night Mode state
    var eqPreset by remember { mutableStateOf(EqPreset.NORMAL) }
    val eqBandsDb = remember { mutableStateListOf(0f, 0f, 0f, 0f, 0f) }
    var bassBoostStrength by remember { mutableFloatStateOf(0f) }
    var isAudioNightModeEnabled by remember { mutableStateOf(false) }
    var isNightModeFallbackActive by remember { mutableStateOf(false) }

    var lastInteractionTick by remember { mutableIntStateOf(0) }
    var toastTriggerTick by remember { mutableIntStateOf(0) }
    var centerBanner by remember { mutableStateOf<CenterBannerState?>(null) }
    var lastDisplayedBanner by remember { mutableStateOf<CenterBannerState?>(null) }
    var leftEdgeVolumeVisible by remember { mutableStateOf(false) }
    var isVolumeDragActive by remember { mutableStateOf(false) }
    var hardwareVolumeHudTick by remember { mutableIntStateOf(0) }
    var rightEdgeBrightnessVisible by remember { mutableStateOf(false) }
    var isBrightnessDragActive by remember { mutableStateOf(false) }
    var brightnessHudTick by remember { mutableIntStateOf(0) }
    var showRemainingTime by remember { mutableStateOf(false) }

    var showPlaybackRemainingTime by remember(playerHudPrefs) {
        mutableStateOf(playerHudPrefs.getBoolean("showPlaybackRemainingTime", true))
    }
    var showPlaybackClock by remember(playerHudPrefs) {
        mutableStateOf(playerHudPrefs.getBoolean("showPlaybackClock", true))
    }
    var showPlaybackBattery by remember(playerHudPrefs) {
        mutableStateOf(playerHudPrefs.getBoolean("showPlaybackBattery", true))
    }
    var playbackStatusPosition by remember(playerHudPrefs) {
        mutableStateOf(playerHudPrefs.getString("playbackStatusPosition", "Top") ?: "Top")
    }
    var currentClockText by remember(context) {
        mutableStateOf(DateFormat.getTimeFormat(context).format(Date()))
    }
    var currentBatteryPercent by remember { mutableIntStateOf(100) }
    var isBatteryCharging by remember { mutableStateOf(false) }

    DisposableEffect(context, playerHudPrefs) {
        val appCtx = context.applicationContext
        fun refreshClockText() {
            currentClockText = DateFormat.getTimeFormat(appCtx).format(Date())
        }
        fun refreshDisplayPrefs() {
            showPlaybackRemainingTime = playerHudPrefs.getBoolean("showPlaybackRemainingTime", true)
            showPlaybackClock = playerHudPrefs.getBoolean("showPlaybackClock", true)
            showPlaybackBattery = playerHudPrefs.getBoolean("showPlaybackBattery", true)
            playbackStatusPosition = playerHudPrefs.getString("playbackStatusPosition", "Top") ?: "Top"
        }
        fun parseBatteryIntent(intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) {
                currentBatteryPercent = ((level * 100f) / scale.toFloat()).roundToInt().coerceIn(0, 100)
            }
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            isBatteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL ||
                plugged != 0
        }

        refreshClockText()
        refreshDisplayPrefs()

        val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            refreshDisplayPrefs()
        }
        playerHudPrefs.registerOnSharedPreferenceChangeListener(prefsListener)

        val timeReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshClockText()
            }
        }
        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                parseBatteryIntent(intent)
            }
        }

        val timeFilter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(timeReceiver, timeFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                appCtx.registerReceiver(timeReceiver, timeFilter)
            }
        }
        val stickyBattery = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appCtx.registerReceiver(batteryReceiver, batteryFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                appCtx.registerReceiver(batteryReceiver, batteryFilter)
            }
        }.getOrNull()
        parseBatteryIntent(stickyBattery)

        onDispose {
            runCatching { playerHudPrefs.unregisterOnSharedPreferenceChangeListener(prefsListener) }
            runCatching { appCtx.unregisterReceiver(timeReceiver) }
            runCatching { appCtx.unregisterReceiver(batteryReceiver) }
        }
    }

    var seekRippleState by remember { mutableStateOf<SeekRippleOverlayState?>(null) }
    var lastSeekRipple by remember { mutableStateOf<SeekRippleOverlayState?>(null) }
    var seekRippleTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(seekRippleTick) {
        if (seekRippleTick > 0) {
            delay(700L)
            seekRippleState = null
        }
    }

    fun triggerSeekRipple(isForward: Boolean, deltaSeconds: Int) {
        val safeDelta = deltaSeconds.coerceAtLeast(1)
        val current = seekRippleState
        val accumulated = if (current != null && current.isForward == isForward) {
            current.seconds + safeDelta
        } else {
            safeDelta
        }
        val nextTick = seekRippleTick + 1
        val nextState = SeekRippleOverlayState(
            isForward = isForward,
            seconds = accumulated,
            triggerTick = nextTick
        )
        seekRippleTick = nextTick
        seekRippleState = nextState
        lastSeekRipple = nextState
    }

    fun showCenterToast(message: String) {
        val toast = CenterBannerState.Toast(message)
        centerBanner = toast
        lastDisplayedBanner = toast
        toastTriggerTick++
    }

    // Brightness (0.01..1.0) & Volume (0.0..2.0 for 200% Software Volume Boost)
    var brightnessFraction by remember {
        mutableFloatStateOf(resolveInitialDisplayBrightness(context))
    }
    var volumeFraction by remember {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        mutableFloatStateOf((curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 2.0f))
    }

    val asyncPersistenceScope = remember {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
    var hasExitedPlayer by remember { mutableStateOf(false) }
    var hasCommittedInitialPlayerFrame by remember(currentVideo.id) { mutableStateOf(false) }
    var hasRenderedFirstFrame by remember(currentVideo.id, currentVideo.uri) { mutableStateOf(false) }
    var entryVeilTimedOut by remember(currentVideo.id, currentVideo.uri) { mutableStateOf(false) }
    LaunchedEffect(currentVideo.id, currentVideo.uri) {
        delay(220L)
        entryVeilTimedOut = true
    }

    fun persistCurrentVideoMemory(
        positionOverrideMs: Long? = null,
        isPlaybackEnded: Boolean = false
    ) {
        val effectiveDuration = exoPlayer.duration.takeIf { it > 0L }
            ?: durationMs.takeIf { it > 0L }
            ?: currentVideo.durationMs.coerceAtLeast(0L)
        val rawPos = positionOverrideMs
            ?: pendingResumePromptMs
            ?: exoPlayer.currentPosition
        val pos = rawPos.coerceAtLeast(0L)
        val effectiveEnded = isPlaybackEnded ||
            (positionOverrideMs == null && exoPlayer.playbackState == Player.STATE_ENDED)

        // Synchronously update in-memory Continue Watching progress state on the spot (first frame)
        onSavePlaybackProgress(currentVideo, pos, effectiveDuration, effectiveEnded)

        val memorySnapshot = VideoPlaybackMemory(
            videoId = currentVideo.id,
            videoUri = currentVideo.uri.toString(),
            resumePositionMs = pos,
            selectedAudioGroupIndex = selectedAudioGroupIdx,
            selectedAudioTrackIndex = selectedAudioTrackIdx,
            selectedSubtitleGroupIndex = selectedSubtitleGroupIdx,
            selectedSubtitleTrackIndex = selectedSubtitleTrackIdx,
            areSubtitlesEnabled = areSubtitlesEnabled,
            subtitleSyncOffsetMs = subtitleSyncOffsetMs,
            scaleMode = scaleMode,
            externalSubtitlePath = latestExternalSubPath
        )
        playbackMemoryRepository.updateMemoryInMemory(memorySnapshot)

        // Persist asynchronously on Dispatchers.IO (using SharedPreferences.Editor.apply(), never blocking .commit())
        asyncPersistenceScope.launch {
            withContext(NonCancellable) {
                playbackMemoryRepository.saveMemory(memorySnapshot)
            }
        }
    }

    val latestPersistCurrentVideoMemory by rememberUpdatedState<(Long?, Boolean) -> Unit> { posOverride, ended ->
        persistCurrentVideoMemory(posOverride, ended)
    }
    val latestPendingResumePromptMs by rememberUpdatedState(pendingResumePromptMs)
    val latestCurrentVideo by rememberUpdatedState(currentVideo)
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestSettings by rememberUpdatedState(settings)
    val latestChapterMarkers by rememberUpdatedState(chapterMarkers)
    val latestCombinedRawChapters by rememberUpdatedState(combinedRawChapters)
    val latestOnSaveBrightnessPreference by rememberUpdatedState(onSaveBrightnessPreference)
    val latestIsLargeOrMkvVideo by rememberUpdatedState(isLargeOrMkvVideo)

    fun capturePlaybackStateForReload(positionOverrideMs: Long? = null) {
        val savedPositionMs = (positionOverrideMs
            ?: pendingSeekPositionMs
            ?: exoPlayer.currentPosition.takeIf { it > 0L }
            ?: currentPositionMs)
            .coerceAtLeast(0L)
        preservedReloadPositionMs = savedPositionMs
        preservedReloadPlayWhenReady = exoPlayer.playWhenReady
    }

    fun performSeek(targetMs: Long, useExactSeek: Boolean = false) {
        val knownMaxDuration = maxOf(
            exoPlayer.duration.takeIf { it > 0L } ?: 0L,
            durationMs.takeIf { it > 0L } ?: 0L,
            currentVideo.durationMs.takeIf { it > 0L } ?: 0L
        )
        val clamped = if (knownMaxDuration > 0L) {
            targetMs.coerceIn(0L, knownMaxDuration)
        } else {
            targetMs.coerceAtLeast(0L)
        }
        pendingSeekPositionMs = clamped
        pendingSeekTimestampMs = System.currentTimeMillis()
        isSeekSettling = true
        currentPositionMs = clamped
        exoPlayer.setSeekParameters(
            if (useExactSeek) SeekParameters.EXACT else SeekParameters.CLOSEST_SYNC
        )
        exoPlayer.seekTo(clamped)
        persistCurrentVideoMemory(positionOverrideMs = clamped)
    }

    fun maybePerformDebouncedScrubSeek(targetMs: Long) {
        // Avoid flooding MatroskaExtractor & hardware HEVC decoders with overlapping seeks while dragging large/MKV files
        if (isLargeOrMkvVideo) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastLiveScrubSeekMs >= 400L) {
            lastLiveScrubSeekMs = now
            val knownMaxDuration = maxOf(
                exoPlayer.duration.takeIf { it > 0L } ?: 0L,
                durationMs.takeIf { it > 0L } ?: 0L,
                currentVideo.durationMs.takeIf { it > 0L } ?: 0L
            )
            val clamped = if (knownMaxDuration > 0L) {
                targetMs.coerceIn(0L, knownMaxDuration)
            } else {
                targetMs.coerceAtLeast(0L)
            }
            exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
            exoPlayer.seekTo(clamped)
        }
    }

    fun attachSubtitleUriToPlayer(subUri: Uri, subMime: String, subLabel: String, localPath: String? = null) {
        val updatedSubs = externalSubtitleUris.filterNot { it.first == subUri } + Triple(subUri, subMime, subLabel)
        externalSubtitleUris = updatedSubs
        if (localPath != null) {
            latestExternalSubPath = localPath
        }
        val resumeAt = exoPlayer.currentPosition.coerceAtLeast(0L)
        val targetLabel = "External ${updatedSubs.size}: $subLabel"
        pendingExternalSubtitleLabel = targetLabel
        val subs = updatedSubs.mapIndexed { idx, (u, m, l) ->
            SubtitleUtils.buildSubtitleConfiguration(
                uri = u,
                mimeType = m,
                label = "External ${idx + 1}: $l",
                id = "ext_${idx + 1}",
                language = "en",
                isDefault = idx == updatedSubs.lastIndex
            )
        }
        val directPlaybackUri = if (currentVideo.isVaultItem && !currentVideo.vaultFilePath.isNullOrBlank()) {
            Uri.fromFile(File(currentVideo.vaultFilePath))
        } else {
            currentVideo.uri
        }
        val mediaItem = MediaItem.Builder()
            .setUri(directPlaybackUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(currentVideo.title)
                    .setDisplayTitle(currentVideo.displayName)
                    .build()
            )
            .setSubtitleConfigurations(subs)
            .build()
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        exoPlayer.setMediaItem(mediaItem, resumeAt)
        exoPlayer.prepare()
        areSubtitlesEnabled = true
        persistCurrentVideoMemory(resumeAt)
        showCenterToast("Loaded Subtitle: $subLabel")
    }

    val openSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            coroutineScope.launch {
                SubtitleUtils.prepareExternalSubtitle(context, uri)
                    .onSuccess { prepared ->
                        attachSubtitleUriToPlayer(
                            subUri = prepared.uri,
                            subMime = prepared.mimeType,
                            subLabel = prepared.label,
                            localPath = prepared.localFile.absolutePath
                        )
                    }
                    .onFailure { error ->
                        showCenterToast(error.message ?: "Failed to load subtitle file")
                    }
            }
        }
    }

    val openAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val label = uri.lastPathSegment?.substringAfterLast('/') ?: "External Audio"
            val extTrack = AudioTrackUiModel(
                id = "ext_audio_${audioTracks.size + 1}",
                groupIndex = -1,
                trackIndex = -1,
                label = label,
                detail = "External Audio Stream / 48 kHz",
                isSelected = true
            )
            isAudioDisabled = false
            audioTracks = audioTracks.map { it.copy(isSelected = false) } + extTrack
            showCenterToast("Loaded Audio: $label")
        }
    }

    // AudioFX Equalizer + BassBoost + LoudnessEnhancer (200% Volume Boost) + DynamicsProcessing (Night Mode)
    var activeAudioSessionId by remember(exoPlayer) {
        mutableIntStateOf(exoPlayer.audioSessionId)
    }
    val audioFxBundle = remember(exoPlayer, activeAudioSessionId) {
        if (activeAudioSessionId == C.AUDIO_SESSION_ID_UNSET || activeAudioSessionId <= 0) {
            PlayerAudioFxBundle(null, null, null, null)
        } else {
            val equalizer = runCatching {
                Equalizer(0, activeAudioSessionId).apply { enabled = true }
            }.getOrNull()
            val bassBoost = runCatching {
                BassBoost(0, activeAudioSessionId).apply { enabled = true }
            }.getOrNull()
            val loudnessEnhancer = runCatching {
                LoudnessEnhancer(activeAudioSessionId).apply {
                    enabled = true
                    setTargetGain(0)
                }
            }.getOrNull()
            val dynamicsProcessing = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                createNightModeDynamicsProcessing(activeAudioSessionId)
            } else {
                null
            }
            PlayerAudioFxBundle(
                equalizer = equalizer,
                bassBoost = bassBoost,
                loudnessEnhancer = loudnessEnhancer,
                dynamicsProcessing = dynamicsProcessing
            )
        }
    }

    DisposableEffect(audioFxBundle) {
        onDispose {
            asyncPersistenceScope.launch {
                runCatching { audioFxBundle.equalizer?.release() }
                runCatching { audioFxBundle.bassBoost?.release() }
                runCatching { audioFxBundle.loudnessEnhancer?.release() }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching {
                        (audioFxBundle.dynamicsProcessing as? DynamicsProcessing)?.release()
                    }
                }
            }
        }
    }

    fun applyLoudnessEnhancerGain(
        fraction: Float = volumeFraction,
        fallbackNightMode: Boolean = isNightModeFallbackActive
    ) {
        // 100% -> 200% progressively applies 0 mB up to +1500 mB via LoudnessEnhancer.
        // In Night Mode fallback (when DynamicsProcessing is unavailable), layer +450 mB safely.
        val boostFraction = (fraction - 1.0f).coerceIn(0f, 1.0f)
        val baseBoostMb = (boostFraction * 1500f).roundToInt()
        val nightModeFallbackMb = if (fallbackNightMode) 450 else 0
        val totalGainMb = (baseBoostMb + nightModeFallbackMb).coerceIn(0, 1950)
        runCatching {
            audioFxBundle.loudnessEnhancer?.let { enhancer ->
                enhancer.enabled = true
                enhancer.setTargetGain(totalGainMb)
            }
        }
    }

    fun applyVolumeAndSoftwareBoost(newFraction: Float) {
        val clamped = newFraction.coerceIn(0f, 2.0f)
        volumeFraction = clamped
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val hwFraction = clamped.coerceIn(0f, 1.0f)
        val newHwVol = (hwFraction * maxVol).roundToInt().coerceIn(0, maxVol)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newHwVol, 0)
        val mutedNow = newHwVol == 0 && clamped <= 0.01f
        isMuted = mutedNow
        if (!mutedNow && exoPlayer.volume == 0f) {
            exoPlayer.volume = 1f
        }
        applyLoudnessEnhancerGain(fraction = clamped, fallbackNightMode = isNightModeFallbackActive)
    }

    fun handleHardwareVolumeKey(event: KeyEvent): Boolean {
        if (isInPipMode) return false
        val keyCode = event.keyCode
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }
        if (event.action == KeyEvent.ACTION_DOWN) {
            val stepPercent = 5
            val deltaPercent = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) stepPercent else -stepPercent
            val currentPercent = (volumeFraction * 100f).roundToInt().coerceIn(0, 200)
            val nextPercent = (currentPercent + deltaPercent).coerceIn(0, 200)
            applyVolumeAndSoftwareBoost(nextPercent / 100f)
            leftEdgeVolumeVisible = true
            hardwareVolumeHudTick++
        }
        // Consume both ACTION_DOWN (including hold-to-repeat) and ACTION_UP to suppress system volume UI
        return true
    }

    val remoteInputModeManager = LocalInputModeManager.current
    val remoteLocalView = LocalView.current
    var isTopHudFocused by remember { mutableStateOf(false) }
    var isBottomHudFocused by remember { mutableStateOf(false) }
    var pendingFocusControls by remember { mutableStateOf(false) }
    val playPauseFocusRequester = remember { FocusRequester() }
    val consumedRemoteKeys = remember { mutableSetOf<Int>() }

    LaunchedEffect(isControlsVisible) {
        if (!isControlsVisible) {
            isTopHudFocused = false
            isBottomHudFocused = false
            pendingFocusControls = false
        }
    }

    LaunchedEffect(isControlsVisible, pendingFocusControls) {
        if (isControlsVisible && pendingFocusControls) {
            delay(50L)
            runCatching { playPauseFocusRequester.requestFocus() }
            pendingFocusControls = false
        }
    }

    fun performRemoteRelativeSeek(deltaMs: Long) {
        val maxDuration = exoPlayer.duration.takeIf { it > 0L } ?: durationMs.coerceAtLeast(1000L)
        val nextPos = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, maxDuration)
        performSeek(nextPos)
        val seconds = (deltaMs / 1000L).toInt()
        triggerSeekRipple(isForward = seconds >= 0, deltaSeconds = kotlin.math.abs(seconds).coerceAtLeast(1))
        isControlsVisible = true
        lastInteractionTick++
    }

    fun togglePlayPauseFromRemote() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
            showCenterToast("Paused")
        } else {
            if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
            exoPlayer.play()
            showCenterToast("Playing")
        }
        if (settings.hapticFeedbackEnabled) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        isControlsVisible = true
        lastInteractionTick++
    }

    fun handleHardwareRemoteKey(event: KeyEvent): Boolean {
        if (isInPipMode) return false
        val hasBlockingOverlay = showGesturesGuide ||
            showLeaveConfirmDialog ||
            showDecoderDialog ||
            showSleepTimerDialog ||
            activeDrawer != PlayerDrawerType.NONE ||
            showSpeedBar ||
            showSubtitleSyncBar ||
            pendingResumePromptMs != null

        val keyCode = event.keyCode
        if (event.action == KeyEvent.ACTION_UP) {
            return consumedRemoteKeys.remove(keyCode)
        }
        if (event.action != KeyEvent.ACTION_DOWN) return false

        // Always handle dedicated hardware media keys when no modal dialog is open
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                if (hasBlockingOverlay || isScreenLocked) return false
                consumedRemoteKeys.add(keyCode)
                togglePlayPauseFromRemote()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                if (hasBlockingOverlay || isScreenLocked) return false
                consumedRemoteKeys.add(keyCode)
                if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
                exoPlayer.play()
                showCenterToast("Playing")
                isControlsVisible = true
                lastInteractionTick++
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (hasBlockingOverlay || isScreenLocked) return false
                consumedRemoteKeys.add(keyCode)
                exoPlayer.pause()
                showCenterToast("Paused")
                isControlsVisible = true
                lastInteractionTick++
                return true
            }
            KeyEvent.KEYCODE_MEDIA_REWIND -> {
                if (hasBlockingOverlay || isScreenLocked) return false
                consumedRemoteKeys.add(keyCode)
                performRemoteRelativeSeek(-10_000L)
                return true
            }
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                if (hasBlockingOverlay || isScreenLocked) return false
                consumedRemoteKeys.add(keyCode)
                performRemoteRelativeSeek(10_000L)
                return true
            }
        }

        if (hasBlockingOverlay) return false

        // Switch Compose cleanly into Keyboard mode on D-Pad press so focus highlights appear on TV
        remoteInputModeManager.requestKeyboardModeSafely()

        if (isScreenLocked) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
                keyCode == KeyEvent.KEYCODE_ENTER ||
                keyCode == KeyEvent.KEYCODE_DPAD_UP ||
                keyCode == KeyEvent.KEYCODE_DPAD_DOWN
            ) {
                isControlsVisible = true
                lastInteractionTick++
                return true
            }
            return false
        }

        val controlsHaveFocus = isControlsVisible && (isTopHudFocused || isBottomHudFocused)
        if (controlsHaveFocus) {
            // Let focused HUD buttons handle D-Pad navigation and activation naturally
            lastInteractionTick++
            return false
        }

        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                consumedRemoteKeys.add(keyCode)
                togglePlayPauseFromRemote()
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                consumedRemoteKeys.add(keyCode)
                performRemoteRelativeSeek(-10_000L)
                true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                consumedRemoteKeys.add(keyCode)
                performRemoteRelativeSeek(10_000L)
                true
            }
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                consumedRemoteKeys.add(keyCode)
                isControlsVisible = true
                lastInteractionTick++
                pendingFocusControls = true
                true
            }
            else -> false
        }
    }

    val latestHandleHardwareVolumeKey by rememberUpdatedState<(KeyEvent) -> Boolean> { event ->
        handleHardwareVolumeKey(event)
    }
    val latestHandleHardwareRemoteKey by rememberUpdatedState<(KeyEvent) -> Boolean> { event ->
        handleHardwareRemoteKey(event)
    }

    DisposableEffect(activity) {
        val mainActivity = activity as? MainActivity
        if (mainActivity != null) {
            mainActivity.setPlayerVolumeKeyHandler { event ->
                latestHandleHardwareVolumeKey(event)
            }
            mainActivity.setPlayerRemoteKeyHandler { event ->
                latestHandleHardwareRemoteKey(event)
            }
            onDispose {
                mainActivity.setPlayerVolumeKeyHandler(null)
                mainActivity.setPlayerRemoteKeyHandler(null)
            }
        } else {
            val window = activity?.window
            val originalCallback = window?.callback
            if (window != null && originalCallback != null) {
                window.callback = object : Window.Callback by originalCallback {
                    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                        if (latestHandleHardwareVolumeKey(event)) return true
                        if (latestHandleHardwareRemoteKey(event)) return true
                        return originalCallback.dispatchKeyEvent(event)
                    }
                }
                onDispose {
                    if (window.callback !== originalCallback) {
                        window.callback = originalCallback
                    }
                }
            } else {
                onDispose {}
            }
        }
    }

    LaunchedEffect(hardwareVolumeHudTick, isVolumeDragActive, leftEdgeVolumeVisible) {
        if (hardwareVolumeHudTick > 0 && !isVolumeDragActive && leftEdgeVolumeVisible) {
            delay(1500L)
            if (!isVolumeDragActive) {
                leftEdgeVolumeVisible = false
            }
        }
    }

    LaunchedEffect(brightnessHudTick, isBrightnessDragActive, rightEdgeBrightnessVisible) {
        if (brightnessHudTick > 0 && !isBrightnessDragActive && rightEdgeBrightnessVisible) {
            delay(1500L)
            if (!isBrightnessDragActive) {
                rightEdgeBrightnessVisible = false
            }
        }
    }

    fun applyEqBandsToHardware(
        levelsDb: List<Float>,
        fallbackNightMode: Boolean = isNightModeFallbackActive
    ) {
        val eq = audioFxBundle.equalizer ?: return
        runCatching {
            val numBands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toFloat()
            val maxMb = range[1].toFloat()
            val speechClarityOffsetDb = listOf(-1.0f, 1.0f, 3.5f, 4.0f, 0.5f)
            for (i in 0 until minOf(numBands, levelsDb.size)) {
                val clarityDb = if (fallbackNightMode) {
                    speechClarityOffsetDb.getOrElse(i) { 0f }
                } else {
                    0f
                }
                val targetMb = ((levelsDb[i] + clarityDb) * 100f).coerceIn(minMb, maxMb).toInt().toShort()
                eq.setBandLevel(i.toShort(), targetMb)
            }
        }
    }

    LaunchedEffect(audioFxBundle, isAudioNightModeEnabled) {
        val dpApplied = if (isAudioNightModeEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dp = audioFxBundle.dynamicsProcessing as? DynamicsProcessing
            if (dp != null) {
                runCatching {
                    dp.enabled = true
                    dp.enabled
                }.getOrDefault(false)
            } else {
                false
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    (audioFxBundle.dynamicsProcessing as? DynamicsProcessing)?.enabled = false
                }
            }
            false
        }

        val fallbackNow = isAudioNightModeEnabled && !dpApplied
        isNightModeFallbackActive = fallbackNow

        applyEqBandsToHardware(eqBandsDb.toList(), fallbackNightMode = fallbackNow)
        runCatching {
            audioFxBundle.bassBoost?.setStrength((bassBoostStrength * 1000f).toInt().toShort())
        }
        applyLoudnessEnhancerGain(fraction = volumeFraction, fallbackNightMode = fallbackNow)
    }

    // Bind ExoPlayer to PlaybackService (Media3 MediaSessionService) for lock-screen & Bluetooth controls
    DisposableEffect(exoPlayer, backgroundAudioActive) {
        PlaybackService.attachPlayer(exoPlayer)
        if (backgroundAudioActive) {
            runCatching {
                context.startService(Intent(context, PlaybackService::class.java))
            }
        }
        onDispose {
            if (!backgroundAudioActive) {
                PlaybackService.attachPlayer(null)
            }
        }
    }

    // Extract embedded container chapters (Matroska EBML Chapters / MP4 chpl) off the main thread
    LaunchedEffect(currentVideo.uri, currentVideo.vaultFilePath, currentVideo.filePath) {
        val localPath = currentVideo.vaultFilePath?.takeIf { it.isNotBlank() }
            ?: currentVideo.filePath?.takeIf { it.isNotBlank() }
        val directPlaybackUri = if (currentVideo.isVaultItem && !currentVideo.vaultFilePath.isNullOrBlank()) {
            Uri.fromFile(File(currentVideo.vaultFilePath))
        } else {
            currentVideo.uri
        }
        val parsedContainerChapters = extractContainerChapters(
            context = context,
            uri = directPlaybackUri,
            directFilePath = localPath
        )
        if (parsedContainerChapters.isNotEmpty()) {
            containerChapters = parsedContainerChapters
        }
    }

    // Apply Remember display brightness preference on video open / switch / mode change
    LaunchedEffect(currentVideo.uri, settings.brightnessMemoryMode) {
        val targetSavedBrightness = when (settings.brightnessMemoryMode) {
            BrightnessMemoryMode.OFF -> null
            BrightnessMemoryMode.ALL_VIDEOS -> settings.savedGlobalBrightness.takeIf { it in 0.01f..1.0f }
            BrightnessMemoryMode.PER_VIDEO ->
                settings.savedPerVideoBrightnessMap[currentVideo.uri.toString()]?.takeIf { it in 0.01f..1.0f }
        }
        if (targetSavedBrightness != null) {
            brightnessFraction = targetSavedBrightness
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = targetSavedBrightness
                win.attributes = lp
            }
        } else {
            brightnessFraction = resolveInitialDisplayBrightness(context)
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
        }
    }

    var lastLoadedVideoUri by remember { mutableStateOf<Uri?>(null) }

    // Load media item and restore smart per-video memory when currentVideo, activeDecoderMode, or MKV fallback changes
    LaunchedEffect(currentVideo.uri, activeDecoderMode, disableMatroskaCuesFallback) {
        val isNewVideo = lastLoadedVideoUri != currentVideo.uri
        lastLoadedVideoUri = currentVideo.uri
        if (isNewVideo) {
            embeddedCueCache.clear()
        }
        hasAppliedRememberedTracks = false
        val savedMem = playbackMemoryRepository.getMemory(currentVideo.id, currentVideo.uri.toString())
        rememberedMemory = savedMem

        val rememberRatio = playerHudPrefs.getBoolean("rememberAspectRatio", false)
        scaleMode = if (rememberRatio) {
            val savedName = playerHudPrefs.getString("savedGlobalAspectRatio", null)
            PlayerScaleMode.entries.firstOrNull { it.name == savedName }
                ?: savedMem?.scaleMode
                ?: scaleMode
        } else {
            PlayerScaleMode.FIT
        }

        val rememberSpeed = playerHudPrefs.getBoolean("rememberPlaybackSpeed", false)
        playbackSpeed = if (rememberSpeed) {
            playerHudPrefs.getFloat("savedGlobalPlaybackSpeed", playbackSpeed)
                .coerceIn(0.25f, 4.0f)
        } else {
            settings.defaultPlaybackSpeed.coerceIn(0.25f, 4.0f)
        }

        if (savedMem != null) {
            val clampedSavedSync = SubtitleSyncEngine.clampOffsetMs(savedMem.subtitleSyncOffsetMs)
            subtitleSyncOffsetMs = clampedSavedSync
            liveSubtitleSyncOffsetMs.set(clampedSavedSync)
            lastExoSyncedOffsetMs = clampedSavedSync
            areSubtitlesEnabled = savedMem.areSubtitlesEnabled
            selectedAudioGroupIdx = savedMem.selectedAudioGroupIndex
            selectedAudioTrackIdx = savedMem.selectedAudioTrackIndex
            selectedSubtitleGroupIdx = savedMem.selectedSubtitleGroupIndex
            selectedSubtitleTrackIdx = savedMem.selectedSubtitleTrackIndex

            val savedExtPath = savedMem.externalSubtitlePath
            if (!savedExtPath.isNullOrBlank()) {
                val extFile = File(savedExtPath)
                if (extFile.exists() && externalSubtitleUris.none { it.first.path == extFile.absolutePath }) {
                    latestExternalSubPath = extFile.absolutePath
                    externalSubtitleUris = externalSubtitleUris + Triple(
                        Uri.fromFile(extFile),
                        SubtitleUtils.mimeTypeForFilename(extFile.name),
                        extFile.name
                    )
                }
            }
        } else if (isNewVideo) {
            subtitleSyncOffsetMs = 0L
            liveSubtitleSyncOffsetMs.set(0L)
            lastExoSyncedOffsetMs = 0L
        }

        val subs = externalSubtitleUris.mapIndexed { idx, (subUri, subMime, subLabel) ->
            SubtitleUtils.buildSubtitleConfiguration(
                uri = subUri,
                mimeType = subMime,
                label = "External ${idx + 1}: $subLabel",
                id = "ext_${idx + 1}",
                language = "en",
                isDefault = idx == externalSubtitleUris.lastIndex
            )
        }
        val directPlaybackUri = if (currentVideo.isVaultItem && !currentVideo.vaultFilePath.isNullOrBlank()) {
            Uri.fromFile(File(currentVideo.vaultFilePath))
        } else {
            currentVideo.uri
        }
        val mediaItem = MediaItem.Builder()
            .setUri(directPlaybackUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(currentVideo.title)
                    .setDisplayTitle(currentVideo.displayName)
                    .build()
            )
            .setSubtitleConfigurations(subs)
            .build()

        val fallbackInitialPos = if (currentVideo.id == initialVideo.id && currentVideo.uri == initialVideo.uri) {
            initialSavedPositionMs
        } else {
            0L
        }
        val rememberedPos = savedMem?.resumePositionMs
            ?: fallbackInitialPos.takeIf { it > 0L }
            ?: settings.playbackPositionsMs[currentVideo.id]
            ?: 0L
        val effectiveDuration = currentVideo.durationMs.coerceAtLeast(1000L)
        val isAlreadyCompleted = isVideoPositionWatched(rememberedPos, effectiveDuration)
        val resumablePos = if (isAlreadyCompleted) 0L else rememberedPos.coerceAtLeast(0L)
        val hasPartialProgress = resumablePos > 5000L
        val shouldForceResume = forceResumeOnStart && !hasConsumedForceResume &&
            currentVideo.id == initialVideo.id && currentVideo.uri == initialVideo.uri
        if (shouldForceResume) {
            hasConsumedForceResume = true
        }
        durationMs = effectiveDuration

        val reloadPos = if (preservedReloadPositionMs >= 0L) {
            preservedReloadPositionMs.also { preservedReloadPositionMs = -1L }
        } else {
            null
        }
        val reloadPlayWhenReady = preservedReloadPlayWhenReady.also { preservedReloadPlayWhenReady = null }

        val targetStartPosMs: Long
        val targetPlayWhenReady: Boolean
        when {
            reloadPos != null -> {
                val clampedReload = reloadPos.coerceIn(0L, maxOf(durationMs, effectiveDuration))
                pendingResumePromptMs = null
                targetStartPosMs = clampedReload
                targetPlayWhenReady = reloadPlayWhenReady ?: true
                currentPositionMs = clampedReload
                pendingSeekPositionMs = clampedReload.takeIf { it > 0L }
                pendingSeekTimestampMs = System.currentTimeMillis()
                isSeekSettling = clampedReload > 0L
                persistCurrentVideoMemory(positionOverrideMs = clampedReload)
            }
            shouldForceResume && resumablePos > 0L -> {
                pendingResumePromptMs = null
                targetStartPosMs = resumablePos
                targetPlayWhenReady = true
                currentPositionMs = resumablePos
                pendingSeekPositionMs = resumablePos
                pendingSeekTimestampMs = System.currentTimeMillis()
                isSeekSettling = true
                persistCurrentVideoMemory(resumablePos)
            }
            settings.resumePlaybackMode == ResumePlaybackMode.ASK && hasPartialProgress && !shouldForceResume -> {
                pendingResumePromptMs = resumablePos
                resumePromptCountdownSec = 4
                targetStartPosMs = 0L
                targetPlayWhenReady = false
                currentPositionMs = 0L
                pendingSeekPositionMs = null
                isSeekSettling = false
                onSavePlaybackProgress(currentVideo, resumablePos, effectiveDuration, false)
            }
            settings.resumePlaybackMode == ResumePlaybackMode.RESUME && resumablePos > 0L -> {
                pendingResumePromptMs = null
                targetStartPosMs = resumablePos
                targetPlayWhenReady = true
                currentPositionMs = resumablePos
                pendingSeekPositionMs = resumablePos
                pendingSeekTimestampMs = System.currentTimeMillis()
                isSeekSettling = true
                persistCurrentVideoMemory(resumablePos)
            }
            else -> {
                pendingResumePromptMs = null
                targetStartPosMs = 0L
                targetPlayWhenReady = true
                currentPositionMs = 0L
                pendingSeekPositionMs = null
                isSeekSettling = false
                persistCurrentVideoMemory(0L)
            }
        }

        // Ensure PlayerView points at the active ExoPlayer instance (guards decoder switches against black screen)
        activePlayerView?.let { pv ->
            if (!hasExitedPlayer && pv.player !== exoPlayer) {
                pv.player = exoPlayer
            }
        }
        if (currentVideo.id == initialVideo.id && currentVideo.uri == initialVideo.uri) {
            val hasAudioPref = !initialPreferredAudioLang.isNullOrBlank()
            val hasSubPref = !initialPreferredSubtitleLang.isNullOrBlank()
            if (hasAudioPref || hasSubPref || initialSubtitlesDisabled) {
                val trackBuilder = exoPlayer.trackSelectionParameters.buildUpon()
                if (hasAudioPref) {
                    trackBuilder.setPreferredAudioLanguage(initialPreferredAudioLang)
                }
                when {
                    initialSubtitlesDisabled -> {
                        trackBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        areSubtitlesEnabled = false
                    }
                    hasSubPref -> {
                        trackBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        trackBuilder.setPreferredTextLanguage(initialPreferredSubtitleLang)
                        areSubtitlesEnabled = true
                    }
                }
                exoPlayer.trackSelectionParameters = trackBuilder.build()
            }
        }
        exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
        exoPlayer.setMediaItem(mediaItem, targetStartPosMs)
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed)
        exoPlayer.repeatMode = if (loopSingleActive) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        exoPlayer.volume = if (isMuted) 0f else 1f
        exoPlayer.playWhenReady = targetPlayWhenReady
        exoPlayer.prepare()
    }

    fun executePlayerExitImmediately() {
        if (hasExitedPlayer) return
        hasExitedPlayer = true
        val lastPositionMs = (pendingResumePromptMs ?: exoPlayer.currentPosition).coerceAtLeast(0L)
        val totalDurationMs = exoPlayer.duration.takeIf { it > 0L }
            ?: durationMs.takeIf { it > 0L }
            ?: currentVideo.durationMs.coerceAtLeast(0L)
        val isEnded = exoPlayer.playbackState == Player.STATE_ENDED

        // Clear transient overlay/sheet/gesture/banner states synchronously so nothing ghosts over the list
        isControlsVisible = false
        activeDrawer = PlayerDrawerType.NONE
        showSpeedBar = false
        showSubtitleSyncBar = false
        showDecoderDialog = false
        showSleepTimerDialog = false
        showInfoDialog = false
        showRenameDialog = false
        showOnlineSubtitleDialog = false
        showDisplayInPlaybackDialog = false
        showGesturesGuide = false
        wasPlayingBeforeGesturesGuide = false
        showLeaveConfirmDialog = false
        activeInteractivePopup = null
        centerBanner = null
        lastDisplayedBanner = null
        seekRippleState = null
        showZoomMiniMap = false
        isZoomOrPanGestureActive = false
        isTemporary2xActive = false
        leftEdgeVolumeVisible = false
        isVolumeDragActive = false
        rightEdgeBrightnessVisible = false
        isBrightnessDragActive = false

        // Hide SurfaceView and detach player immediately so hardware overlay cannot flash during fadeOut
        exoPlayer.playWhenReady = false
        activePlayerView?.apply {
            visibility = android.view.View.INVISIBLE
            keepScreenOn = false
            setKeepContentOnPlayerReset(false)
            player = null
        }

        // Update in-memory Continue Watching progress state on the spot & dispatch async Dispatchers.IO persistence
        durationMs = totalDurationMs
        persistCurrentVideoMemory(
            positionOverrideMs = lastPositionMs,
            isPlaybackEnded = isEnded
        )

        // Restore Portrait orientation & clear activePlayingVideo = null immediately on the first frame (<16ms)
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onClosePlayer()
    }

    suspend fun executeSleepTimerFadeAndExit() {
        if (isSleepFadeOutRunning) return
        isSleepFadeOutRunning = true
        val startVolume = exoPlayer.volume.coerceIn(0f, 1f)
        val fadeSteps = 20
        for (step in 1..fadeSteps) {
            val fraction = 1f - (step.toFloat() / fadeSteps.toFloat())
            exoPlayer.volume = (startVolume * fraction).coerceIn(0f, 1f)
            delay(100L)
        }
        exoPlayer.pause()
        exoPlayer.volume = if (isMuted) 0f else 1f
        sleepTimerSelection = SleepTimerSelection.Off
        sleepTimerRemainingSeconds = null
        executePlayerExitImmediately()
    }

    // Apply configured 8-mode VideoOrientationMode after dark player surface has mounted
    fun applyConfiguredOrientation(
        videoW: Int,
        videoH: Int,
        rotationDegrees: Int = 0,
        explicitTargetOrientation: Int? = null
    ) {
        if (hasExitedPlayer) return
        val act = activity ?: return
        val resolvedOrientation = explicitTargetOrientation ?: resolveTargetActivityOrientation(
            mode = settings.videoOrientationMode,
            width = videoW,
            height = videoH,
            rotationDegrees = rotationDegrees
        )
        val targetOrientation = if (
            settings.videoOrientationMode == VideoOrientationMode.VIDEO &&
            resolvedOrientation == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        ) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            resolvedOrientation
        }
        val normalizedRot = ((rotationDegrees % 360) + 360) % 360
        val isRotated90or270 = (normalizedRot == 90 || normalizedRot == 270)
        val effectiveWidth = if (isRotated90or270) videoH else videoW
        val effectiveHeight = if (isRotated90or270) videoW else videoH

        isLandscape = when (targetOrientation) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE -> true
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT,
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT -> false
            else -> effectiveWidth >= effectiveHeight
        }
        if (act.requestedOrientation != targetOrientation) {
            act.requestedOrientation = targetOrientation
        }
    }

    // Apply target orientation synchronously on the very first frame (zero artificial delay)
    // so landscape videos open straight into landscape without a portrait flash.
    var lastAppliedOrientationKey by remember { mutableStateOf<Pair<Long, VideoOrientationMode>?>(null) }
    SideEffect {
        val orientationKey = currentVideo.id to settings.videoOrientationMode
        if (!hasExitedPlayer && lastAppliedOrientationKey != orientationKey) {
            lastAppliedOrientationKey = orientationKey
            hasCommittedInitialPlayerFrame = true
            manualOrientationOverridden = false
            applyConfiguredOrientation(
                videoW = activeVideoWidth.takeIf { it > 0 } ?: currentVideo.width,
                videoH = activeVideoHeight.takeIf { it > 0 } ?: currentVideo.height,
                rotationDegrees = activeVideoRotation
            )
        }
    }

    fun requestPlayerExit() {
        if (latestSettings.confirmBeforeLeavingPlayback) {
            showLeaveConfirmDialog = true
        } else {
            executePlayerExitImmediately()
        }
    }

    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = true) { progress: Flow<BackEventCompat> ->
        try {
            progress.collect { backEvent ->
                predictiveBackProgress = if (isScreenLocked) {
                    0f
                } else {
                    backEvent.progress.coerceIn(0f, 1f)
                }
            }
            predictiveBackProgress = 0f
            if (isScreenLocked) {
                isControlsVisible = true
                lastInteractionTick++
            } else if (showGesturesGuide) {
                showGesturesGuide = false
                if (wasPlayingBeforeGesturesGuide) {
                    exoPlayer.play()
                }
                wasPlayingBeforeGesturesGuide = false
            } else if (showLeaveConfirmDialog) {
                showLeaveConfirmDialog = false
            } else if (activeDrawer != PlayerDrawerType.NONE) {
                activeDrawer = PlayerDrawerType.NONE
            } else if (showSpeedBar) {
                showSpeedBar = false
            } else if (showSubtitleSyncBar) {
                showSubtitleSyncBar = false
            } else if (isControlsVisible &&
                (remoteInputModeManager.inputMode == InputMode.Keyboard || !remoteLocalView.isInTouchMode)
            ) {
                isControlsVisible = false
                isTopHudFocused = false
                isBottomHudFocused = false
            } else {
                requestPlayerExit()
            }
        } catch (_: CancellationException) {
            predictiveBackProgress = 0f
        }
    }

    // Keep-screen-on, adaptive status bar brightness, & orientation restoration when leaving player
    val localView = LocalView.current
    val latestIsDarkTheme by rememberUpdatedState(LocalExtendedPalette.current.isDark)
    val isAdaptiveLightStatusBar = rememberVideoLuminanceState(
        playerView = activePlayerView,
        isControlsVisible = isControlsVisible,
        isPlaying = isPlaying,
        isInPipMode = isInPipMode
    )

    DisposableEffect(Unit) {
        activity?.window?.let { win ->
            win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            WindowCompat.getInsetsController(win, localView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
        onDispose {
            activity?.window?.let { win ->
                win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
                WindowCompat.getInsetsController(win, localView).apply {
                    show(WindowInsetsCompat.Type.systemBars())
                    isAppearanceLightStatusBars = !latestIsDarkTheme
                    isAppearanceLightNavigationBars = !latestIsDarkTheme
                }
            }
            if (!hasExitedPlayer) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
    }

    // Sync system status & navigation bars cleanly with player HUD tap / auto-hide visibility
    LaunchedEffect(isControlsVisible, isInPipMode) {
        if (!isInPipMode) {
            activity?.window?.let { win ->
                val insetsController = WindowCompat.getInsetsController(win, localView)
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (isControlsVisible) {
                    insetsController.show(WindowInsetsCompat.Type.systemBars())
                } else {
                    insetsController.hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    // Dynamically match status bar icons/text to top scrim (white) or sampled video frame luminance
    LaunchedEffect(isControlsVisible, isAdaptiveLightStatusBar, isInPipMode) {
        if (!isInPipMode) {
            activity?.window?.let { win ->
                val insetsController = WindowCompat.getInsetsController(win, localView)
                insetsController.isAppearanceLightStatusBars = if (isControlsVisible) {
                    false
                } else {
                    isAdaptiveLightStatusBar
                }
            }
        }
    }

    // Immediately collapse HUD & overlays when entering PiP and restore HUD cleanly on exit
    var wasInPipBefore by remember { mutableStateOf(isInPipMode) }
    LaunchedEffect(isInPictureInPictureMode) {
        localIsInPipMode = isInPictureInPictureMode ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                componentActivity?.isInPictureInPictureMode == true)
    }
    LaunchedEffect(isInPipMode) {
        if (isInPipMode) {
            wasInPipBefore = true
            activity?.window?.decorView?.setBackgroundColor(android.graphics.Color.BLACK)
            isControlsVisible = false
            isTemporary2xActive = false
            activeDrawer = PlayerDrawerType.NONE
            showSpeedBar = false
            showSubtitleSyncBar = false
            showDecoderDialog = false
            showSleepTimerDialog = false
            showInfoDialog = false
            showRenameDialog = false
            showOnlineSubtitleDialog = false
            showDisplayInPlaybackDialog = false
            showGesturesGuide = false
            wasPlayingBeforeGesturesGuide = false
            showLeaveConfirmDialog = false
            leftEdgeVolumeVisible = false
            isVolumeDragActive = false
            rightEdgeBrightnessVisible = false
            isBrightnessDragActive = false
            centerBanner = null
        } else if (wasInPipBefore) {
            wasInPipBefore = false
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val hwFraction = (curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
            if (volumeFraction <= 1.0f || hwFraction < 0.99f) {
                volumeFraction = hwFraction
                isMuted = curVol == 0
            }
            isControlsVisible = true
            lastInteractionTick++
        }
    }

    // Track Activity PiP transitions directly as well for immediate local sync
    DisposableEffect(componentActivity) {
        if (componentActivity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            onDispose {}
        } else {
            val consumer = Consumer<PictureInPictureModeChangedInfo> { info ->
                val enteredPip = info.isInPictureInPictureMode
                localIsInPipMode = enteredPip
                if (enteredPip) {
                    activity?.window?.decorView?.setBackgroundColor(android.graphics.Color.BLACK)
                    isControlsVisible = false
                }
            }
            componentActivity.addOnPictureInPictureModeChangedListener(consumer)
            onDispose {
                componentActivity.removeOnPictureInPictureModeChangedListener(consumer)
            }
        }
    }

    // Sync Android 12+ Auto-PiP params, aspect ratio, and RemoteAction Play/Pause state live
    LaunchedEffect(
        isPlaying,
        isScreenLocked,
        settings.backgroundAudioOrPipOnHome,
        activeVideoWidth,
        activeVideoHeight,
        activeVideoRotation
    ) {
        val activeForAutoPip = isPlaying && !isScreenLocked
        val allowAutoPip = activeForAutoPip && settings.backgroundAudioOrPipOnHome
        onPipMetadataChanged(activeVideoWidth, activeVideoHeight, activeVideoRotation, activeForAutoPip)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
            runCatching {
                val params = buildPlayerPictureInPictureParams(
                    context = context,
                    width = activeVideoWidth,
                    height = activeVideoHeight,
                    rotationDegrees = activeVideoRotation,
                    isPlaying = isPlaying,
                    autoEnterEnabled = allowAutoPip
                )
                activity.setPictureInPictureParams(params)
            }
        }
    }

    // Explicitly disable Android 12+ Auto-PiP when leaving VideoPlayerScreen back to Home/Browser
    DisposableEffect(activity) {
        onDispose {
            onPipMetadataChanged(0, 0, 0, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activity != null) {
                runCatching {
                    activity.setPictureInPictureParams(
                        PictureInPictureParams.Builder()
                            .setAutoEnterEnabled(false)
                            .build()
                    )
                }
            }
        }
    }

    // Handle PiP RemoteAction broadcasts (Rewind 10s, Play/Pause, Forward 10s)
    DisposableEffect(context, exoPlayer) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != ACTION_PIP_CONTROL) return
                when (intent.getIntExtra(EXTRA_PIP_CONTROL_TYPE, -1)) {
                    PIP_CONTROL_REWIND -> {
                        val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                        performSeek(target)
                    }
                    PIP_CONTROL_PLAY_PAUSE -> {
                        if (exoPlayer.isPlaying) {
                            exoPlayer.pause()
                        } else {
                            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                exoPlayer.seekTo(0L)
                            }
                            exoPlayer.play()
                        }
                    }
                    PIP_CONTROL_FORWARD -> {
                        val total = exoPlayer.duration.takeIf { it > 0L } ?: durationMs
                        val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(total)
                        performSeek(target)
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // Pause playback on background unless Background Audio or PiP mode is active
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer, backgroundAudioActive, currentVideo) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (!hasExitedPlayer) {
                        persistCurrentVideoMemory()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    val inPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                        activity?.isInPictureInPictureMode == true
                    if (!inPip && !backgroundAudioActive && !hasExitedPlayer) {
                        exoPlayer.pause()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                    reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
                ) {
                    val target = pendingSeekPositionMs
                    if (target != null) {
                        val landedPos = newPosition.positionMs.coerceAtLeast(0L)
                        if (landedPos < 1_000L && target > 5_000L) {
                            if (latestIsLargeOrMkvVideo && !disableMatroskaCuesFallback && !hasAttemptedSeekSnapRecovery) {
                                hasAttemptedSeekSnapRecovery = true
                                preservedReloadPositionMs = target
                                preservedReloadPlayWhenReady = exoPlayer.playWhenReady
                                disableMatroskaCuesFallback = true
                            }
                            return
                        }
                        if (exoPlayer.playbackState == Player.STATE_READY && !exoPlayer.isLoading) {
                            val elapsed = System.currentTimeMillis() - pendingSeekTimestampMs
                            if (abs(landedPos - target) <= 10_000L || elapsed >= 800L) {
                                pendingSeekPositionMs = null
                                isSeekSettling = false
                                if (!isScrubbing) {
                                    currentPositionMs = landedPos
                                }
                            } else if (!isScrubbing) {
                                currentPositionMs = target
                            }
                        } else if (!isScrubbing) {
                            currentPositionMs = landedPos.takeIf { it > 0L } ?: target
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val recoveryPos = (pendingSeekPositionMs
                    ?: currentPositionMs.takeIf { it > 0L }
                    ?: exoPlayer.currentPosition)
                    .coerceAtLeast(0L)
                android.util.Log.e(
                    "AuraPlayer",
                    "PlaybackException [${error.errorCodeName}] at ${recoveryPos}ms (decoder=$activeDecoderMode)",
                    error
                )
                val isDecoderError = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ||
                    error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED
                if (latestIsLargeOrMkvVideo && !isDecoderError && !disableMatroskaCuesFallback && !hasAttemptedSeekSnapRecovery) {
                    hasAttemptedSeekSnapRecovery = true
                    preservedReloadPositionMs = recoveryPos
                    preservedReloadPlayWhenReady = exoPlayer.playWhenReady
                    disableMatroskaCuesFallback = true
                } else if (isDecoderError && activeDecoderMode != DecoderPriority.SW && !hasAttemptedSwDecoderRecovery) {
                    hasAttemptedSwDecoderRecovery = true
                    preservedReloadPositionMs = recoveryPos
                    preservedReloadPlayWhenReady = exoPlayer.playWhenReady
                    activeDecoderMode = DecoderPriority.SW
                    showCenterToast("Switching to SW decoder")
                } else if (!hasAttemptedErrorRePrepare && recoveryPos > 0L) {
                    hasAttemptedErrorRePrepare = true
                    val resumePlay = exoPlayer.playWhenReady
                    pendingSeekPositionMs = recoveryPos
                    pendingSeekTimestampMs = System.currentTimeMillis()
                    isSeekSettling = true
                    exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                    exoPlayer.seekTo(recoveryPos)
                    exoPlayer.playWhenReady = resumePlay
                    exoPlayer.prepare()
                } else {
                    pendingSeekPositionMs = null
                    isSeekSettling = false
                    showCenterToast("Playback error: ${error.errorCodeName}")
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing &&
                    exoPlayer.playbackState != Player.STATE_IDLE &&
                    exoPlayer.playbackState != Player.STATE_ENDED &&
                    latestPendingResumePromptMs == null
                ) {
                    latestPersistCurrentVideoMemory(null, false)
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                activeAudioSessionId = audioSessionId
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                chapters = buildVideoChapters(mediaMetadata, durationMs, latestCombinedRawChapters)
            }

            override fun onMetadata(metadata: Metadata) {
                val extracted = mutableListOf<VideoChapter>()
                for (i in 0 until metadata.length()) {
                    val entry = metadata.get(i)
                    if (entry is ChapterFrame && entry.startTimeMs >= 0) {
                        var title = ""
                        for (s in 0 until entry.subFrameCount) {
                            val sub = entry.getSubFrame(s)
                            if (sub is TextInformationFrame && sub.id == "TIT2") {
                                title = sub.values.firstOrNull().orEmpty().trim()
                                if (title.isNotEmpty()) break
                            }
                        }
                        if (title.isEmpty()) {
                            title = entry.chapterId.trim().ifEmpty { "Chapter ${extracted.size + 1}" }
                        }
                        extracted.add(
                            VideoChapter(
                                title = title,
                                startTimeMs = entry.startTimeMs.toLong()
                            )
                        )
                    }
                }
                if (extracted.isNotEmpty()) {
                    val mergedId3 = (id3Chapters + extracted)
                        .distinctBy { it.startTimeMs }
                        .sortedBy { it.startTimeMs }
                    id3Chapters = mergedId3
                    val combined = (mergedId3 + containerChapters)
                        .distinctBy { it.startTimeMs }
                        .sortedBy { it.startTimeMs }
                    chapters = buildVideoChapters(exoPlayer.mediaMetadata, durationMs, combined)
                }
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                val rot = ((videoSize.unappliedRotationDegrees % 360) + 360) % 360
                val isRotated90or270 = (rot == 90 || rot == 270)
                val effectiveW = if (isRotated90or270) videoSize.height else videoSize.width
                val effectiveH = if (isRotated90or270) videoSize.width else videoSize.height
                if (effectiveW > 0 && effectiveH > 0) {
                    activeVideoWidth = videoSize.width
                    activeVideoHeight = videoSize.height
                    activeVideoRotation = rot
                    detectedResolutionText = "${effectiveW}×${effectiveH}"
                    val initialDimensionsUnknown = latestCurrentVideo.width <= 0 || latestCurrentVideo.height <= 0
                    if (initialDimensionsUnknown &&
                        !manualOrientationOverridden &&
                        hasCommittedInitialPlayerFrame &&
                        !hasExitedPlayer
                    ) {
                        applyConfiguredOrientation(
                            videoW = videoSize.width,
                            videoH = videoSize.height,
                            rotationDegrees = rot
                        )
                    }
                }
            }

            override fun onCues(cueGroup: CueGroup) {
                if (!areSubtitlesEnabled) {
                    activeCueLines = emptyList()
                    return
                }
                val hasExternalTimeline = activeExternalCues != null && !subtitleStyleConfig.useEmbeddedAssStyles
                if (!hasExternalTimeline) {
                    activeCueLines = cueGroup.cues
                        .mapNotNull { cue -> cue.text?.toString()?.trim() }
                        .filter { it.isNotEmpty() }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val (parsedAudio, parsedSubs) = parseExoTracks(tracks)
                audioTracks = parsedAudio
                subtitleTracks = parsedSubs

                if (selectedAudioGroupIdx >= 0 && selectedAudioTrackIdx >= 0) {
                    val audioGroup = tracks.groups.getOrNull(selectedAudioGroupIdx)
                    if (audioGroup != null && selectedAudioTrackIdx in 0 until audioGroup.length) {
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .setOverrideForType(
                                TrackSelectionOverride(audioGroup.mediaTrackGroup, selectedAudioTrackIdx)
                            )
                            .build()
                    }
                }

                val pendingLabel = pendingExternalSubtitleLabel
                if (pendingLabel != null) {
                    val matchedExternal = parsedSubs.lastOrNull { it.label == pendingLabel }
                        ?: parsedSubs.lastOrNull { it.isExternal }
                    val matchedGroup = matchedExternal?.let { tracks.groups.getOrNull(it.groupIndex) }
                    if (matchedExternal != null && matchedGroup != null) {
                        pendingExternalSubtitleLabel = null
                        areSubtitlesEnabled = true
                        selectedSubtitleGroupIdx = matchedExternal.groupIndex
                        selectedSubtitleTrackIdx = matchedExternal.trackIndex
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(
                                TrackSelectionOverride(matchedGroup.mediaTrackGroup, matchedExternal.trackIndex)
                            )
                            .build()
                    }
                }

                if (!hasAppliedRememberedTracks) {
                    hasAppliedRememberedTracks = true
                    val mem = rememberedMemory
                    if (mem != null) {
                        selectedAudioGroupIdx = mem.selectedAudioGroupIndex
                        selectedAudioTrackIdx = mem.selectedAudioTrackIndex
                        val audioGroup = tracks.groups.getOrNull(mem.selectedAudioGroupIndex)
                        if (audioGroup != null && mem.selectedAudioTrackIndex in 0 until audioGroup.length) {
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                .setOverrideForType(
                                    TrackSelectionOverride(audioGroup.mediaTrackGroup, mem.selectedAudioTrackIndex)
                                )
                                .build()
                        }
                        if (!mem.areSubtitlesEnabled) {
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                .build()
                        } else {
                            val subGroup = tracks.groups.getOrNull(mem.selectedSubtitleGroupIndex)
                            if (subGroup != null && mem.selectedSubtitleTrackIndex in 0 until subGroup.length) {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(
                                        TrackSelectionOverride(subGroup.mediaTrackGroup, mem.selectedSubtitleTrackIndex)
                                    )
                                    .build()
                            }
                        }
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isExoBuffering = playbackState == Player.STATE_BUFFERING
                if (exoPlayer.duration > 0) {
                    durationMs = exoPlayer.duration
                    chapters = buildVideoChapters(exoPlayer.mediaMetadata, durationMs, latestCombinedRawChapters)
                }
                if (playbackState == Player.STATE_READY) {
                    val pendingTarget = pendingSeekPositionMs
                    if (pendingTarget != null) {
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        val elapsed = System.currentTimeMillis() - pendingSeekTimestampMs
                        val snappedBackToZero = pos < 1_000L && pendingTarget > 5_000L
                        if (!snappedBackToZero && (abs(pos - pendingTarget) <= 2_500L || elapsed >= 800L)) {
                            pendingSeekPositionMs = null
                            isSeekSettling = false
                            if (!isScrubbing) {
                                currentPositionMs = pos
                            }
                        }
                    }
                    val currentTracks = exoPlayer.currentTracks
                    val audioGroup = currentTracks.groups.getOrNull(selectedAudioGroupIdx)
                    if (selectedAudioGroupIdx >= 0 && selectedAudioTrackIdx >= 0 && audioGroup != null && selectedAudioTrackIdx in 0 until audioGroup.length) {
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .setOverrideForType(
                                TrackSelectionOverride(audioGroup.mediaTrackGroup, selectedAudioTrackIdx)
                            )
                            .build()
                    } else if (!isAudioDisabled) {
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .build()
                    }
                }
                if (playbackState == Player.STATE_ENDED) {
                    val completedPos = exoPlayer.duration.takeIf { it > 0L }
                        ?: latestDurationMs.takeIf { it > 0L }
                        ?: latestCurrentVideo.durationMs.coerceAtLeast(1L)
                    latestPersistCurrentVideoMemory(completedPos, true)
                    if (sleepTimerSelection == SleepTimerSelection.EndOfVideo) {
                        coroutineScope.launch {
                            executeSleepTimerFadeAndExit()
                        }
                    } else if (shuffleActive && effectivePlaylist.size > 1) {
                        val nextIdx = (effectivePlaylist.indices - currentIndex).random()
                        currentIndex = nextIdx
                    } else if (latestSettings.autoPlayNextEpisode && currentIndex < effectivePlaylist.lastIndex) {
                        val nextVid = effectivePlaylist.getOrNull(currentIndex + 1)
                        val nextMarkerKey = "next_video_${latestCurrentVideo.id}"
                        if (nextVid != null && nextMarkerKey !in dismissedMarkerIds) {
                            activeInteractivePopup = InteractivePlaybackPopup.NextVideo(
                                markerId = nextMarkerKey,
                                nextVideoTitle = nextVid.title
                            )
                        }
                        isControlsVisible = true
                    } else {
                        isControlsVisible = true
                    }
                }
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            if (!hasExitedPlayer) {
                latestPersistCurrentVideoMemory(null, exoPlayer.playbackState == Player.STATE_ENDED)
            }
            exoPlayer.removeListener(listener)
            // Only detach PlayerView if it is still bound to THIS disposed ExoPlayer instance;
            // prevents decoder switches from clearing the newly bound player's video surface.
            if (activePlayerView?.player === exoPlayer) {
                activePlayerView?.player = null
            }
            exoPlayer.playWhenReady = false
            // Release ExoPlayer asynchronously after the UI navigation frame commits so closing feels instant (<16ms)
            Handler(Looper.getMainLooper()).post {
                runCatching {
                    exoPlayer.stop()
                    exoPlayer.release()
                }
            }
        }
    }

    // 6-second interactive countdown timer for Skip Intro, Skip Outro, and Next Video popups:
    // If not tapped within 6 seconds, smoothly hides the popup and records the marker in dismissedMarkerIds.
    LaunchedEffect(activeInteractivePopup?.markerId) {
        val currentPopup = activeInteractivePopup ?: return@LaunchedEffect
        val totalWindowMs = 6000L
        val stepMs = 50L
        var elapsedMs = 0L
        popupCountdownFraction = 1f
        while (elapsedMs < totalWindowMs) {
            delay(stepMs)
            if (activeInteractivePopup?.markerId != currentPopup.markerId) return@LaunchedEffect
            elapsedMs += stepMs
            popupCountdownFraction = (1f - (elapsedMs.toFloat() / totalWindowMs.toFloat())).coerceIn(0f, 1f)
        }
        if (activeInteractivePopup?.markerId == currentPopup.markerId) {
            if (currentPopup.markerId !in dismissedMarkerIds) {
                dismissedMarkerIds.add(currentPopup.markerId)
            }
            activeInteractivePopup = null
        }
    }

    // 60/120fps Smooth Playback Progress Interpolation while seekbar is visible and playing
    LaunchedEffect(
        exoPlayer,
        isPlaying,
        playbackSpeed,
        isTemporary2xActive,
        isControlsVisible,
        settings.showSeekbarWhenControlsHidden,
        isScrubbing,
        isSeekSettling
    ) {
        val seekbarVisible = isControlsVisible || settings.showSeekbarWhenControlsHidden
        if (!isPlaying || !seekbarVisible || isUserSeeking) return@LaunchedEffect

        var anchorExoPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        var anchorRealtimeMs = SystemClock.elapsedRealtime()
        while (true) {
            withFrameNanos {
                val nowRealtimeMs = SystemClock.elapsedRealtime()
                val elapsedMs = (nowRealtimeMs - anchorRealtimeMs).coerceAtLeast(0L)
                if (elapsedMs >= 500L) {
                    anchorExoPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    anchorRealtimeMs = nowRealtimeMs
                    if (pendingSeekPositionMs == null && !isUserSeeking) {
                        currentPositionMs = anchorExoPosMs
                    }
                } else if (pendingSeekPositionMs == null && !isUserSeeking) {
                    val activeSpeed = if (isTemporary2xActive) {
                        settings.holdForSpeedMultiplier.coerceIn(0.5f, 4.0f)
                    } else {
                        playbackSpeed.coerceIn(0.25f, 4.0f)
                    }
                    val totalDur = exoPlayer.duration.takeIf { it > 0L } ?: durationMs.coerceAtLeast(1000L)
                    val interpolated = (anchorExoPosMs + (elapsedMs * activeSpeed).toLong())
                        .coerceIn(0L, totalDur)
                    currentPositionMs = interpolated
                }
            }
        }
    }

    // Poll playback position smoothly + A-B repeat + Interactive Skip Intro / Skip Outro / Next Video popup detection
    LaunchedEffect(exoPlayer, isPlaying, currentVideo, abRepeatStartMs, abRepeatEndMs) {
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val pendingTarget = pendingSeekPositionMs
            if (pendingTarget != null) {
                val elapsedSinceSeek = System.currentTimeMillis() - pendingSeekTimestampMs
                val snappedBackToZero = pos < 1_000L && pendingTarget > 5_000L
                val settledNearTarget = !snappedBackToZero && abs(pos - pendingTarget) <= 1_500L
                val readyAfterSettling = !snappedBackToZero &&
                    exoPlayer.playbackState == Player.STATE_READY &&
                    !exoPlayer.isLoading &&
                    elapsedSinceSeek >= 1_200L
                if (snappedBackToZero &&
                    elapsedSinceSeek >= 1_500L &&
                    latestIsLargeOrMkvVideo &&
                    !disableMatroskaCuesFallback &&
                    !hasAttemptedSeekSnapRecovery
                ) {
                    hasAttemptedSeekSnapRecovery = true
                    preservedReloadPositionMs = pendingTarget
                    preservedReloadPlayWhenReady = exoPlayer.playWhenReady
                    disableMatroskaCuesFallback = true
                } else if (settledNearTarget || readyAfterSettling || elapsedSinceSeek >= 4_500L) {
                    pendingSeekPositionMs = null
                    isSeekSettling = false
                    if (!isScrubbing) {
                        currentPositionMs = pos
                    }
                } else if (!isScrubbing) {
                    currentPositionMs = pendingTarget
                }
            } else if (!isUserSeeking) {
                currentPositionMs = pos
            }
            if (exoPlayer.duration > 0 && exoPlayer.duration != durationMs) {
                durationMs = exoPlayer.duration
                chapters = buildVideoChapters(exoPlayer.mediaMetadata, durationMs, latestCombinedRawChapters)
            }
            val startA = abRepeatStartMs
            val endB = abRepeatEndMs
            if (startA != null && endB != null && endB > startA && pos >= endB) {
                performSeek(startA)
            }

            // Interactive popup detection for Auto-Skip Intro, Auto-Skip Outro, & Autoplay Next Video
            val totalDur = exoPlayer.duration.takeIf { it > 0L } ?: durationMs
            if (isPlaying &&
                pendingTarget == null &&
                !isScrubbing &&
                latestPendingResumePromptMs == null &&
                totalDur > 0L
            ) {
                val activeMarkers = latestChapterMarkers
                val introMatch = if (latestSettings.autoSkipIntro) {
                    activeMarkers.firstOrNull { marker ->
                        val chapterKey = "intro:${marker.startMs}:${marker.title}"
                        chapterKey !in dismissedMarkerIds &&
                            isIntroChapterTitle(marker.title) &&
                            (marker.endMs - marker.startMs) >= 1000L &&
                            pos in marker.startMs..(marker.endMs - 500L)
                    }
                } else {
                    null
                }

                val fallbackOpeningIntroActive = latestSettings.autoSkipIntro &&
                    introMatch == null &&
                    activeMarkers.none { isIntroChapterTitle(it.title) } &&
                    totalDur >= 180_000L &&
                    pos in 5_000L..90_000L &&
                    "intro:opening_window" !in dismissedMarkerIds

                val outroMatch = if (latestSettings.autoSkipOutro) {
                    activeMarkers.firstOrNull { marker ->
                        val chapterKey = "outro:${marker.startMs}:${marker.title}"
                        chapterKey !in dismissedMarkerIds &&
                            isOutroChapterTitle(marker.title) &&
                            (marker.endMs - marker.startMs) >= 1000L &&
                            pos in marker.startMs..(marker.endMs - 500L)
                    }
                } else {
                    null
                }

                val remainingMs = (totalDur - pos).coerceAtLeast(0L)
                val hasNextInPlaylist = effectivePlaylist.size > 1 && currentIndex < effectivePlaylist.lastIndex
                val nextVideoMarkerKey = "next_video_${currentVideo.id}"
                val shouldShowNextVideoPopup = latestSettings.autoPlayNextEpisode &&
                    hasNextInPlaylist &&
                    remainingMs in 1L..10_000L &&
                    nextVideoMarkerKey !in dismissedMarkerIds

                when {
                    introMatch != null -> {
                        val key = "intro:${introMatch.startMs}:${introMatch.title}"
                        if (activeInteractivePopup?.markerId != key) {
                            activeInteractivePopup = InteractivePlaybackPopup.SkipIntro(
                                markerId = key,
                                targetSeekMs = introMatch.endMs.coerceIn(0L, totalDur),
                                subtitleText = introMatch.title
                            )
                        }
                    }
                    fallbackOpeningIntroActive -> {
                        val key = "intro:opening_window"
                        if (activeInteractivePopup?.markerId != key) {
                            activeInteractivePopup = InteractivePlaybackPopup.SkipIntro(
                                markerId = key,
                                targetSeekMs = (pos + 85_000L).coerceAtMost(totalDur)
                            )
                        }
                    }
                    outroMatch != null -> {
                        val key = "outro:${outroMatch.startMs}:${outroMatch.title}"
                        if (activeInteractivePopup?.markerId != key) {
                            activeInteractivePopup = InteractivePlaybackPopup.SkipOutro(
                                markerId = key,
                                targetSeekMs = outroMatch.endMs.coerceIn(0L, totalDur),
                                hasPostCredits = outroMatch.endMs < totalDur - 1500L,
                                subtitleText = outroMatch.title
                            )
                        }
                    }
                    shouldShowNextVideoPopup -> {
                        val nextVid = effectivePlaylist.getOrNull(currentIndex + 1)
                        if (nextVid != null && activeInteractivePopup?.markerId != nextVideoMarkerKey) {
                            activeInteractivePopup = InteractivePlaybackPopup.NextVideo(
                                markerId = nextVideoMarkerKey,
                                nextVideoTitle = nextVid.title
                            )
                        }
                    }
                }
            }

            delay(180L)
        }
    }

    // Immediate real-time subtitle evaluation for external files & cached embedded cues
    val subtitleEvalPositionMs = if (isScrubbing) {
        scrubPositionMs
    } else {
        pendingSeekPositionMs ?: currentPositionMs
    }
    LaunchedEffect(
        areSubtitlesEnabled,
        activeExternalCues,
        subtitleSyncOffsetMs,
        subtitleEvalPositionMs,
        embeddedCueRevision,
        subtitleStyleConfig.useEmbeddedAssStyles
    ) {
        if (!areSubtitlesEnabled) {
            activeCueLines = emptyList()
            return@LaunchedEffect
        }
        val externalCues = activeExternalCues
        if (externalCues != null && !subtitleStyleConfig.useEmbeddedAssStyles) {
            activeCueLines = SubtitleSyncEngine.activeCueLinesAt(
                cues = externalCues,
                playbackPositionMs = subtitleEvalPositionMs,
                syncOffsetMs = subtitleSyncOffsetMs
            )
        } else if (subtitleSyncOffsetMs != 0L &&
            embeddedCueCache.isNotEmpty() &&
            !subtitleStyleConfig.useEmbeddedAssStyles
        ) {
            val snapshot = embeddedCueCache.snapshot()
            val lookupMs = subtitleEvalPositionMs - subtitleSyncOffsetMs
            val hasCoverage = snapshot.any {
                lookupMs in (it.startTimeMs - 1200L)..(it.endTimeMs + 1200L)
            }
            if (hasCoverage) {
                activeCueLines = SubtitleSyncEngine.activeCueLinesAt(
                    cues = snapshot,
                    playbackPositionMs = subtitleEvalPositionMs,
                    syncOffsetMs = subtitleSyncOffsetMs
                )
            }
        }
    }

    // High-frequency (40ms) real-time subtitle polling while playing with parsed external cues or active embedded offset
    LaunchedEffect(
        exoPlayer,
        isPlaying,
        areSubtitlesEnabled,
        isScrubbing,
        activeExternalCues,
        subtitleSyncOffsetMs,
        subtitleStyleConfig.useEmbeddedAssStyles
    ) {
        val needsDirectPolling = isPlaying &&
            areSubtitlesEnabled &&
            !isScrubbing &&
            !subtitleStyleConfig.useEmbeddedAssStyles &&
            (activeExternalCues != null || (subtitleSyncOffsetMs != 0L && embeddedCueCache.isNotEmpty()))
        if (!needsDirectPolling) return@LaunchedEffect

        while (true) {
            val livePos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val externalCues = activeExternalCues
            if (externalCues != null) {
                val lines = SubtitleSyncEngine.activeCueLinesAt(
                    cues = externalCues,
                    playbackPositionMs = livePos,
                    syncOffsetMs = subtitleSyncOffsetMs
                )
                if (lines != activeCueLines) {
                    activeCueLines = lines
                }
            } else if (subtitleSyncOffsetMs != 0L && embeddedCueCache.isNotEmpty()) {
                val snapshot = embeddedCueCache.snapshot()
                val lookupMs = livePos - subtitleSyncOffsetMs
                val hasCoverage = snapshot.any {
                    lookupMs in (it.startTimeMs - 1200L)..(it.endTimeMs + 1200L)
                }
                if (hasCoverage) {
                    val lines = SubtitleSyncEngine.activeCueLinesAt(
                        cues = snapshot,
                        playbackPositionMs = livePos,
                        syncOffsetMs = subtitleSyncOffsetMs
                    )
                    if (lines != activeCueLines) {
                        activeCueLines = lines
                    }
                }
            }
            delay(40L)
        }
    }

    // Debounced SampleStream resync for embedded container tracks or native ASS/PiP SubtitleView when offset changes live
    LaunchedEffect(
        subtitleSyncOffsetMs,
        activeExternalCues,
        subtitleStyleConfig.useEmbeddedAssStyles,
        isInPipMode,
        areSubtitlesEnabled,
        selectedSubtitleTrack?.id
    ) {
        val usesExoTextRendererDirectly = areSubtitlesEnabled &&
            selectedSubtitleTrack != null &&
            (activeExternalCues == null || subtitleStyleConfig.useEmbeddedAssStyles)
        if (!usesExoTextRendererDirectly) return@LaunchedEffect
        if (subtitleSyncOffsetMs == lastExoSyncedOffsetMs) return@LaunchedEffect

        delay(350L)
        if (subtitleSyncOffsetMs != lastExoSyncedOffsetMs) {
            lastExoSyncedOffsetMs = subtitleSyncOffsetMs
            if (exoPlayer.playbackState == Player.STATE_READY ||
                exoPlayer.playbackState == Player.STATE_BUFFERING
            ) {
                exoPlayer.seekTo(exoPlayer.currentPosition.coerceAtLeast(0L))
            }
        }
    }

    // Show subtle loading indicator only if buffering persists longer than 300ms
    LaunchedEffect(isExoBuffering) {
        if (isExoBuffering) {
            delay(300L)
            showBufferingSpinner = true
        } else {
            showBufferingSpinner = false
        }
    }

    // Periodic 2-second playback progress persistence during active playback
    LaunchedEffect(exoPlayer, isPlaying, currentVideo) {
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            delay(2000L)
            if (exoPlayer.isPlaying && pendingResumePromptMs == null && !isScrubbing) {
                persistCurrentVideoMemory()
            }
        }
    }

    // Sleep timer live countdown + gentle 2s fade-out exit
    LaunchedEffect(sleepTimerSelection) {
        when (val selection = sleepTimerSelection) {
            is SleepTimerSelection.Off -> {
                sleepTimerRemainingSeconds = null
            }
            is SleepTimerSelection.Minutes -> {
                var remainingSec = (selection.minutes * 60).coerceAtLeast(1)
                sleepTimerRemainingSeconds = remainingSec
                while (remainingSec > 0) {
                    delay(1000L)
                    remainingSec--
                    sleepTimerRemainingSeconds = remainingSec
                }
                executeSleepTimerFadeAndExit()
            }
            is SleepTimerSelection.EndOfVideo -> {
                sleepTimerRemainingSeconds = null
            }
        }
    }

    // Resume "Ask" mode 4-second auto-select countdown
    LaunchedEffect(pendingResumePromptMs) {
        val resumeMs = pendingResumePromptMs ?: return@LaunchedEffect
        for (sec in 4 downTo 1) {
            resumePromptCountdownSec = sec
            delay(1000L)
            if (pendingResumePromptMs != resumeMs) return@LaunchedEffect
        }
        pendingResumePromptMs = null
        performSeek(resumeMs)
        exoPlayer.playWhenReady = true
    }

    // Ensure live tracks are refreshed whenever Audio or Subtitle drawer opens
    LaunchedEffect(activeDrawer, exoPlayer) {
        if (activeDrawer != PlayerDrawerType.NONE) {
            lastNonNoneDrawer = activeDrawer
        }
        if (activeDrawer == PlayerDrawerType.AUDIO || activeDrawer == PlayerDrawerType.SUBTITLE) {
            val (parsedAudio, parsedSubs) = parseExoTracks(exoPlayer.currentTracks)
            audioTracks = parsedAudio
            subtitleTracks = parsedSubs
        }
    }

    // Automatically dismiss speed bar & extra top toolbar whenever HUD controls hide, screen locks, or a side drawer opens
    LaunchedEffect(isControlsVisible, isScreenLocked, activeDrawer) {
        if (!isControlsVisible || isScreenLocked || activeDrawer != PlayerDrawerType.NONE) {
            showSpeedBar = false
        }
        if (!isControlsVisible) {
            isExtraRibbonExpanded = false
        }
    }

    // Auto-hide HUD controls after 3.5s of inactivity (pauses while dragging volume/brightness sliders)
    LaunchedEffect(
        isControlsVisible,
        isPlaying,
        isScrubbing,
        leftEdgeVolumeVisible,
        rightEdgeBrightnessVisible,
        lastInteractionTick,
        activeDrawer,
        showSpeedBar,
        showSubtitleSyncBar,
        showDecoderDialog,
        showSleepTimerDialog,
        showInfoDialog,
        showRenameDialog,
        showOnlineSubtitleDialog,
        showDisplayInPlaybackDialog,
        showGesturesGuide,
        pendingResumePromptMs
    ) {
        if (
            isControlsVisible &&
            isPlaying &&
            !isScrubbing &&
            !leftEdgeVolumeVisible &&
            !rightEdgeBrightnessVisible &&
            activeDrawer == PlayerDrawerType.NONE &&
            !showDecoderDialog &&
            !showSleepTimerDialog &&
            !showInfoDialog &&
            !showRenameDialog &&
            !showOnlineSubtitleDialog &&
            !showDisplayInPlaybackDialog &&
            !showGesturesGuide &&
            pendingResumePromptMs == null
        ) {
            delay(3500L)
            showSpeedBar = false
            isControlsVisible = false
        }
    }

    // Auto-dismiss transient center banners 1.2s after the last button tap
    LaunchedEffect(centerBanner, toastTriggerTick) {
        val current = centerBanner
        if (current != null) {
            lastDisplayedBanner = current
        }
        if (current is CenterBannerState.Toast || current is CenterBannerState.Zoom) {
            delay(1200L)
            centerBanner = null
        }
    }

    val themeEntryBg = if (latestIsDarkTheme) Color(0xFF0A1124) else Color(0xFFF2F6FD)
    val showEntryVeil = !hasExitedPlayer && !isInPipMode && !hasRenderedFirstFrame && !entryVeilTimedOut
    val entryVeilAlpha by animateFloatAsState(
        targetValue = if (showEntryVeil) 1f else 0f,
        animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
        label = "player_entry_veil_alpha"
    )
    val playerBackdropAlpha by animateFloatAsState(
        targetValue = when {
            hasExitedPlayer -> 0f
            isInPipMode -> 1f
            hasRenderedFirstFrame || entryVeilTimedOut -> 1f
            else -> 0f
        },
        animationSpec = tween(
            durationMillis = if (hasExitedPlayer) 60 else 135,
            easing = FastOutSlowInEasing
        ),
        label = "player_backdrop_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (hasExitedPlayer) Color.Transparent else Color.Black.copy(alpha = playerBackdropAlpha))
            .testTag("video_player_screen")
    ) {
        // Hardware/FFmpeg Accelerated PlayerView with Subtitle Customization & Pinch-to-Zoom scaling
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setKeepContentOnPlayerReset(true)
                    useController = false
                    resizeMode = scaleMode.resizeMode
                    player = exoPlayer
                    keepScreenOn = true
                    activePlayerView = this
                }
            },
            update = { playerView ->
                activePlayerView = playerView
                if (hasExitedPlayer) {
                    if (playerView.visibility != android.view.View.INVISIBLE) {
                        playerView.visibility = android.view.View.INVISIBLE
                    }
                    playerView.keepScreenOn = false
                    playerView.setKeepContentOnPlayerReset(false)
                    if (playerView.player != null) {
                        playerView.player = null
                    }
                    return@AndroidView
                }
                if (playerView.visibility != android.view.View.VISIBLE) {
                    playerView.visibility = android.view.View.VISIBLE
                }
                if (playerView.player !== exoPlayer) {
                    playerView.player = exoPlayer
                }
                playerView.keepScreenOn = true
                playerView.resizeMode = if (isInPipMode) {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                } else {
                    scaleMode.resizeMode
                }
                playerView.videoSurfaceView?.apply {
                    val effectiveScale = if (isInPipMode) 1f else animatedZoomScale
                    val effectivePan = if (isInPipMode || effectiveScale <= 1.01f) Offset.Zero else animatedPanOffset
                    scaleX = effectiveScale
                    scaleY = effectiveScale
                    translationX = effectivePan.x
                    translationY = effectivePan.y
                }
                playerView.subtitleView?.apply {
                    val showNativeSubView = areSubtitlesEnabled && subtitleStyleConfig.useEmbeddedAssStyles
                    visibility = if (showNativeSubView) android.view.View.VISIBLE else android.view.View.GONE
                    setApplyEmbeddedStyles(subtitleStyleConfig.useEmbeddedAssStyles)
                    setApplyEmbeddedFontSizes(if (isInPipMode) false else subtitleStyleConfig.useEmbeddedAssStyles)
                    setFixedTextSize(
                        TypedValue.COMPLEX_UNIT_SP,
                        if (isInPipMode) 10f else subtitleStyleConfig.effectiveTextSizeSp
                    )
                    setBottomPaddingFraction(
                        if (isInPipMode) 0.04f else subtitleStyleConfig.bottomMarginFraction
                    )
                    val edgeType = when {
                        subtitleStyleConfig.borderEnabled -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
                        subtitleStyleConfig.dropShadowEnabled -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                        else -> CaptionStyleCompat.EDGE_TYPE_NONE
                    }
                    setStyle(
                        CaptionStyleCompat(
                            subtitleStyleConfig.textColorArgb,
                            if (subtitleStyleConfig.backgroundEnabled) {
                                subtitleStyleConfig.backgroundColorArgb
                            } else {
                                android.graphics.Color.TRANSPARENT
                            },
                            android.graphics.Color.TRANSPARENT,
                            edgeType,
                            subtitleStyleConfig.borderColorArgb,
                            subtitleStyleConfig.fontFamily.toAndroidTypeface(subtitleStyleConfig.isBold)
                        )
                    )
                }
            },
            onRelease = { playerView ->
                playerView.visibility = android.view.View.INVISIBLE
                playerView.keepScreenOn = false
                playerView.setKeepContentOnPlayerReset(false)
                playerView.player = null
                if (activePlayerView === playerView) {
                    activePlayerView = null
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { playerSurfaceSizePx = it }
                .testTag("exoplayer_surface_view")
        )

        // Smooth first-frame veil matching the underlying library surface so SurfaceView never pops black on open
        if (entryVeilAlpha > 0.01f && !hasExitedPlayer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = entryVeilAlpha }
                    .background(themeEntryBg)
            )
        }

        // Optional Night-Mode Blue-Light Warmth Filter over video surface only
        if (nightModeActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x28FF9800))
                    .testTag("night_tint_overlay")
            )
        }

        // Dedicated Surface Gesture Layer positioned BELOW the HUD & Drawers
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(
                        isScreenLocked,
                        durationMs,
                    settings.brightnessSwipeEnabled,
                    settings.volumeSwipeEnabled,
                    settings.horizontalSeekSwipeEnabled,
                    settings.pinchToZoomEnabled,
                    settings.holdForSpeedMultiplier,
                    settings.horizontalSwipeSensitivity,
                    settings.doubleTapSeekAreaWidthPercent,
                    settings.doubleTapLeftAction,
                    settings.doubleTapCenterAction,
                    settings.doubleTapRightAction,
                    settings.useSingleTapForCenterGesture,
                    settings.doubleTapSeekSeconds,
                    settings.hapticFeedbackEnabled,
                    longPress2xEnabled,
                    playbackSpeed,
                    chapters
                ) {
                    var lastTapTimeMs = 0L
                    var lastTapX = 0f

                    fun executeConfiguredTapAction(action: String, isRightZone: Boolean) {
                        when (action) {
                            "Seek" -> {
                                val seekDeltaMs = settings.doubleTapSeekSeconds * 1000L
                                val nextPos = if (isRightZone) {
                                    (exoPlayer.currentPosition + seekDeltaMs).coerceAtMost(durationMs)
                                } else {
                                    (exoPlayer.currentPosition - seekDeltaMs).coerceAtLeast(0L)
                                }
                                performSeek(nextPos)
                                triggerSeekRipple(
                                    isForward = isRightZone,
                                    deltaSeconds = settings.doubleTapSeekSeconds
                                )
                            }
                            "Play/Pause" -> {
                                if (exoPlayer.isPlaying) {
                                    exoPlayer.pause()
                                    showCenterToast("Paused")
                                } else {
                                    if (exoPlayer.playbackState == Player.STATE_ENDED) exoPlayer.seekTo(0L)
                                    exoPlayer.play()
                                    showCenterToast("Playing")
                                }
                            }
                            "Previous" -> {
                                if (currentIndex > 0) {
                                    persistCurrentVideoMemory()
                                    currentIndex--
                                } else {
                                    performSeek(0L)
                                }
                                showCenterToast("Previous")
                            }
                            "Next" -> {
                                if (currentIndex < effectivePlaylist.lastIndex) {
                                    persistCurrentVideoMemory()
                                    currentIndex++
                                    showCenterToast("Next")
                                } else {
                                    val target = (exoPlayer.currentPosition + settings.doubleTapSeekSeconds * 1000L)
                                        .coerceAtMost(durationMs)
                                    performSeek(target)
                                    showCenterToast("+${settings.doubleTapSeekSeconds}s")
                                }
                            }
                        }
                        if (action != "None" && settings.hapticFeedbackEnabled) {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        val startX = down.position.x
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val heightPx = size.height.toFloat().coerceAtLeast(1f)
                        val downTimestamp = System.currentTimeMillis()

                        var gestureType = ActiveGestureType.NONE
                        var totalDx = 0f
                        var totalDy = 0f
                        val scrubStartPosMs = if (isUserSeeking) {
                            pendingSeekPositionMs ?: scrubPositionMs
                        } else {
                            exoPlayer.currentPosition.coerceAtLeast(0L)
                        }
                        var targetScrubMs = scrubStartPosMs
                        var movedSignificantly = false
                        var triggeredLongPress2x = false
                        var anyConsumedByChild = down.isConsumed

                        // Multi-x Press-and-Hold Speed Boost (configured 1.5x–3.0x)
                        val longPressJob = if (!isScreenLocked && longPress2xEnabled) {
                            coroutineScope.launch {
                                delay(380L)
                                if (!movedSignificantly && !anyConsumedByChild) {
                                    triggeredLongPress2x = true
                                    isTemporary2xActive = true
                                    if (settings.hapticFeedbackEnabled) {
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    exoPlayer.setPlaybackSpeed(settings.holdForSpeedMultiplier)
                                }
                            }
                        } else null

                        try {
                            do {
                                val event = awaitPointerEvent()
                                val canceled = event.changes.any { it.isConsumed }
                                if (canceled) {
                                    anyConsumedByChild = true
                                    longPressJob?.cancel()
                                } else {
                                    if (isScreenLocked) {
                                        val pan = event.calculatePan()
                                        if (abs(pan.x) > 18f || abs(pan.y) > 18f) {
                                            movedSignificantly = true
                                        }
                                    } else if (event.changes.size >= 2 && settings.pinchToZoomEnabled) {
                                        longPressJob?.cancel()
                                        gestureType = ActiveGestureType.PINCH
                                        isZoomOrPanGestureActive = true
                                        movedSignificantly = true
                                        val zoomChange = event.calculateZoom()
                                        val pinchPan = event.calculatePan()
                                        val nextScale = (zoomScale * zoomChange).coerceIn(1.0f, 4.0f)
                                        zoomScale = nextScale
                                        panOffset = clampZoomPanOffset(
                                            offset = panOffset + pinchPan,
                                            scale = nextScale,
                                            viewportWidth = widthPx,
                                            viewportHeight = heightPx
                                        )
                                        val zoomBanner = CenterBannerState.Zoom((nextScale * 100f).roundToInt())
                                        centerBanner = zoomBanner
                                        lastDisplayedBanner = zoomBanner
                                        toastTriggerTick++
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    } else {
                                        val pan = event.calculatePan()
                                        totalDx += pan.x
                                        totalDy += pan.y

                                        if (gestureType == ActiveGestureType.NONE && !triggeredLongPress2x) {
                                            val touchSlop = 22f
                                            if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                                movedSignificantly = true
                                                longPressJob?.cancel()
                                                gestureType = when {
                                                    zoomScale > 1.05f && settings.pinchToZoomEnabled -> {
                                                        isZoomOrPanGestureActive = true
                                                        ActiveGestureType.PAN
                                                    }
                                                    abs(totalDx) > abs(totalDy) * 1.2f && settings.horizontalSeekSwipeEnabled -> {
                                                        isHorizontalSwipeScrubbing = true
                                                        isSeekbarScrubbing = false
                                                        scrubPositionMs = scrubStartPosMs
                                                        lastLiveScrubSeekMs = 0L
                                                        exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                                                        ActiveGestureType.SCRUB
                                                    }
                                                    startX < widthPx * 0.5f && settings.brightnessSwipeEnabled ->
                                                        ActiveGestureType.BRIGHTNESS
                                                    startX >= widthPx * 0.5f && settings.volumeSwipeEnabled ->
                                                        ActiveGestureType.VOLUME
                                                    else -> ActiveGestureType.NONE
                                                }
                                            }
                                        }

                                        when (gestureType) {
                                            ActiveGestureType.PAN -> {
                                                isZoomOrPanGestureActive = true
                                                panOffset = clampZoomPanOffset(
                                                    offset = panOffset + pan,
                                                    scale = zoomScale,
                                                    viewportWidth = widthPx,
                                                    viewportHeight = heightPx
                                                )
                                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                            }
                                            ActiveGestureType.BRIGHTNESS -> {
                                                val delta = -pan.y / (heightPx * 0.72f)
                                                brightnessFraction = (brightnessFraction + delta).coerceIn(0.01f, 1.0f)
                                                activity?.window?.let { win ->
                                                    val lp = win.attributes
                                                    lp.screenBrightness = brightnessFraction
                                                    win.attributes = lp
                                                }
                                                rightEdgeBrightnessVisible = true
                                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                            }
                                            ActiveGestureType.VOLUME -> {
                                                // Extends up to 2.0f (200% Software Volume Boost via LoudnessEnhancer)
                                                val delta = (-pan.y / (heightPx * 0.72f)) * 2.0f
                                                applyVolumeAndSoftwareBoost(volumeFraction + delta)
                                                isVolumeDragActive = true
                                                leftEdgeVolumeVisible = true
                                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                            }
                                            ActiveGestureType.SCRUB -> {
                                                // Horizontal swipe scrubbing (~150s full width at default 50 sensitivity, scaled proportionally)
                                                val sensitivityScale = (settings.horizontalSwipeSensitivity / 50f).coerceIn(0.2f, 2.0f)
                                                val baseScrubRangeMs = minOf(durationMs, 150_000L).coerceAtLeast(10_000L)
                                                val normalizedDx = (totalDx / widthPx.coerceAtLeast(1f))
                                                val deltaMs = (normalizedDx * baseScrubRangeMs * sensitivityScale).toLong()
                                                val knownMax = maxOf(
                                                    exoPlayer.duration.takeIf { it > 0L } ?: 0L,
                                                    durationMs.takeIf { it > 0L } ?: 0L,
                                                    currentVideo.durationMs.takeIf { it > 0L } ?: 0L,
                                                    1000L
                                                )
                                                targetScrubMs = (scrubStartPosMs + deltaMs).coerceIn(0L, knownMax)
                                                scrubPositionMs = targetScrubMs
                                                maybePerformDebouncedScrubSeek(targetScrubMs)
                                                val activeChapter = findChapterForPosition(chapters, targetScrubMs)
                                                val scrubBanner = CenterBannerState.Scrub(
                                                    targetTimeMs = targetScrubMs,
                                                    deltaMs = targetScrubMs - scrubStartPosMs,
                                                    chapterTitle = activeChapter?.title
                                                )
                                                centerBanner = scrubBanner
                                                lastDisplayedBanner = scrubBanner
                                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                            }
                                            else -> Unit
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        } finally {
                            longPressJob?.cancel()
                            if (isZoomOrPanGestureActive) {
                                isZoomOrPanGestureActive = false
                            }
                            if (triggeredLongPress2x) {
                                isTemporary2xActive = false
                                exoPlayer.setPlaybackSpeed(playbackSpeed)
                            }
                            if (gestureType == ActiveGestureType.SCRUB) {
                                performSeek(targetScrubMs, useExactSeek = false)
                                isHorizontalSwipeScrubbing = false
                                centerBanner = null
                            } else if (isHorizontalSwipeScrubbing) {
                                isHorizontalSwipeScrubbing = false
                            }
                        }
                        if (gestureType == ActiveGestureType.BRIGHTNESS) {
                            isBrightnessDragActive = false
                            rightEdgeBrightnessVisible = false
                            lastInteractionTick++
                            if (latestSettings.brightnessMemoryMode != BrightnessMemoryMode.OFF) {
                                latestOnSaveBrightnessPreference(
                                    latestCurrentVideo.uri.toString(),
                                    brightnessFraction
                                )
                            }
                        }
                        if (gestureType == ActiveGestureType.VOLUME) {
                            isVolumeDragActive = false
                            leftEdgeVolumeVisible = false
                            lastInteractionTick++
                        }

                        if (!movedSignificantly && !triggeredLongPress2x && !anyConsumedByChild) {
                            val now = System.currentTimeMillis()
                            val zoneFraction = (settings.doubleTapSeekAreaWidthPercent / 100f).coerceIn(0.15f, 0.45f)
                            val isLeftZone = startX < widthPx * zoneFraction
                            val isRightZone = startX > widthPx * (1f - zoneFraction)
                            val isCenterZone = !isLeftZone && !isRightZone

                            if (!isScreenLocked && now - lastTapTimeMs < 260L && abs(startX - lastTapX) < widthPx * 0.35f) {
                                when {
                                    isLeftZone -> executeConfiguredTapAction(settings.doubleTapLeftAction, isRightZone = false)
                                    isRightZone -> executeConfiguredTapAction(settings.doubleTapRightAction, isRightZone = true)
                                    else -> executeConfiguredTapAction(settings.doubleTapCenterAction, isRightZone = true)
                                }
                                lastTapTimeMs = 0L
                            } else {
                                lastTapTimeMs = downTimestamp
                                lastTapX = startX
                                if (activeDrawer != PlayerDrawerType.NONE) {
                                    activeDrawer = PlayerDrawerType.NONE
                                } else if (showSpeedBar) {
                                    showSpeedBar = false
                                } else if (showSubtitleSyncBar) {
                                    showSubtitleSyncBar = false
                                } else if (!isScreenLocked && settings.useSingleTapForCenterGesture && isCenterZone) {
                                    executeConfiguredTapAction(settings.doubleTapCenterAction, isRightZone = true)
                                } else {
                                    val nextVisible = !isControlsVisible
                                    isControlsVisible = nextVisible
                                    if (!nextVisible) {
                                        showSpeedBar = false
                                    }
                                }
                                lastInteractionTick++
                            }
                        }
                    }
                }
        )
        }

        // Cinema-Grade HUD-Aware Subtitle Overlay with Direct Vertical Drag & Center `↕ <0–150>` OSD Readout
        SubtitleOverlay(
            cueLines = activeCueLines,
            areSubtitlesEnabled = areSubtitlesEnabled && !subtitleStyleConfig.useEmbeddedAssStyles,
            isInPipMode = isInPipMode,
            isScreenLocked = isScreenLocked,
            controlsVisible = (isControlsVisible || showSubtitleSyncBar) && !isScreenLocked && activeDrawer == PlayerDrawerType.NONE,
            bottomHudHeightDp = if (showSubtitleSyncBar && !isControlsVisible) 88.dp else bottomHudHeightDp,
            styleConfig = subtitleStyleConfig,
            isSubtitleDrawerOpen = activeDrawer == PlayerDrawerType.SUBTITLE,
            onBottomMarginDragUpdate = { newMargin ->
                subtitleStyleConfig = subtitleStyleConfig.copy(bottomMargin = newMargin.coerceIn(0, 150))
            },
            onBottomMarginDragCommit = { finalMargin ->
                val clampedMargin = finalMargin.coerceIn(0, 150)
                subtitleStyleConfig = subtitleStyleConfig.copy(bottomMargin = clampedMargin)
                coroutineScope.launch {
                    subtitlePreferences.saveBottomMargin(clampedMargin)
                }
            }
        )

        // Immediately unmount all HUD overlays when in PiP mode (zero fade-out linger or flash)
        if (!isInPipMode) {
        // Multi-x Press-and-Hold Floating Pill (`2.0x ▶▶`) near top center of screen
        AnimatedVisibility(
            visible = isTemporary2xActive,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 22.dp)
        ) {
            val formattedHoldSpeed = remember(settings.holdForSpeedMultiplier) {
                val raw = String.format(Locale.US, "%.2f", settings.holdForSpeedMultiplier)
                raw.trimEnd('0').trimEnd('.') + if (raw.contains('.')) "" else ""
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .border(1.dp, PlayerSeekPeriwinkle.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .testTag("floating_2x_speed_pill"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${formattedHoldSpeed}x ▶▶",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
            }
        }

        // Horizontal safe drawing + display cutout insets so volume/brightness pills never overlap
        // the punch-hole camera cutout regardless of landscape rotation direction.
        val horizontalSafeInsets = WindowInsets.safeDrawing
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal)
            .asPaddingValues()

        // XPlayer-Style Translucent Full-Screen Status Overlay (Remaining Time, Clock, Battery)
        // Visible ONLY when !areControlsVisible and at least one of the 3 items is enabled.
        val areControlsVisible = isControlsVisible
        val isAnyPlaybackStatusEnabled = showPlaybackRemainingTime || showPlaybackClock || showPlaybackBattery
        val statusOverlayAlignment = if (playbackStatusPosition == "Bottom") {
            Alignment.BottomCenter
        } else {
            Alignment.TopCenter
        }
        val effectivePosForStatusMs = if (isScrubbing) {
            scrubPositionMs
        } else {
            pendingSeekPositionMs ?: currentPositionMs
        }
        val liveRemainingTimeText = "-${formatDuration((durationMs - effectivePosForStatusMs).coerceAtLeast(0L))}"

        AnimatedVisibility(
            visible = !isInPipMode && !areControlsVisible && isAnyPlaybackStatusEnabled,
            enter = fadeIn(tween(durationMillis = 200, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = 160, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .align(statusOverlayAlignment)
                .fillMaxWidth()
                .zIndex(1.8f)
                .windowInsetsPadding(
                    WindowInsets.displayCutout.only(
                        WindowInsetsSides.Horizontal +
                            if (playbackStatusPosition == "Bottom") WindowInsetsSides.Bottom else WindowInsetsSides.Top
                    )
                )
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            PlaybackFullscreenStatusOverlay(
                showRemainingTime = showPlaybackRemainingTime,
                remainingTimeText = liveRemainingTimeText,
                showClock = showPlaybackClock,
                clockText = currentClockText,
                showBattery = showPlaybackBattery,
                batteryPercent = currentBatteryPercent,
                isCharging = isBatteryCharging,
                modifier = Modifier.testTag("playback_fullscreen_status_overlay")
            )
        }

        // OPPOSITE-SIDE VERTICAL VOLUME SLIDER (Pinned to LEFT edge, directly interactive 0%–200% Boost)
        AnimatedVisibility(
            visible = !isInPipMode && leftEdgeVolumeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .zIndex(8f)
                .padding(horizontalSafeInsets)
                .padding(start = 16.dp)
        ) {
            val volPercent = (volumeFraction * 100f).roundToInt().coerceIn(0, 200)
            val isBoostActive = volPercent > 100
            VerticalEdgeSliderPill(
                icon = if (volumeFraction <= 0.01f) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                fraction = (volumeFraction / 2.0f).coerceIn(0f, 1f),
                labelText = "$volPercent%",
                isBoostActive = isBoostActive,
                onFractionChanged = { newNormFraction ->
                    applyVolumeAndSoftwareBoost((newNormFraction.coerceIn(0f, 1f)) * 2.0f)
                    leftEdgeVolumeVisible = true
                    hardwareVolumeHudTick++
                    lastInteractionTick++
                },
                onInteractionActiveChanged = { active ->
                    isVolumeDragActive = active
                    leftEdgeVolumeVisible = true
                    hardwareVolumeHudTick++
                    lastInteractionTick++
                },
                modifier = Modifier.testTag("left_edge_volume_slider")
            )
        }

        // OPPOSITE-SIDE VERTICAL BRIGHTNESS SLIDER (Pinned to RIGHT edge, directly interactive 0%–100%)
        AnimatedVisibility(
            visible = !isInPipMode && rightEdgeBrightnessVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .zIndex(8f)
                .padding(horizontalSafeInsets)
                .padding(end = 16.dp)
        ) {
            VerticalEdgeSliderPill(
                icon = Icons.Filled.WbSunny,
                fraction = brightnessFraction,
                labelText = "${(brightnessFraction * 100f).roundToInt()}%",
                isBoostActive = false,
                onFractionChanged = { newNormFraction ->
                    val clampedBrightness = newNormFraction.coerceIn(0.01f, 1.0f)
                    brightnessFraction = clampedBrightness
                    activity?.window?.let { win ->
                        val lp = win.attributes
                        lp.screenBrightness = clampedBrightness
                        win.attributes = lp
                    }
                    rightEdgeBrightnessVisible = true
                    brightnessHudTick++
                    lastInteractionTick++
                },
                onInteractionActiveChanged = { active ->
                    isBrightnessDragActive = active
                    rightEdgeBrightnessVisible = true
                    brightnessHudTick++
                    lastInteractionTick++
                    if (!active && latestSettings.brightnessMemoryMode != BrightnessMemoryMode.OFF) {
                        latestOnSaveBrightnessPreference(
                            latestCurrentVideo.uri.toString(),
                            brightnessFraction
                        )
                    }
                },
                modifier = Modifier.testTag("right_edge_brightness_slider")
            )
        }

        // Subtle buffering indicator shown only when rebuffering exceeds 300ms
        AnimatedVisibility(
            visible = showBufferingSpinner && !isInPipMode && !isScrubbing && pendingResumePromptMs == null && centerBanner == null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier
                .align(Alignment.Center)
                .zIndex(14f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0E1320).copy(alpha = 0.60f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            ) {
                AuraLiquidBufferingRing(
                    size = 34.dp,
                    strokeWidth = 3.dp,
                    showHalo = true,
                    primaryColor = Color(0xFF2563EB),
                    secondaryColor = Color(0xFF4DA3FF),
                    trackColor = Color.White.copy(alpha = 0.18f)
                )
            }
        }

        // Exact Center Action Feedback / Seek / Zoom Pill (`Alignment.Center`)
        // Suppress centered seek popup while dragging the seekbar thumb so only the thumb card shows.
        val suppressCenterSeekBanner = isSeekbarScrubbing && centerBanner is CenterBannerState.Scrub
        AnimatedVisibility(
            visible = !isInPipMode && centerBanner != null && !suppressCenterSeekBanner,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.92f, animationSpec = tween(150)),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.Center)
                .zIndex(15f)
        ) {
            val bannerToRender = centerBanner ?: lastDisplayedBanner
            if (bannerToRender != null) {
                val scrubThumbBitmap = if (bannerToRender is CenterBannerState.Scrub) {
                    seekThumbnailProvider.getThumbnailFor(currentVideo.uri, bannerToRender.targetTimeMs)
                } else {
                    null
                }
                CenterSeekOrStatusPill(
                    banner = bannerToRender,
                    scrubThumbnailBitmap = scrubThumbBitmap,
                    isPortraitThumbnail = seekThumbnailProvider.isPortraitVideo || currentVideo.isPortraitVideo
                )
            }
        }

        // Crisp circular ripple + animated double-chevron overlay on double-tap / D-Pad seek
        val activeSeekRipple = seekRippleState
        val renderedSeekRipple = activeSeekRipple ?: lastSeekRipple
        AnimatedVisibility(
            visible = !isInPipMode && activeSeekRipple != null,
            enter = fadeIn(tween(120, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(220, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .align(if (renderedSeekRipple?.isForward == true) Alignment.CenterEnd else Alignment.CenterStart)
                .zIndex(16f)
        ) {
            renderedSeekRipple?.let { rippleState ->
                DoubleTapSeekRippleOverlay(state = rippleState)
            }
        }

        // Auto-Fading Liquid Glass Viewport Mini-Map in top-right below status bar
        AnimatedVisibility(
            visible = !isInPipMode && !isScreenLocked && animatedZoomScale > 1.05f && showZoomMiniMap,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180)),
            exit = fadeOut(tween(260)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .zIndex(14f)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 56.dp, end = 16.dp)
        ) {
            ZoomViewportMiniMap(
                zoomScale = animatedZoomScale,
                panOffset = animatedPanOffset,
                viewportSize = playerSurfaceSizePx
            )
        }

        // One-Tap "Reset Zoom" Liquid Glass Pill
        val resetZoomTopPadding by animateDpAsState(
            targetValue = when {
                isControlsVisible && !isScreenLocked && activeDrawer == PlayerDrawerType.NONE -> 116.dp
                !areControlsVisible && isAnyPlaybackStatusEnabled && playbackStatusPosition == "Top" -> 44.dp
                else -> 16.dp
            },
            animationSpec = tween(durationMillis = 200),
            label = "reset_zoom_pill_top_padding"
        )
        AnimatedVisibility(
            visible = !isInPipMode &&
                !isScreenLocked &&
                !isTemporary2xActive &&
                zoomScale > 1.05f &&
                activeDrawer == PlayerDrawerType.NONE,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(14f)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = resetZoomTopPadding)
        ) {
            ResetZoomLiquidPill(
                onResetZoom = {
                    isZoomOrPanGestureActive = false
                    zoomScale = 1.0f
                    panOffset = Offset.Zero
                    lastInteractionTick++
                }
            )
        }

        // Interactive 6-Second Tap-to-Execute Liquid Glass Playback Popup
        // ("Skip Intro ›|", "Skip Outro ›|", "Next Video ›|") with circular countdown progress ring
        val popupVisible = activeInteractivePopup != null &&
            !isScreenLocked &&
            !isInPipMode &&
            !isScrubbing &&
            activeDrawer == PlayerDrawerType.NONE
        AnimatedVisibility(
            visible = popupVisible,
            enter = fadeIn(tween(220)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(200)) + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(end = 20.dp, bottom = if (isPortrait) 172.dp else 116.dp)
                .zIndex(12f)
        ) {
            val popup = activeInteractivePopup
            if (popup != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .shadow(10.dp, RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF1E293B).copy(alpha = 0.86f),
                                    Color(0xFF2563EB).copy(alpha = 0.78f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.75f),
                                    PlayerSeekPeriwinkle.copy(alpha = 0.55f)
                                )
                            ),
                            shape = RoundedCornerShape(50)
                        )
                        .clickable {
                            if (popup.markerId !in dismissedMarkerIds) {
                                dismissedMarkerIds.add(popup.markerId)
                            }
                            activeInteractivePopup = null
                            when (popup) {
                                is InteractivePlaybackPopup.SkipIntro -> {
                                    performSeek(popup.targetSeekMs)
                                    showCenterToast("Skipped Intro")
                                }
                                is InteractivePlaybackPopup.SkipOutro -> {
                                    if (popup.hasPostCredits) {
                                        performSeek(popup.targetSeekMs)
                                        showCenterToast("Skipped Outro")
                                    } else if (effectivePlaylist.size > 1 && currentIndex < effectivePlaylist.lastIndex) {
                                        persistCurrentVideoMemory(durationMs)
                                        showCenterToast("Skipped Outro")
                                        currentIndex = (currentIndex + 1).coerceAtMost(effectivePlaylist.lastIndex)
                                    } else {
                                        performSeek(durationMs)
                                        exoPlayer.pause()
                                        showCenterToast("Skipped Outro")
                                    }
                                }
                                is InteractivePlaybackPopup.NextVideo -> {
                                    persistCurrentVideoMemory()
                                    currentIndex = (currentIndex + 1).coerceAtMost(effectivePlaylist.lastIndex)
                                }
                            }
                            lastInteractionTick++
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag(
                            when (popup) {
                                is InteractivePlaybackPopup.SkipIntro -> "interactive_skip_intro_popup"
                                is InteractivePlaybackPopup.SkipOutro -> "interactive_skip_outro_popup"
                                is InteractivePlaybackPopup.NextVideo -> "next_episode_pill"
                            }
                        )
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(22.dp)
                    ) {
                        CircularProgressIndicator(
                            progress = { popupCountdownFraction.coerceIn(0f, 1f) },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.24f),
                            strokeWidth = 2.2.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = popup.actionLabel,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (!popup.subtitleText.isNullOrBlank()) {
                            Text(
                                text = popup.subtitleText!!,
                                color = Color.White.copy(alpha = 0.82f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 160.dp)
                            )
                        }
                    }
                }
            }
        }

        // Screen Locked Floating Unlock Icon in TOP-LEFT corner
        AnimatedVisibility(
            visible = !isInPipMode && isScreenLocked && isControlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 20.dp, top = 20.dp)
        ) {
            FrostedCircleHudButton(
                icon = Icons.Filled.Lock,
                contentDescription = "Unlock Screen",
                size = 48.dp,
                onClick = {
                    isScreenLocked = false
                    lastInteractionTick++
                },
                modifier = Modifier.testTag("unlock_screen_controls_button")
            )
        }

        // MAIN MX PLAYER HUD (Top Header + Second-Row Quick Ribbon + Bottom Seek/Transport)
        AnimatedVisibility(
            visible = !hasExitedPlayer && !isInPipMode && isControlsVisible && !isScreenLocked && activeDrawer == PlayerDrawerType.NONE,
            enter = fadeIn(tween(durationMillis = 140, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(durationMillis = if (hasExitedPlayer) 60 else 160, easing = FastOutSlowInEasing)),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                val topHudAlpha by animateFloatAsState(
                    targetValue = if (isScrubbing) 0f else 1f,
                    animationSpec = tween(durationMillis = 150),
                    label = "top_hud_scrub_fade"
                )

                // Top Gradient Scrim + Header Bar + Second-Row Circular Quick-Action Ribbon
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .animateEnterExit(
                            enter = slideInVertically(
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                initialOffsetY = { -it / 5 }
                            ),
                            exit = slideOutVertically(
                                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                                targetOffsetY = { -it / 6 }
                            )
                        )
                        .graphicsLayer { alpha = topHudAlpha }
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.78f),
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                        .clickable(
                            enabled = !isScrubbing,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { lastInteractionTick++ }
                        )
                        .onFocusChanged { focusState ->
                            isTopHudFocused = focusState.hasFocus
                        }
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    // 1. Top Header Bar: Back Arrow + Marquee Title + Audio Track + Subtitles + Decoder Pill + More (⋮)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = { requestPlayerExit() },
                            modifier = Modifier
                                .size(48.dp)
                                .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                .testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }

                        Text(
                            text = currentVideo.displayName,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .basicMarquee()
                        )

                        IconButton(
                            onClick = {
                                val (parsedAudio, parsedSubs) = parseExoTracks(exoPlayer.currentTracks)
                                audioTracks = parsedAudio
                                subtitleTracks = parsedSubs
                                showSpeedBar = false
                                isControlsVisible = false
                                lastNonNoneDrawer = PlayerDrawerType.AUDIO
                                activeDrawer = PlayerDrawerType.AUDIO
                                lastInteractionTick++
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                .testTag("player_audio_track_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Audiotrack,
                                contentDescription = "Audio Track",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = {
                                val (parsedAudio, parsedSubs) = parseExoTracks(exoPlayer.currentTracks)
                                audioTracks = parsedAudio
                                subtitleTracks = parsedSubs
                                showSpeedBar = false
                                showSubtitleSyncBar = false
                                isControlsVisible = false
                                lastNonNoneDrawer = PlayerDrawerType.SUBTITLE
                                activeDrawer = PlayerDrawerType.SUBTITLE
                                lastInteractionTick++
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                .testTag("player_subtitles_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Subtitles,
                                contentDescription = "Subtitles",
                                tint = if (areSubtitlesEnabled) Color.White else Color.White.copy(alpha = 0.5f)
                            )
                        }

                        // Outlined Decoder Mode Pill (HW / HW+ / SW)
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .tvFocusHighlight(shape = RoundedCornerShape(8.dp), scaleOnFocus = 1.06f, glowElevation = 0.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .clickable {
                                    showSpeedBar = false
                                    showDecoderDialog = true
                                    lastInteractionTick++
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                .testTag("player_decoder_pill"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeDecoderMode.badgeText,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = {
                                showSpeedBar = false
                                isControlsVisible = false
                                lastNonNoneDrawer = PlayerDrawerType.MORE_OPTIONS
                                activeDrawer = PlayerDrawerType.MORE_OPTIONS
                                lastInteractionTick++
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                .testTag("player_more_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "More Options",
                                tint = Color.White
                            )
                        }
                    }

                    val sleepTimerBadgeLabel: String? = when (sleepTimerSelection) {
                        is SleepTimerSelection.Off -> null
                        is SleepTimerSelection.Minutes -> {
                            val secs = sleepTimerRemainingSeconds ?: 0
                            String.format(Locale.US, "%02d:%02d", secs / 60, secs % 60)
                        }
                        is SleepTimerSelection.EndOfVideo -> "End of video"
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // 2. Single-Line Quick-Action Ribbon:
                    // Newly revealed tools expand on the LEFT (`expandFrom = Alignment.End`),
                    // smoothly pushing the core visible tools (`Equalizer, 1X, Screenshot, Background Play, Rotation`)
                    // and the `>` / `<` toggle button across to the RIGHT in one fluid horizontal motion.
                    val chevronRotation by animateFloatAsState(
                        targetValue = if (isExtraRibbonExpanded) 180f else 0f,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
                        label = "ribbon_expand_chevron_rotation"
                    )
                    val exactFrameDurationMs = remember(currentVideo.frameRate) {
                        (1000f / currentVideo.frameRate.coerceAtLeast(1f)).toLong().coerceAtLeast(16L)
                    }

                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isControlsVisible && !leftEdgeVolumeVisible && !rightEdgeBrightnessVisible,
                            enter = fadeIn(animationSpec = tween(durationMillis = 180)),
                            exit = fadeOut(animationSpec = tween(durationMillis = 140)),
                            label = "player_quick_ribbon_visibility"
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .testTag("player_quick_ribbon")
                            ) {
                        // LEFT: Newly Revealed Tools (Night Mode, Shuffle, Loop, Mute, Sleep Timer, A-B Repeat, Frame Step)
                        AnimatedVisibility(
                            visible = isExtraRibbonExpanded,
                            enter = expandHorizontally(
                                expandFrom = Alignment.End,
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)
                            ) + fadeIn(animationSpec = tween(200)),
                            exit = shrinkHorizontally(
                                shrinkTowards = Alignment.End,
                                animationSpec = tween(200)
                            ) + fadeOut(animationSpec = tween(150))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Night Tint (warm amber blue-light filter overlay)
                                FrostedCircleHudButton(
                                    icon = Icons.Filled.DarkMode,
                                    contentDescription = "Night Tint",
                                    size = 40.dp,
                                    iconSize = 19.dp,
                                    isActiveHighlight = nightModeActive,
                                    onClick = {
                                        nightModeActive = !nightModeActive
                                        showCenterToast(if (nightModeActive) "Night Tint: ON" else "Night Tint: OFF")
                                        lastInteractionTick++
                                    },
                                    modifier = Modifier.testTag("ribbon_night_tint_button")
                                )

                                // Shuffle
                                FrostedCircleHudButton(
                                    icon = Icons.Filled.Shuffle,
                                    contentDescription = "Shuffle",
                                    size = 40.dp,
                                    iconSize = 19.dp,
                                    isActiveHighlight = shuffleActive,
                                    onClick = {
                                        shuffleActive = !shuffleActive
                                        showCenterToast(if (shuffleActive) "Shuffle: ON" else "Shuffle: OFF")
                                        lastInteractionTick++
                                    },
                                    modifier = Modifier.testTag("ribbon_shuffle_button")
                                )

                                // Loop Current Video
                                FrostedCircleHudButton(
                                    icon = if (loopSingleActive) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                    contentDescription = "Loop",
                                    size = 40.dp,
                                    iconSize = 19.dp,
                                    isActiveHighlight = loopSingleActive,
                                    onClick = {
                                        loopSingleActive = !loopSingleActive
                                        exoPlayer.repeatMode = if (loopSingleActive) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                        showCenterToast(if (loopSingleActive) "Loop Current Video: ON" else "Loop: OFF")
                                        lastInteractionTick++
                                    },
                                    modifier = Modifier.testTag("ribbon_loop_button")
                                )

                                // Mute / Unmute
                                FrostedCircleHudButton(
                                    icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Mute",
                                    size = 40.dp,
                                    iconSize = 19.dp,
                                    isActiveHighlight = isMuted,
                                    onClick = {
                                        isMuted = !isMuted
                                        exoPlayer.volume = if (isMuted) 0f else 1f
                                        showCenterToast(if (isMuted) "Muted" else "Audio Unmuted")
                                        lastInteractionTick++
                                    },
                                    modifier = Modifier.testTag("ribbon_mute_button")
                                )

                                // Sleep Timer
                                FrostedCircleHudButton(
                                    icon = Icons.Filled.Timer,
                                    contentDescription = "Sleep Timer",
                                    size = 40.dp,
                                    iconSize = 19.dp,
                                    isActiveHighlight = sleepTimerSelection != SleepTimerSelection.Off,
                                    onClick = {
                                        showSleepTimerDialog = true
                                        lastInteractionTick++
                                    },
                                    modifier = Modifier.testTag("ribbon_sleep_timer_button")
                                )

                                // A–B Loop Repeater circular button
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                abRepeatEndMs != null -> Color(0xFF22D3EE).copy(alpha = 0.35f)
                                                abRepeatStartMs != null -> PlayerSeekPeriwinkle.copy(alpha = 0.45f)
                                                else -> PlayerHudGlassBg
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            when {
                                                abRepeatEndMs != null -> Color(0xFF22D3EE)
                                                abRepeatStartMs != null -> PlayerSeekPeriwinkle
                                                else -> PlayerHudGlassBorder
                                            },
                                            CircleShape
                                        )
                                        .clickable {
                                            val livePos = exoPlayer.currentPosition.coerceAtLeast(0L)
                                            when {
                                                abRepeatStartMs == null -> {
                                                    abRepeatStartMs = livePos
                                                    showCenterToast("Point A set")
                                                }
                                                abRepeatEndMs == null -> {
                                                    val startA = abRepeatStartMs!!
                                                    if (abs(livePos - startA) < 300L) {
                                                        showCenterToast("Move playhead past A")
                                                    } else if (livePos < startA) {
                                                        abRepeatStartMs = livePos
                                                        abRepeatEndMs = startA
                                                        showCenterToast("A–B loop active")
                                                    } else {
                                                        abRepeatEndMs = livePos
                                                        showCenterToast("A–B loop active")
                                                    }
                                                }
                                                else -> {
                                                    abRepeatStartMs = null
                                                    abRepeatEndMs = null
                                                    showCenterToast("A–B loop cleared")
                                                }
                                            }
                                            lastInteractionTick++
                                        }
                                        .testTag("ribbon_ab_loop_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Repeat,
                                        contentDescription = "A-B Loop",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(16.dp)
                                            .offset(y = (-4).dp)
                                    )
                                    Text(
                                        text = when {
                                            abRepeatEndMs != null -> "A-B"
                                            abRepeatStartMs != null -> "A→"
                                            else -> "A-B"
                                        },
                                        color = if (abRepeatStartMs != null) Color(0xFF22D3EE) else Color.White,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.offset(y = 8.dp)
                                    )
                                }

                                // Previous Frame (<|)
                                Box(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(PlayerHudGlassBg)
                                        .border(1.dp, PlayerHudGlassBorder, RoundedCornerShape(999.dp))
                                        .clickable {
                                            exoPlayer.pause()
                                            val prevFramePos = (exoPlayer.currentPosition - exactFrameDurationMs).coerceAtLeast(0L)
                                            performSeek(prevFramePos)
                                            showCenterToast("Frame -${exactFrameDurationMs}ms")
                                            lastInteractionTick++
                                        }
                                        .padding(horizontal = 12.dp)
                                        .testTag("ribbon_prev_frame_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "<|",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                // Next Frame (|>)
                                Box(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(PlayerHudGlassBg)
                                        .border(1.dp, PlayerHudGlassBorder, RoundedCornerShape(999.dp))
                                        .clickable {
                                            exoPlayer.pause()
                                            val nextFramePos = (exoPlayer.currentPosition + exactFrameDurationMs).coerceAtMost(durationMs)
                                            performSeek(nextFramePos)
                                            showCenterToast("Frame +${exactFrameDurationMs}ms")
                                            lastInteractionTick++
                                        }
                                        .padding(horizontal = 12.dp)
                                        .testTag("ribbon_next_frame_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "|>",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // EXISTING CORE TOOLS (glide smoothly to the right when expanded):
                        // 1. Equalizer
                        FrostedCircleHudButton(
                            icon = Icons.Filled.Equalizer,
                            contentDescription = "Equalizer",
                            size = 40.dp,
                            iconSize = 20.dp,
                            isActiveHighlight = eqPreset != EqPreset.NORMAL || bassBoostStrength > 0f,
                            onClick = {
                                showSpeedBar = false
                                isControlsVisible = false
                                lastNonNoneDrawer = PlayerDrawerType.EQUALIZER
                                activeDrawer = PlayerDrawerType.EQUALIZER
                                lastInteractionTick++
                            },
                            modifier = Modifier.testTag("ribbon_equalizer_button")
                        )

                        // 2. Playback Speed (1X)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (showSpeedBar || playbackSpeed != 1.0f) PlayerSeekPeriwinkle.copy(alpha = 0.45f)
                                    else PlayerHudGlassBg
                                )
                                .border(1.dp, PlayerHudGlassBorder, CircleShape)
                                .clickable {
                                    showSpeedBar = !showSpeedBar
                                    lastInteractionTick++
                                }
                                .testTag("playback_speed_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            val speedLabel = if (playbackSpeed % 1f == 0f) {
                                "${playbackSpeed.toInt()}X"
                            } else {
                                "${String.format(Locale.US, "%.2f", playbackSpeed).trimEnd('0').trimEnd('.')}X"
                            }
                            Text(
                                text = speedLabel,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // 3. Screenshot
                        FrostedCircleHudButton(
                            icon = Icons.Filled.CameraAlt,
                            contentDescription = "Screenshot",
                            size = 40.dp,
                            iconSize = 19.dp,
                            onClick = {
                                lastInteractionTick++
                                coroutineScope.launch {
                                    val saved = captureFrameToPictures(context, currentVideo, currentPositionMs)
                                    showCenterToast(
                                        if (saved) "Screenshot saved to Pictures" else "Unable to capture frame"
                                    )
                                }
                            },
                            modifier = Modifier.testTag("ribbon_screenshot_button")
                        )

                        // 4. Background Play (Headphones)
                        FrostedCircleHudButton(
                            icon = Icons.Filled.Headset,
                            contentDescription = "Background Play",
                            size = 40.dp,
                            iconSize = 19.dp,
                            isActiveHighlight = backgroundAudioActive,
                            onClick = {
                                backgroundAudioActive = !backgroundAudioActive
                                if (backgroundAudioActive) {
                                    runCatching {
                                        context.startService(Intent(context, PlaybackService::class.java))
                                    }
                                }
                                showCenterToast(
                                    if (backgroundAudioActive) "Background Play: ON" else "Background Play: OFF"
                                )
                                lastInteractionTick++
                            },
                            modifier = Modifier.testTag("background_audio_button")
                        )

                        // 5. Screen Rotation
                        FrostedCircleHudButton(
                            icon = Icons.Filled.ScreenRotation,
                            contentDescription = "Screen Rotation",
                            size = 40.dp,
                            iconSize = 19.dp,
                            onClick = {
                                manualOrientationOverridden = true
                                isLandscape = !isLandscape
                                activity?.requestedOrientation = if (isLandscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                }
                                lastInteractionTick++
                            },
                            modifier = Modifier.testTag("screen_rotation_button")
                        )

                        // RIGHT END: Smoothly Rotating `>` / `<` Toggle Button
                        FrostedCircleHudButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = if (isExtraRibbonExpanded) "Collapse Quick Tools" else "Expand Quick Tools",
                            size = 40.dp,
                            iconSize = 20.dp,
                            iconModifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                            onClick = {
                                isExtraRibbonExpanded = !isExtraRibbonExpanded
                                lastInteractionTick++
                            },
                                modifier = Modifier.testTag("ribbon_expand_button")
                            )
                            }
                        }
                    }

                    // Live Sleep Timer Countdown Badge inside HUD
                    if (sleepTimerBadgeLabel != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .padding(start = 10.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(PlayerHudGlassBg)
                                .border(1.dp, PlayerSeekPeriwinkle.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                .clickable {
                                    showSleepTimerDialog = true
                                    lastInteractionTick++
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("player_sleep_timer_badge")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = "Sleep Timer Active",
                                tint = PlayerSeekPeriwinkle,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = sleepTimerBadgeLabel,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // 3. BOTTOM TRANSPORT & SEEK AREA (Pinned to bottom with subtle dark gradient scrim)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .animateEnterExit(
                            enter = slideInVertically(
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                initialOffsetY = { it / 5 }
                            ),
                            exit = slideOutVertically(
                                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
                                targetOffsetY = { it / 6 }
                            )
                        )
                        .zIndex(2f)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Black.copy(alpha = 0.82f)
                                )
                            )
                        )
                        .onFocusChanged { focusState ->
                            isBottomHudFocused = focusState.hasFocus
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { lastInteractionTick++ }
                        )
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                        )
                        .onSizeChanged { bottomHudHeightPx = it.height }
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
                ) {
                    // Seek Row: Left Timestamp + Sky-Blue (#58A6FF) Slider with Thumb-Anchored Tooltip + Right Total Duration / Remaining Time Toggle
                    SeekBarWithFloatingTooltip(
                        positionProvider = {
                            if (isScrubbing) scrubPositionMs else (pendingSeekPositionMs ?: currentPositionMs)
                        },
                        durationMs = durationMs,
                        isPlaying = isPlaying && !isScrubbing,
                        isScrubbing = isSeekbarScrubbing,
                        chapters = chapters,
                        abLoopStartMs = abRepeatStartMs,
                        abLoopEndMs = abRepeatEndMs,
                        onSeekStartOrUpdate = { targetMs ->
                            if (!isSeekbarScrubbing) {
                                lastLiveScrubSeekMs = 0L
                                exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                            }
                            isHorizontalSwipeScrubbing = false
                            isSeekbarScrubbing = true
                            scrubPositionMs = targetMs
                            maybePerformDebouncedScrubSeek(targetMs)
                            centerBanner = null
                            lastInteractionTick++
                        },
                        onSeekCommit = { targetMs ->
                            scrubPositionMs = targetMs
                            performSeek(targetMs, useExactSeek = false)
                            centerBanner = null
                            lastInteractionTick++
                            isSeekbarScrubbing = false
                        },
                        seekBarTestTag = "player_seek_slider",
                        showTimestamps = true,
                        showRemainingTime = showRemainingTime,
                        onToggleRemainingTime = {
                            showRemainingTime = !showRemainingTime
                            lastInteractionTick++
                        },
                        seekThumbnailProvider = seekThumbnailProvider,
                        videoUri = currentVideo.uri,
                        hapticFeedbackEnabled = settings.hapticFeedbackEnabled,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(if (isPortrait) 8.dp else 4.dp))

                    val onLockClick: () -> Unit = {
                        isScreenLocked = true
                        isControlsVisible = true
                        lastInteractionTick++
                    }
                    val onPreviousClick: () -> Unit = {
                        if (currentIndex > 0) {
                            persistCurrentVideoMemory()
                            currentIndex--
                        } else {
                            performSeek(0L)
                        }
                        lastInteractionTick++
                    }
                    val onRewind10sClick: () -> Unit = {
                        val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                        performSeek(target)
                        lastInteractionTick++
                    }
                    val onPlayPauseClick: () -> Unit = {
                        if (exoPlayer.isPlaying) {
                            exoPlayer.pause()
                        } else {
                            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                exoPlayer.seekTo(0L)
                            }
                            exoPlayer.play()
                        }
                        if (settings.hapticFeedbackEnabled) {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        lastInteractionTick++
                    }
                    val onForward10sClick: () -> Unit = {
                        val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)
                        performSeek(target)
                        lastInteractionTick++
                    }
                    val onNextClick: () -> Unit = {
                        if (currentIndex < effectivePlaylist.lastIndex) {
                            persistCurrentVideoMemory()
                            currentIndex++
                        } else {
                            val target = (exoPlayer.currentPosition + settings.doubleTapSeekSeconds * 1000L)
                                .coerceAtMost(durationMs)
                            performSeek(target)
                        }
                        lastInteractionTick++
                    }
                    val onPipClick: () -> Unit = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                            try {
                                activity.window.decorView.setBackgroundColor(android.graphics.Color.BLACK)
                                isControlsVisible = false
                                isTemporary2xActive = false
                                activeDrawer = PlayerDrawerType.NONE
                                showSpeedBar = false
                                showSubtitleSyncBar = false
                                centerBanner = null
                                localIsInPipMode = true
                                val pipParams = buildPlayerPictureInPictureParams(
                                    context = context,
                                    width = activeVideoWidth,
                                    height = activeVideoHeight,
                                    rotationDegrees = activeVideoRotation,
                                    isPlaying = isPlaying,
                                    autoEnterEnabled = isPlaying && !isScreenLocked && settings.backgroundAudioOrPipOnHome
                                )
                                val entered = activity.enterPictureInPictureMode(pipParams)
                                if (!entered) {
                                    localIsInPipMode = componentActivity?.isInPictureInPictureMode == true
                                    isControlsVisible = true
                                }
                            } catch (_: Exception) {
                                localIsInPipMode = componentActivity?.isInPictureInPictureMode == true
                                isControlsVisible = true
                                showCenterToast("PiP Mode Requested")
                            }
                        } else {
                            showCenterToast("PiP requires Android 8.0+")
                            lastInteractionTick++
                        }
                    }
                    val onScaleModeClick: () -> Unit = {
                        val modes = PlayerScaleMode.entries
                        val nextMode = modes[(modes.indexOf(scaleMode) + 1) % modes.size]
                        scaleMode = nextMode
                        isZoomOrPanGestureActive = false
                        zoomScale = 1.0f
                        panOffset = Offset.Zero
                        playerHudPrefs.edit()
                            .putString("savedGlobalAspectRatio", nextMode.name)
                            .apply()
                        persistCurrentVideoMemory()
                        showCenterToast(nextMode.label)
                        lastInteractionTick++
                    }
                    val onRotateClick: () -> Unit = {
                        manualOrientationOverridden = true
                        isLandscape = !isLandscape
                        activity?.requestedOrientation = if (isLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        }
                        lastInteractionTick++
                    }

                    if (isPortrait) {
                        // Portrait: Two clean, well-spaced rows to prevent PiP & transport button crowding
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Row 1 — Primary Transport Row (Centered): Previous • Rewind -10s • Play/Pause • Forward +10s • Next
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("portrait_primary_transport_row")
                            ) {
                                IconButton(
                                    onClick = onPreviousClick,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("player_previous_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipPrevious,
                                        contentDescription = "Previous Video",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onRewind10sClick,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("player_rewind_10s_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Replay10,
                                        contentDescription = "Rewind 10 seconds",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }

                                val portraitPlayInteraction = remember { MutableInteractionSource() }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .focusRequester(playPauseFocusRequester)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f)
                                        .pressBounce(portraitPlayInteraction, pressedScale = 0.94f)
                                        .clip(CircleShape)
                                        .background(PlayerHudGlassBg)
                                        .border(1.dp, PlayerHudGlassBorder, CircleShape)
                                        .clickable(
                                            interactionSource = portraitPlayInteraction,
                                            indication = ripple(),
                                            onClick = onPlayPauseClick
                                        )
                                        .testTag("play_pause_button")
                                ) {
                                    AnimatedContent(
                                        targetState = isPlaying,
                                        transitionSpec = {
                                            (fadeIn(tween(140, easing = FastOutSlowInEasing)) +
                                                scaleIn(initialScale = 0.72f, animationSpec = tween(160, easing = FastOutSlowInEasing)))
                                                .togetherWith(
                                                    fadeOut(tween(110, easing = FastOutSlowInEasing)) +
                                                        scaleOut(targetScale = 0.72f, animationSpec = tween(110, easing = FastOutSlowInEasing))
                                                )
                                        },
                                        label = "play_pause_morph_portrait"
                                    ) { playing ->
                                        Icon(
                                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (playing) "Pause" else "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = onForward10sClick,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("player_forward_10s_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Forward10,
                                        contentDescription = "Forward 10 seconds",
                                        tint = Color.White,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onNextClick,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("player_next_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipNext,
                                        contentDescription = "Next Video",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            // Row 2 — Secondary Utility Row: Left Lock | Right PiP + Aspect Ratio + Rotate Orientation
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .testTag("portrait_secondary_utility_row")
                            ) {
                                IconButton(
                                    onClick = onLockClick,
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .size(48.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("lock_screen_controls_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LockOpen,
                                        contentDescription = "Lock Screen Controls",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.align(Alignment.CenterEnd)
                                ) {
                                    IconButton(
                                        onClick = onPipClick,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                            .testTag("pip_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PictureInPictureAlt,
                                            contentDescription = "Picture-in-Picture",
                                            tint = Color.White,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = onScaleModeClick,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                            .testTag("aspect_ratio_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AspectRatio,
                                            contentDescription = "Aspect Ratio / Resize Mode",
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = onRotateClick,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                            .testTag("bottom_screen_rotation_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ScreenRotation,
                                            contentDescription = "Rotate Orientation",
                                            tint = Color.White,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Landscape: Unified wide single-row transport layout with >= 14.dp spacing
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("landscape_transport_row")
                        ) {
                            // Far Left: Screen Lock (Padlock)
                            IconButton(
                                onClick = onLockClick,
                                modifier = Modifier
                                    .size(48.dp)
                                    .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                    .testTag("lock_screen_controls_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LockOpen,
                                    contentDescription = "Lock Screen Controls",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            // Center: Previous, Rewind -10s, Play/Pause, Forward +10s, Next
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onPreviousClick,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("player_previous_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipPrevious,
                                        contentDescription = "Previous Video",
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onRewind10sClick,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("player_rewind_10s_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Replay10,
                                        contentDescription = "Rewind 10 seconds",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }

                                val landscapePlayInteraction = remember { MutableInteractionSource() }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .focusRequester(playPauseFocusRequester)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f)
                                        .pressBounce(landscapePlayInteraction, pressedScale = 0.94f)
                                        .clip(CircleShape)
                                        .background(PlayerHudGlassBg)
                                        .border(1.dp, PlayerHudGlassBorder, CircleShape)
                                        .clickable(
                                            interactionSource = landscapePlayInteraction,
                                            indication = ripple(),
                                            onClick = onPlayPauseClick
                                        )
                                        .testTag("play_pause_button")
                                ) {
                                    AnimatedContent(
                                        targetState = isPlaying,
                                        transitionSpec = {
                                            (fadeIn(tween(140, easing = FastOutSlowInEasing)) +
                                                scaleIn(initialScale = 0.72f, animationSpec = tween(160, easing = FastOutSlowInEasing)))
                                                .togetherWith(
                                                    fadeOut(tween(110, easing = FastOutSlowInEasing)) +
                                                        scaleOut(targetScale = 0.72f, animationSpec = tween(110, easing = FastOutSlowInEasing))
                                                )
                                        },
                                        label = "play_pause_morph_landscape"
                                    ) { playing ->
                                        Icon(
                                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = if (playing) "Pause" else "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = onForward10sClick,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("player_forward_10s_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Forward10,
                                        contentDescription = "Forward 10 seconds",
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onNextClick,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("player_next_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipNext,
                                        contentDescription = "Next Video",
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            // Far Right: Picture-in-Picture (PiP) + Aspect Ratio / Resize Mode
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onPipClick,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("pip_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PictureInPictureAlt,
                                        contentDescription = "Picture-in-Picture",
                                        tint = Color.White,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onScaleModeClick,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
                                        .testTag("aspect_ratio_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AspectRatio,
                                        contentDescription = "Aspect Ratio / Resize Mode",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Elevated Floating Playback Speed Bar (`zIndex(20f)`) above gesture & HUD layers
        AnimatedVisibility(
            visible = !isInPipMode &&
                showSpeedBar &&
                isControlsVisible &&
                !isScreenLocked &&
                activeDrawer == PlayerDrawerType.NONE,
            enter = fadeIn(tween(150)) + slideInVertically { it / 3 },
            exit = fadeOut(tween(150)) + slideOutVertically { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(20f)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = if (isPortrait) 184.dp else 128.dp)
        ) {
            FloatingPlaybackSpeedBar(
                speed = playbackSpeed,
                onSpeedChange = { newSpeed ->
                    val clamped = newSpeed.coerceIn(0.25f, 4.0f)
                    playbackSpeed = clamped
                    exoPlayer.setPlaybackSpeed(clamped)
                    exoPlayer.playbackParameters = PlaybackParameters(clamped)
                    playerHudPrefs.edit()
                        .putFloat("savedGlobalPlaybackSpeed", clamped)
                        .apply()
                    lastInteractionTick++
                },
                onClose = {
                    showSpeedBar = false
                    lastInteractionTick++
                }
            )
        }

        // Elevated Floating Real-Time Subtitle Sync Bar (±500ms step adjustments)
        AnimatedVisibility(
            visible = !isInPipMode &&
                showSubtitleSyncBar &&
                !isScreenLocked &&
                activeDrawer == PlayerDrawerType.NONE,
            enter = fadeIn(tween(150)) + slideInVertically { it / 3 },
            exit = fadeOut(tween(150)) + slideOutVertically { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(20f)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    bottom = if (isControlsVisible) {
                        if (isPortrait) 184.dp else 128.dp
                    } else {
                        22.dp
                    }
                )
        ) {
            FloatingSubtitleSyncBar(
                offsetMs = subtitleSyncOffsetMs,
                onStepOffsetMs = { steps ->
                    val clamped = SubtitleSyncEngine.stepOffsetMs(subtitleSyncOffsetMs, steps)
                    subtitleSyncOffsetMs = clamped
                    liveSubtitleSyncOffsetMs.set(clamped)
                    persistCurrentVideoMemory()
                    lastInteractionTick++
                },
                onResetOffset = {
                    subtitleSyncOffsetMs = 0L
                    liveSubtitleSyncOffsetMs.set(0L)
                    persistCurrentVideoMemory()
                    showCenterToast("Subtitle Sync: 0.0s")
                    lastInteractionTick++
                },
                onClose = {
                    showSubtitleSyncBar = false
                    lastInteractionTick++
                }
            )
        }

        // Optional compact Wavy Seekbar when HUD controls are hidden
        AnimatedVisibility(
            visible = !isInPipMode &&
                settings.showSeekbarWhenControlsHidden &&
                !isControlsVisible &&
                !isScreenLocked &&
                activeDrawer == PlayerDrawerType.NONE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(1.5f)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SeekBarWithFloatingTooltip(
                positionProvider = {
                    if (isScrubbing) scrubPositionMs else (pendingSeekPositionMs ?: currentPositionMs)
                },
                durationMs = durationMs,
                isPlaying = isPlaying && !isScrubbing,
                isScrubbing = isSeekbarScrubbing,
                chapters = chapters,
                abLoopStartMs = abRepeatStartMs,
                abLoopEndMs = abRepeatEndMs,
                onSeekStartOrUpdate = { targetMs ->
                    if (!isSeekbarScrubbing) {
                        lastLiveScrubSeekMs = 0L
                        exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                    }
                    isHorizontalSwipeScrubbing = false
                    isSeekbarScrubbing = true
                    scrubPositionMs = targetMs
                    maybePerformDebouncedScrubSeek(targetMs)
                    centerBanner = null
                },
                onSeekCommit = { targetMs ->
                    scrubPositionMs = targetMs
                    performSeek(targetMs, useExactSeek = false)
                    isSeekbarScrubbing = false
                },
                seekBarTestTag = "hidden_controls_wavy_seekbar",
                showTimestamps = false,
                seekThumbnailProvider = seekThumbnailProvider,
                videoUri = currentVideo.uri,
                hapticFeedbackEnabled = settings.hapticFeedbackEnabled,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Sleek Translucent Resume Prompt Pill for 3-State "Ask" Mode (auto-selects after 4s)
        AnimatedVisibility(
            visible = !isInPipMode && pendingResumePromptMs != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .zIndex(4f)
                .padding(horizontal = 24.dp)
        ) {
            val targetMs = pendingResumePromptMs ?: 0L
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF101524).copy(alpha = 0.90f))
                    .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 22.dp, vertical = 18.dp)
                    .testTag("resume_ask_dialog")
            ) {
                Text(
                    text = "Resume from ${formatDurationMillis(targetMs)}?",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Auto-resuming in ${resumePromptCountdownSec}s",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 12.sp
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                            .clickable {
                                pendingResumePromptMs = null
                                performSeek(0L)
                                exoPlayer.playWhenReady = true
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag("resume_ask_start_over")
                    ) {
                        Text(
                            text = "Start Over",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(PlayerSeekPeriwinkle)
                            .clickable {
                                pendingResumePromptMs = null
                                performSeek(targetMs)
                                exoPlayer.playWhenReady = true
                            }
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                            .testTag("resume_ask_resume")
                    ) {
                        Text(
                            text = "Resume",
                            color = Color.Black,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // MX Player-Style Translucent Right-Side Overlay Drawers (`RightSidePlayerDrawer`)
        RightSidePlayerDrawer(
            visible = !isInPipMode && activeDrawer != PlayerDrawerType.NONE,
            isLandscape = isLandscape,
            onDismiss = {
                activeDrawer = PlayerDrawerType.NONE
                lastInteractionTick++
            }
        ) {
            val drawerToRender = if (activeDrawer != PlayerDrawerType.NONE) activeDrawer else lastNonNoneDrawer
            when (drawerToRender) {
                PlayerDrawerType.AUDIO -> {
                    AudioTrackDrawerContent(
                        tracks = audioTracks,
                        isAudioDisabled = isAudioDisabled,
                        useSwAudioDecoder = useSwAudioDecoder,
                        audioSyncOffsetMs = audioSyncOffsetMs,
                        stereoMode = stereoMode,
                        selectedAudioGroupIdx = selectedAudioGroupIdx,
                        selectedAudioTrackIdx = selectedAudioTrackIdx,
                        isNightModeEnabled = isAudioNightModeEnabled,
                        onToggleNightMode = { enabled ->
                            isAudioNightModeEnabled = enabled
                            showCenterToast(
                                if (enabled) "Night Mode: ON" else "Night Mode: OFF"
                            )
                            lastInteractionTick++
                        },
                        onSelectTrack = { track ->
                            isAudioDisabled = false
                            exoPlayer.volume = if (isMuted) 0f else 1f
                            selectedAudioGroupIdx = track.groupIndex
                            selectedAudioTrackIdx = track.trackIndex
                            val group = exoPlayer.currentTracks.groups.getOrNull(track.groupIndex)
                            if (group != null) {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex))
                                    .build()
                            }
                            audioTracks = audioTracks.map { it.copy(isSelected = it.groupIndex == track.groupIndex && it.trackIndex == track.trackIndex) }
                            persistCurrentVideoMemory()
                            showCenterToast("Audio: ${track.label}")
                            activeDrawer = PlayerDrawerType.NONE
                            lastInteractionTick++
                        },
                        onSelectDefaultAudio = {
                            isAudioDisabled = false
                            selectedAudioGroupIdx = -1
                            selectedAudioTrackIdx = -1
                            exoPlayer.volume = if (isMuted) 0f else 1f
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                .build()
                            persistCurrentVideoMemory()
                            showCenterToast("Audio: Default Stream")
                            activeDrawer = PlayerDrawerType.NONE
                            lastInteractionTick++
                        },
                        onDisableAudio = {
                            isAudioDisabled = true
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                                .build()
                            showCenterToast("Audio Disabled")
                            activeDrawer = PlayerDrawerType.NONE
                            lastInteractionTick++
                        },
                        onToggleSwAudioDecoder = { enabled ->
                            useSwAudioDecoder = enabled
                            capturePlaybackStateForReload()
                            activeDecoderMode = if (enabled) DecoderPriority.HW_PLUS else DecoderPriority.HW
                            showCenterToast(
                                if (enabled) "FFmpeg SW Audio Decoder: ON" else "HW Audio Decoder: ON"
                            )
                            lastInteractionTick++
                        },
                        onOpenExternalAudio = {
                            openAudioLauncher.launch(arrayOf("audio/*", "*/*"))
                            lastInteractionTick++
                        },
                        onCycleStereoMode = {
                            stereoMode = stereoMode.next()
                            showCenterToast("Stereo Mode: ${stereoMode.label}")
                            lastInteractionTick++
                        },
                        onAdjustAudioSyncMs = { newOffset ->
                            audioSyncOffsetMs = newOffset.coerceIn(-5000, 5000)
                            lastInteractionTick++
                        },
                        onClose = {
                            activeDrawer = PlayerDrawerType.NONE
                            lastInteractionTick++
                        }
                    )
                }

                PlayerDrawerType.SUBTITLE -> {
                    SubtitleDrawerContent(
                        tracks = subtitleTracks,
                        areSubtitlesEnabled = areSubtitlesEnabled,
                        subtitleSyncOffsetMs = subtitleSyncOffsetMs,
                        subtitleSpeed = subtitleSpeed,
                        styleConfig = subtitleStyleConfig,
                        onSelectTrack = { track ->
                            areSubtitlesEnabled = true
                            selectedSubtitleGroupIdx = track.groupIndex
                            selectedSubtitleTrackIdx = track.trackIndex
                            val group = exoPlayer.currentTracks.groups.getOrNull(track.groupIndex)
                            if (group != null) {
                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                    .buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, track.trackIndex))
                                    .build()
                            }
                            subtitleTracks = subtitleTracks.map { it.copy(isSelected = it.id == track.id) }
                            persistCurrentVideoMemory()
                            showCenterToast("Subtitle: ${track.label}")
                            activeDrawer = PlayerDrawerType.NONE
                            lastInteractionTick++
                        },
                        onDisableSubtitles = {
                            areSubtitlesEnabled = false
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                .build()
                            persistCurrentVideoMemory()
                            showCenterToast("Subtitles Disabled")
                            activeDrawer = PlayerDrawerType.NONE
                            lastInteractionTick++
                        },
                        onOpenExternalSubtitle = {
                            openSubtitleLauncher.launch(SubtitleUtils.PICKER_MIME_TYPES)
                            lastInteractionTick++
                        },
                        onSearchOnlineSubtitles = {
                            activeDrawer = PlayerDrawerType.NONE
                            showOnlineSubtitleDialog = true
                            lastInteractionTick++
                        },
                        onAdjustSubtitleSyncMs = { newOffset ->
                            val clamped = SubtitleSyncEngine.clampOffsetMs(newOffset)
                            subtitleSyncOffsetMs = clamped
                            liveSubtitleSyncOffsetMs.set(clamped)
                            persistCurrentVideoMemory()
                            showCenterToast("Subtitle Sync: ${SubtitleSyncEngine.formatSyncOffset(clamped)}")
                            lastInteractionTick++
                        },
                        onOpenFloatingSyncBar = {
                            activeDrawer = PlayerDrawerType.NONE
                            isControlsVisible = false
                            showSpeedBar = false
                            showSubtitleSyncBar = true
                            lastInteractionTick++
                        },
                        onAdjustSubtitleSpeed = { newSpeed ->
                            subtitleSpeed = newSpeed
                            lastInteractionTick++
                        },
                        onUpdateStyleConfig = { updatedStyle ->
                            subtitleStyleConfig = updatedStyle
                            coroutineScope.launch {
                                subtitlePreferences.saveStyleConfig(updatedStyle)
                            }
                            lastInteractionTick++
                        },
                        onResetStyleConfig = {
                            val defaultConfig = SubtitleStyleConfig.Default
                            subtitleStyleConfig = defaultConfig
                            coroutineScope.launch {
                                subtitlePreferences.resetToDefault()
                            }
                            lastInteractionTick++
                        },
                        onClose = {
                            activeDrawer = PlayerDrawerType.NONE
                            lastInteractionTick++
                        }
                    )
                }

                PlayerDrawerType.EQUALIZER -> {
                    EqualizerDrawerContent(
                        selectedPreset = eqPreset,
                        bandLevelsDb = eqBandsDb,
                        bassBoostStrength = bassBoostStrength,
                        onSelectPreset = { preset ->
                            eqPreset = preset
                            preset.bandsDb.forEachIndexed { idx, v -> eqBandsDb[idx] = v }
                            applyEqBandsToHardware(preset.bandsDb)
                        },
                        onBandLevelChange = { idx, db ->
                            eqPreset = EqPreset.CUSTOM
                            eqBandsDb[idx] = db
                            applyEqBandsToHardware(eqBandsDb.toList())
                        },
                        onBassBoostChange = { strength ->
                            bassBoostStrength = strength
                            runCatching {
                                audioFxBundle.bassBoost?.setStrength((strength * 1000f).toInt().toShort())
                            }
                        },
                        onClose = {
                            activeDrawer = PlayerDrawerType.NONE
                            lastInteractionTick++
                        }
                    )
                }

                PlayerDrawerType.MORE_OPTIONS -> {
                    val drawerTimerLabel: String? = when (sleepTimerSelection) {
                        is SleepTimerSelection.Off -> null
                        is SleepTimerSelection.Minutes -> {
                            val secs = sleepTimerRemainingSeconds ?: 0
                            String.format(Locale.US, "%02d:%02d", secs / 60, secs % 60)
                        }
                        is SleepTimerSelection.EndOfVideo -> "End of video"
                    }
                    MoreOptionsDrawerContent(
                        longPress2xEnabled = longPress2xEnabled,
                        sleepTimerStatusLabel = drawerTimerLabel,
                        onCycleAspectRatio = {
                            val modes = PlayerScaleMode.entries
                            val nextMode = modes[(modes.indexOf(scaleMode) + 1) % modes.size]
                            scaleMode = nextMode
                            isZoomOrPanGestureActive = false
                            zoomScale = 1.0f
                            panOffset = Offset.Zero
                            playerHudPrefs.edit()
                                .putString("savedGlobalAspectRatio", nextMode.name)
                                .apply()
                            persistCurrentVideoMemory()
                            showCenterToast(nextMode.label)
                            activeDrawer = PlayerDrawerType.NONE
                            lastInteractionTick++
                        },
                        onToggleLongPress2x = { longPress2xEnabled = it },
                        onOpenSleepTimer = {
                            activeDrawer = PlayerDrawerType.NONE
                            showSleepTimerDialog = true
                            lastInteractionTick++
                        },
                        onShowInformation = {
                            activeDrawer = PlayerDrawerType.NONE
                            showInfoDialog = true
                            lastInteractionTick++
                        },
                        onShareVideo = {
                            activeDrawer = PlayerDrawerType.NONE
                            onShareVideo(currentVideo)
                        },
                        onRenameVideo = {
                            activeDrawer = PlayerDrawerType.NONE
                            showRenameDialog = true
                            lastInteractionTick++
                        },
                        onDeleteVideo = {
                            activeDrawer = PlayerDrawerType.NONE
                            onDeleteVideoFromPlayer(currentVideo)
                            executePlayerExitImmediately()
                        },
                        onOpenSettings = {
                            activeDrawer = PlayerDrawerType.NONE
                            executePlayerExitImmediately()
                            onOpenSettingsFromPlayer()
                        },
                        onClose = {
                            activeDrawer = PlayerDrawerType.NONE
                            lastInteractionTick++
                        },
                        onOpenDisplayInPlayback = {
                            activeDrawer = PlayerDrawerType.NONE
                            showDisplayInPlaybackDialog = true
                            lastInteractionTick++
                        },
                        onOpenGesturesGuide = {
                            activeDrawer = PlayerDrawerType.NONE
                            wasPlayingBeforeGesturesGuide = exoPlayer.isPlaying
                            if (exoPlayer.isPlaying) {
                                exoPlayer.pause()
                            }
                            showGesturesGuide = true
                            lastInteractionTick++
                        }
                    )
                }

                PlayerDrawerType.NONE -> Unit
            }
        }
        }
    }

    if (showOnlineSubtitleDialog) {
        OnlineSubtitleSearchDialog(
            videoTitle = currentVideo.displayName,
            onDismiss = { showOnlineSubtitleDialog = false },
            onSelectAndDownload = { chosenResult ->
                coroutineScope.launch {
                    try {
                        val (downloadedUri, downloadedFile) = OpenSubtitlesHelper.downloadSubtitleToCache(
                            context = context,
                            result = chosenResult,
                            videoTitle = currentVideo.displayName
                        )
                        showOnlineSubtitleDialog = false
                        attachSubtitleUriToPlayer(
                            subUri = downloadedUri,
                            subMime = MimeTypes.APPLICATION_SUBRIP,
                            subLabel = "${chosenResult.languageLabel} (${downloadedFile.name})",
                            localPath = downloadedFile.absolutePath
                        )
                        showCenterToast("Downloaded: ${chosenResult.title}")
                    } catch (e: Exception) {
                        showCenterToast("Subtitle download failed: ${e.localizedMessage ?: "Unknown error"}")
                    }
                }
            }
        )
    }

    if (showDecoderDialog) {
        DecoderSelectorDialog(
            activeDecoder = activeDecoderMode,
            onSelectDecoder = { chosen ->
                if (chosen != activeDecoderMode) {
                    capturePlaybackStateForReload()
                    activeDecoderMode = chosen
                    showCenterToast("Switched to ${chosen.label}")
                }
            },
            onDismiss = { showDecoderDialog = false }
        )
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            activeSelection = sleepTimerSelection,
            onSelectOption = { choice ->
                sleepTimerSelection = choice
                showCenterToast(
                    when (choice) {
                        is SleepTimerSelection.Off -> "Sleep Timer turned off"
                        is SleepTimerSelection.Minutes -> "Sleep Timer: ${choice.minutes} min"
                        is SleepTimerSelection.EndOfVideo -> "Sleep Timer: End of current video"
                    }
                )
            },
            onDismiss = { showSleepTimerDialog = false }
        )
    }

    if (showInfoDialog) {
        val activeAudioSummary = audioTracks.firstOrNull { it.isSelected }?.let { "${it.label} (${it.detail})" }
            ?: currentVideo.audioTrackInfo
        PlayerVideoInfoDialog(
            video = currentVideo,
            decoderMode = activeDecoderMode,
            detectedResolution = detectedResolutionText,
            audioSummary = activeAudioSummary,
            onDismiss = { showInfoDialog = false }
        )
    }

    if (showRenameDialog) {
        RenameVideoDialog(
            video = currentVideo,
            onDismiss = { showRenameDialog = false },
            onConfirmRename = { newBase ->
                showRenameDialog = false
                onRenameVideoFromPlayer(currentVideo, newBase)
                showCenterToast("Renamed to $newBase")
            }
        )
    }

    if (showDisplayInPlaybackDialog) {
        DisplayInPlaybackDialog(
            initialShowRemainingTime = showPlaybackRemainingTime,
            initialShowClock = showPlaybackClock,
            initialShowBattery = showPlaybackBattery,
            initialPosition = playbackStatusPosition,
            onConfirm = { remTime, clock, battery, pos ->
                showPlaybackRemainingTime = remTime
                showPlaybackClock = clock
                showPlaybackBattery = battery
                playbackStatusPosition = pos
                playerHudPrefs.edit()
                    .putBoolean("showPlaybackRemainingTime", remTime)
                    .putBoolean("showPlaybackClock", clock)
                    .putBoolean("showPlaybackBattery", battery)
                    .putString("playbackStatusPosition", pos)
                    .apply()
                showDisplayInPlaybackDialog = false
            },
            onDismiss = { showDisplayInPlaybackDialog = false }
        )
    }

    if (showGesturesGuide) {
        GesturesGuideSheet(
            onDismiss = {
                showGesturesGuide = false
                if (wasPlayingBeforeGesturesGuide) {
                    exoPlayer.play()
                }
                wasPlayingBeforeGesturesGuide = false
                lastInteractionTick++
            }
        )
    }

    if (showLeaveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirmDialog = false },
            containerColor = Color(0xFF161821),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = {
                Text(
                    text = "Leave playback?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = "Exit video player and save your current playback position?",
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveConfirmDialog = false
                        executePlayerExitImmediately()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2563EB),
                        contentColor = Color.White
                    )
                ) {
                    Text("Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirmDialog = false }) {
                    Text("Stay", color = PlayerSeekPeriwinkle)
                }
            }
        )
    }
}

@Composable
private fun OnlineSubtitleSearchDialog(
    videoTitle: String,
    onDismiss: () -> Unit,
    onSelectAndDownload: (OnlineSubtitleResult) -> Unit
) {
    var queryText by remember(videoTitle) {
        mutableStateOf(OpenSubtitlesHelper.cleanQueryFromFilename(videoTitle))
    }
    var selectedLangCode by remember { mutableStateOf("en") }
    var isSearching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<OnlineSubtitleResult>>(emptyList()) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedLangCode) {
        isSearching = true
        results = OpenSubtitlesHelper.searchSubtitles(queryText, selectedLangCode)
        isSearching = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF161821),
        titleContentColor = Color.White,
        textContentColor = Color.White.copy(alpha = 0.88f),
        title = {
            Text(
                text = "Online Subtitle Search (.srt)",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        singleLine = true,
                        label = { Text("Movie / Episode Title", color = Color.White.copy(alpha = 0.7f)) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("online_subtitle_query_input")
                    )
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                isSearching = true
                                results = OpenSubtitlesHelper.searchSubtitles(queryText, selectedLangCode)
                                isSearching = false
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PlayerSeekPeriwinkle.copy(alpha = 0.25f))
                            .testTag("online_subtitle_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search Subtitles",
                            tint = PlayerSeekPeriwinkle
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OpenSubtitlesHelper.supportedLanguages.forEach { (code, label) ->
                        val isSelected = selectedLangCode == code
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) PlayerSeekPeriwinkle
                                    else Color.White.copy(alpha = 0.1f)
                                )
                                .clickable { selectedLangCode = code }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("subtitle_lang_$code")
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (isSearching) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = PlayerSeekPeriwinkle,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                } else {
                    results.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .clickable { onSelectAndDownload(item) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("online_subtitle_result_${item.id}")
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${item.languageLabel} • ${item.releaseGroup} • ★ ${item.rating}",
                                    color = PlayerSeekPeriwinkle,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.CloudDownload,
                                contentDescription = "Download .srt",
                                tint = PlayerSeekPeriwinkle,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PlayerSeekPeriwinkle)
            }
        }
    )
}

/**
 * Opposite-Side Vertical Pill Slider (`48.dp` wide, `186.dp` tall, `#CC141418`):
 * - Brightness: Left-side vertical swipe -> pinned to RIGHT edge with Sun icon + %
 * - Volume: Right-side vertical swipe -> pinned to LEFT edge with Speaker icon + % (100%-200% in amber/blue boost tint)
 * - Directly interactive via `pointerInput` (`detectTapGestures` and `detectVerticalDragGestures`) when visible:
 *   tapping or dragging along the slider sets its value proportionally to the vertical touch position,
 *   consumes pointer events so background half-screen swipe gestures do not fire, and resets the auto-hide timer.
 */
@Composable
private fun VerticalEdgeSliderPill(
    icon: ImageVector,
    fraction: Float,
    labelText: String,
    isBoostActive: Boolean = false,
    onFractionChanged: (Float) -> Unit = {},
    onInteractionActiveChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val latestOnFractionChanged by rememberUpdatedState(onFractionChanged)
    val latestOnInteractionActiveChanged by rememberUpdatedState(onInteractionActiveChanged)
    var trackTopInRootY by remember { mutableFloatStateOf(0f) }
    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var pillTopInRootY by remember { mutableFloatStateOf(0f) }
    var pillHeightPx by remember { mutableFloatStateOf(0f) }

    fun resolveFractionFromLocalY(localY: Float): Float {
        val rootY = pillTopInRootY + localY
        return if (trackHeightPx > 1f) {
            (1f - ((rootY - trackTopInRootY) / trackHeightPx)).coerceIn(0f, 1f)
        } else {
            val fallbackTop = pillHeightPx * 0.20f
            val fallbackBottom = (pillHeightPx * 0.80f).coerceAtLeast(fallbackTop + 1f)
            (1f - ((localY - fallbackTop) / (fallbackBottom - fallbackTop))).coerceIn(0f, 1f)
        }
    }

    val fillBrush = if (isBoostActive) {
        Brush.verticalGradient(listOf(Color(0xFFF59E0B), Color(0xFF38BDF8)))
    } else {
        Brush.verticalGradient(listOf(PlayerSeekPeriwinkle, PlayerSeekPeriwinkle))
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .width(48.dp)
            .height(160.dp)
            .onGloballyPositioned { coords ->
                pillTopInRootY = coords.positionInParent().y
                pillHeightPx = coords.size.height.toFloat()
            }
            .clip(RoundedCornerShape(24.dp))
            .background(PlayerVerticalSliderBg)
            .border(
                width = 1.dp,
                color = if (isBoostActive) Color(0xFFF59E0B).copy(alpha = 0.7f) else PlayerHudGlassBorder,
                shape = RoundedCornerShape(24.dp)
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        latestOnInteractionActiveChanged(true)
                        latestOnFractionChanged(resolveFractionFromLocalY(offset.y))
                        try {
                            awaitRelease()
                        } finally {
                            latestOnInteractionActiveChanged(false)
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { startOffset ->
                        latestOnInteractionActiveChanged(true)
                        latestOnFractionChanged(resolveFractionFromLocalY(startOffset.y))
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        latestOnFractionChanged(resolveFractionFromLocalY(change.position.y))
                    },
                    onDragEnd = {
                        latestOnInteractionActiveChanged(false)
                    },
                    onDragCancel = {
                        latestOnInteractionActiveChanged(false)
                    }
                )
            }
            .padding(vertical = 12.dp, horizontal = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isBoostActive) Color(0xFFF59E0B) else Color.White,
            modifier = Modifier.size(18.dp)
        )

        Box(
            modifier = Modifier
                .width(6.dp)
                .weight(1f)
                .padding(vertical = 8.dp)
                .onGloballyPositioned { coords ->
                    trackTopInRootY = pillTopInRootY + coords.positionInParent().y
                    trackHeightPx = coords.size.height.toFloat()
                }
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.25f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(clamped)
                    .clip(RoundedCornerShape(999.dp))
                    .background(fillBrush)
            )
        }

        Text(
            text = labelText,
            color = if (isBoostActive) Color(0xFFFBBF24) else Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatDuration(ms: Long): String = formatDurationMillis(ms)

/**
 * XPlayer-Style Translucent Full-Screen Status Overlay (`!areControlsVisible`):
 * - Soft translucent white (`Color.White.copy(alpha = 0.42f)`), `12.sp`, `FontWeight.Normal`,
 *   `maxLines = 1`, `softWrap = false`, paired with a very soft dark drop shadow
 *   (`Shadow(color = Color.Black.copy(alpha = 0.35f), blurRadius = 2f)`) and no solid background box.
 * - Left side: live remaining time (`"-${formatDuration((durationMs - currentPositionMs).coerceAtLeast(0L))}"`)
 *   when `showPlaybackRemainingTime` is checked.
 * - Right side: dynamic battery icon (charging bolt when plugged in, subtle `alpha = 0.65f` red tint when `<= 15%`) + battery %
 *   when `showPlaybackBattery` is checked, alongside current local device time when `showPlaybackClock` is checked.
 */
@Composable
private fun PlaybackFullscreenStatusOverlay(
    showRemainingTime: Boolean,
    remainingTimeText: String,
    showClock: Boolean,
    clockText: String,
    showBattery: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    modifier: Modifier = Modifier
) {
    val translucentWhite = Color.White.copy(alpha = 0.42f)
    val softDropShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.35f),
            blurRadius = 2f
        )
    }
    val statusTextStyle = remember(softDropShadow) {
        TextStyle(shadow = softDropShadow)
    }

    val clampedBattery = batteryPercent.coerceIn(0, 100)
    val isLowBattery = !isCharging && clampedBattery <= 15
    val batteryTint = if (isLowBattery) {
        Color(0xFFF87171).copy(alpha = 0.65f)
    } else {
        translucentWhite
    }
    val batteryIcon = when {
        isCharging -> Icons.Filled.BatteryChargingFull
        isLowBattery -> Icons.Filled.BatteryAlert
        else -> Icons.Filled.BatteryFull
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        // Left side: Live Remaining Time
        if (showRemainingTime) {
            Text(
                text = remainingTimeText,
                color = translucentWhite,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                softWrap = false,
                style = statusTextStyle,
                modifier = Modifier.testTag("playback_status_remaining_time")
            )
        } else {
            Spacer(modifier = Modifier.width(1.dp))
        }

        // Right side: Battery icon + Battery % alongside Clock
        if (showBattery || showClock) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showBattery) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.testTag("playback_status_battery")
                    ) {
                        Icon(
                            imageVector = batteryIcon,
                            contentDescription = null,
                            tint = batteryTint,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "$clampedBattery%",
                            color = batteryTint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                            style = statusTextStyle
                        )
                    }
                }

                if (showClock) {
                    Text(
                        text = clockText,
                        color = translucentWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                        style = statusTextStyle,
                        modifier = Modifier.testTag("playback_status_clock")
                    )
                }
            }
        }
    }
}

@Composable
private fun CenterSeekOrStatusPill(
    banner: CenterBannerState,
    scrubThumbnailBitmap: ImageBitmap? = null,
    isPortraitThumbnail: Boolean = false
) {
    val pillShape = RoundedCornerShape(16.dp)
    val horizontalPad = if (banner is CenterBannerState.Scrub) 12.dp else 20.dp
    val verticalPad = if (banner is CenterBannerState.Scrub) 10.dp else 11.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .shadow(
                elevation = 16.dp,
                shape = pillShape,
                ambientColor = Color.Black.copy(alpha = 0.50f),
                spotColor = Color.Black.copy(alpha = 0.65f)
            )
            .clip(pillShape)
            .background(Color(0xFF0F172A).copy(alpha = 0.78f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), pillShape)
            .padding(horizontal = horizontalPad, vertical = verticalPad)
            .testTag("center_feedback_toast_pill")
    ) {
        when (banner) {
            is CenterBannerState.Scrub -> {
                val sign = if (banner.deltaMs >= 0) "+" else "-"
                val targetFormatted = formatDurationMillis(banner.targetTimeMs)
                val deltaFormatted = formatDurationMillis(abs(banner.deltaMs))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SeekThumbnailFrameBox(
                        previewBitmap = scrubThumbnailBitmap,
                        isPortrait = isPortraitThumbnail
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!banner.chapterTitle.isNullOrBlank()) {
                        Text(
                            text = banner.chapterTitle,
                            color = PlayerSeekPeriwinkle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 168.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = targetFormatted,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "[$sign$deltaFormatted]",
                            color = PlayerSeekPeriwinkle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            is CenterBannerState.Zoom -> {
                Text(
                    text = "${banner.percent}%",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            is CenterBannerState.Toast -> {
                Text(
                    text = banner.message,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun clampZoomPanOffset(
    offset: Offset,
    scale: Float,
    viewportWidth: Float,
    viewportHeight: Float
): Offset {
    if (scale <= 1.0f || viewportWidth <= 0f || viewportHeight <= 0f) return Offset.Zero
    val maxPanX = (viewportWidth * (scale - 1f)) / 2f
    val maxPanY = (viewportHeight * (scale - 1f)) / 2f
    return Offset(
        x = offset.x.coerceIn(-maxPanX, maxPanX),
        y = offset.y.coerceIn(-maxPanY, maxPanY)
    )
}

@Composable
private fun ZoomViewportMiniMap(
    zoomScale: Float,
    panOffset: Offset,
    viewportSize: IntSize,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val miniMapShape = RoundedCornerShape(10.dp)
    val scaleLabel = remember(zoomScale) {
        String.format(Locale.US, "%.1fx", zoomScale)
    }

    Box(
        modifier = modifier
            .size(width = 84.dp, height = 48.dp)
            .clip(miniMapShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.30f), miniMapShape)
            .testTag("zoom_viewport_minimap")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = zoomScale.coerceAtLeast(1f)
            val vw = viewportSize.width.toFloat().coerceAtLeast(1f)
            val vh = viewportSize.height.toFloat().coerceAtLeast(1f)
            val normW = (1f / s).coerceIn(0f, 1f)
            val normH = (1f / s).coerceIn(0f, 1f)
            val maxLeft = (1f - normW).coerceIn(0f, 1f)
            val maxTop = (1f - normH).coerceIn(0f, 1f)
            val normLeft = ((vw * (s - 1f) / 2f - panOffset.x) / (vw * s)).coerceIn(0f, maxLeft)
            val normTop = ((vh * (s - 1f) / 2f - panOffset.y) / (vh * s)).coerceIn(0f, maxTop)

            val rectLeft = (normLeft * size.width).coerceIn(0f, size.width)
            val rectTop = (normTop * size.height).coerceIn(0f, size.height)
            val maxAllowedW = (size.width - rectLeft).coerceAtLeast(0f)
            val maxAllowedH = (size.height - rectTop).coerceAtLeast(0f)
            val rectW = (normW * size.width).coerceIn(0f, maxAllowedW)
            val rectH = (normH * size.height).coerceIn(0f, maxAllowedH)
            val innerCorner = 3.dp.toPx()

            drawRoundRect(
                color = primaryColor.copy(alpha = 0.25f),
                topLeft = Offset(rectLeft, rectTop),
                size = Size(rectW, rectH),
                cornerRadius = CornerRadius(innerCorner, innerCorner)
            )
            drawRoundRect(
                color = primaryColor,
                topLeft = Offset(rectLeft, rectTop),
                size = Size(rectW, rectH),
                cornerRadius = CornerRadius(innerCorner, innerCorner),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(3.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        ) {
            Text(
                text = scaleLabel,
                color = Color.White,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 10.sp
            )
        }
    }
}

@Composable
private fun ResetZoomLiquidPill(
    onResetZoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
            .clickable(onClick = onResetZoom)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("reset_zoom_pill")
    ) {
        Icon(
            imageVector = Icons.Rounded.ZoomOutMap,
            contentDescription = "Reset Zoom",
            tint = Color.White,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = "Reset Zoom",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun FrostedCircleHudButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
    iconModifier: Modifier = Modifier,
    isActiveHighlight: Boolean = false
) {
    val glassConfig = LocalLiquidGlassConfig.current
    val useGlassStyle = glassConfig.enabled && glassConfig.hdrModeEnabled
    val bgAlpha = if (useGlassStyle) {
        (0.45f * glassConfig.backdropOpacity.coerceIn(0.35f, 1f)).coerceIn(0.20f, 0.72f)
    } else {
        0.55f
    }
    val bg = if (isActiveHighlight) {
        PlayerSeekPeriwinkle.copy(alpha = 0.55f)
    } else if (useGlassStyle) {
        PlayerHudGlassBg.copy(alpha = bgAlpha)
    } else {
        Color.Black.copy(alpha = 0.58f)
    }
    val borderWidth = if (useGlassStyle) glassConfig.effectiveHighlightStrokeDp() else 1.dp
    val borderColor = if (useGlassStyle) {
        PlayerHudGlassBorder.copy(alpha = (0.28f * glassConfig.highlightStrength).coerceIn(0.08f, 0.75f))
    } else {
        Color.White.copy(alpha = 0.16f)
    }

    Box(
        modifier = modifier
            .size(size)
            .tvFocusHighlight(shape = CircleShape, scaleOnFocus = 1.08f, glowElevation = 0.dp)
            .clip(CircleShape)
            .background(bg)
            .border(borderWidth, borderColor, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier
                .size(iconSize)
                .then(iconModifier)
        )
    }
}

internal fun buildVideoChapters(
    mediaMetadata: MediaMetadata,
    durationMs: Long,
    metadataChapters: List<VideoChapter> = emptyList()
): List<VideoChapter> {
    val safeDur = durationMs.coerceAtLeast(1000L)
    val parsed = mutableListOf<VideoChapter>()

    val extras = mediaMetadata.extras
    if (extras != null) {
        val titles = extras.getStringArray("chapter_titles")
        val starts = extras.getLongArray("chapter_starts_ms")
        if (titles != null && starts != null && titles.size == starts.size) {
            for (i in titles.indices) {
                val title = titles[i].trim()
                val start = starts[i]
                if (title.isNotEmpty() && start in 0L until safeDur) {
                    parsed.add(VideoChapter(title, start))
                }
            }
        }
    }

    metadataChapters.forEach { chapter ->
        if (chapter.title.isNotBlank() && chapter.startTimeMs in 0L until safeDur) {
            parsed.add(chapter)
        }
    }

    return parsed
        .distinctBy { it.startTimeMs }
        .sortedBy { it.startTimeMs }
}

internal fun resolveChapterMarkers(
    chapters: List<VideoChapter>,
    totalDurationMs: Long
): List<ChapterMarker> {
    if (chapters.isEmpty()) return emptyList()
    val safeTotal = totalDurationMs.coerceAtLeast(0L)
    val sorted = chapters
        .filter { it.title.isNotBlank() && it.startTimeMs >= 0L }
        .distinctBy { it.startTimeMs }
        .sortedBy { it.startTimeMs }
    if (sorted.isEmpty()) return emptyList()

    return sorted.mapIndexed { index, chapter ->
        val rawEnd = if (index < sorted.lastIndex) {
            sorted[index + 1].startTimeMs
        } else {
            safeTotal
        }
        ChapterMarker(
            title = chapter.title.trim(),
            startMs = chapter.startTimeMs,
            endMs = rawEnd.coerceAtLeast(chapter.startTimeMs)
        )
    }
}

private val INTRO_EXACT_TITLES = setOf(
    "intro",
    "opening",
    "op",
    "opening credits",
    "main title",
    "title sequence",
    "theme song"
)
private val INTRO_WORD_REGEX = Regex("\\b(op|opening|intro)(\\s*\\d+)?\\b")
private val INTRO_EXPLICIT_TAG_REGEX = Regex("\\bintro(\\s*\\d+)?\\b")

internal fun isIntroChapterTitle(title: String): Boolean {
    val normalized = title.trim()
        .lowercase(Locale.ROOT)
        .replace(Regex("[_\\-]+"), " ")
        .replace(Regex("\\s+"), " ")
    if (normalized.isEmpty()) return false

    val hasColdOpenOrRecap = normalized.contains("cold open") || normalized.contains("recap")
    if (hasColdOpenOrRecap && !INTRO_EXPLICIT_TAG_REGEX.containsMatchIn(normalized)) {
        return false
    }

    if (normalized in INTRO_EXACT_TITLES) return true
    if (normalized.contains("opening credits") ||
        normalized.contains("main title") ||
        normalized.contains("title sequence") ||
        normalized.contains("theme song")
    ) {
        return true
    }
    return INTRO_WORD_REGEX.containsMatchIn(normalized)
}

private val OUTRO_EXACT_TITLES = setOf(
    "outro",
    "ending",
    "ed",
    "end credits",
    "closing",
    "closing credits",
    "credits"
)
private val OUTRO_WORD_REGEX = Regex("\\b(ed|ending|outro|credits)(\\s*\\d+)?\\b")

internal fun isOutroChapterTitle(title: String): Boolean {
    val normalized = title.trim()
        .lowercase(Locale.ROOT)
        .replace(Regex("[_\\-]+"), " ")
        .replace(Regex("\\s+"), " ")
    if (normalized.isEmpty()) return false
    if (isIntroChapterTitle(title)) return false
    if (normalized.contains("post credit") || normalized.contains("after credit")) return false

    if (normalized in OUTRO_EXACT_TITLES) return true
    if (normalized.contains("end credits") || normalized.contains("closing credits")) return true
    return OUTRO_WORD_REGEX.containsMatchIn(normalized)
}

private fun resolveInitialDisplayBrightness(context: Context): Float {
    val sysVal = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 140)
    }.getOrDefault(140)
    return (sysVal / 255f).coerceIn(0.05f, 1.0f)
}

internal suspend fun extractContainerChapters(
    context: Context,
    uri: Uri,
    directFilePath: String? = null
): List<VideoChapter> = withContext(Dispatchers.IO) {
    runCatching {
        val directFile = directFilePath?.let { File(it) }?.takeIf { it.isFile && it.canRead() }
            ?: uri.takeIf { it.scheme == "file" }?.path?.let { File(it) }?.takeIf { it.isFile && it.canRead() }
        if (directFile != null) {
            FileInputStream(directFile).use { fis ->
                return@runCatching parseChaptersFromFileChannel(fis.channel)
            }
        }
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@runCatching emptyList()
        pfd.use { descriptor ->
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { fis ->
                return@runCatching parseChaptersFromFileChannel(fis.channel)
            }
        }
    }.getOrDefault(emptyList())
}

internal fun parseChaptersFromFileChannel(channel: FileChannel): List<VideoChapter> {
    val fileSize = runCatching { channel.size() }.getOrDefault(0L)
    if (fileSize < 16L) return emptyList()
    channel.position(0L)
    val magic = ByteArray(8)
    val read = readFullyFromChannel(channel, magic, 0, 8)
    if (read < 8) return emptyList()
    channel.position(0L)

    return if (magic[0] == 0x1A.toByte() &&
        magic[1] == 0x45.toByte() &&
        magic[2] == 0xDF.toByte() &&
        magic[3] == 0xA3.toByte()
    ) {
        parseMatroskaChaptersFromChannel(channel, fileSize)
    } else {
        parseMp4ChaptersFromChannel(channel, fileSize)
    }
}

private fun parseMatroskaChaptersFromChannel(channel: FileChannel, fileSize: Long): List<VideoChapter> {
    // Read EBML header element
    val headerId = readEbmlId(channel, fileSize) ?: return emptyList()
    if (headerId != 0x1A45DFA3L) return emptyList()
    val headerSize = readEbmlSize(channel, fileSize) ?: return emptyList()
    if (headerSize < 0L || channel.position() + headerSize >= fileSize) return emptyList()
    channel.position(channel.position() + headerSize)

    // Expect Segment (0x18538067)
    val segId = readEbmlId(channel, fileSize) ?: return emptyList()
    if (segId != 0x18538067L) return emptyList()
    val segSize = readEbmlSize(channel, fileSize)
    val segDataStart = channel.position()
    val segEnd = if (segSize != null && segSize > 0L) minOf(fileSize, segDataStart + segSize) else fileSize

    var chaptersOffset: Long? = null
    var iterations = 0
    while (channel.position() < segEnd && iterations++ < 64) {
        val elemStart = channel.position()
        val elemId = readEbmlId(channel, segEnd) ?: break
        val elemSize = readEbmlSize(channel, segEnd) ?: break
        val dataStart = channel.position()
        if (elemSize < 0L) break

        when (elemId) {
            0x1043A770L -> { // Chapters
                val endPos = minOf(segEnd, dataStart + elemSize)
                return parseEbmlChaptersPayload(channel, dataStart, endPos)
            }
            0x114D9B74L -> { // SeekHead
                val endPos = minOf(segEnd, dataStart + elemSize)
                val foundSeek = findChaptersSeekOffsetInSeekHead(channel, dataStart, endPos, segDataStart)
                if (foundSeek != null) {
                    chaptersOffset = foundSeek
                }
                channel.position(endPos)
            }
            0x1F43B675L -> { // Cluster: jump to SeekHead target if known, otherwise stop scanning
                val jumpPos = chaptersOffset
                if (jumpPos != null && jumpPos > elemStart && jumpPos < segEnd) {
                    channel.position(jumpPos)
                    chaptersOffset = null
                } else {
                    break
                }
            }
            else -> {
                val nextPos = dataStart + elemSize
                if (nextPos <= elemStart || nextPos > segEnd) break
                channel.position(nextPos)
            }
        }
    }

    val targetOffset = chaptersOffset
    if (targetOffset != null && targetOffset in segDataStart until segEnd) {
        channel.position(targetOffset)
        val elemId = readEbmlId(channel, segEnd)
        val elemSize = readEbmlSize(channel, segEnd)
        if (elemId == 0x1043A770L && elemSize != null && elemSize > 0L) {
            val dataStart = channel.position()
            return parseEbmlChaptersPayload(channel, dataStart, minOf(segEnd, dataStart + elemSize))
        }
    }
    return emptyList()
}

private fun findChaptersSeekOffsetInSeekHead(
    channel: FileChannel,
    startPos: Long,
    endPos: Long,
    segmentDataStart: Long
): Long? {
    channel.position(startPos)
    while (channel.position() < endPos) {
        val id = readEbmlId(channel, endPos) ?: break
        val size = readEbmlSize(channel, endPos) ?: break
        val childStart = channel.position()
        val childEnd = minOf(endPos, childStart + size.coerceAtLeast(0L))
        if (id == 0x4DBBL) { // Seek
            var seekIdValue = -1L
            var seekPosValue = -1L
            while (channel.position() < childEnd) {
                val sid = readEbmlId(channel, childEnd) ?: break
                val ssize = readEbmlSize(channel, childEnd) ?: break
                val sStart = channel.position()
                val sEnd = minOf(childEnd, sStart + ssize.coerceAtLeast(0L))
                when (sid) {
                    0x53ABL -> seekIdValue = readEbmlUInt(channel, ssize.toInt().coerceIn(0, 8))
                    0x53ACL -> seekPosValue = readEbmlUInt(channel, ssize.toInt().coerceIn(0, 8))
                }
                channel.position(sEnd)
            }
            if (seekIdValue == 0x1043A770L && seekPosValue >= 0L) {
                return segmentDataStart + seekPosValue
            }
        }
        channel.position(childEnd)
    }
    return null
}

private fun parseEbmlChaptersPayload(
    channel: FileChannel,
    startPos: Long,
    endPos: Long
): List<VideoChapter> {
    val result = mutableListOf<VideoChapter>()
    channel.position(startPos)
    while (channel.position() < endPos) {
        val id = readEbmlId(channel, endPos) ?: break
        val size = readEbmlSize(channel, endPos) ?: break
        val childStart = channel.position()
        val childEnd = minOf(endPos, childStart + size.coerceAtLeast(0L))
        if (id == 0x45B9L) { // EditionEntry
            parseEbmlEditionEntry(channel, childStart, childEnd, result)
            if (result.isNotEmpty()) break
        }
        channel.position(childEnd)
    }
    return result.distinctBy { it.startTimeMs }.sortedBy { it.startTimeMs }
}

private fun parseEbmlEditionEntry(
    channel: FileChannel,
    startPos: Long,
    endPos: Long,
    out: MutableList<VideoChapter>
) {
    channel.position(startPos)
    while (channel.position() < endPos) {
        val id = readEbmlId(channel, endPos) ?: break
        val size = readEbmlSize(channel, endPos) ?: break
        val childStart = channel.position()
        val childEnd = minOf(endPos, childStart + size.coerceAtLeast(0L))
        if (id == 0xB6L) { // ChapterAtom
            parseEbmlChapterAtom(channel, childStart, childEnd, out)
        }
        channel.position(childEnd)
    }
}

private fun parseEbmlChapterAtom(
    channel: FileChannel,
    startPos: Long,
    endPos: Long,
    out: MutableList<VideoChapter>
) {
    channel.position(startPos)
    var timeStartNs = -1L
    var chapterTitle = ""
    while (channel.position() < endPos) {
        val id = readEbmlId(channel, endPos) ?: break
        val size = readEbmlSize(channel, endPos) ?: break
        val childStart = channel.position()
        val childEnd = minOf(endPos, childStart + size.coerceAtLeast(0L))
        when (id) {
            0x91L -> { // ChapterTimeStart (nanoseconds)
                timeStartNs = readEbmlUInt(channel, size.toInt().coerceIn(0, 8))
            }
            0x80L -> { // ChapterDisplay
                if (chapterTitle.isEmpty()) {
                    chapterTitle = parseEbmlChapterDisplayTitle(channel, childStart, childEnd)
                }
            }
            0xB6L -> { // Nested ChapterAtom
                parseEbmlChapterAtom(channel, childStart, childEnd, out)
            }
        }
        channel.position(childEnd)
    }
    if (timeStartNs >= 0L) {
        val title = chapterTitle.ifBlank { "Chapter ${out.size + 1}" }
        out.add(VideoChapter(title = title, startTimeMs = timeStartNs / 1_000_000L))
    }
}

private fun parseEbmlChapterDisplayTitle(channel: FileChannel, startPos: Long, endPos: Long): String {
    channel.position(startPos)
    while (channel.position() < endPos) {
        val id = readEbmlId(channel, endPos) ?: break
        val size = readEbmlSize(channel, endPos) ?: break
        val childStart = channel.position()
        val childEnd = minOf(endPos, childStart + size.coerceAtLeast(0L))
        if (id == 0x85L && size in 1L..4096L) { // ChapString (UTF-8)
            val bytes = ByteArray(size.toInt())
            val read = readFullyFromChannel(channel, bytes, 0, bytes.size)
            if (read > 0) {
                return String(bytes, 0, read, Charsets.UTF_8).trim()
            }
        }
        channel.position(childEnd)
    }
    return ""
}

private fun readEbmlId(channel: FileChannel, limit: Long): Long? {
    if (channel.position() >= limit) return null
    val first = readSingleByte(channel) ?: return null
    var mask = 0x80
    var length = 1
    while (length <= 4 && (first and mask) == 0) {
        mask = mask shr 1
        length++
    }
    if (length > 4 || channel.position() + (length - 1) > limit) return null
    var value = first.toLong()
    for (i in 1 until length) {
        val b = readSingleByte(channel) ?: return null
        value = (value shl 8) or b.toLong()
    }
    return value
}

private fun readEbmlSize(channel: FileChannel, limit: Long): Long? {
    if (channel.position() >= limit) return null
    val first = readSingleByte(channel) ?: return null
    var mask = 0x80
    var length = 1
    while (length <= 8 && (first and mask) == 0) {
        mask = mask shr 1
        length++
    }
    if (length > 8 || channel.position() + (length - 1) > limit) return null
    var value = (first and (mask - 1)).toLong()
    for (i in 1 until length) {
        val b = readSingleByte(channel) ?: return null
        value = (value shl 8) or b.toLong()
    }
    return value
}

private fun readEbmlUInt(channel: FileChannel, byteLen: Int): Long {
    var result = 0L
    for (i in 0 until byteLen) {
        val b = readSingleByte(channel) ?: return -1L
        result = (result shl 8) or b.toLong()
    }
    return result
}

private fun parseMp4ChaptersFromChannel(channel: FileChannel, fileSize: Long): List<VideoChapter> {
    val moovRange = findMp4BoxRange(channel, 0L, fileSize, 0x6D6F6F76) ?: return emptyList() // moov
    val udtaRange = findMp4BoxRange(channel, moovRange.first, moovRange.second, 0x75647461) ?: return emptyList() // udta
    val chplRange = findMp4BoxRange(channel, udtaRange.first, udtaRange.second, 0x6368706C) ?: return emptyList() // chpl

    val payloadLen = (chplRange.second - chplRange.first).toInt().coerceAtLeast(0)
    if (payloadLen < 6 || payloadLen > 1024 * 1024) return emptyList()
    channel.position(chplRange.first)
    val bytes = ByteArray(payloadLen)
    val read = readFullyFromChannel(channel, bytes, 0, payloadLen)
    if (read < 6) return emptyList()

    val buf = ByteBuffer.wrap(bytes, 0, read).order(ByteOrder.BIG_ENDIAN)
    val version = buf.get().toInt() and 0xFF
    buf.position(4) // skip flags (3 bytes)
    if (version == 1) {
        if (buf.remaining() < 5) return emptyList()
        buf.int // skip 4-byte reserved
    }
    if (buf.remaining() < 1) return emptyList()
    val count = buf.get().toInt() and 0xFF
    val out = mutableListOf<VideoChapter>()
    for (i in 0 until count) {
        if (buf.remaining() < 9) break
        val timestamp100Ns = buf.long
        val titleLen = buf.get().toInt() and 0xFF
        if (buf.remaining() < titleLen) break
        val titleBytes = ByteArray(titleLen)
        buf.get(titleBytes)
        val startMs = (timestamp100Ns / 10_000L).coerceAtLeast(0L)
        val title = String(titleBytes, Charsets.UTF_8).trim().ifEmpty { "Chapter ${i + 1}" }
        out.add(VideoChapter(title = title, startTimeMs = startMs))
    }
    return out.distinctBy { it.startTimeMs }.sortedBy { it.startTimeMs }
}

private fun findMp4BoxRange(
    channel: FileChannel,
    startPos: Long,
    endPos: Long,
    targetFourCc: Int
): Pair<Long, Long>? {
    channel.position(startPos)
    val headerBuf = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
    var iterations = 0
    while (channel.position() + 8L <= endPos && iterations++ < 256) {
        val boxStart = channel.position()
        headerBuf.clear()
        headerBuf.limit(8)
        if (readBufferFully(channel, headerBuf) < 8) break
        headerBuf.flip()
        val size32 = headerBuf.int.toLong() and 0xFFFFFFFFL
        val type = headerBuf.int
        var headerLen = 8L
        val boxSize = when (size32) {
            0L -> endPos - boxStart
            1L -> {
                if (channel.position() + 8L > endPos) break
                headerBuf.clear()
                headerBuf.limit(8)
                if (readBufferFully(channel, headerBuf) < 8) break
                headerBuf.flip()
                headerLen = 16L
                headerBuf.long
            }
            else -> size32
        }
        if (boxSize < headerLen) break
        val dataStart = boxStart + headerLen
        val boxEnd = minOf(endPos, boxStart + boxSize)
        if (type == targetFourCc) {
            return dataStart to boxEnd
        }
        if (boxEnd <= boxStart) break
        channel.position(boxEnd)
    }
    return null
}

private fun readSingleByte(channel: FileChannel): Int? {
    val buf = ByteBuffer.allocate(1)
    val n = channel.read(buf)
    if (n != 1) return null
    return buf.get(0).toInt() and 0xFF
}

private fun readFullyFromChannel(channel: FileChannel, dest: ByteArray, offset: Int, len: Int): Int {
    val buf = ByteBuffer.wrap(dest, offset, len)
    return readBufferFully(channel, buf)
}

private fun readBufferFully(channel: FileChannel, buf: ByteBuffer): Int {
    var total = 0
    while (buf.hasRemaining()) {
        val n = channel.read(buf)
        if (n <= 0) break
        total += n
    }
    return total
}

internal fun findChapterForPosition(chapters: List<VideoChapter>, positionMs: Long): VideoChapter? {
    if (chapters.isEmpty()) return null
    return chapters.lastOrNull { it.startTimeMs <= positionMs } ?: chapters.firstOrNull()
}

private suspend fun captureFrameToPictures(
    context: Context,
    video: VideoItem,
    positionMs: Long
): Boolean = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    return@withContext try {
        retriever.setDataSource(context, video.uri)
        val bitmap = retriever.getFrameAtTime(
            positionMs * 1000L,
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        ) ?: return@withContext false

        val filename = "Aura_${System.currentTimeMillis()}.png"
        val resolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AuraPlayer")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val outUri = resolver.insert(collection, values) ?: return@withContext false
        resolver.openOutputStream(outUri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val publish = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(outUri, publish, null, null)
        }
        true
    } catch (_: Exception) {
        false
    } finally {
        runCatching { retriever.release() }
    }
}

@OptIn(UnstableApi::class)
private fun parseExoTracks(tracks: Tracks): Pair<List<AudioTrackUiModel>, List<SubtitleTrackUiModel>> {
    val parsedAudio = mutableListOf<AudioTrackUiModel>()
    val parsedSubs = mutableListOf<SubtitleTrackUiModel>()

    tracks.groups.forEachIndexed { groupIdx, group ->
        if (group.type == C.TRACK_TYPE_AUDIO) {
            for (trackIdx in 0 until group.length) {
                val fmt = group.getTrackFormat(trackIdx)
                val codecName = when (fmt.sampleMimeType) {
                    MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Digital Plus"
                    MimeTypes.AUDIO_AC3 -> "Dolby Digital (AC3)"
                    MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD -> "DTS Audio"
                    MimeTypes.AUDIO_TRUEHD -> "Dolby TrueHD"
                    MimeTypes.AUDIO_AAC -> "AAC"
                    MimeTypes.AUDIO_FLAC -> "FLAC"
                    MimeTypes.AUDIO_OPUS -> "Opus"
                    else -> fmt.sampleMimeType?.substringAfter('/')?.uppercase(Locale.US) ?: "Audio"
                }
                val channels = when (fmt.channelCount) {
                    6 -> "5.1"
                    8 -> "7.1"
                    2 -> "Stereo"
                    1 -> "Mono"
                    else -> if (fmt.channelCount > 0) "${fmt.channelCount}ch" else ""
                }
                val sampleRate = if (fmt.sampleRate > 0) "${fmt.sampleRate / 1000} kHz" else ""
                val bitrate = if (fmt.bitrate > 0) "${fmt.bitrate / 1000} Kbps" else ""
                val lang = fmt.language?.let { Locale(it).displayLanguage }?.takeIf { it.isNotBlank() }
                    ?: "Track ${parsedAudio.size + 1}"
                val detailSpecs = listOf(codecName, channels, sampleRate, bitrate)
                    .filter { it.isNotEmpty() }
                    .joinToString(" / ")
                val detailWithLang = if (detailSpecs.isNotEmpty()) "$detailSpecs - $lang" else lang
                parsedAudio.add(
                    AudioTrackUiModel(
                        id = "a_${groupIdx}_$trackIdx",
                        groupIndex = groupIdx,
                        trackIndex = trackIdx,
                        label = fmt.label?.takeIf { it.isNotBlank() } ?: "Track ${parsedAudio.size + 1} - $lang",
                        detail = detailWithLang,
                        isSelected = group.isTrackSelected(trackIdx)
                    )
                )
            }
        } else if (group.type == C.TRACK_TYPE_TEXT) {
            for (trackIdx in 0 until group.length) {
                val fmt = group.getTrackFormat(trackIdx)
                val lang = fmt.language?.let { Locale(it).displayLanguage }?.takeIf { it.isNotBlank() }
                val label = fmt.label?.takeIf { it.isNotBlank() } ?: lang ?: "Subtitle ${parsedSubs.size + 1}"
                parsedSubs.add(
                    SubtitleTrackUiModel(
                        id = "s_${groupIdx}_$trackIdx",
                        groupIndex = groupIdx,
                        trackIndex = trackIdx,
                        label = label,
                        isExternal = fmt.id?.startsWith("ext") == true || label.startsWith("External"),
                        isSelected = group.isTrackSelected(trackIdx),
                        formatId = fmt.id
                    )
                )
            }
        }
    }
    return parsedAudio to parsedSubs
}

@Composable
private fun rememberVideoLuminanceState(
    playerView: PlayerView?,
    isControlsVisible: Boolean,
    isPlaying: Boolean,
    isInPipMode: Boolean
): Boolean {
    var isLightTopRegion by remember { mutableStateOf(false) }

    LaunchedEffect(playerView, isControlsVisible, isPlaying, isInPipMode) {
        if (isControlsVisible || isInPipMode || playerView == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            isLightTopRegion = false
            return@LaunchedEffect
        }

        while (true) {
            val luminance = sampleTopRegionLuminance(playerView)
            if (luminance != null) {
                isLightTopRegion = luminance >= 0.5f
            }
            delay(800L)
        }
    }

    return isLightTopRegion
}

@OptIn(UnstableApi::class)
private suspend fun sampleTopRegionLuminance(playerView: PlayerView): Float? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
    val surfaceView = playerView.videoSurfaceView ?: return null
    if (!surfaceView.isAttachedToWindow || surfaceView.width <= 0 || surfaceView.height <= 0) {
        return null
    }

    val sampleWidth = 32
    val sampleHeight = 18

    val bitmap: Bitmap = when (surfaceView) {
        is SurfaceView -> {
            val surface = surfaceView.holder?.surface
            if (surface == null || !surface.isValid) return null
            val destBitmap = Bitmap.createBitmap(sampleWidth, sampleHeight, Bitmap.Config.ARGB_8888)
            val copyStatus = withTimeoutOrNull(400L) {
                suspendCancellableCoroutine<Int> { cont ->
                    runCatching {
                        PixelCopy.request(
                            surfaceView,
                            destBitmap,
                            { result ->
                                if (cont.isActive) {
                                    cont.resume(result)
                                }
                            },
                            Handler(Looper.getMainLooper())
                        )
                    }.onFailure {
                        if (cont.isActive) {
                            cont.resume(PixelCopy.ERROR_UNKNOWN)
                        }
                    }
                }
            }
            if (copyStatus != PixelCopy.SUCCESS) {
                destBitmap.recycle()
                return null
            }
            destBitmap
        }
        is TextureView -> {
            if (!surfaceView.isAvailable) return null
            surfaceView.getBitmap(sampleWidth, sampleHeight) ?: return null
        }
        else -> return null
    }

    return try {
        withContext(Dispatchers.Default) {
            val width = bitmap.width
            val topRows = (bitmap.height / 4).coerceAtLeast(3).coerceAtMost(bitmap.height)
            if (width <= 0 || topRows <= 0) return@withContext null

            val pixels = IntArray(width * topRows)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, topRows)

            var totalLuminance = 0f
            for (px in pixels) {
                val r = ((px shr 16) and 0xFF) / 255f
                val g = ((px shr 8) and 0xFF) / 255f
                val b = (px and 0xFF) / 255f
                totalLuminance += (0.299f * r + 0.587f * g + 0.114f * b)
            }
            (totalLuminance / pixels.size.toFloat()).coerceIn(0f, 1f)
        }
    } finally {
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }
}

private data class PlayerAudioFxBundle(
    val equalizer: Equalizer?,
    val bassBoost: BassBoost?,
    val loudnessEnhancer: LoudnessEnhancer?,
    val dynamicsProcessing: Any?
)

@RequiresApi(Build.VERSION_CODES.P)
private fun createNightModeDynamicsProcessing(audioSessionId: Int): DynamicsProcessing? {
    return runCatching {
        val config = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2,
            false,
            0,
            true,
            3,
            true,
            4,
            true
        ).build()

        val mbc = DynamicsProcessing.Mbc(true, true, 3).apply {
            // Tame low-end booms/explosions
            setBand(
                0,
                DynamicsProcessing.MbcBand(
                    true,
                    250f,
                    12f,
                    180f,
                    4.0f,
                    -18f,
                    6f,
                    -90f,
                    1.0f,
                    0f,
                    2.5f
                )
            )
            // Lift quiet dialogue in the vocal midrange while softly compressing peaks
            setBand(
                1,
                DynamicsProcessing.MbcBand(
                    true,
                    4000f,
                    15f,
                    180f,
                    4.0f,
                    -18f,
                    6f,
                    -90f,
                    1.0f,
                    0f,
                    5.0f
                )
            )
            // Smooth sharp upper transients
            setBand(
                2,
                DynamicsProcessing.MbcBand(
                    true,
                    20000f,
                    12f,
                    160f,
                    4.0f,
                    -18f,
                    6f,
                    -90f,
                    1.0f,
                    0f,
                    4.0f
                )
            )
        }

        val postEq = DynamicsProcessing.Eq(true, true, 4).apply {
            setBand(0, DynamicsProcessing.EqBand(true, 250f, -1.5f))
            setBand(1, DynamicsProcessing.EqBand(true, 1000f, 2.0f))
            setBand(2, DynamicsProcessing.EqBand(true, 4000f, 4.5f))
            setBand(3, DynamicsProcessing.EqBand(true, 20000f, 0.5f))
        }

        val limiter = DynamicsProcessing.Limiter(
            true,
            true,
            0,
            1f,
            60f,
            4.0f,
            -2.0f,
            0f
        )

        DynamicsProcessing(0, audioSessionId, config).apply {
            setMbcAllChannelsTo(mbc)
            setPostEqAllChannelsTo(postEq)
            setLimiterAllChannelsTo(limiter)
            enabled = false
        }
    }.getOrNull()
}

private data class SeekRippleOverlayState(
    val isForward: Boolean,
    val seconds: Int,
    val triggerTick: Int
)

/**
 * Lightweight GPU-friendly circular ripple + staggered double-chevron overlay
 * shown when double-tapping left/right or pressing D-Pad Left/Right to seek.
 */
@Composable
private fun DoubleTapSeekRippleOverlay(
    state: SeekRippleOverlayState,
    modifier: Modifier = Modifier
) {
    val rippleProgress = remember(state.triggerTick) { Animatable(0f) }
    val chevronPhase = remember(state.triggerTick) { Animatable(0f) }

    LaunchedEffect(state.triggerTick) {
        rippleProgress.snapTo(0f)
        chevronPhase.snapTo(0f)
        rippleProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }
    LaunchedEffect(state.triggerTick) {
        chevronPhase.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
        )
    }

    val p = rippleProgress.value
    val c = chevronPhase.value
    val directionSign = if (state.isForward) 1f else -1f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(horizontal = 24.dp)
            .size(136.dp)
    ) {
        // Expanding circular ripple wave
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension * (0.30f + 0.24f * p)
            val fillAlpha = (1f - p) * 0.24f
            val strokeAlpha = (1f - p) * 0.45f
            drawCircle(
                color = Color.White.copy(alpha = fillAlpha),
                radius = radius
            )
            drawCircle(
                color = Color(0xFF93C5FD).copy(alpha = strokeAlpha),
                radius = radius,
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Animated double-chevron (« or »)
            Canvas(
                modifier = Modifier
                    .width(44.dp)
                    .height(22.dp)
            ) {
                val strokeWidth = 2.8.dp.toPx()
                val h = size.height
                val halfH = h / 2f
                val chevW = 9.dp.toPx()
                val centerY = halfH
                val baseShift = directionSign * ((c - 0.5f) * 6.dp.toPx())

                fun drawChevron(cx: Float, alpha: Float) {
                    val path = Path().apply {
                        if (state.isForward) {
                            moveTo(cx - chevW * 0.5f, centerY - halfH * 0.65f)
                            lineTo(cx + chevW * 0.5f, centerY)
                            lineTo(cx - chevW * 0.5f, centerY + halfH * 0.65f)
                        } else {
                            moveTo(cx + chevW * 0.5f, centerY - halfH * 0.65f)
                            lineTo(cx - chevW * 0.5f, centerY)
                            lineTo(cx + chevW * 0.5f, centerY + halfH * 0.65f)
                        }
                    }
                    drawPath(
                        path = path,
                        color = Color.White.copy(alpha = alpha.coerceIn(0f, 1f)),
                        style = Stroke(
                            width = strokeWidth,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                val firstAlpha = (0.45f + 0.55f * kotlin.math.sin(c * Math.PI).toFloat())
                val secondAlpha = (0.35f + 0.65f * kotlin.math.sin(((c - 0.18f).coerceIn(0f, 1f)) * Math.PI).toFloat())
                val leftX = size.width * 0.36f + baseShift
                val rightX = size.width * 0.64f + baseShift
                if (state.isForward) {
                    drawChevron(leftX, firstAlpha)
                    drawChevron(rightX, secondAlpha)
                } else {
                    drawChevron(rightX, firstAlpha)
                    drawChevron(leftX, secondAlpha)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (state.isForward) "+${state.seconds}s »" else "« -${state.seconds}s",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp
            )
        }
    }
}


