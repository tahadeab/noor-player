package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.DecoderType
import com.example.data.update.UpdateInfo
import com.example.data.update.UpdateManager
import com.example.data.update.VersionUtils
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.components.CastSheet
import com.example.ui.components.AudioSubtitleSelectorSheet
import com.example.ui.components.EqualizerSheet
import com.example.ui.components.PlaybackSpeedSheet
import com.example.ui.components.MXBottomNav
import com.example.ui.components.MXNavTab
import com.example.ui.components.MXTopBar
import com.example.ui.components.NetworkStreamDialog
import com.example.ui.components.PrivateVaultDialog
import com.example.ui.components.VideoInfoDialog
import com.example.ui.components.VideoTrimmerDialog
import com.example.ui.screens.AllVideosScreen
import com.example.ui.screens.AudioPlayerScreen
import com.example.ui.screens.FolderDetailScreen
import com.example.ui.screens.LocalFoldersScreen
import com.example.ui.screens.OnlineStreamsScreen
import com.example.ui.screens.PrivateVaultScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VideoPlayerActivityScreen
import com.example.ui.theme.MXPlayerTheme
import com.example.ui.viewmodel.MXPlayerViewModel

class MainActivity : ComponentActivity() {
    private var isInPipMode by mutableStateOf(false)
    private var shouldAutoPip by mutableStateOf(false)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* granted or not */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 13+: the media playback notification needs runtime permission to be visible.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
        enableEdgeToEdge()
        setContent {
            val viewModel: MXPlayerViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsState()

            MXPlayerTheme(themeMode = themeMode) {
                MXPlayerApp(
                    viewModel = viewModel,
                    inPipMode = isInPipMode,
                    onTogglePip = { enterPipMode() },
                    onAutoPipChanged = { shouldAutoPip = it }
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    override fun onUserLeaveHint() {
        if (shouldAutoPip && !isInPipMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPipMode()
        }
        super.onUserLeaveHint()
    }

    private fun enterPipMode() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val builder = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(true)
                builder.setSeamlessResizeEnabled(true)
            }
            enterPictureInPictureMode(builder.build())
        }
    }
}

