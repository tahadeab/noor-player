package com.tahadeab.noorplayer

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Environment
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tahadeab.noorplayer.data.db.VaultEntryEntity
import com.tahadeab.noorplayer.data.model.DecoderType
import com.tahadeab.noorplayer.data.update.UpdateInfo
import com.tahadeab.noorplayer.data.update.UpdateManager
import com.tahadeab.noorplayer.data.update.VersionUtils
import com.tahadeab.noorplayer.ui.components.AudioSubtitleSelectorSheet
import com.tahadeab.noorplayer.ui.components.CastSheet
import com.tahadeab.noorplayer.ui.components.EqualizerSheet
import com.tahadeab.noorplayer.ui.components.NoorBottomBar
import com.tahadeab.noorplayer.ui.components.NoorNavigationRail
import com.tahadeab.noorplayer.ui.components.MXNavTab
import com.tahadeab.noorplayer.ui.components.MXTopBar
import com.tahadeab.noorplayer.ui.components.NetworkStreamDialog
import com.tahadeab.noorplayer.ui.components.PlaybackSpeedSheet
import com.tahadeab.noorplayer.ui.components.PrivateVaultDialog
import com.tahadeab.noorplayer.ui.components.StudyNotesSheet
import com.tahadeab.noorplayer.ui.components.TranscriptSheet
import com.tahadeab.noorplayer.ui.components.UpdateAvailableDialog
import com.tahadeab.noorplayer.ui.components.VideoInfoDialog
import com.tahadeab.noorplayer.ui.screens.AllVideosScreen
import com.tahadeab.noorplayer.ui.screens.AudioPlayerScreen
import com.tahadeab.noorplayer.ui.screens.FolderDetailScreen
import com.tahadeab.noorplayer.ui.screens.LocalFoldersScreen
import com.tahadeab.noorplayer.ui.screens.LibrarySection
import com.tahadeab.noorplayer.ui.screens.NoorHomeScreen
import com.tahadeab.noorplayer.ui.screens.NoorLibraryScreen
import com.tahadeab.noorplayer.ui.screens.OnlineStreamsScreen
import com.tahadeab.noorplayer.ui.screens.PrivateVaultScreen
import com.tahadeab.noorplayer.ui.screens.SettingsScreen
import com.tahadeab.noorplayer.ui.screens.VideoPlayerActivityScreen
import com.tahadeab.noorplayer.ui.theme.NoorAccent
import com.tahadeab.noorplayer.ui.theme.NoorAppearance
import com.tahadeab.noorplayer.ui.theme.NoorTheme
import com.tahadeab.noorplayer.ui.viewmodel.DeleteOutcome
import com.tahadeab.noorplayer.ui.viewmodel.MXPlayerViewModel
import com.tahadeab.noorplayer.playback.subtitles.SubtitleParser
import com.tahadeab.noorplayer.study.StudyNotesExporter
import com.tahadeab.noorplayer.util.AppLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REQUEST_MEDIA = 1002

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}

