package com.istiak.auraplayer

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.istiak.auraplayer.ui.components.ToggleMotionStyle
import com.istiak.auraplayer.ui.theme.AppThemePalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_player_settings")

enum class ThemeMode(val label: String, val fullLabel: String = label) {
    SYSTEM("System", "System"),
    LIGHT("Light", "Light"),
    DARK("Dark", "Dark")
}

enum class DecoderPriority(val label: String, val badgeText: String) {
    HW("HW decoder", "HW"),
    HW_PLUS("HW+ decoder", "HW+"),
    SW("SW decoder", "SW");

    companion object {
        fun fromStored(value: String?): DecoderPriority {
            return when (value) {
                "HW" -> HW
                "HW_PLUS" -> HW_PLUS
                "SW", "SOFTWARE" -> SW
                else -> HW_PLUS
            }
        }
    }
}

enum class ResumePlaybackMode(val label: String) {
    ASK("Ask"),
    RESUME("Resume"),
    START_OVER("Start Over");

    companion object {
        fun fromStored(value: String?, legacyDefaultResume: Boolean? = null): ResumePlaybackMode {
            val parsed = value?.let { stored -> entries.firstOrNull { it.name == stored } }
            if (parsed != null) return parsed
            return when (legacyDefaultResume) {
                true -> RESUME
                false -> START_OVER
                null -> RESUME
            }
        }
    }
}

enum class BrightnessMemoryMode(
    val label: String,
    val rowSubtitle: String,
    val description: String
) {
    OFF(
        label = "Off",
        rowSubtitle = "Off (Use system brightness)",
        description = "Always start playback with system brightness"
    ),
    ALL_VIDEOS(
        label = "Across all videos",
        rowSubtitle = "Across all videos",
        description = "Restore the last brightness level used in the player"
    ),
    PER_VIDEO(
        label = "Per video",
        rowSubtitle = "Per video",
        description = "Save and restore brightness individually for each video"
    );

    companion object {
        fun fromStored(value: String?): BrightnessMemoryMode {
            return entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) ||
                    it.label.equals(value, ignoreCase = true)
            } ?: ALL_VIDEOS
        }
    }
}

enum class VideoOrientationMode(val label: String) {
    FREE("Free"),
    VIDEO("Video"),
    PORTRAIT("Portrait"),
    REVERSE_PORTRAIT("Reverse portrait"),
    SENSOR_PORTRAIT("Sensor portrait"),
    LANDSCAPE("Landscape"),
    REVERSE_LANDSCAPE("Reverse landscape"),
    SENSOR_LANDSCAPE("Sensor landscape");

    companion object {
        fun fromStored(value: String?): VideoOrientationMode {
            return entries.firstOrNull { it.name == value } ?: VIDEO
        }
    }
}

enum class SortField(val label: String) {
    TITLE("Title"),
    DATE("Date"),
    PLAYED_TIME("Played time"),
    STATUS("Status"),
    LENGTH("Length"),
    SIZE("Size"),
    RESOLUTION("Resolution"),
    PATH("Path"),
    FRAME_RATE("Frame rate"),
    TYPE("Type")
}

enum class LibraryViewMode(val label: String) {
    FOLDER("All folders"),
    TREE("Folders"),
    LIBRARY("Files")
}

enum class LibraryLayoutMode(val label: String) {
    LIST("List"),
    GRID("Grid")
}

enum class DisplayField(val label: String, val defaultEnabled: Boolean) {
    THUMBNAILS("Thumbnail", true),
    DURATION("Length", true),
    EXTENSION("File extension", false),
    PLAYED_TIME("Played time", false),
    RESOLUTION("Resolution", true),
    FRAMERATE("Frame rate", false),
    PATH("Path", false),
    SIZE("Size", true),
    DATE("Date", false),
    TOTAL_MEDIA("Total Media", true),
    FOLDER_SIZE("Folder Size", true),
    TOTAL_DURATION("Total Duration", true),
    CODEC_SUPPORT("Codec support", false),
    SUBTITLE("Subtitle", false),
    PROGRESS_BAR("Progress Bar", true);

    companion object {
        val defaultSet: Set<DisplayField> = entries.filter { it.defaultEnabled }.toSet()
    }
}

enum class MovieMetadataMode(val label: String, val subtitle: String) {
    SMART_AUTO(
        label = "Smart Auto-Detect",
        subtitle = "Priority folders + 45m+ movies with year or release tags"
    ),
    MOVIES_ONLY(
        label = "Movies Folder Only",
        subtitle = "Only enrich videos inside Movies, Films, or Cinema folders"
    ),
    OFF(
        label = "Off",
        subtitle = "Disable automatic online movie metadata lookup"
    );

    companion object {
        fun fromStored(value: String?): MovieMetadataMode {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SMART_AUTO
        }
    }
}