@Composable
fun MXPlayerApp(
    viewModel: MXPlayerViewModel,
    inPipMode: Boolean = false,
    onTogglePip: () -> Unit = {},
    onAutoPipChanged: (Boolean) -> Unit = {}
) {
    val allVideos by viewModel.allVideos.collectAsState()
    val allAudio by viewModel.allAudio.collectAsState()
    val vaultMedia by viewModel.vaultMedia.collectAsState()
    val filteredVideos by viewModel.filteredVideos.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFolder by viewModel.selectedFolderName.collectAsState()

    val activeMediaItem by viewModel.currentMediaItem.collectAsState()
    val controller by viewModel.controller.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isBuffering by viewModel.isBuffering.collectAsState()
    val playbackError by viewModel.playbackError.collectAsState()
    val positionMs by viewModel.playbackPositionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val speed by viewModel.playbackSpeed.collectAsState()
    val decoderType by viewModel.decoderType.collectAsState()
    val aspectRatio by viewModel.aspectRatio.collectAsState()
    val volumePercent by viewModel.volumePercent.collectAsState()
    val brightnessPercent by viewModel.brightnessPercent.collectAsState()
    val isScreenLocked by viewModel.isScreenLocked.collectAsState()

    val availableSubtitles by viewModel.availableSubtitles.collectAsState()
    val selectedSubtitle by viewModel.selectedSubtitle.collectAsState()
    val subtitleDelayMs by viewModel.subtitleDelayMs.collectAsState()
    val availableAudio by viewModel.availableAudioTracks.collectAsState()
    val selectedAudio by viewModel.selectedAudioTrack.collectAsState()
    val equalizerPreset by viewModel.equalizerPreset.collectAsState()

    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()

    // Modals
    val showInfoModal by viewModel.showInfoModal.collectAsState()
    val showNetworkStreamDialog by viewModel.showNetworkStreamDialog.collectAsState()
    val showEqualizerSheet by viewModel.showEqualizerSheet.collectAsState()
    val showPlaybackSpeedSheet by viewModel.showPlaybackSpeedSheet.collectAsState()
    val showAudioSubSheet by viewModel.showAudioSubSheet.collectAsState()
    val showVaultPinDialog by viewModel.showVaultPinDialog.collectAsState()
    val showTrimmerDialog by viewModel.showTrimmerDialog.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()

    var currentTab by remember { mutableStateOf(MXNavTab.FOLDERS) }
    val sortOption by viewModel.sortOption.collectAsState()

    val isVideoActive = activeMediaItem != null && activeMediaItem!!.isVideo

    // Allow the system to auto-enter Picture-in-Picture when the user goes home during video playback.
    LaunchedEffect(isVideoActive, isPlaying) {
        onAutoPipChanged(isVideoActive && isPlaying)
    }

    // System back closes the video player and saves the position.
    // Audio keeps playing in the background while browsing other tabs and via the media notification.
    BackHandler(enabled = isVideoActive) {
        viewModel.closePlayer()
    }

    // Private vault visibility (requires an unlocked session).
    var showVault by remember { mutableStateOf(false) }
    val vaultOpen = showVault && isVaultUnlocked

    // DLNA / UPnP casting sheet.
    var showCastSheet by remember { mutableStateOf(false) }

    // Automatic update check against GitHub Releases (at most once every 12 hours).
    val context = LocalContext.current
    val updateManager = remember { UpdateManager(context) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    LaunchedEffect(Unit) {
        if (UpdateManager.shouldAutoCheck(context)) {
            updateManager.fetchLatestRelease().onSuccess { info ->
                UpdateManager.markChecked(context)
                if (info != null && VersionUtils.isNewer(info.version, updateManager.currentVersion)) {
                    availableUpdate = info
                }
            }
        }
    }

    // If active MediaItem is set, show Fullscreen Video Player!
    if (activeMediaItem != null && activeMediaItem!!.isVideo) {
        VideoPlayerActivityScreen(
            mediaItem = activeMediaItem!!,
            player = controller,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            playbackError = playbackError,
            currentPositionMs = positionMs,
            durationMs = durationMs,
            decoderType = decoderType,
            aspectRatio = aspectRatio,
            playbackSpeed = speed,
            volumePercent = volumePercent,
            brightnessPercent = brightnessPercent,
            isScreenLocked = isScreenLocked,
            subtitleTrack = selectedSubtitle,
            subtitleDelayMs = subtitleDelayMs,
            inPipMode = inPipMode,
            onTogglePlayPause = { viewModel.togglePlayPause() },
            onSeek = { viewModel.seekTo(it) },
            onSeekByOffset = { viewModel.seekByOffset(it) },
            onToggleDecoder = {
                val next = when (decoderType) {
                    DecoderType.HW_PLUS -> DecoderType.HW
                    DecoderType.HW -> DecoderType.SW
                    DecoderType.SW -> DecoderType.HW_PLUS
                }
                viewModel.setDecoderType(next)
            },
            onCycleAspectRatio = { viewModel.cycleAspectRatio() },
            onSpeedSelected = { viewModel.setPlaybackSpeed(it) },
            onOpenSpeedSheet = { viewModel.openPlaybackSpeedSheet() },
            onVolumeChanged = { viewModel.setVolume(it) },
            onBrightnessChanged = { viewModel.setBrightness(it) },
            onToggleLock = { viewModel.toggleScreenLock() },
            onOpenAudioSubSheet = { viewModel.openAudioSubSheet() },
            onOpenEqualizer = { viewModel.openEqualizerSheet() },
            onOpenInfo = { viewModel.openVideoInfo(activeMediaItem!!) },
            onTogglePip = onTogglePip,
            onBack = { viewModel.closePlayer() },
            formatTime = { viewModel.formatTimeMs(it) }
        )
    } else {
        Scaffold(
            topBar = {
                MXTopBar(
                    title = if (vaultOpen) "Private Vault" else when (currentTab) {
                        MXNavTab.FOLDERS -> selectedFolder ?: "Folders"
                        MXNavTab.ALL_VIDEOS -> "All Videos"
                        MXNavTab.ONLINE -> "Online Streams"
                        MXNavTab.MUSIC -> "Noor Music"
                        MXNavTab.SETTINGS -> "Settings"
                    },
                    subtitle = if (vaultOpen) "${vaultMedia.size} private items" else when (currentTab) {
                        MXNavTab.FOLDERS -> if (selectedFolder != null) "${filteredVideos.size} items" else "${allVideos.size} total videos"
                        MXNavTab.ALL_VIDEOS -> "${filteredVideos.size} videos"
                        MXNavTab.ONLINE -> "Trending HLS & Web Streams"
                        MXNavTab.MUSIC -> "${allAudio.size} songs"
                        MXNavTab.SETTINGS -> "Player preferences"
                    },
                    searchQuery = searchQuery,
                    onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                    onOpenNetworkStream = { viewModel.openNetworkStreamDialog() },
                    onOpenVault = {
                        if (isVaultUnlocked) showVault = true else viewModel.openVaultPinDialog()
                    },
                    onOpenEqualizer = { viewModel.openEqualizerSheet() },
                    onOpenCast = { showCastSheet = true },
                    sortOption = sortOption,
                    onSortOptionSelected = { sort -> viewModel.setSortOption(sort) },
                    onBackClick = when {
                        vaultOpen -> {
                            { showVault = false; viewModel.lockVault() }
                        }
                        selectedFolder != null && currentTab == MXNavTab.FOLDERS -> {
                            { viewModel.selectFolder(null) }
                        }
                        else -> null
                    }
                )
            },
            bottomBar = {
                MXBottomNav(
                    currentTab = currentTab,
                    onTabSelected = {
                        if (it == MXNavTab.FOLDERS) viewModel.selectFolder(null)
                        if (showVault) {
                            showVault = false
                            viewModel.lockVault()
                        }
                        currentTab = it
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (vaultOpen) {
                    PrivateVaultScreen(
                        vaultMedia = vaultMedia,
                        isUnlocked = isVaultUnlocked,
                        onOpenPinDialog = { viewModel.openVaultPinDialog() },
                        onLockVault = { showVault = false; viewModel.lockVault() },
                        onPlayVideo = { viewModel.playMedia(it) },
                        onRemoveFromVault = { viewModel.removeFromVault(it) },
                        formatSize = { viewModel.formatFileSize(it) }
                    )
                } else when (currentTab) {
                    MXNavTab.FOLDERS -> {
                        if (selectedFolder != null) {
                            FolderDetailScreen(
                                folderName = selectedFolder!!,
                                videos = filteredVideos,
                                onBack = { viewModel.selectFolder(null) },
                                onPlayVideo = { viewModel.playMedia(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onMoveToVault = { viewModel.moveToVault(it) },
                                onOpenInfo = { viewModel.openVideoInfo(it) },
                                onOpenTrimmer = { viewModel.openTrimmerDialog(it) },
                                onDeleteVideo = { viewModel.deleteMediaItem(it) },
                                formatTime = { viewModel.formatTimeMs(it) },
                                formatSize = { viewModel.formatFileSize(it) }
                            )
                        } else {
                            LocalFoldersScreen(
                                videos = filteredVideos,
                                onFolderClick = { folder -> viewModel.selectFolder(folder) },
                                formatSize = { viewModel.formatFileSize(it) }
                            )
                        }
                    }

                    MXNavTab.ALL_VIDEOS -> {
                        AllVideosScreen(
                            videos = filteredVideos,
                            onPlayVideo = { viewModel.playMedia(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onMoveToVault = { viewModel.moveToVault(it) },
                            onOpenInfo = { viewModel.openVideoInfo(it) },
                            onOpenTrimmer = { viewModel.openTrimmerDialog(it) },
                            onDeleteVideo = { viewModel.deleteMediaItem(it) },
                            formatTime = { viewModel.formatTimeMs(it) },
                            formatSize = { viewModel.formatFileSize(it) }
                        )
                    }

                    MXNavTab.ONLINE -> {
                        OnlineStreamsScreen(
                            onPlayStream = { url, title -> viewModel.playNetworkStream(url, title) },
                            onOpenNetworkStreamDialog = { viewModel.openNetworkStreamDialog() }
                        )
                    }

                    MXNavTab.MUSIC -> {
                        AudioPlayerScreen(
                            audioFiles = allAudio,
                            activeAudio = activeMediaItem,
                            isPlaying = isPlaying,
                            currentPosMs = positionMs,
                            durationMs = durationMs,
                            onPlayAudio = { viewModel.playMedia(it) },
                            onTogglePlayPause = { viewModel.togglePlayPause() },
                            onSeek = { viewModel.seekTo(it) },
                            onOpenEqualizer = { viewModel.openEqualizerSheet() },
                            formatTime = { viewModel.formatTimeMs(it) }
                        )
                    }

                    MXNavTab.SETTINGS -> {
                        SettingsScreen(
                            currentDecoder = decoderType,
                            currentTheme = themeMode,
                            onDecoderChanged = { viewModel.setDecoderType(it) },
                            onThemeChanged = { viewModel.setThemeMode(it) },
                            onOpenEqualizer = { viewModel.openEqualizerSheet() }
                        )
                    }
                }
            }
        }
    }

    // --- OVERLAY DIALOGS & SHEETS ---

    if (showInfoModal != null) {
        VideoInfoDialog(
            item = showInfoModal!!,
            formatTime = { viewModel.formatTimeMs(it) },
            formatSize = { viewModel.formatFileSize(it) },
            onDismiss = { viewModel.closeVideoInfo() }
        )
    }

    if (showNetworkStreamDialog) {
        NetworkStreamDialog(
            onPlayStream = { url, title -> viewModel.playNetworkStream(url, title) },
            onDismiss = { viewModel.closeNetworkStreamDialog() }
        )
    }

    if (showEqualizerSheet) {
        EqualizerSheet(
            activePreset = equalizerPreset,
            onPresetSelected = { viewModel.setEqualizerPreset(it) },
            onDismiss = { viewModel.closeEqualizerSheet() }
        )
    }

    if (showPlaybackSpeedSheet) {
        PlaybackSpeedSheet(
            currentSpeed = speed,
            onSpeedSelected = { viewModel.setPlaybackSpeed(it) },
            onDismiss = { viewModel.closePlaybackSpeedSheet() }
        )
    }

    if (showAudioSubSheet) {
        AudioSubtitleSelectorSheet(
            availableSubtitles = availableSubtitles,
            selectedSubtitle = selectedSubtitle,
            subtitleDelayMs = subtitleDelayMs,
            availableAudioTracks = availableAudio,
            selectedAudioTrack = selectedAudio,
            volumePercent = volumePercent,
            onSelectSubtitle = { viewModel.selectSubtitle(it) },
            onLoadLocalSrt = { name, content -> viewModel.loadLocalSrtFile(name, content) },
            onAdjustSubtitleDelay = { viewModel.adjustSubtitleDelay(it) },
            onSelectAudioTrack = { viewModel.selectAudioTrack(it) },
            onVolumeChange = { viewModel.setVolume(it) },
            onDismiss = { viewModel.closeAudioSubSheet() }
        )
    }

    if (showVaultPinDialog) {
        PrivateVaultDialog(
            onUnlock = { pin ->
                val ok = viewModel.unlockVault(pin)
                if (ok) showVault = true
                ok
            },
            onDismiss = { viewModel.closeVaultPinDialog() }
        )
    }

    if (showTrimmerDialog != null) {
        VideoTrimmerDialog(
            item = showTrimmerDialog!!,
            formatTime = { viewModel.formatTimeMs(it) },
            onDismiss = { viewModel.closeTrimmerDialog() }
        )
    }

    if (showCastSheet) {
        CastSheet(onDismiss = { showCastSheet = false })
    }

    availableUpdate?.let { info ->
        UpdateAvailableDialog(
            info = info,
            currentVersion = updateManager.currentVersion,
            onDismiss = { availableUpdate = null }
        )
    }
}