class MainActivity : FragmentActivity() {
    private var isInPipMode by mutableStateOf(false)
    private var shouldAutoPip by mutableStateOf(false)
    internal var mediaPermissionResultCallback: (() -> Unit)? = null

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_MEDIA) {
            mediaPermissionResultCallback?.invoke()
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 13+: the media playback notification needs runtime permission to be visible.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001) }
        }
        enableEdgeToEdge()
        setContent {
            val viewModel: MXPlayerViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsState()
            var accent by remember { mutableStateOf(NoorAppearance.getAccent(this@MainActivity)) }

            NoorTheme(themeMode = themeMode, accent = accent) {
                MXPlayerApp(
                    viewModel = viewModel,
                    accent = accent,
                    onAccentChanged = { chosen ->
                        NoorAppearance.setAccent(this@MainActivity, chosen)
                        accent = chosen
                    },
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
    accent: NoorAccent = NoorAccent.VIOLET,
    onAccentChanged: (NoorAccent) -> Unit = {},
    inPipMode: Boolean = false,
    onTogglePip: () -> Unit = {},
    onAutoPipChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val deleteCancelledText = stringResource(R.string.delete_cancelled)
    val deleteFailedText = stringResource(R.string.delete_failed)

    DisposableEffect(viewModel) {
        val host = context.findActivityOrNull() as? MainActivity
        host?.mediaPermissionResultCallback = { viewModel.refreshLibrary() }
        onDispose { host?.mediaPermissionResultCallback = null }
    }

    fun requestMediaPermissions(includeAudio: Boolean = true) {
        val activity = context.findActivityOrNull() ?: return
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            buildList {
                add(Manifest.permission.READ_MEDIA_VIDEO)
                if (includeAudio) add(Manifest.permission.READ_MEDIA_AUDIO)
            }.toTypedArray()
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        runCatching { ActivityCompat.requestPermissions(activity, permissions, REQUEST_MEDIA) }
    }

    // Rescan device media whenever the app returns to the foreground (e.g. after granting access).
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshLibrary()
            if (event == Lifecycle.Event.ON_STOP) viewModel.lockVault()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val allVideos by viewModel.allVideos.collectAsState()
    val allAudio by viewModel.allAudio.collectAsState()
    val networkStreams by viewModel.networkStreams.collectAsState()
    val vaultMedia by viewModel.vaultMedia.collectAsState()
    val filteredVideos by viewModel.filteredVideos.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFolder by viewModel.selectedFolderName.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val hasVideoPermission by viewModel.hasVideoPermission.collectAsState()
    val hasAudioPermission by viewModel.hasAudioPermission.collectAsState()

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
    val secondarySubtitle by viewModel.secondarySubtitle.collectAsState()
    val subtitleDelayMs by viewModel.subtitleDelayMs.collectAsState()
    val availableAudio by viewModel.availableAudioTracks.collectAsState()
    val selectedAudio by viewModel.selectedAudioTrack.collectAsState()
    val equalizerPreset by viewModel.equalizerPreset.collectAsState()
    val equalizerEnabled by viewModel.equalizerEnabled.collectAsState()
    val equalizerGains by viewModel.equalizerGainsDb.collectAsState()

    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()
    val hasVaultPin by viewModel.hasVaultPin.collectAsState()
    val appSettingsState by viewModel.appSettings.collectAsState()
    val biometricAvailable = remember {
        runCatching {
            BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
    }
    val vaultEntries by viewModel.vaultEntries.collectAsState()
    val vaultMessage by viewModel.vaultMessage.collectAsState()
    val embeddedCueText by viewModel.embeddedCueText.collectAsState()
    val pendingVaultOriginalDelete by viewModel.pendingVaultOriginalDelete.collectAsState()
    val decoderDiagnostics by viewModel.decoderDiagnostics.collectAsState()

    // Modals
    val showInfoModal by viewModel.showInfoModal.collectAsState()
    val showNetworkStreamDialog by viewModel.showNetworkStreamDialog.collectAsState()
    val showEqualizerSheet by viewModel.showEqualizerSheet.collectAsState()
    val showPlaybackSpeedSheet by viewModel.showPlaybackSpeedSheet.collectAsState()
    val showAudioSubSheet by viewModel.showAudioSubSheet.collectAsState()
    val showVaultPinDialog by viewModel.showVaultPinDialog.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()

    val favoriteVideos by viewModel.favoriteVideos.collectAsState()
    val homeSections by viewModel.homeSections.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val studyNotes by viewModel.studyNotes.collectAsState()

    var currentTab by remember { mutableStateOf(MXNavTab.HOME) }
    var librarySection by remember { mutableStateOf(LibrarySection.FOLDERS) }
    var showSettings by remember { mutableStateOf(false) }
    var isSearchMode by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<com.tahadeab.noorplayer.data.db.MediaItemEntity?>(null) }
    val sortOption by viewModel.sortOption.collectAsState()

    val isVideoActive = activeMediaItem != null && activeMediaItem!!.isVideo

    // Allow the system to auto-enter Picture-in-Picture when the user goes home during video playback.
    LaunchedEffect(isVideoActive, isPlaying) {
        onAutoPipChanged(isVideoActive && isPlaying)
    }

    // Private vault visibility (requires an unlocked session).
    var showVault by remember { mutableStateOf(false) }
    fun promptBiometricUnlock() {
        val activity = context.findActivityOrNull() as? FragmentActivity ?: return
        if (!biometricAvailable) return
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.unlockVaultWithBiometric()
                    showVault = true
                }
            }
        )
        runCatching {
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(context.getString(R.string.vault_biometric_title))
                    .setSubtitle(context.getString(R.string.vault_biometric_subtitle))
                    .setNegativeButtonText(context.getString(R.string.cancel))
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .build()
            )
        }
    }
    val vaultOpen = showVault && isVaultUnlocked

    // Block screenshots / recent-app previews while the vault is open.
    val hostActivity = context.findActivityOrNull() as? MainActivity
    DisposableEffect(vaultOpen) {
        if (vaultOpen) {
            hostActivity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            hostActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose { hostActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    var pendingSystemDelete by remember { mutableStateOf<Pair<com.tahadeab.noorplayer.data.db.MediaItemEntity, String?>?>(null) }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val pending = pendingSystemDelete
        pendingSystemDelete = null
        if (pending != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                viewModel.onDeleteConfirmed(pending.first, pending.second)
            } else {
                viewModel.onDeleteCancelled()
                Toast.makeText(context, deleteCancelledText, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun executeDelete(outcome: DeleteOutcome?) {
        when (outcome) {
            is DeleteOutcome.NeedsSystemConfirmation -> {
                pendingSystemDelete = outcome.item to outcome.vaultEntryId
                runCatching {
                    deleteLauncher.launch(IntentSenderRequest.Builder(outcome.sender).build())
                }.onFailure {
                    pendingSystemDelete = null
                    Toast.makeText(context, deleteFailedText, Toast.LENGTH_SHORT).show()
                }
            }
            is DeleteOutcome.Failed -> {
                Toast.makeText(context, deleteFailedText, Toast.LENGTH_SHORT).show()
            }
            else -> Unit
        }
    }

    var pendingVaultDelete by remember { mutableStateOf<VaultEntryEntity?>(null) }

    // DLNA / UPnP casting sheet.
    var showCastSheet by remember { mutableStateOf(false) }
    var showTranscript by remember { mutableStateOf(false) }
    var showStudyNotes by remember { mutableStateOf(false) }
    val exportScope = rememberCoroutineScope()
    val transcriptSavedTemplate = stringResource(R.string.transcript_exported)
    val studyExportTemplate = stringResource(R.string.study_exported)
    val studyExportFailed = stringResource(R.string.study_export_failed)
    val transcriptFailedText = stringResource(R.string.transcript_export_failed)
    val backupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            exportScope.launch {
                val ok = runCatching {
                    val json = viewModel.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } != null
                    }
                }.getOrDefault(false)
                Toast.makeText(
                    context,
                    context.getString(if (ok) R.string.backup_saved else R.string.backup_failed),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            exportScope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
                val ok = if (text != null) runCatching { viewModel.importBackupJson(text) }.getOrDefault(false) else false
                Toast.makeText(
                    context,
                    context.getString(if (ok) R.string.backup_imported else R.string.backup_failed),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
    fun exportStudyNotes() {
        val media = activeMediaItem ?: return
        val notesForMedia = studyNotes.filter { it.mediaId == media.id }
        if (notesForMedia.isEmpty()) return
        val baseName = media.title.replace(Regex("[\\/:*?\"<>|]"), "_").take(80).ifBlank { "study_notes" }
        exportScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = java.io.File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "NoorStudyNotes")
                    if (!dir.exists()) dir.mkdirs()
                    val file = java.io.File(dir, "$baseName.md")
                    file.writeText(StudyNotesExporter.toMarkdown(media.title, notesForMedia), Charsets.UTF_8)
                    file.absolutePath
                }
            }
            Toast.makeText(
                context,
                result.getOrNull()?.let { studyExportTemplate.format(it) } ?: studyExportFailed,
                Toast.LENGTH_LONG
            ).show()
        }
    }
    fun exportTranscript(format: String) {
        val lines = selectedSubtitle?.srtLines ?: emptyList()
        val baseName = (activeMediaItem?.title ?: "transcript")
            .replace(Regex("[\\/:*?\"<>|]"), "_")
            .take(80)
            .ifBlank { "transcript" }
        exportScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = java.io.File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "NoorTranscripts")
                    if (!dir.exists()) dir.mkdirs()
                    val file = java.io.File(dir, "$baseName.${format.lowercase()}")
                    val content = if (format == "VTT") SubtitleParser.toVtt(lines) else SubtitleParser.toSrt(lines)
                    file.writeText(content, Charsets.UTF_8)
                    file.absolutePath
                }
            }
            Toast.makeText(
                context,
                result.getOrNull()?.let { transcriptSavedTemplate.format(it) } ?: transcriptFailedText,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Automatic update check against GitHub Releases (at most once every 12 hours).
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

    // Unified back behaviour: player -> vault -> settings -> search -> folder -> Home -> exit.
    fun handleBack() {
        when {
            isVideoActive -> viewModel.closePlayer()
            vaultOpen -> {
                showVault = false
                viewModel.lockVault()
            }
            showSettings -> showSettings = false
            isSearchMode -> {
                isSearchMode = false
                viewModel.updateSearchQuery("")
            }
            currentTab == MXNavTab.LIBRARY && selectedFolder != null -> viewModel.selectFolder(null)
            currentTab != MXNavTab.HOME -> currentTab = MXNavTab.HOME
        }
    }

    val canHandleBack = isVideoActive || vaultOpen || showSettings || isSearchMode ||
        (currentTab == MXNavTab.LIBRARY && selectedFolder != null) || currentTab != MXNavTab.HOME

    BackHandler(enabled = canHandleBack) { handleBack() }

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
            secondarySubtitleTrack = secondarySubtitle,
            subtitleDelayMs = subtitleDelayMs,
            embeddedSubtitleText = embeddedCueText,
            inPipMode = inPipMode,
            diagnostics = decoderDiagnostics,
            onOpenTranscript = { showTranscript = true },
            onOpenStudyNotes = { showStudyNotes = true },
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
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wideLayout = maxWidth >= 840.dp
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    MXTopBar(
                        title = if (vaultOpen) stringResource(R.string.title_vault)
                        else if (showSettings) stringResource(R.string.settings_screen_title)
                        else when (currentTab) {
                            MXNavTab.HOME -> stringResource(R.string.app_name)
                            MXNavTab.VIDEOS -> stringResource(R.string.nav_videos)
                            MXNavTab.MUSIC -> stringResource(R.string.title_music)
                            MXNavTab.LIBRARY -> when (librarySection) {
                                LibrarySection.FOLDERS -> selectedFolder ?: stringResource(R.string.library_folders)
                                LibrarySection.STREAMS -> stringResource(R.string.title_streams)
                                LibrarySection.FAVORITES -> stringResource(R.string.library_favorites)
                                LibrarySection.VAULT -> stringResource(R.string.title_vault)
                            }
                        },
                        subtitle = if (vaultOpen) {
                            pluralStringResource(R.plurals.count_private_items, vaultMedia.size, vaultMedia.size)
                        } else if (showSettings) {
                            stringResource(R.string.subtitle_player_preferences)
                        } else when (currentTab) {
                            MXNavTab.HOME -> stringResource(R.string.home_subtitle, allVideos.size, allAudio.size)
                            MXNavTab.VIDEOS -> pluralStringResource(R.plurals.count_videos, filteredVideos.size, filteredVideos.size)
                            MXNavTab.MUSIC -> pluralStringResource(R.plurals.count_tracks, allAudio.size, allAudio.size)
                            MXNavTab.LIBRARY -> when {
                                librarySection == LibrarySection.FOLDERS && selectedFolder != null ->
                                    pluralStringResource(R.plurals.count_in_folder, filteredVideos.size, filteredVideos.size)
                                !hasVideoPermission && librarySection == LibrarySection.FOLDERS ->
                                    stringResource(R.string.library_permission_missing)
                                else -> stringResource(R.string.subtitle_folders_root, allVideos.size, allVideos.map { it.folderName }.distinct().size)
                            }
                        },
                        searchQuery = searchQuery,
                        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                        isSearchMode = isSearchMode,
                        onSearchModeChange = { active ->
                            isSearchMode = active
                            if (!active) viewModel.updateSearchQuery("")
                        },
                        onOpenNetworkStream = { viewModel.openNetworkStreamDialog() },
                        onOpenVault = {
                            if (isVaultUnlocked) showVault = true else viewModel.openVaultPinDialog()
                        },
                        onOpenSettings = {
                            showSettings = true
                            showVault = false
                            isSearchMode = false
                            viewModel.updateSearchQuery("")
                        },
                        onOpenEqualizer = { viewModel.openEqualizerSheet() },
                        onOpenCast = { showCastSheet = true },
                        sortOption = sortOption,
                        onSortOptionSelected = { sort -> viewModel.setSortOption(sort) },
                        onBackClick = if (vaultOpen || showSettings || isSearchMode ||
                            (currentTab == MXNavTab.LIBRARY && selectedFolder != null) || currentTab != MXNavTab.HOME
                        ) {
                            { handleBack() }
                        } else null
                    )
                },
                bottomBar = {
                    if (!wideLayout) {
                        NoorBottomBar(
                            currentTab = currentTab,
                            onTabSelected = { tab ->
                                showSettings = false
                                if (tab != MXNavTab.LIBRARY) viewModel.selectFolder(null)
                                if (tab != currentTab) {
                                    isSearchMode = false
                                    viewModel.updateSearchQuery("")
                                }
                                if (showVault) {
                                    showVault = false
                                    viewModel.lockVault()
                                }
                                currentTab = tab
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (wideLayout) {
                        NoorNavigationRail(
                            currentTab = currentTab,
                            onTabSelected = { tab ->
                                showSettings = false
                                if (tab != MXNavTab.LIBRARY) viewModel.selectFolder(null)
                                if (tab != currentTab) {
                                    isSearchMode = false
                                    viewModel.updateSearchQuery("")
                                }
                                if (showVault) {
                                    showVault = false
                                    viewModel.lockVault()
                                }
                                currentTab = tab
                            },
                            modifier = Modifier.width(88.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        if (vaultOpen) {
                            PrivateVaultScreen(
                                encryptedItems = vaultEntries,
                                legacyItems = vaultMedia,
                                isUnlocked = isVaultUnlocked,
                                hasPin = hasVaultPin,
                                message = vaultMessage,
                                onOpenPinDialog = { viewModel.openVaultPinDialog() },
                                onLockVault = { showVault = false; viewModel.lockVault() },
                                onPlayEncrypted = { viewModel.playVaultEntry(it) },
                                onPlayLegacy = { viewModel.playMedia(it) },
                                onExportEncrypted = { viewModel.exportVaultEntry(it) },
                                onDeleteEncrypted = { pendingVaultDelete = it },
                                onMigrateLegacy = { viewModel.migrateLegacyHidden(it) },
                                onUnhideLegacy = { viewModel.unhideLegacyItem(it) },
                                onDismissMessage = { viewModel.clearVaultMessage() },
                                formatSize = { viewModel.formatFileSize(it) }
                            )
                        } else if (showSettings) {
                            SettingsScreen(
                                currentDecoder = decoderType,
                                currentTheme = themeMode,
                                currentAccent = accent,
                                currentLanguage = AppLocale.getLanguage(context),
                                onDecoderChanged = { viewModel.setDecoderType(it) },
                                onThemeChanged = { viewModel.setThemeMode(it) },
                                onAccentChanged = onAccentChanged,
                                onLanguageChanged = { language ->
                                    AppLocale.setLanguage(context, language)
                                    context.findActivityOrNull()?.recreate()
                                },
                                onOpenEqualizer = { viewModel.openEqualizerSheet() },
                                hasVideoPermission = hasVideoPermission,
                                hasAudioPermission = hasAudioPermission,
                                isScanning = isScanning,
                                onRequestPermission = { requestMediaPermissions(includeAudio = true) },
                                onRescan = { viewModel.refreshLibrary() },
                                onExportBackup = { backupExportLauncher.launch("noor-player-backup.json") },
                                onImportBackup = { backupImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                onClearCache = {
                                    exportScope.launch {
                                        withContext(Dispatchers.IO) {
                                            context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                                        }
                                        Toast.makeText(context, context.getString(R.string.cache_cleared), Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        } else when (currentTab) {
                            MXNavTab.HOME -> NoorHomeScreen(
                                videos = allVideos,
                                audio = allAudio,
                                homeSections = homeSections,
                                hasVideoPermission = hasVideoPermission,
                                isScanning = isScanning,
                                onPlayVideo = { viewModel.playMedia(it) },
                                onPlayAudio = { viewModel.playMedia(it) },
                                onOpenStreams = {
                                    currentTab = MXNavTab.LIBRARY
                                    librarySection = LibrarySection.STREAMS
                                },
                                onOpenVault = {
                                    if (isVaultUnlocked) showVault = true else viewModel.openVaultPinDialog()
                                },
                                onOpenSettings = { showSettings = true },
                                onOpenCast = { showCastSheet = true },
                                onRescan = { viewModel.refreshLibrary() },
                                onRequestPermission = { requestMediaPermissions(includeAudio = true) },
                                onToggleSection = { viewModel.toggleHomeSection(it) },
                                onResetSections = { viewModel.resetHomeSections() },
                                formatTime = { viewModel.formatTimeMs(it) },
                                formatSize = { viewModel.formatFileSize(it) }
                            )

                            MXNavTab.VIDEOS -> AllVideosScreen(
                                videos = filteredVideos,
                                onPlayVideo = { viewModel.playMedia(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onMoveToVault = { viewModel.moveToVault(it) },
                                onOpenInfo = { viewModel.openVideoInfo(it) },
                                onDeleteVideo = { pendingDelete = it },
                                formatTime = { viewModel.formatTimeMs(it) },
                                formatSize = { viewModel.formatFileSize(it) },
                                hasPermission = hasVideoPermission,
                                isScanning = isScanning,
                                onRequestPermission = { requestMediaPermissions(includeAudio = true) },
                                onRescan = { viewModel.refreshLibrary() }
                            )

                            MXNavTab.MUSIC -> AudioPlayerScreen(
                                audioFiles = allAudio,
                                activeAudio = activeMediaItem,
                                isPlaying = isPlaying,
                                currentPosMs = positionMs,
                                durationMs = durationMs,
                                onPlayAudio = { viewModel.playMedia(it) },
                                onTogglePlayPause = { viewModel.togglePlayPause() },
                                onSeek = { viewModel.seekTo(it) },
                                onOpenEqualizer = { viewModel.openEqualizerSheet() },
                                formatTime = { viewModel.formatTimeMs(it) },
                                hasPermission = hasAudioPermission,
                                isScanning = isScanning,
                                onRequestPermission = { requestMediaPermissions(includeAudio = true) },
                                onRescan = { viewModel.refreshLibrary() },
                                playlists = playlists,
                                onCreatePlaylist = { viewModel.createPlaylist(it) },
                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                onAddToPlaylist = { playlistId, mediaId -> viewModel.addToPlaylist(playlistId, mediaId) },
                                onRemoveFromPlaylist = { playlistId, mediaId -> viewModel.removeFromPlaylist(playlistId, mediaId) },
                                onLoadPlaylistSongs = { id, onLoaded -> viewModel.loadPlaylistSongs(id, onLoaded) }
                            )

                            MXNavTab.LIBRARY -> NoorLibraryScreen(
                                section = librarySection,
                                onSectionChange = { librarySection = it },
                                videos = filteredVideos,
                                filteredVideos = filteredVideos,
                                favorites = favoriteVideos,
                                streams = networkStreams,
                                selectedFolder = selectedFolder,
                                hasVideoPermission = hasVideoPermission,
                                isScanning = isScanning,
                                onFolderClick = { viewModel.selectFolder(it) },
                                onFolderBack = { viewModel.selectFolder(null) },
                                onPlayVideo = { viewModel.playMedia(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onMoveToVault = { viewModel.moveToVault(it) },
                                onOpenInfo = { viewModel.openVideoInfo(it) },
                                onDeleteVideo = { pendingDelete = it },
                                onPlayStream = { viewModel.playMedia(it) },
                                onRemoveStream = { viewModel.removeSavedStream(it) },
                                onOpenNetworkStreamDialog = { viewModel.openNetworkStreamDialog() },
                                onOpenVault = {
                                    if (isVaultUnlocked) showVault = true else viewModel.openVaultPinDialog()
                                },
                                onRequestPermission = { requestMediaPermissions(includeAudio = true) },
                                onRescan = { viewModel.refreshLibrary() },
                                formatTime = { viewModel.formatTimeMs(it) },
                                formatSize = { viewModel.formatFileSize(it) }
                            )
                        }
                    }
                }
            }
        }
    }

    // --- OVERLAY DIALOGS & SHEETS ---

    pendingDelete?.let { item ->
        val isStream = item.uri.startsWith("http", true) || item.uri.startsWith("rtsp", true) || item.uri.startsWith("rtmp", true)
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        if (isStream) R.string.delete_confirm_stream_desc else R.string.delete_confirm_desc,
                        item.title
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    executeDelete(viewModel.prepareDelete(item))
                }) {
                    Text(stringResource(R.string.delete_confirm_action), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    pendingVaultDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingVaultDelete = null },
            title = { Text(stringResource(R.string.vault_delete_confirm_title)) },
            text = { Text(stringResource(R.string.vault_delete_confirm_desc, entry.title)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingVaultDelete = null
                    viewModel.deleteVaultEntry(entry)
                }) {
                    Text(stringResource(R.string.delete_confirm_action), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingVaultDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    pendingVaultOriginalDelete?.let { original ->
        AlertDialog(
            onDismissRequest = {
                viewModel.dismissVaultOriginalDelete()
                },
            title = { Text(stringResource(R.string.vault_import_original_title)) },
            text = { Text(stringResource(R.string.vault_import_original_desc, original.title)) },
            confirmButton = {
                TextButton(onClick = {
                    val outcome = viewModel.confirmDeleteVaultOriginal()
                    executeDelete(outcome)
                }) {
                    Text(stringResource(R.string.vault_import_delete_original), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.dismissVaultOriginalDelete()
                }) {
                    Text(stringResource(R.string.vault_import_keep_original))
                }
            }
        )
    }

    if (showInfoModal != null) {
        VideoInfoDialog(
            item = showInfoModal!!,
            formatTime = { viewModel.formatTimeMs(it) },
            formatSize = { viewModel.formatFileSize(it) },
            diagnostics = decoderDiagnostics,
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
            initialEnabled = equalizerEnabled,
            initialGainsDb = equalizerGains,
            onPresetSelected = { preset ->
                viewModel.setEqualizerPreset(preset)
            },
            onEqChanged = { enabled, gains ->
                viewModel.setEqualizer(enabled, gains)
            },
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
            secondarySubtitle = secondarySubtitle,
            subtitleDelayMs = subtitleDelayMs,
            availableAudioTracks = availableAudio,
            selectedAudioTrack = selectedAudio,
            volumePercent = volumePercent,
            onSelectSubtitle = { viewModel.selectSubtitle(it) },
            onSelectSecondarySubtitle = { viewModel.selectSecondarySubtitle(it) },
            onLoadLocalSrt = { name, content -> viewModel.loadLocalSrtFile(name, content) },
            onLoadLocalSubtitleBytes = { name, bytes -> viewModel.loadLocalSubtitleBytes(name, bytes) },
            onAdjustSubtitleDelay = { viewModel.adjustSubtitleDelay(it) },
            onSelectAudioTrack = { viewModel.selectAudioTrack(it) },
            onVolumeChange = { viewModel.setVolume(it) },
            onDismiss = { viewModel.closeAudioSubSheet() }
        )
    }

    if (showVaultPinDialog) {
        PrivateVaultDialog(
            hasPin = hasVaultPin,
            onUnlock = { pin ->
                val check = viewModel.attemptUnlockVault(pin)
                if (check is com.tahadeab.noorplayer.security.PinCheck.Ok) showVault = true
                check
            },
            onCreatePin = { pin, onDone ->
                viewModel.createVaultPin(pin) { ok ->
                    if (ok) showVault = true
                    onDone(ok)
                }
            },
            biometricEnabled = appSettingsState?.vaultBiometricEnabled == true,
            biometricAvailable = biometricAvailable,
            onBiometricUnlock = { promptBiometricUnlock() },
            onBiometricEnabledChange = { viewModel.setVaultBiometricEnabled(it) },
            onDismiss = { viewModel.closeVaultPinDialog() }
        )
    }

    if (showCastSheet) {
        CastSheet(onDismiss = { showCastSheet = false })
    }

    if (showStudyNotes) {
        val media = activeMediaItem
        StudyNotesSheet(
            mediaTitle = media?.title.orEmpty(),
            currentPositionMs = positionMs,
            notes = studyNotes.filter { it.mediaId == media?.id },
            onSeek = { target ->
                viewModel.seekTo(target)
                showStudyNotes = false
            },
            onAddNote = { pos, text ->
                media?.let { viewModel.addStudyNote(it.id, it.title, pos, text) }
            },
            onDeleteNote = { id -> viewModel.deleteStudyNote(id) },
            onExportMarkdown = { exportStudyNotes() },
            onDismiss = { showStudyNotes = false }
        )
    }

    if (showTranscript) {
        TranscriptSheet(
            title = selectedSubtitle?.name ?: activeMediaItem?.title.orEmpty(),
            lines = selectedSubtitle?.srtLines ?: emptyList(),
            delayMs = subtitleDelayMs,
            onSeek = { target ->
                viewModel.seekTo(target)
                showTranscript = false
            },
            onExportSrt = { exportTranscript("SRT") },
            onExportVtt = { exportTranscript("VTT") },
            onDismiss = { showTranscript = false }
        )
    }

    availableUpdate?.let { info ->
        UpdateAvailableDialog(
            info = info,
            currentVersion = updateManager.currentVersion,
            onDismiss = { availableUpdate = null }
        )
    }
}