data class AppSettingsState(
    // Appearance & Library
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appThemePalette: AppThemePalette = AppThemePalette.AURORA,
    val showFullNames: Boolean = false,
    val showNewVideoLabel: Boolean = true,
    val newVideoLabelDaysThreshold: Int = 7,
    val showVideoThumbnails: Boolean = true,
    val showHiddenFolders: Boolean = false,
    val hiddenFolderScanLibrary: Boolean = true,
    val hiddenFolderScanTree: Boolean = true,
    val hiddenFolderScanFolders: Boolean = true,
    val recognizeNoMedia: Boolean = true,
    val scanDotFolders: Boolean = false,
    val markerFiles: Set<String> = setOf(".nomedia"),
    val minVideoDurationSec: Int = 0,
    val minFileSizeMb: Int = 0,
    val blacklistedFolders: Set<String> = emptySet(),
    val whitelistedFolders: Set<String> = emptySet(),
    val whitelistEnabled: Boolean = false,
    val displayLengthOverThumbnail: Boolean = true,
    val resumePlaybackMode: ResumePlaybackMode = ResumePlaybackMode.RESUME,

    // Playback & Decoder
    val videoOrientationMode: VideoOrientationMode = VideoOrientationMode.VIDEO,
    val autoRotateToVideoOrientation: Boolean = true,
    val decoderPriority: DecoderPriority = DecoderPriority.HW_PLUS,
    val backgroundAudioOrPipOnHome: Boolean = false,
    val autoPlayNextEpisode: Boolean = true,
    val autoSkipIntro: Boolean = true,
    val autoSkipOutro: Boolean = true,
    val brightnessMemoryMode: BrightnessMemoryMode = BrightnessMemoryMode.ALL_VIDEOS,
    val savedGlobalBrightness: Float = -1f,
    val savedPerVideoBrightnessMap: Map<String, Float> = emptyMap(),
    val doubleTapSeekSeconds: Int = 10,
    val defaultPlaybackSpeed: Float = 1.0f,

    // Gestures & Controls
    val hapticFeedbackEnabled: Boolean = true,
    val confirmBeforeLeavingPlayback: Boolean = false,
    val brightnessSwipeEnabled: Boolean = true,
    val volumeSwipeEnabled: Boolean = true,
    val horizontalSeekSwipeEnabled: Boolean = true,
    val pinchToZoomEnabled: Boolean = true,
    val pinchToZoomSubtitlesEnabled: Boolean = true,
    val twoFingerSwipeForSpeedEnabled: Boolean = true,
    val swipeSubtitlesToSeekEnabled: Boolean = true,
    val invertSwipeSubtitlesDirection: Boolean = false,
    val showSeekbarWhenControlsHidden: Boolean = false,
    val swipeUpCenterForPlaylistEnabled: Boolean = true,
    val horizontalSwipeSensitivity: Int = 50,
    val holdForSpeedMultiplier: Float = 2.0f,
    val doubleTapSeekAreaWidthPercent: Int = 35,
    val doubleTapLeftAction: String = "Seek",
    val doubleTapCenterAction: String = "Play/Pause",
    val doubleTapRightAction: String = "Seek",
    val useSingleTapForCenterGesture: Boolean = false,
    val holdAndDragSubtitlesEnabled: Boolean = true,
    val mediaControlPreviousAction: String = "Previous video",
    val mediaControlPlayPauseAction: String = "Toggle play/pause",
    val mediaControlNextAction: String = "Next video",

    // Privacy & Vault
    val biometricVaultLockEnabled: Boolean = true,
    val autoLockVaultOnMinimize: Boolean = true,
    val appDisguiseMode: AppDisguiseMode = AppDisguiseMode.DEFAULT,
    val hideSecureFolderSettings: Boolean = false,
    val vaultSecurityQuestion: String = "",
    val vaultSecurityAnswer: String = "",
    val encryptedVaultPinRecord: String = "",

    // Sort & View Options
    val sortField: SortField = SortField.TITLE,
    val sortAscending: Boolean = true,
    val viewMode: LibraryViewMode = LibraryViewMode.TREE,
    val layoutMode: LibraryLayoutMode = LibraryLayoutMode.LIST,
    val groupSeriesEnabled: Boolean = true,
    val enabledFields: Set<DisplayField> = DisplayField.defaultSet,

    // Playback & Duration Tracking
    val lastPlayedVideoUri: String? = null,
    val watchedVideoIds: Set<Long> = emptySet(),
    val markedSeenVideoIds: Set<Long> = emptySet(),
    val seenBaselineEpochSec: Long = 0L,
    val playbackPositionsMs: Map<Long, Long> = emptyMap(),
    val cachedDurationsMs: Map<Long, Long> = emptyMap(),
    val notifiedUpdateVersion: String = "",
    val dismissedUpdateVersion: String = "",
    val lastNotifiedUpdateTag: String = notifiedUpdateVersion,
    val lastDismissedOrInstalledTag: String = dismissedUpdateVersion,

    // Movie Metadata & Detail View
    val movieMetadataMode: MovieMetadataMode = MovieMetadataMode.SMART_AUTO,
    val movieMetadataExcludedFolders: Set<String> = emptySet(),
    val userMarkedMovieFolders: Set<String> = emptySet(),
    val manualMovieVideoIds: Set<Long> = emptySet(),
    val ignoredMetadataVideoIds: Set<Long> = emptySet(),
    val customTmdbApiKey: String = "",
    val toggleMotionStyle: ToggleMotionStyle = ToggleMotionStyle.SQUEEZE
) {
    val defaultResumePlayback: Boolean
        get() = resumePlaybackMode == ResumePlaybackMode.RESUME

    val autoPlayNextVideo: Boolean
        get() = autoPlayNextEpisode
}

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_THEME_PALETTE = stringPreferencesKey("app_theme_palette")
        val SHOW_FULL_NAMES = booleanPreferencesKey("show_full_names")
        val SHOW_NEW_VIDEO_LABEL = booleanPreferencesKey("show_new_video_label")
        val NEW_VIDEO_LABEL_DAYS_THRESHOLD = intPreferencesKey("new_video_label_days_threshold")
        val SHOW_VIDEO_THUMBNAILS = booleanPreferencesKey("show_video_thumbnails")
        val SHOW_HIDDEN_FOLDERS = booleanPreferencesKey("show_hidden_folders")
        val HIDDEN_SCAN_LIBRARY = booleanPreferencesKey("hidden_scan_library")
        val HIDDEN_SCAN_TREE = booleanPreferencesKey("hidden_scan_tree")
        val HIDDEN_SCAN_FOLDERS = booleanPreferencesKey("hidden_scan_folders")
        val RECOGNIZE_NOMEDIA = booleanPreferencesKey("recognize_nomedia")
        val SCAN_DOT_FOLDERS = booleanPreferencesKey("scan_dot_folders")
        val MARKER_FILES = stringSetPreferencesKey("marker_files")
        val MIN_VIDEO_DURATION_SEC = intPreferencesKey("min_video_duration_sec")
        val MIN_FILE_SIZE_MB = intPreferencesKey("min_file_size_mb")
        val BLACKLISTED_FOLDERS = stringSetPreferencesKey("blacklisted_folders")
        val WHITELISTED_FOLDERS = stringSetPreferencesKey("whitelisted_folders")
        val WHITELIST_ENABLED = booleanPreferencesKey("whitelist_enabled")
        val DISPLAY_LENGTH_OVER_THUMB = booleanPreferencesKey("display_length_over_thumb")
        val DEFAULT_RESUME_PLAYBACK = booleanPreferencesKey("default_resume_playback")
        val RESUME_PLAYBACK_MODE = stringPreferencesKey("resume_playback_mode")

        val VIDEO_ORIENTATION_MODE = stringPreferencesKey("video_orientation_mode")
        val AUTO_ROTATE_TO_VIDEO = booleanPreferencesKey("auto_rotate_to_video")
        val DECODER_PRIORITY = stringPreferencesKey("decoder_priority")
        val BG_AUDIO_OR_PIP = booleanPreferencesKey("bg_audio_or_pip")
        val AUTO_PLAY_NEXT_EPISODE = booleanPreferencesKey("auto_play_next_episode")
        val AUTO_SKIP_INTRO = booleanPreferencesKey("auto_skip_intro")
        val AUTO_SKIP_OUTRO = booleanPreferencesKey("auto_skip_outro")
        val BRIGHTNESS_MEMORY_MODE = stringPreferencesKey("brightness_memory_mode")
        val SAVED_GLOBAL_BRIGHTNESS = floatPreferencesKey("saved_global_brightness")
        val SAVED_PER_VIDEO_BRIGHTNESS_MAP = stringSetPreferencesKey("saved_per_video_brightness_map")
        val DOUBLE_TAP_SEEK_SEC = intPreferencesKey("double_tap_seek_sec")
        val DEFAULT_PLAYBACK_SPEED = floatPreferencesKey("default_playback_speed")

        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val CONFIRM_BEFORE_LEAVING = booleanPreferencesKey("confirm_before_leaving")
        val BRIGHTNESS_SWIPE = booleanPreferencesKey("brightness_swipe")
        val VOLUME_SWIPE = booleanPreferencesKey("volume_swipe")
        val HORIZONTAL_SEEK_SWIPE = booleanPreferencesKey("horizontal_seek_swipe")
        val PINCH_TO_ZOOM = booleanPreferencesKey("pinch_to_zoom")
        val PINCH_TO_ZOOM_SUBTITLES = booleanPreferencesKey("pinch_to_zoom_subtitles")
        val TWO_FINGER_SWIPE_SPEED = booleanPreferencesKey("two_finger_swipe_speed")
        val SWIPE_SUBTITLES_TO_SEEK = booleanPreferencesKey("swipe_subtitles_to_seek")
        val INVERT_SWIPE_SUBTITLES = booleanPreferencesKey("invert_swipe_subtitles")
        val SHOW_SEEKBAR_HIDDEN = booleanPreferencesKey("show_seekbar_hidden")
        val SWIPE_UP_CENTER_PLAYLIST = booleanPreferencesKey("swipe_up_center_playlist")
        val HORIZONTAL_SWIPE_SENSITIVITY = intPreferencesKey("horizontal_swipe_sensitivity")
        val HOLD_FOR_SPEED_MULTIPLIER = floatPreferencesKey("hold_for_speed_multiplier")
        val DOUBLE_TAP_AREA_WIDTH = intPreferencesKey("double_tap_area_width")
        val DOUBLE_TAP_LEFT_ACTION = stringPreferencesKey("double_tap_left_action")
        val DOUBLE_TAP_CENTER_ACTION = stringPreferencesKey("double_tap_center_action")
        val DOUBLE_TAP_RIGHT_ACTION = stringPreferencesKey("double_tap_right_action")
        val SINGLE_TAP_CENTER_GESTURE = booleanPreferencesKey("single_tap_center_gesture")
        val HOLD_DRAG_SUBTITLES = booleanPreferencesKey("hold_drag_subtitles")
        val MEDIA_CTRL_PREVIOUS = stringPreferencesKey("media_ctrl_previous")
        val MEDIA_CTRL_PLAY_PAUSE = stringPreferencesKey("media_ctrl_play_pause")
        val MEDIA_CTRL_NEXT = stringPreferencesKey("media_ctrl_next")

        val BIOMETRIC_VAULT_LOCK = booleanPreferencesKey("biometric_vault_lock")
        val AUTO_LOCK_VAULT_MINIMIZE = booleanPreferencesKey("auto_lock_vault_minimize")
        val APP_DISGUISE_MODE = stringPreferencesKey("app_disguise_mode")
        val HIDE_SECURE_FOLDER_SETTINGS = booleanPreferencesKey("hide_secure_folder_settings")
        val VAULT_SECURITY_QUESTION = stringPreferencesKey("vault_security_question")
        val VAULT_SECURITY_ANSWER = stringPreferencesKey("vault_security_answer")
        val VAULT_PIN_HASH_RECORD = stringPreferencesKey("vault_pin_hash_record")
        val LEGACY_VAULT_PIN = stringPreferencesKey("vault_pin")
        val LEGACY_VAULT_FALLBACK_PIN = stringPreferencesKey("vault_fallback_pin")
        val LEGACY_VAULT_PIN_PLAINTEXT = stringPreferencesKey("vault_pin_plaintext")

        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_ASCENDING = booleanPreferencesKey("sort_ascending")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val GROUP_SERIES_ENABLED = booleanPreferencesKey("group_series_enabled")
        val ENABLED_FIELDS = stringSetPreferencesKey("enabled_fields")

        val LAST_PLAYED_URI = stringPreferencesKey("last_played_uri")
        val WATCHED_VIDEO_IDS = stringSetPreferencesKey("watched_video_ids")
        val MARKED_SEEN_VIDEO_IDS = stringSetPreferencesKey("marked_seen_video_ids")
        val SEEN_BASELINE_EPOCH_SEC = longPreferencesKey("seen_baseline_epoch_sec")
        val PLAYBACK_POSITIONS = stringSetPreferencesKey("playback_positions")
        val CACHED_DURATIONS = stringSetPreferencesKey("cached_durations")
        val NOTIFIED_UPDATE_VERSION = stringPreferencesKey("notified_update_version")
        val DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
        val LAST_NOTIFIED_UPDATE_TAG = stringPreferencesKey("last_notified_update_tag")
        val LAST_DISMISSED_OR_INSTALLED_TAG = stringPreferencesKey("last_dismissed_or_installed_tag")

        val MOVIE_METADATA_MODE = stringPreferencesKey("movie_metadata_mode")
        val MOVIE_METADATA_EXCLUDED_FOLDERS = stringSetPreferencesKey("movie_metadata_excluded_folders")
        val USER_MARKED_MOVIE_FOLDERS = stringSetPreferencesKey("user_marked_movie_folders")
        val MANUAL_MOVIE_VIDEO_IDS = stringSetPreferencesKey("manual_movie_video_ids")
        val IGNORED_METADATA_VIDEO_IDS = stringSetPreferencesKey("ignored_metadata_video_ids")
        val CUSTOM_TMDB_API_KEY = stringPreferencesKey("custom_tmdb_api_key")
        val TOGGLE_MOTION_STYLE = stringPreferencesKey("toggle_motion_style")
    }

    val settingsFlow: Flow<AppSettingsState> = context.appDataStore.data.map { prefs ->
        val themeMode = prefs[Keys.THEME_MODE]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.SYSTEM
        val appThemePalette = AppThemePalette.fromStored(prefs[Keys.APP_THEME_PALETTE])

        val decoderPriority = DecoderPriority.fromStored(prefs[Keys.DECODER_PRIORITY])
        val appDisguiseMode = AppDisguiseMode.fromStored(prefs[Keys.APP_DISGUISE_MODE])
        val legacyAutoRotate = prefs[Keys.AUTO_ROTATE_TO_VIDEO] ?: true
        val videoOrientationMode = prefs[Keys.VIDEO_ORIENTATION_MODE]?.let {
            VideoOrientationMode.fromStored(it)
        } ?: if (legacyAutoRotate) VideoOrientationMode.VIDEO else VideoOrientationMode.PORTRAIT

        val sortField = prefs[Keys.SORT_FIELD]?.let {
            runCatching { SortField.valueOf(it) }.getOrNull()
        } ?: SortField.TITLE

        val viewMode = prefs[Keys.VIEW_MODE]?.let {
            runCatching { LibraryViewMode.valueOf(it) }.getOrNull()
        } ?: LibraryViewMode.TREE

        val layoutMode = prefs[Keys.LAYOUT_MODE]?.let {
            runCatching { LibraryLayoutMode.valueOf(it) }.getOrNull()
        } ?: LibraryLayoutMode.LIST

        val enabledFields = prefs[Keys.ENABLED_FIELDS]?.mapNotNull { name ->
            runCatching { DisplayField.valueOf(name) }.getOrNull()
        }?.toSet() ?: DisplayField.defaultSet

        val watchedIds = prefs[Keys.WATCHED_VIDEO_IDS]?.mapNotNull { it.toLongOrNull() }?.toSet()
            ?: emptySet()
        val markedSeenIds = prefs[Keys.MARKED_SEEN_VIDEO_IDS]?.mapNotNull { it.toLongOrNull() }?.toSet()
            ?: emptySet()

        val positionsMap = parseLongPairMap(prefs[Keys.PLAYBACK_POSITIONS])
        val cachedDurationsMap = parseLongPairMap(prefs[Keys.CACHED_DURATIONS])
        val perVideoBrightnessMap = parseUriFloatMap(prefs[Keys.SAVED_PER_VIDEO_BRIGHTNESS_MAP])
        val brightnessMemoryMode = BrightnessMemoryMode.fromStored(prefs[Keys.BRIGHTNESS_MEMORY_MODE])
        val rawGlobalBrightness = prefs[Keys.SAVED_GLOBAL_BRIGHTNESS] ?: -1f
        val savedGlobalBrightness = if (rawGlobalBrightness in 0.01f..1.0f) rawGlobalBrightness else -1f

        val storedMarkers = prefs[Keys.MARKER_FILES]
        val markerFiles = if (storedMarkers == null) setOf(".nomedia") else storedMarkers

        AppSettingsState(
            themeMode = themeMode,
            appThemePalette = appThemePalette,
            showFullNames = prefs[Keys.SHOW_FULL_NAMES] ?: false,
            showNewVideoLabel = prefs[Keys.SHOW_NEW_VIDEO_LABEL] ?: true,
            newVideoLabelDaysThreshold = (prefs[Keys.NEW_VIDEO_LABEL_DAYS_THRESHOLD] ?: 7).coerceIn(1, 30),
            showVideoThumbnails = prefs[Keys.SHOW_VIDEO_THUMBNAILS] ?: true,
            showHiddenFolders = prefs[Keys.SHOW_HIDDEN_FOLDERS] ?: false,
            hiddenFolderScanLibrary = prefs[Keys.HIDDEN_SCAN_LIBRARY] ?: true,
            hiddenFolderScanTree = prefs[Keys.HIDDEN_SCAN_TREE] ?: true,
            hiddenFolderScanFolders = prefs[Keys.HIDDEN_SCAN_FOLDERS] ?: true,
            recognizeNoMedia = prefs[Keys.RECOGNIZE_NOMEDIA] ?: true,
            scanDotFolders = prefs[Keys.SCAN_DOT_FOLDERS] ?: false,
            markerFiles = markerFiles,
            minVideoDurationSec = prefs[Keys.MIN_VIDEO_DURATION_SEC] ?: 0,
            minFileSizeMb = prefs[Keys.MIN_FILE_SIZE_MB] ?: 0,
            blacklistedFolders = prefs[Keys.BLACKLISTED_FOLDERS] ?: emptySet(),
            whitelistedFolders = prefs[Keys.WHITELISTED_FOLDERS] ?: emptySet(),
            whitelistEnabled = prefs[Keys.WHITELIST_ENABLED] ?: false,
            displayLengthOverThumbnail = prefs[Keys.DISPLAY_LENGTH_OVER_THUMB] ?: true,
            resumePlaybackMode = ResumePlaybackMode.fromStored(
                value = prefs[Keys.RESUME_PLAYBACK_MODE],
                legacyDefaultResume = prefs[Keys.DEFAULT_RESUME_PLAYBACK]
            ),
            videoOrientationMode = videoOrientationMode,
            autoRotateToVideoOrientation = videoOrientationMode == VideoOrientationMode.VIDEO ||
                videoOrientationMode == VideoOrientationMode.FREE,
            decoderPriority = decoderPriority,
            backgroundAudioOrPipOnHome = prefs[Keys.BG_AUDIO_OR_PIP] ?: false,
            autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT_EPISODE] ?: true,
            autoSkipIntro = prefs[Keys.AUTO_SKIP_INTRO] ?: true,
            autoSkipOutro = prefs[Keys.AUTO_SKIP_OUTRO] ?: true,
            brightnessMemoryMode = brightnessMemoryMode,
            savedGlobalBrightness = savedGlobalBrightness,
            savedPerVideoBrightnessMap = perVideoBrightnessMap,
            doubleTapSeekSeconds = prefs[Keys.DOUBLE_TAP_SEEK_SEC] ?: 10,
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_PLAYBACK_SPEED] ?: 1.0f,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            confirmBeforeLeavingPlayback = prefs[Keys.CONFIRM_BEFORE_LEAVING] ?: false,
            brightnessSwipeEnabled = prefs[Keys.BRIGHTNESS_SWIPE] ?: true,
            volumeSwipeEnabled = prefs[Keys.VOLUME_SWIPE] ?: true,
            horizontalSeekSwipeEnabled = prefs[Keys.HORIZONTAL_SEEK_SWIPE] ?: true,
            pinchToZoomEnabled = prefs[Keys.PINCH_TO_ZOOM] ?: true,
            pinchToZoomSubtitlesEnabled = prefs[Keys.PINCH_TO_ZOOM_SUBTITLES] ?: true,
            twoFingerSwipeForSpeedEnabled = prefs[Keys.TWO_FINGER_SWIPE_SPEED] ?: true,
            swipeSubtitlesToSeekEnabled = prefs[Keys.SWIPE_SUBTITLES_TO_SEEK] ?: true,
            invertSwipeSubtitlesDirection = prefs[Keys.INVERT_SWIPE_SUBTITLES] ?: false,
            showSeekbarWhenControlsHidden = prefs[Keys.SHOW_SEEKBAR_HIDDEN] ?: false,
            swipeUpCenterForPlaylistEnabled = prefs[Keys.SWIPE_UP_CENTER_PLAYLIST] ?: true,
            horizontalSwipeSensitivity = (prefs[Keys.HORIZONTAL_SWIPE_SENSITIVITY] ?: 50).coerceIn(10, 100),
            holdForSpeedMultiplier = (prefs[Keys.HOLD_FOR_SPEED_MULTIPLIER] ?: 2.0f).coerceIn(1.5f, 3.0f),
            doubleTapSeekAreaWidthPercent = (prefs[Keys.DOUBLE_TAP_AREA_WIDTH] ?: 35).coerceIn(15, 45),
            doubleTapLeftAction = prefs[Keys.DOUBLE_TAP_LEFT_ACTION] ?: "Seek",
            doubleTapCenterAction = prefs[Keys.DOUBLE_TAP_CENTER_ACTION] ?: "Play/Pause",
            doubleTapRightAction = prefs[Keys.DOUBLE_TAP_RIGHT_ACTION] ?: "Seek",
            useSingleTapForCenterGesture = prefs[Keys.SINGLE_TAP_CENTER_GESTURE] ?: false,
            holdAndDragSubtitlesEnabled = prefs[Keys.HOLD_DRAG_SUBTITLES] ?: true,
            mediaControlPreviousAction = prefs[Keys.MEDIA_CTRL_PREVIOUS] ?: "Previous video",
            mediaControlPlayPauseAction = prefs[Keys.MEDIA_CTRL_PLAY_PAUSE] ?: "Toggle play/pause",
            mediaControlNextAction = prefs[Keys.MEDIA_CTRL_NEXT] ?: "Next video",
            biometricVaultLockEnabled = prefs[Keys.BIOMETRIC_VAULT_LOCK] ?: true,
            autoLockVaultOnMinimize = prefs[Keys.AUTO_LOCK_VAULT_MINIMIZE] ?: true,
            appDisguiseMode = appDisguiseMode,
            hideSecureFolderSettings = prefs[Keys.HIDE_SECURE_FOLDER_SETTINGS] ?: false,
            vaultSecurityQuestion = prefs[Keys.VAULT_SECURITY_QUESTION] ?: "",
            vaultSecurityAnswer = BiometricAuth.decryptSecretValue(prefs[Keys.VAULT_SECURITY_ANSWER] ?: ""),
            encryptedVaultPinRecord = prefs[Keys.VAULT_PIN_HASH_RECORD] ?: "",
            sortField = sortField,
            sortAscending = prefs[Keys.SORT_ASCENDING] ?: true,
            viewMode = viewMode,
            layoutMode = layoutMode,
            groupSeriesEnabled = prefs[Keys.GROUP_SERIES_ENABLED] ?: true,
            enabledFields = enabledFields,
            lastPlayedVideoUri = prefs[Keys.LAST_PLAYED_URI],
            watchedVideoIds = watchedIds,
            markedSeenVideoIds = markedSeenIds,
            seenBaselineEpochSec = prefs[Keys.SEEN_BASELINE_EPOCH_SEC] ?: 0L,
            playbackPositionsMs = positionsMap,
            cachedDurationsMs = cachedDurationsMap,
            notifiedUpdateVersion = prefs[Keys.NOTIFIED_UPDATE_VERSION]
                ?: prefs[Keys.LAST_NOTIFIED_UPDATE_TAG]
                ?: "",
            dismissedUpdateVersion = prefs[Keys.DISMISSED_UPDATE_VERSION]
                ?: prefs[Keys.LAST_DISMISSED_OR_INSTALLED_TAG]
                ?: "",
            lastNotifiedUpdateTag = prefs[Keys.NOTIFIED_UPDATE_VERSION]
                ?: prefs[Keys.LAST_NOTIFIED_UPDATE_TAG]
                ?: "",
            lastDismissedOrInstalledTag = prefs[Keys.DISMISSED_UPDATE_VERSION]
                ?: prefs[Keys.LAST_DISMISSED_OR_INSTALLED_TAG]
                ?: "",
            movieMetadataMode = MovieMetadataMode.fromStored(prefs[Keys.MOVIE_METADATA_MODE]),
            movieMetadataExcludedFolders = prefs[Keys.MOVIE_METADATA_EXCLUDED_FOLDERS] ?: emptySet(),
            userMarkedMovieFolders = prefs[Keys.USER_MARKED_MOVIE_FOLDERS] ?: emptySet(),
            manualMovieVideoIds = prefs[Keys.MANUAL_MOVIE_VIDEO_IDS]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet(),
            ignoredMetadataVideoIds = prefs[Keys.IGNORED_METADATA_VIDEO_IDS]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet(),
            customTmdbApiKey = BiometricAuth.decryptSecretValue(prefs[Keys.CUSTOM_TMDB_API_KEY] ?: ""),
            toggleMotionStyle = ToggleMotionStyle.fromStored(prefs[Keys.TOGGLE_MOTION_STYLE])
        )
    }

    private fun parseLongPairMap(entries: Set<String>?): Map<Long, Long> {
        val map = mutableMapOf<Long, Long>()
        entries?.forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val id = parts[0].toLongOrNull()
                val value = parts[1].toLongOrNull()
                if (id != null && value != null) {
                    map[id] = value
                }
            }
        }
        return map
    }

    private fun parseUriFloatMap(entries: Set<String>?): Map<String, Float> {
        val map = mutableMapOf<String, Float>()
        entries?.forEach { entry ->
            val sepIdx = entry.lastIndexOf('=')
            if (sepIdx > 0 && sepIdx < entry.lastIndex) {
                val decodedKey = Uri.decode(entry.substring(0, sepIdx))
                val value = entry.substring(sepIdx + 1).toFloatOrNull()
                if (decodedKey.isNotEmpty() && value != null && value in 0.01f..1.0f) {
                    map[decodedKey] = value
                }
            }
        }
        return map
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAppThemePalette(palette: AppThemePalette) {
        context.appDataStore.edit { it[Keys.APP_THEME_PALETTE] = palette.name }
    }

    suspend fun setShowFullNames(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.SHOW_FULL_NAMES] = enabled }
    }

    suspend fun setShowNewVideoLabel(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.SHOW_NEW_VIDEO_LABEL] = enabled }
    }

    suspend fun setNewVideoLabelDaysThreshold(days: Int) {
        context.appDataStore.edit { it[Keys.NEW_VIDEO_LABEL_DAYS_THRESHOLD] = days.coerceIn(1, 30) }
    }

    suspend fun setShowVideoThumbnails(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.SHOW_VIDEO_THUMBNAILS] = enabled }
    }

    suspend fun setShowHiddenFolders(show: Boolean) {
        context.appDataStore.edit { it[Keys.SHOW_HIDDEN_FOLDERS] = show }
    }

    suspend fun setHiddenFolderScanTarget(library: Boolean, tree: Boolean, folders: Boolean) {
        context.appDataStore.edit {
            it[Keys.HIDDEN_SCAN_LIBRARY] = library
            it[Keys.HIDDEN_SCAN_TREE] = tree
            it[Keys.HIDDEN_SCAN_FOLDERS] = folders
        }
    }

    suspend fun setRecognizeNoMedia(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.RECOGNIZE_NOMEDIA] = enabled }
    }

    suspend fun setScanDotFolders(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.SCAN_DOT_FOLDERS] = enabled }
    }

    suspend fun setMarkerFiles(markers: Set<String>) {
        context.appDataStore.edit { it[Keys.MARKER_FILES] = markers }
    }

    suspend fun setMinVideoDurationSec(seconds: Int) {
        context.appDataStore.edit { it[Keys.MIN_VIDEO_DURATION_SEC] = seconds }
    }

    suspend fun setMinFileSizeMb(mb: Int) {
        context.appDataStore.edit { it[Keys.MIN_FILE_SIZE_MB] = mb }
    }

    suspend fun setBlacklistedFolders(folders: Set<String>) {
        context.appDataStore.edit { it[Keys.BLACKLISTED_FOLDERS] = folders }
    }

    suspend fun setWhitelistedFolders(folders: Set<String>, enabled: Boolean) {
        context.appDataStore.edit {
            it[Keys.WHITELISTED_FOLDERS] = folders
            it[Keys.WHITELIST_ENABLED] = enabled
        }
    }

    suspend fun setResumePlaybackMode(mode: ResumePlaybackMode) {
        context.appDataStore.edit {
            it[Keys.RESUME_PLAYBACK_MODE] = mode.name
            it[Keys.DEFAULT_RESUME_PLAYBACK] = (mode == ResumePlaybackMode.RESUME)
        }
    }

    suspend fun setVideoOrientationMode(mode: VideoOrientationMode) {
        context.appDataStore.edit {
            it[Keys.VIDEO_ORIENTATION_MODE] = mode.name
            it[Keys.AUTO_ROTATE_TO_VIDEO] = (mode == VideoOrientationMode.VIDEO || mode == VideoOrientationMode.FREE)
        }
    }

    suspend fun setAutoRotateToVideoOrientation(enabled: Boolean) {
        context.appDataStore.edit {
            it[Keys.AUTO_ROTATE_TO_VIDEO] = enabled
            it[Keys.VIDEO_ORIENTATION_MODE] = if (enabled) {
                VideoOrientationMode.VIDEO.name
            } else {
                VideoOrientationMode.PORTRAIT.name
            }
        }
    }

    suspend fun setDecoderPriority(priority: DecoderPriority) {
        context.appDataStore.edit { it[Keys.DECODER_PRIORITY] = priority.name }
    }

    suspend fun setBackgroundAudioOrPipOnHome(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.BG_AUDIO_OR_PIP] = enabled }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.AUTO_PLAY_NEXT_EPISODE] = enabled }
    }

    suspend fun setAutoSkipIntro(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.AUTO_SKIP_INTRO] = enabled }
    }

    suspend fun setAutoSkipOutro(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.AUTO_SKIP_OUTRO] = enabled }
    }

    suspend fun setBrightnessMemoryMode(mode: BrightnessMemoryMode) {
        context.appDataStore.edit { it[Keys.BRIGHTNESS_MEMORY_MODE] = mode.name }
    }

    suspend fun savePlayerBrightness(videoKey: String, brightness: Float) {
        val clamped = brightness.coerceIn(0.01f, 1.0f)
        context.appDataStore.edit { prefs ->
            val mode = BrightnessMemoryMode.fromStored(prefs[Keys.BRIGHTNESS_MEMORY_MODE])
            when (mode) {
                BrightnessMemoryMode.OFF -> Unit
                BrightnessMemoryMode.ALL_VIDEOS -> {
                    prefs[Keys.SAVED_GLOBAL_BRIGHTNESS] = clamped
                }
                BrightnessMemoryMode.PER_VIDEO -> {
                    if (videoKey.isNotBlank()) {
                        val currentMap = parseUriFloatMap(prefs[Keys.SAVED_PER_VIDEO_BRIGHTNESS_MAP]).toMutableMap()
                        currentMap[videoKey] = clamped
                        prefs[Keys.SAVED_PER_VIDEO_BRIGHTNESS_MAP] = currentMap.entries
                            .map { (k, v) -> "${Uri.encode(k)}=$v" }
                            .toSet()
                    }
                }
            }
        }
    }

    suspend fun setDoubleTapSeekSeconds(seconds: Int) {
        context.appDataStore.edit { it[Keys.DOUBLE_TAP_SEEK_SEC] = seconds }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.appDataStore.edit { it[Keys.DEFAULT_PLAYBACK_SPEED] = speed }
    }

    suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setConfirmBeforeLeavingPlayback(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.CONFIRM_BEFORE_LEAVING] = enabled }
    }

    suspend fun setBrightnessSwipeEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.BRIGHTNESS_SWIPE] = enabled }
    }

    suspend fun setVolumeSwipeEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.VOLUME_SWIPE] = enabled }
    }

    suspend fun setHorizontalSeekSwipeEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.HORIZONTAL_SEEK_SWIPE] = enabled }
    }

    suspend fun setPinchToZoomEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.PINCH_TO_ZOOM] = enabled }
    }

    suspend fun setPinchToZoomSubtitlesEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.PINCH_TO_ZOOM_SUBTITLES] = enabled }
    }

    suspend fun setTwoFingerSwipeForSpeedEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.TWO_FINGER_SWIPE_SPEED] = enabled }
    }

    suspend fun setSwipeSubtitlesToSeekEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.SWIPE_SUBTITLES_TO_SEEK] = enabled }
    }

    suspend fun setInvertSwipeSubtitlesDirection(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.INVERT_SWIPE_SUBTITLES] = enabled }
    }

    suspend fun setShowSeekbarWhenControlsHidden(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.SHOW_SEEKBAR_HIDDEN] = enabled }
    }

    suspend fun setSwipeUpCenterForPlaylistEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.SWIPE_UP_CENTER_PLAYLIST] = enabled }
    }

    suspend fun setHorizontalSwipeSensitivity(sensitivity: Int) {
        context.appDataStore.edit { it[Keys.HORIZONTAL_SWIPE_SENSITIVITY] = sensitivity.coerceIn(10, 100) }
    }

    suspend fun setHoldForSpeedMultiplier(multiplier: Float) {
        context.appDataStore.edit { it[Keys.HOLD_FOR_SPEED_MULTIPLIER] = multiplier.coerceIn(1.5f, 3.0f) }
    }

    suspend fun setDoubleTapSeekAreaWidthPercent(percent: Int) {
        context.appDataStore.edit { it[Keys.DOUBLE_TAP_AREA_WIDTH] = percent.coerceIn(15, 45) }
    }

    suspend fun setDoubleTapLeftAction(action: String) {
        context.appDataStore.edit { it[Keys.DOUBLE_TAP_LEFT_ACTION] = action }
    }

    suspend fun setDoubleTapCenterAction(action: String) {
        context.appDataStore.edit { it[Keys.DOUBLE_TAP_CENTER_ACTION] = action }
    }

    suspend fun setDoubleTapRightAction(action: String) {
        context.appDataStore.edit { it[Keys.DOUBLE_TAP_RIGHT_ACTION] = action }
    }

    suspend fun setUseSingleTapForCenterGesture(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.SINGLE_TAP_CENTER_GESTURE] = enabled }
    }

    suspend fun setHoldAndDragSubtitlesEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.HOLD_DRAG_SUBTITLES] = enabled }
    }

    suspend fun setMediaControlPreviousAction(action: String) {
        context.appDataStore.edit { it[Keys.MEDIA_CTRL_PREVIOUS] = action }
    }

    suspend fun setMediaControlPlayPauseAction(action: String) {
        context.appDataStore.edit { it[Keys.MEDIA_CTRL_PLAY_PAUSE] = action }
    }

    suspend fun setMediaControlNextAction(action: String) {
        context.appDataStore.edit { it[Keys.MEDIA_CTRL_NEXT] = action }
    }

    suspend fun setBiometricVaultLockEnabled(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.BIOMETRIC_VAULT_LOCK] = enabled }
    }

    suspend fun setAutoLockVaultOnMinimize(enabled: Boolean) {
        context.appDataStore.edit { it[Keys.AUTO_LOCK_VAULT_MINIMIZE] = enabled }
    }

    suspend fun setAppDisguiseMode(mode: AppDisguiseMode) {
        context.appDataStore.edit { it[Keys.APP_DISGUISE_MODE] = mode.name }
    }

    suspend fun setHideSecureFolderSettings(hidden: Boolean) {
        context.appDataStore.edit { it[Keys.HIDE_SECURE_FOLDER_SETTINGS] = hidden }
    }

    suspend fun setVaultSecurityQuestion(question: String, answer: String) {
        val trimmedAnswer = answer.trim()
        val encryptedAnswer = if (trimmedAnswer.isEmpty()) "" else BiometricAuth.encryptSecretValue(trimmedAnswer)
        context.appDataStore.edit {
            it[Keys.VAULT_SECURITY_QUESTION] = question.trim()
            it[Keys.VAULT_SECURITY_ANSWER] = encryptedAnswer
        }
    }

    suspend fun saveEncryptedVaultPinRecord(encryptedRecord: String) {
        context.appDataStore.edit {
            if (encryptedRecord.isBlank()) {
                it.remove(Keys.VAULT_PIN_HASH_RECORD)
            } else {
                it[Keys.VAULT_PIN_HASH_RECORD] = encryptedRecord
            }
            it.remove(Keys.LEGACY_VAULT_PIN)
            it.remove(Keys.LEGACY_VAULT_FALLBACK_PIN)
            it.remove(Keys.LEGACY_VAULT_PIN_PLAINTEXT)
        }
    }

    /**
     * Migrates any legacy plaintext PIN stored in DataStore into PBKDF2-HMAC-SHA256 +
     * Android Keystore `EncryptedSharedPreferences`, immediately deletes all legacy plaintext keys,
     * and upgrades any legacy plaintext recovery answer to AES-256-GCM when Keystore is available.
     */
    suspend fun migrateAndPurgeLegacyVaultSecrets(): String? {
        var migratedRecord: String? = null
        context.appDataStore.edit { prefs ->
            val legacyPlaintext = prefs[Keys.LEGACY_VAULT_PIN]
                ?: prefs[Keys.LEGACY_VAULT_FALLBACK_PIN]
                ?: prefs[Keys.LEGACY_VAULT_PIN_PLAINTEXT]
            if (!legacyPlaintext.isNullOrBlank()) {
                val created = BiometricAuth.migrateLegacyPlaintextPin(context, legacyPlaintext)
                if (!created.isNullOrBlank()) {
                    prefs[Keys.VAULT_PIN_HASH_RECORD] = created
                    migratedRecord = created
                }
            }
            prefs.remove(Keys.LEGACY_VAULT_PIN)
            prefs.remove(Keys.LEGACY_VAULT_FALLBACK_PIN)
            prefs.remove(Keys.LEGACY_VAULT_PIN_PLAINTEXT)

            val rawAnswer = prefs[Keys.VAULT_SECURITY_ANSWER]
            if (!rawAnswer.isNullOrBlank() && !BiometricAuth.isEncryptedPayload(rawAnswer)) {
                val encryptedAnswer = BiometricAuth.encryptSecretValue(rawAnswer)
                if (encryptedAnswer != rawAnswer) {
                    prefs[Keys.VAULT_SECURITY_ANSWER] = encryptedAnswer
                }
            }
        }
        return migratedRecord
    }

    suspend fun clearVaultSecurityRecords() {
        context.appDataStore.edit {
            it.remove(Keys.VAULT_PIN_HASH_RECORD)
            it.remove(Keys.VAULT_SECURITY_QUESTION)
            it.remove(Keys.VAULT_SECURITY_ANSWER)
            it.remove(Keys.LEGACY_VAULT_PIN)
            it.remove(Keys.LEGACY_VAULT_FALLBACK_PIN)
            it.remove(Keys.LEGACY_VAULT_PIN_PLAINTEXT)
        }
    }

    suspend fun setSortField(field: SortField) {
        context.appDataStore.edit { it[Keys.SORT_FIELD] = field.name }
    }

    suspend fun setSortAscending(ascending: Boolean) {
        context.appDataStore.edit { it[Keys.SORT_ASCENDING] = ascending }
    }

    suspend fun setViewMode(mode: LibraryViewMode) {
        context.appDataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setLayoutMode(mode: LibraryLayoutMode) {
        context.appDataStore.edit { it[Keys.LAYOUT_MODE] = mode.name }
    }

    suspend fun toggleDisplayField(field: DisplayField) {
        context.appDataStore.edit { prefs ->
            val current = prefs[Keys.ENABLED_FIELDS]?.mapNotNull {
                runCatching { DisplayField.valueOf(it) }.getOrNull()
            }?.toMutableSet() ?: DisplayField.defaultSet.toMutableSet()

            if (current.contains(field)) {
                current.remove(field)
            } else {
                current.add(field)
            }
            prefs[Keys.ENABLED_FIELDS] = current.map { it.name }.toSet()
        }
    }

    suspend fun applySortViewOptions(
        sortField: SortField,
        sortAscending: Boolean,
        viewMode: LibraryViewMode,
        layoutMode: LibraryLayoutMode,
        enabledFields: Set<DisplayField>,
        displayLengthOverThumbnail: Boolean,
        showHiddenFolders: Boolean,
        recognizeNoMedia: Boolean
    ) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.SORT_FIELD] = sortField.name
            prefs[Keys.SORT_ASCENDING] = sortAscending
            prefs[Keys.VIEW_MODE] = viewMode.name
            prefs[Keys.LAYOUT_MODE] = layoutMode.name
            prefs[Keys.ENABLED_FIELDS] = enabledFields.map { it.name }.toSet()
            prefs[Keys.DISPLAY_LENGTH_OVER_THUMB] = displayLengthOverThumbnail
            prefs[Keys.SHOW_HIDDEN_FOLDERS] = showHiddenFolders
            prefs[Keys.RECOGNIZE_NOMEDIA] = recognizeNoMedia
        }
    }

    suspend fun putCachedDurations(newDurations: Map<Long, Long>) {
        if (newDurations.isEmpty()) return
        context.appDataStore.edit { prefs ->
            val current = parseLongPairMap(prefs[Keys.CACHED_DURATIONS]).toMutableMap()
            current.putAll(newDurations)
            prefs[Keys.CACHED_DURATIONS] = current.entries.map { "${it.key}:${it.value}" }.toSet()
        }
    }

    suspend fun clearCachedDurations() {
        context.appDataStore.edit { prefs ->
            prefs.remove(Keys.CACHED_DURATIONS)
        }
    }

    suspend fun recordVideoPlayback(
        videoId: Long,
        videoUri: String,
        positionMs: Long,
        isWatched: Boolean = false
    ) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.LAST_PLAYED_URI] = videoUri

            val watched = prefs[Keys.WATCHED_VIDEO_IDS]?.toMutableSet() ?: mutableSetOf()
            watched.add(videoId.toString())
            prefs[Keys.WATCHED_VIDEO_IDS] = watched

            if (!isWatched) {
                val markedSeen = prefs[Keys.MARKED_SEEN_VIDEO_IDS]?.toMutableSet()
                if (markedSeen != null && markedSeen.remove(videoId.toString())) {
                    prefs[Keys.MARKED_SEEN_VIDEO_IDS] = markedSeen
                }
            }

            val posEntries = prefs[Keys.PLAYBACK_POSITIONS]?.toMutableSet() ?: mutableSetOf()
            posEntries.removeAll { it.startsWith("$videoId:") }
            posEntries.add("$videoId:$positionMs")
            prefs[Keys.PLAYBACK_POSITIONS] = posEntries
        }
    }

    suspend fun clearVideoPlaybackPosition(videoId: Long) {
        context.appDataStore.edit { prefs ->
            val posEntries = prefs[Keys.PLAYBACK_POSITIONS]?.toMutableSet() ?: return@edit
            posEntries.removeAll { it.startsWith("$videoId:") }
            prefs[Keys.PLAYBACK_POSITIONS] = posEntries
        }
    }

    suspend fun setGroupSeriesEnabled(enabled: Boolean) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.GROUP_SERIES_ENABLED] = enabled
        }
    }

    suspend fun markAllVideosAsSeen(
        allVideoIds: Collection<Long>,
        baselineEpochSec: Long = System.currentTimeMillis() / 1000L
    ) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.SEEN_BASELINE_EPOCH_SEC] = baselineEpochSec
            val watched = prefs[Keys.WATCHED_VIDEO_IDS]?.toMutableSet() ?: mutableSetOf()
            allVideoIds.forEach { watched.add(it.toString()) }
            prefs[Keys.WATCHED_VIDEO_IDS] = watched
        }
    }

    suspend fun setNotifiedUpdateVersion(tagName: String) {
        val cleaned = tagName.trim()
        context.appDataStore.edit { prefs ->
            prefs[Keys.NOTIFIED_UPDATE_VERSION] = cleaned
            prefs[Keys.LAST_NOTIFIED_UPDATE_TAG] = cleaned
        }
    }

    suspend fun setDismissedUpdateVersion(tagName: String) {
        val cleaned = tagName.trim()
        context.appDataStore.edit { prefs ->
            prefs[Keys.DISMISSED_UPDATE_VERSION] = cleaned
            prefs[Keys.LAST_DISMISSED_OR_INSTALLED_TAG] = cleaned
        }
    }

    suspend fun setLastNotifiedUpdateTag(tagName: String) {
        setNotifiedUpdateVersion(tagName)
    }

    suspend fun setLastDismissedOrInstalledTag(tagName: String) {
        setDismissedUpdateVersion(tagName)
    }

    suspend fun setMovieMetadataMode(mode: MovieMetadataMode) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.MOVIE_METADATA_MODE] = mode.name
        }
    }

    suspend fun setMovieMetadataExcludedFolders(folders: Set<String>) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.MOVIE_METADATA_EXCLUDED_FOLDERS] = folders
        }
    }

    suspend fun setUserMarkedMovieFolders(folders: Set<String>) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.USER_MARKED_MOVIE_FOLDERS] = folders
        }
    }

    suspend fun setVideoManualMovieOverride(videoId: Long, treatAsMovie: Boolean) {
        context.appDataStore.edit { prefs ->
            val manual = prefs[Keys.MANUAL_MOVIE_VIDEO_IDS]?.toMutableSet() ?: mutableSetOf()
            val ignored = prefs[Keys.IGNORED_METADATA_VIDEO_IDS]?.toMutableSet() ?: mutableSetOf()
            if (treatAsMovie) {
                manual.add(videoId.toString())
                ignored.remove(videoId.toString())
            } else {
                manual.remove(videoId.toString())
            }
            prefs[Keys.MANUAL_MOVIE_VIDEO_IDS] = manual
            prefs[Keys.IGNORED_METADATA_VIDEO_IDS] = ignored
        }
    }

    suspend fun setVideoMetadataIgnored(videoId: Long, ignored: Boolean) {
        context.appDataStore.edit { prefs ->
            val ignoredSet = prefs[Keys.IGNORED_METADATA_VIDEO_IDS]?.toMutableSet() ?: mutableSetOf()
            val manualSet = prefs[Keys.MANUAL_MOVIE_VIDEO_IDS]?.toMutableSet() ?: mutableSetOf()
            if (ignored) {
                ignoredSet.add(videoId.toString())
                manualSet.remove(videoId.toString())
            } else {
                ignoredSet.remove(videoId.toString())
            }
            prefs[Keys.IGNORED_METADATA_VIDEO_IDS] = ignoredSet
            prefs[Keys.MANUAL_MOVIE_VIDEO_IDS] = manualSet
        }
    }

    suspend fun setCustomTmdbApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        context.appDataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.CUSTOM_TMDB_API_KEY)
            } else {
                prefs[Keys.CUSTOM_TMDB_API_KEY] = BiometricAuth.encryptSecretValue(cleaned)
            }
        }
    }

    suspend fun setVideoWatched(videoId: Long, watched: Boolean) {
        context.appDataStore.edit { prefs ->
            val watchedSet = prefs[Keys.WATCHED_VIDEO_IDS]?.toMutableSet() ?: mutableSetOf()
            if (watched) watchedSet.add(videoId.toString()) else watchedSet.remove(videoId.toString())
            prefs[Keys.WATCHED_VIDEO_IDS] = watchedSet
        }
    }

    suspend fun setToggleMotionStyle(style: ToggleMotionStyle) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.TOGGLE_MOTION_STYLE] = style.storedKey
        }
    }
}
