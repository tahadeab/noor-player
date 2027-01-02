package com.tahadeab.noorplayer.ui.navigation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tahadeab.noorplayer.AppContainer
import com.tahadeab.noorplayer.AppViewModelFactory
import com.tahadeab.noorplayer.BuildConfig
import com.tahadeab.noorplayer.MainActivity
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.db.VaultEntryEntity
import com.tahadeab.noorplayer.data.model.DecoderType
import com.tahadeab.noorplayer.data.update.VersionUtils
import com.tahadeab.noorplayer.playback.decoder.FfmpegDecoderSupport
import com.tahadeab.noorplayer.playback.subtitles.SubtitleParser
import com.tahadeab.noorplayer.security.MediaTagSync
import com.tahadeab.noorplayer.security.PendingMediaTagSync
import com.tahadeab.noorplayer.security.PinCheck
import com.tahadeab.noorplayer.study.StudyNotesExporter
import com.tahadeab.noorplayer.ui.components.AudioSubtitleSelectorSheet
import com.tahadeab.noorplayer.ui.components.AudioTagEditorDialog
import com.tahadeab.noorplayer.ui.components.CastSheet
import com.tahadeab.noorplayer.ui.components.EqualizerSheet
import com.tahadeab.noorplayer.ui.components.NetworkStreamDialog
import com.tahadeab.noorplayer.ui.components.NoorBottomBar
import com.tahadeab.noorplayer.ui.components.NoorMiniPlayerBar
import com.tahadeab.noorplayer.ui.components.NoorNavTab
import com.tahadeab.noorplayer.ui.components.NoorNavigationRail
import com.tahadeab.noorplayer.ui.components.NoorTopBar
import com.tahadeab.noorplayer.ui.components.PlaybackSpeedSheet
import com.tahadeab.noorplayer.ui.components.PrivateVaultDialog
import com.tahadeab.noorplayer.ui.components.SleepTimerSheet
import com.tahadeab.noorplayer.ui.components.StudyNotesSheet
import com.tahadeab.noorplayer.ui.components.TranscriptSheet
import com.tahadeab.noorplayer.ui.components.UpdateAvailableDialog
import com.tahadeab.noorplayer.ui.components.VideoInfoDialog
import com.tahadeab.noorplayer.ui.screens.AllVideosScreen
import com.tahadeab.noorplayer.ui.screens.AudioPlayerScreen
import com.tahadeab.noorplayer.ui.screens.FolderDetailScreen
import com.tahadeab.noorplayer.ui.screens.LibrarySection
import com.tahadeab.noorplayer.ui.screens.NoorHomeScreen
import com.tahadeab.noorplayer.ui.screens.NoorLibraryScreen
import com.tahadeab.noorplayer.ui.screens.NowPlayingScreen
import com.tahadeab.noorplayer.ui.screens.PrivateVaultScreen
import com.tahadeab.noorplayer.ui.screens.SettingsScreen
import com.tahadeab.noorplayer.ui.screens.VideoPlayerActivityScreen
import com.tahadeab.noorplayer.ui.theme.NoorAccent
import com.tahadeab.noorplayer.ui.theme.NoorAppearance
import com.tahadeab.noorplayer.ui.viewmodel.DeleteOutcome
import com.tahadeab.noorplayer.ui.viewmodel.LibraryViewModel
import com.tahadeab.noorplayer.ui.viewmodel.PlayerViewModel
import com.tahadeab.noorplayer.ui.viewmodel.SettingsViewModel
import com.tahadeab.noorplayer.ui.viewmodel.VaultViewModel
import com.tahadeab.noorplayer.util.findActivityOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val REQUEST_MEDIA = 1002

/** Route table for the single-activity NavHost. */
object Routes {
    const val HOME = "home"
    const val VIDEOS = "videos"
    const val MUSIC = "music"
    const val LIBRARY = "library"
    const val STREAMS = "streams"
    const val FOLDER = "folder/{folder}"
    const val SETTINGS = "settings"
    const val VAULT = "vault"
    const val PLAYER = "player"

    const val LIBRARY_PATTERN = "library?section={section}"

    fun library(section: LibrarySection): String = "library?section=${section.name}"
    fun folder(name: String): String = "folder/${Uri.encode(name)}"
}

/**
 * App shell: owns the NavHost, top/bottom chrome, permission/lifecycle effects and modal
 * orchestration. Business logic lives in the four focused ViewModels.
 */
@Composable
fun NoorApp(
    container: AppContainer,
    settingsViewModel: SettingsViewModel,
    onAccentChanged: (NoorAccent) -> Unit = settingsViewModel::setAccent,
    inPipMode: Boolean = false,
    onTogglePip: () -> Unit = {},
    onAutoPipChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val factory = remember(container) { AppViewModelFactory(container) }
    val libraryViewModel: LibraryViewModel = viewModel(factory = factory)
    val playerViewModel: PlayerViewModel = viewModel(factory = factory)
    val vaultViewModel: VaultViewModel = viewModel(factory = factory)

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isPlayerRoute = currentRoute == Routes.PLAYER

    val deleteCancelledText = stringResource(R.string.delete_cancelled)
    val deleteFailedText = stringResource(R.string.delete_failed)

    // --- Permission callback ---
    DisposableEffect(libraryViewModel) {
        val host = context.findActivityOrNull() as? MainActivity
        host?.mediaPermissionResultCallback = { libraryViewModel.refreshLibrary() }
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

    // Rescan device media on resume; lock the vault when the app goes to background.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) libraryViewModel.refreshLibrary()
            if (event == Lifecycle.Event.ON_STOP) vaultViewModel.lockVault()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // --- Collected state (lifecycle-aware) ---
    val allVideos by libraryViewModel.allVideos.collectAsStateWithLifecycle()
    val allAudio by libraryViewModel.allAudio.collectAsStateWithLifecycle()
    val networkStreams by libraryViewModel.networkStreams.collectAsStateWithLifecycle()
    val filteredVideos by libraryViewModel.filteredVideos.collectAsStateWithLifecycle()
    val searchQuery by libraryViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFolder by libraryViewModel.selectedFolderName.collectAsStateWithLifecycle()
    val isScanning by libraryViewModel.isScanning.collectAsStateWithLifecycle()
    val hasVideoPermission by libraryViewModel.hasVideoPermission.collectAsStateWithLifecycle()
    val hasAudioPermission by libraryViewModel.hasAudioPermission.collectAsStateWithLifecycle()
    val favoriteVideos by libraryViewModel.favoriteVideos.collectAsStateWithLifecycle()
    val homeSections by libraryViewModel.homeSections.collectAsStateWithLifecycle()
    val playlists by libraryViewModel.playlists.collectAsStateWithLifecycle()
    val sortOption by libraryViewModel.sortOption.collectAsStateWithLifecycle()

    val activeMediaItem by playerViewModel.currentMediaItem.collectAsStateWithLifecycle()
    val queue by playerViewModel.queue.collectAsStateWithLifecycle()
    val backgroundAudioPlay by playerViewModel.backgroundAudioPlay.collectAsStateWithLifecycle()
    val controller by playerViewModel.controller.collectAsStateWithLifecycle()
    val isPlaying by playerViewModel.isPlaying.collectAsStateWithLifecycle()
    val isBuffering by playerViewModel.isBuffering.collectAsStateWithLifecycle()
    val playbackError by playerViewModel.playbackError.collectAsStateWithLifecycle()
    val positionMs by playerViewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val durationMs by playerViewModel.durationMs.collectAsStateWithLifecycle()
    val speed by playerViewModel.playbackSpeed.collectAsStateWithLifecycle()
    val decoderType by playerViewModel.decoderType.collectAsStateWithLifecycle()
    val aspectRatio by playerViewModel.aspectRatio.collectAsStateWithLifecycle()
    val volumePercent by playerViewModel.volumePercent.collectAsStateWithLifecycle()
    val brightnessPercent by playerViewModel.brightnessPercent.collectAsStateWithLifecycle()
    val isScreenLocked by playerViewModel.isScreenLocked.collectAsStateWithLifecycle()
    val availableSubtitles by playerViewModel.availableSubtitles.collectAsStateWithLifecycle()
    val selectedSubtitle by playerViewModel.selectedSubtitle.collectAsStateWithLifecycle()
    val secondarySubtitle by playerViewModel.secondarySubtitle.collectAsStateWithLifecycle()
    val subtitleDelayMs by playerViewModel.subtitleDelayMs.collectAsStateWithLifecycle()
    val availableAudio by playerViewModel.availableAudioTracks.collectAsStateWithLifecycle()
    val selectedAudio by playerViewModel.selectedAudioTrack.collectAsStateWithLifecycle()
    val equalizerPreset by playerViewModel.equalizerPreset.collectAsStateWithLifecycle()
    val equalizerEnabled by playerViewModel.equalizerEnabled.collectAsStateWithLifecycle()
    val equalizerGains by playerViewModel.equalizerGainsDb.collectAsStateWithLifecycle()
    val embeddedCueText by playerViewModel.embeddedCueText.collectAsStateWithLifecycle()
    val decoderDiagnostics by playerViewModel.decoderDiagnostics.collectAsStateWithLifecycle()
    val showInfoModal by playerViewModel.showInfoModal.collectAsStateWithLifecycle()
    val showNetworkStreamDialog by playerViewModel.showNetworkStreamDialog.collectAsStateWithLifecycle()
    val showEqualizerSheet by playerViewModel.showEqualizerSheet.collectAsStateWithLifecycle()
    val showPlaybackSpeedSheet by playerViewModel.showPlaybackSpeedSheet.collectAsStateWithLifecycle()
    val showAudioSubSheet by playerViewModel.showAudioSubSheet.collectAsStateWithLifecycle()
    val studyNotes by playerViewModel.studyNotes.collectAsStateWithLifecycle()
    val skipSilenceEnabled by playerViewModel.skipSilenceEnabled.collectAsStateWithLifecycle()
    val abLoopState by playerViewModel.abLoopState.collectAsStateWithLifecycle()
    val sleepTimerRemainingMs by playerViewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()
    val playbackPitch by playerViewModel.playbackPitch.collectAsStateWithLifecycle()
    val equalizerPreampDb by playerViewModel.equalizerPreampDb.collectAsStateWithLifecycle()
    val bassBoostStrength by playerViewModel.bassBoostStrength.collectAsStateWithLifecycle()
    val virtualizerStrength by playerViewModel.virtualizerStrength.collectAsStateWithLifecycle()
    val audioDelayMs by playerViewModel.audioDelayMs.collectAsStateWithLifecycle()
    val autoFrameRate by settingsViewModel.autoFrameRate.collectAsStateWithLifecycle()
    val crossfadeSeconds by settingsViewModel.crossfadeSeconds.collectAsStateWithLifecycle()
    val aiModels by settingsViewModel.models.collectAsStateWithLifecycle()
    val pomodoroState by playerViewModel.pomodoroState.collectAsStateWithLifecycle()
    val pomodoroAutoPause by playerViewModel.pomodoroAutoPause.collectAsStateWithLifecycle()
    val tagEditorItem by playerViewModel.tagEditorItem.collectAsStateWithLifecycle()
    val transcriptionProgress by playerViewModel.transcriptionProgress.collectAsStateWithLifecycle()
    val sleepTimerEndOfTrack by playerViewModel.sleepTimerEndOfTrack.collectAsStateWithLifecycle()
    val showSleepTimerSheet by playerViewModel.showSleepTimerSheet.collectAsStateWithLifecycle()

    val isVaultUnlocked by vaultViewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val hasVaultPin by vaultViewModel.hasVaultPin.collectAsStateWithLifecycle()
    val vaultEntries by vaultViewModel.vaultEntries.collectAsStateWithLifecycle()
    val vaultMedia by vaultViewModel.vaultMedia.collectAsStateWithLifecycle()
    val vaultMessage by vaultViewModel.vaultMessage.collectAsStateWithLifecycle()
    val pendingVaultOriginalDelete by vaultViewModel.pendingVaultOriginalDelete.collectAsStateWithLifecycle()
    val showVaultPinDialog by vaultViewModel.showVaultPinDialog.collectAsStateWithLifecycle()

    val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()
    val accent by settingsViewModel.accent.collectAsStateWithLifecycle()
    val language by settingsViewModel.language.collectAsStateWithLifecycle()
    val availableUpdate by settingsViewModel.availableUpdate.collectAsStateWithLifecycle()
    val checkingUpdates by settingsViewModel.checkingUpdates.collectAsStateWithLifecycle()
    val updateMessage by settingsViewModel.updateMessage.collectAsStateWithLifecycle()

    var isSearchMode by remember { mutableStateOf(false) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<MediaItemEntity?>(null) }
    var pendingVaultDelete by remember { mutableStateOf<VaultEntryEntity?>(null) }
    var showCastSheet by remember { mutableStateOf(false) }
    var showTranscript by remember { mutableStateOf(false) }
    var showStudyNotes by remember { mutableStateOf(false) }

    val activeVideo = activeMediaItem?.takeIf { it.isVideo }
    val activeAudio = activeMediaItem?.takeIf { !it.isVideo }
    val routeBase = currentRoute?.substringBefore("?")
    val isNestedRoute = routeBase in setOf(Routes.FOLDER, Routes.SETTINGS, Routes.VAULT, Routes.STREAMS)
    val hideBottomBar = routeBase in setOf(Routes.SETTINGS, Routes.VAULT, Routes.STREAMS, Routes.FOLDER)
    val showMiniPlayer = !isPlayerRoute && !showNowPlaying && activeAudio != null &&
        routeBase !in setOf(Routes.SETTINGS, Routes.VAULT, Routes.STREAMS)
    val libraryArg = backStackEntry?.arguments?.getString("section")
    val librarySection = when {
        routeBase == Routes.STREAMS -> LibrarySection.STREAMS
        libraryArg != null -> runCatching { LibrarySection.valueOf(libraryArg) }.getOrDefault(LibrarySection.FOLDERS)
        else -> LibrarySection.FOLDERS
    }

    // Close Now Playing automatically when audio stops being the active media.
    LaunchedEffect(activeMediaItem?.id, activeMediaItem?.isVideo) {
        val media = activeMediaItem
        if (media == null || media.isVideo) showNowPlaying = false
    }

    // Auto-open the fullscreen player route for video playback and leave it when playback closes.
    LaunchedEffect(activeVideo?.id) {
        if (activeVideo != null && currentRoute != Routes.PLAYER) {
            navController.navigate(Routes.PLAYER) { launchSingleTop = true }
        }
    }
    LaunchedEffect(currentRoute, activeVideo) {
        if (currentRoute == Routes.PLAYER && activeVideo == null) {
            if (navController.previousBackStackEntry != null) navController.popBackStack()
            else navController.navigate(Routes.HOME) { popUpTo(Routes.HOME) { inclusive = true } }
        }
    }

    // Auto-PiP hint while video is actively playing.
    LaunchedEffect(activeVideo != null, isPlaying) {
        onAutoPipChanged(activeVideo != null && isPlaying)
    }

    val biometricAvailable = remember {
        runCatching {
            BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
    }

    fun openVault() {
        if (isVaultUnlocked) {
            navController.navigate(Routes.VAULT) { launchSingleTop = true }
        } else {
            vaultViewModel.openVaultPinDialog()
        }
    }

    fun navigateTab(tab: NoorNavTab) {
        isSearchMode = false
        libraryViewModel.updateSearchQuery("")
        if (routeBase == Routes.VAULT) vaultViewModel.lockVault()
        if (tab != NoorNavTab.LIBRARY) libraryViewModel.selectFolder(null)
        val target = when (tab) {
            NoorNavTab.HOME -> Routes.HOME
            NoorNavTab.VIDEOS -> Routes.VIDEOS
            NoorNavTab.MUSIC -> Routes.MUSIC
            NoorNavTab.LIBRARY -> Routes.library(LibrarySection.FOLDERS)
        }
        if (routeBase == target.substringBefore("?") && (tab != NoorNavTab.LIBRARY || librarySection == LibrarySection.FOLDERS)) return
        navController.navigate(target) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Block screenshots / recents previews while the unlocked vault is on screen.
    val vaultOpen = routeBase == Routes.VAULT && isVaultUnlocked
    val hostActivity = context.findActivityOrNull() as? MainActivity
    DisposableEffect(vaultOpen) {
        if (vaultOpen) {
            hostActivity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            hostActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose { hostActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    // --- System-confirmed deletion launcher ---
    var pendingSystemDelete by remember { mutableStateOf<Pair<MediaItemEntity, String?>?>(null) }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val pending = pendingSystemDelete
        pendingSystemDelete = null
        if (pending != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                libraryViewModel.onDeleteConfirmed(pending.first, pending.second)
                playerViewModel.closeIfActive(pending.first.id)
            } else {
                libraryViewModel.onDeleteCancelled()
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
            is DeleteOutcome.Done -> {
                playerViewModel.closeIfActive(outcome.item.id)
            }
            is DeleteOutcome.Failed -> {
                Toast.makeText(context, deleteFailedText, Toast.LENGTH_SHORT).show()
            }
            else -> Unit
        }
    }

    // --- Backup, export and update side effects ---
    val exportScope = rememberCoroutineScope()
    val transcriptSavedTemplate = stringResource(R.string.transcript_exported)
    val studyExportTemplate = stringResource(R.string.study_exported)
    val studyExportFailed = stringResource(R.string.study_export_failed)
    val transcriptFailedText = stringResource(R.string.transcript_export_failed)

    val backupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            exportScope.launch {
                val ok = runCatching {
                    val json = settingsViewModel.exportBackupJson()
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
                val ok = if (text != null) runCatching { settingsViewModel.importBackupJson(text) }.getOrDefault(false) else false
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

    // --- Audio tag MediaStore write-request flow ---
    var pendingTagSync by remember { mutableStateOf<PendingMediaTagSync?>(null) }
    val tagSyncLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val pending = pendingTagSync
        pendingTagSync = null
        if (pending != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                exportScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        MediaTagSync.applyDirect(
                            context, pending.uriString, pending.title, pending.artist, pending.album
                        )
                    }
                    Toast.makeText(
                        context,
                        context.getString(
                            if (ok) R.string.audio_tags_media_store_synced else R.string.audio_tags_failed
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                Toast.makeText(
                    context, context.getString(R.string.audio_tags_media_store_prompt), Toast.LENGTH_SHORT
                ).show()
            }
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
    LaunchedEffect(Unit) {
        settingsViewModel.checkForUpdate(manual = false)
    }

    fun promptBiometricUnlock() {
        val activity = context.findActivityOrNull() as? FragmentActivity ?: return
        if (!biometricAvailable) return
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    vaultViewModel.unlockVaultWithBiometric()
                    navController.navigate(Routes.VAULT) { launchSingleTop = true }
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

    // Exit search mode with back before letting the NavHost pop.
    BackHandler(enabled = isSearchMode) {
        isSearchMode = false
        libraryViewModel.updateSearchQuery("")
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wideLayout = maxWidth >= 840.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = if (isPlayerRoute) WindowInsets(0) else WindowInsets.safeDrawing,
            topBar = {
                if (!isPlayerRoute) {
                    NoorTopBar(
                        title = when (routeBase) {
                            Routes.VAULT -> stringResource(R.string.title_vault)
                            Routes.SETTINGS -> stringResource(R.string.settings_screen_title)
                            Routes.HOME -> stringResource(R.string.app_name)
                            Routes.VIDEOS -> stringResource(R.string.nav_videos)
                            Routes.MUSIC -> stringResource(R.string.title_music)
                            Routes.FOLDER -> selectedFolder ?: stringResource(R.string.library_folders)
                            Routes.STREAMS -> stringResource(R.string.title_streams)
                            else -> when (librarySection) {
                                LibrarySection.FOLDERS -> selectedFolder ?: stringResource(R.string.library_folders)
                                LibrarySection.STREAMS -> stringResource(R.string.title_streams)
                                LibrarySection.FAVORITES -> stringResource(R.string.library_favorites)
                                LibrarySection.VAULT -> stringResource(R.string.title_vault)
                            }
                        },
                        subtitle = when (routeBase) {
                            Routes.VAULT -> pluralStringResource(R.plurals.count_private_items, vaultMedia.size, vaultMedia.size)
                            Routes.SETTINGS -> stringResource(R.string.subtitle_player_preferences)
                            Routes.HOME -> stringResource(R.string.home_subtitle, allVideos.size, allAudio.size)
                            Routes.VIDEOS -> pluralStringResource(R.plurals.count_videos, filteredVideos.size, filteredVideos.size)
                            Routes.MUSIC -> pluralStringResource(R.plurals.count_tracks, allAudio.size, allAudio.size)
                            Routes.FOLDER -> pluralStringResource(R.plurals.count_in_folder, filteredVideos.size, filteredVideos.size)
                            else -> when {
                                librarySection == LibrarySection.FOLDERS && selectedFolder != null ->
                                    pluralStringResource(R.plurals.count_in_folder, filteredVideos.size, filteredVideos.size)
                                !hasVideoPermission && librarySection == LibrarySection.FOLDERS ->
                                    stringResource(R.string.library_permission_missing)
                                else -> stringResource(
                                    R.string.subtitle_folders_root,
                                    allVideos.size,
                                    allVideos.map { it.folderName }.distinct().size
                                )
                            }
                        },
                        searchQuery = searchQuery,
                        onSearchQueryChange = { libraryViewModel.updateSearchQuery(it) },
                        isSearchMode = isSearchMode,
                        onSearchModeChange = { active ->
                            isSearchMode = active
                            if (!active) libraryViewModel.updateSearchQuery("")
                        },
                        onOpenNetworkStream = { playerViewModel.openNetworkStreamDialog() },
                        onOpenVault = { openVault() },
                        onOpenSettings = {
                            isSearchMode = false
                            libraryViewModel.updateSearchQuery("")
                            if (routeBase == Routes.VAULT) vaultViewModel.lockVault()
                            navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                        },
                        onOpenEqualizer = { playerViewModel.openEqualizerSheet() },
                        onOpenCast = { showCastSheet = true },
                        sortOption = sortOption,
                        onSortOptionSelected = { libraryViewModel.setSortOption(it) },
                        showSearchAction = routeBase != Routes.SETTINGS,
                        showSettingsAction = routeBase != Routes.SETTINGS,
                        showVaultAction = routeBase != Routes.SETTINGS,
                        onBackClick = if (isNestedRoute) {
                            {
                                if (isSearchMode) {
                                    isSearchMode = false
                                    libraryViewModel.updateSearchQuery("")
                                }
                                if (routeBase == Routes.FOLDER) libraryViewModel.selectFolder(null)
                                if (routeBase == Routes.VAULT) vaultViewModel.lockVault()
                                if (!navController.popBackStack()) {
                                    navController.navigate(Routes.HOME) { launchSingleTop = true }
                                }
                            }
                        } else null
                    )
                }
            },
            bottomBar = {
                if (!isPlayerRoute && !showNowPlaying) {
                    androidx.compose.foundation.layout.Column {
                        if (showMiniPlayer && activeAudio != null) {
                            NoorMiniPlayerBar(
                                item = activeAudio,
                                isPlaying = isPlaying,
                                currentPosMs = positionMs,
                                durationMs = durationMs,
                                onTogglePlayPause = { playerViewModel.togglePlayPause() },
                                onNext = { playerViewModel.skipNext(allAudio) },
                                onExpand = { showNowPlaying = true }
                            )
                        }
                        if (!wideLayout && !hideBottomBar) {
                            NoorBottomBar(currentTab = tabForRoute(routeBase), onTabSelected = { navigateTab(it) })
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (wideLayout && !isPlayerRoute) {
                    NoorNavigationRail(
                        currentTab = tabForRoute(routeBase),
                        onTabSelected = { navigateTab(it) },
                        modifier = Modifier.width(88.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    NavHost(navController = navController, startDestination = Routes.HOME) {
                        composable(Routes.HOME) {
                            NoorHomeScreen(
                                videos = allVideos,
                                audio = allAudio,
                                homeSections = homeSections,
                                hasVideoPermission = hasVideoPermission,
                                isScanning = isScanning,
                                onPlayVideo = { playerViewModel.playMedia(it) },
                                onPlayAudio = { playerViewModel.playMedia(it) },
                                onOpenStreams = { navController.navigate(Routes.STREAMS) { launchSingleTop = true } },
                                onOpenVault = { openVault() },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                                onOpenCast = { showCastSheet = true },
                                onRescan = { libraryViewModel.refreshLibrary() },
                                onRequestPermission = { requestMediaPermissions(includeAudio = true) },
                                onToggleSection = { libraryViewModel.toggleHomeSection(it) },
                                onResetSections = { libraryViewModel.resetHomeSections() },
                                formatTime = { libraryViewModel.formatTimeMs(it) },
                                formatSize = { libraryViewModel.formatFileSize(it) }
                            )
                        }
                        composable(Routes.VIDEOS) {
                            AllVideosScreen(
                                videos = filteredVideos,
                                onPlayVideo = { playerViewModel.playMedia(it) },
                                onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
                                onMoveToVault = { vaultViewModel.moveToVault(it) },
                                onOpenInfo = { playerViewModel.openVideoInfo(it) },
                                onDeleteVideo = { pendingDelete = it },
                                formatTime = { libraryViewModel.formatTimeMs(it) },
                                formatSize = { libraryViewModel.formatFileSize(it) },
                                hasPermission = hasVideoPermission,
                                isScanning = isScanning,
                                onRequestPermission = { requestMediaPermissions(includeAudio = true) },
                                onRescan = { libraryViewModel.refreshLibrary() }
                            )
                        }
                        composable(Routes.MUSIC) {
                            AudioPlayerScreen(
                                audioFiles = allAudio,
                                activeAudio = activeMediaItem,
                                isPlaying = isPlaying,
                                currentPosMs = positionMs,
                                durationMs = durationMs,
                                onPlayAudio = { playerViewModel.playMedia(it) },
                                onTogglePlayPause = { playerViewModel.togglePlayPause() },
                                onSeek = { playerViewModel.seekTo(it) },
                                onOpenEqualizer = { playerViewModel.openEqualizerSheet() },
                                formatTime = { libraryViewModel.formatTimeMs(it) },
                                hasPermission = hasAudioPermission,
                                isScanning = isScanning,
                                onRequestPermission = { requestMediaPermissions(includeAudio = true) },
                                onRescan = { libraryViewModel.refreshLibrary() },
                                playlists = playlists,
                                onCreatePlaylist = { libraryViewModel.createPlaylist(it) },
                                onDeletePlaylist = { libraryViewModel.deletePlaylist(it) },
                                onAddToPlaylist = { playlistId, mediaId -> libraryViewModel.addToPlaylist(playlistId, mediaId) },
                                onRemoveFromPlaylist = { playlistId, mediaId -> libraryViewModel.removeFromPlaylist(playlistId, mediaId) },
                                onLoadPlaylistSongs = { id, onLoaded -> libraryViewModel.loadPlaylistSongs(id, onLoaded) },
                                onOpenNowPlaying = { showNowPlaying = true },
                                onPlayNext = { playerViewModel.playNext(it) },
                                onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
                                onOpenTrackInfo = { playerViewModel.openVideoInfo(it) },
                                onEditTags = { playerViewModel.openAudioTagEditor(it) }
                            )
                        }
                        libraryDestination(
                            route = Routes.LIBRARY_PATTERN,
                            sectionResolver = { arg ->
                                arg?.let { runCatching { LibrarySection.valueOf(it) }.getOrDefault(LibrarySection.FOLDERS) }
                                    ?: LibrarySection.FOLDERS
                            },
                            sectionArg = true
                        ) { section ->
                            LibraryContent(
                                section = section,
                                libraryViewModel = libraryViewModel,
                                playerViewModel = playerViewModel,
                                vaultViewModel = vaultViewModel,
                                navController = navController,
                                openVault = { openVault() },
                                requestPermission = { requestMediaPermissions(includeAudio = true) },
                                onDeleteVideo = { pendingDelete = it }
                            )
                        }
                        composable(Routes.STREAMS) {
                            LibraryContent(
                                section = LibrarySection.STREAMS,
                                libraryViewModel = libraryViewModel,
                                playerViewModel = playerViewModel,
                                vaultViewModel = vaultViewModel,
                                navController = navController,
                                openVault = { openVault() },
                                requestPermission = { requestMediaPermissions(includeAudio = true) },
                                onDeleteVideo = { pendingDelete = it }
                            )
                        }
                        composable(
                            route = Routes.FOLDER,
                            arguments = listOf(navArgument("folder") { type = NavType.StringType })
                        ) { entry ->
                            val folderName = entry.arguments?.getString("folder") ?: selectedFolder.orEmpty()
                            FolderDetailScreen(
                                folderName = folderName,
                                videos = filteredVideos,
                                onPlayVideo = { playerViewModel.playMedia(it) },
                                onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
                                onMoveToVault = { vaultViewModel.moveToVault(it) },
                                onOpenInfo = { playerViewModel.openVideoInfo(it) },
                                onDeleteVideo = { pendingDelete = it },
                                formatTime = { libraryViewModel.formatTimeMs(it) },
                                formatSize = { libraryViewModel.formatFileSize(it) }
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                currentDecoder = decoderType,
                                currentTheme = themeMode,
                                currentAccent = accent,
                                currentLanguage = language,
                                onDecoderChanged = {
                                    playerViewModel.setDecoderType(it)
                                    settingsViewModel.setDefaultDecoder(it)
                                },
                                onThemeChanged = { settingsViewModel.setThemeMode(it) },
                                onAccentChanged = { chosen ->
                                    settingsViewModel.setAccent(chosen)
                                    onAccentChanged(chosen)
                                },
                                onLanguageChanged = { chosen ->
                                    settingsViewModel.setLanguage(chosen)
                                    context.findActivityOrNull()?.recreate()
                                },
                                onOpenEqualizer = { playerViewModel.openEqualizerSheet() },
                                hasVideoPermission = hasVideoPermission,
                                hasAudioPermission = hasAudioPermission,
                                isScanning = isScanning,
                                onRequestPermission = { requestMediaPermissions(includeAudio = true) },
                                onRescan = { libraryViewModel.refreshLibrary() },
                                onExportBackup = { backupExportLauncher.launch("noor-player-backup.json") },
                                onImportBackup = { backupImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                                onClearCache = {
                                    settingsViewModel.clearCache {
                                        Toast.makeText(context, context.getString(R.string.cache_cleared), Toast.LENGTH_SHORT).show()
                                    }
                                },
                                updateManager = settingsViewModel.updateManager,
                                checkingUpdates = checkingUpdates,
                                updateMessage = updateMessage,
                                availableUpdate = availableUpdate,
                                onCheckForUpdate = { settingsViewModel.checkForUpdate(manual = true) },
                                onDismissUpdate = { settingsViewModel.dismissAvailableUpdate() },
                                ffmpegAvailable = FfmpegDecoderSupport.isAvailable(),
                                autoFrameRate = autoFrameRate,
                                onAutoFrameRateChanged = { enabled ->
                                    settingsViewModel.setAutoFrameRate(enabled)
                                    playerViewModel.setAutoFrameRate(enabled)
                                },
                                crossfadeSeconds = crossfadeSeconds,
                                onCrossfadeChanged = { seconds ->
                                    settingsViewModel.setCrossfadeSeconds(seconds)
                                    playerViewModel.setCrossfadeSeconds(seconds)
                                },
                                models = aiModels,
                                onImportModel = { uri ->
                                    settingsViewModel.importModel(uri) { ok, name ->
                                        val msg = if (ok) {
                                            context.getString(R.string.ai_models_imported, name.orEmpty())
                                        } else {
                                            context.getString(R.string.ai_models_import_failed)
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }
                                },
                                onDeleteModel = { id ->
                                    settingsViewModel.deleteModel(id) { ok ->
                                        if (ok) {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.ai_models_deleted),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            )
                        }
                        composable(Routes.VAULT) {
                            DisposableEffect(Unit) {
                                onDispose { vaultViewModel.lockVault() }
                            }
                            PrivateVaultScreen(
                                encryptedItems = vaultEntries,
                                legacyItems = vaultMedia,
                                isUnlocked = isVaultUnlocked,
                                hasPin = hasVaultPin,
                                message = vaultMessage,
                                onOpenPinDialog = { vaultViewModel.openVaultPinDialog() },
                                onLockVault = {
                                    vaultViewModel.lockVault()
                                    navController.popBackStack()
                                },
                                onPlayEncrypted = { playerViewModel.playVaultEntry(it) },
                                onPlayLegacy = { playerViewModel.playMedia(it) },
                                onExportEncrypted = { vaultViewModel.exportVaultEntry(it) },
                                onDeleteEncrypted = { pendingVaultDelete = it },
                                onMigrateLegacy = { vaultViewModel.migrateLegacyHidden(it) },
                                onUnhideLegacy = { vaultViewModel.unhideLegacyItem(it) },
                                onDismissMessage = { vaultViewModel.clearVaultMessage() },
                                formatSize = { libraryViewModel.formatFileSize(it) }
                            )
                        }
                        composable(Routes.PLAYER) {
                            val media = activeMediaItem
                            if (media != null && media.isVideo) {
                                VideoPlayerActivityScreen(
                                    mediaItem = media,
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
                                    onTogglePlayPause = { playerViewModel.togglePlayPause() },
                                    onSeek = { playerViewModel.seekTo(it) },
                                    onSeekByOffset = { playerViewModel.seekByOffset(it) },
                                    onToggleDecoder = {
                                        val next = when (decoderType) {
                                            DecoderType.HW_PLUS -> DecoderType.HW
                                            DecoderType.HW -> DecoderType.SW
                                            DecoderType.SW -> if (FfmpegDecoderSupport.isAvailable()) {
                                                DecoderType.FFMPEG
                                            } else {
                                                DecoderType.HW_PLUS
                                            }
                                            DecoderType.FFMPEG -> DecoderType.HW_PLUS
                                        }
                                        playerViewModel.setDecoderType(next)
                                    },
                                    onCycleAspectRatio = { playerViewModel.cycleAspectRatio() },
                                    onSpeedSelected = { playerViewModel.setPlaybackSpeed(it) },
                                    onOpenSpeedSheet = { playerViewModel.openPlaybackSpeedSheet() },
                                    onVolumeChanged = { playerViewModel.setVolume(it) },
                                    onBrightnessChanged = { playerViewModel.setBrightness(it) },
                                    onToggleLock = { playerViewModel.toggleScreenLock() },
                                    onOpenAudioSubSheet = { playerViewModel.openAudioSubSheet() },
                                    onOpenEqualizer = { playerViewModel.openEqualizerSheet() },
                                    onOpenInfo = { playerViewModel.openVideoInfo(media) },
                                    onTogglePip = onTogglePip,
                                    backgroundAudioPlay = backgroundAudioPlay,
                                    onToggleBackgroundAudio = { playerViewModel.toggleBackgroundAudioPlay() },
                                    skipSilenceEnabled = skipSilenceEnabled,
                                    onToggleSkipSilence = { playerViewModel.toggleSkipSilence() },
                                    abLoopState = abLoopState,
                                    onCycleAbLoop = { playerViewModel.cycleAbLoop() },
                                    sleepTimerRemainingMs = sleepTimerRemainingMs,
                                    sleepTimerEndOfTrack = sleepTimerEndOfTrack,
                                    onOpenSleepTimer = { playerViewModel.openSleepTimerSheet() },
                                    onBack = { playerViewModel.closePlayer() },
                                    formatTime = { libraryViewModel.formatTimeMs(it) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-screen Now Playing overlay for audio playback.
        val nowPlayingItem = activeAudio
        if (showNowPlaying && nowPlayingItem != null) {
            val freshItem = allAudio.firstOrNull { it.id == nowPlayingItem.id } ?: nowPlayingItem
            NowPlayingScreen(
                item = freshItem,
                isPlaying = isPlaying,
                currentPosMs = positionMs,
                durationMs = durationMs,
                queue = queue,
                audioFiles = allAudio,
                formatTime = { libraryViewModel.formatTimeMs(it) },
                onTogglePlayPause = { playerViewModel.togglePlayPause() },
                onSeek = { playerViewModel.seekTo(it) },
                onOpenEqualizer = { playerViewModel.openEqualizerSheet() },
                onPlayAudio = { playerViewModel.playMedia(it) },
                onPlayNextTrack = { playerViewModel.playQueued(it) },
                onClearQueue = { playerViewModel.clearQueue() },
                onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
                onDismiss = { showNowPlaying = false },
                skipSilenceEnabled = skipSilenceEnabled,
                onToggleSkipSilence = { playerViewModel.toggleSkipSilence() },
                abLoopState = abLoopState,
                onCycleAbLoop = { playerViewModel.cycleAbLoop() },
                sleepTimerRemainingMs = sleepTimerRemainingMs,
                sleepTimerEndOfTrack = sleepTimerEndOfTrack,
                onOpenSleepTimer = { playerViewModel.openSleepTimerSheet() },
                onMoveQueueItem = { from, to -> playerViewModel.moveQueueItem(from, to) },
                onRemoveQueueItem = { item -> playerViewModel.removeFromQueue(item) },
                onSaveQueueAsPlaylist = { name -> playerViewModel.saveQueueAsPlaylist(name) }
            )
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
                    executeDelete(libraryViewModel.prepareDelete(item))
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
                    vaultViewModel.deleteVaultEntry(entry) { removedId -> playerViewModel.closeIfActive(removedId) }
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
            onDismissRequest = { vaultViewModel.dismissVaultOriginalDelete() },
            title = { Text(stringResource(R.string.vault_import_original_title)) },
            text = { Text(stringResource(R.string.vault_import_original_desc, original.title)) },
            confirmButton = {
                TextButton(onClick = {
                    val pending = vaultViewModel.takeVaultOriginalDelete()
                    if (pending != null) {
                        executeDelete(libraryViewModel.prepareDelete(pending.first, pending.second))
                    }
                }) {
                    Text(stringResource(R.string.vault_import_delete_original), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { vaultViewModel.dismissVaultOriginalDelete() }) {
                    Text(stringResource(R.string.vault_import_keep_original))
                }
            }
        )
    }

    showInfoModal?.let { item ->
        VideoInfoDialog(
            item = item,
            formatTime = { libraryViewModel.formatTimeMs(it) },
            formatSize = { libraryViewModel.formatFileSize(it) },
            diagnostics = decoderDiagnostics,
            onDismiss = { playerViewModel.closeVideoInfo() }
        )
    }

    if (showNetworkStreamDialog) {
        NetworkStreamDialog(
            onPlayStream = { url, title -> playerViewModel.playNetworkStream(url, title) },
            onDismiss = { playerViewModel.closeNetworkStreamDialog() }
        )
    }

    if (showEqualizerSheet) {
        EqualizerSheet(
            activePreset = equalizerPreset,
            initialEnabled = equalizerEnabled,
            initialGainsDb = equalizerGains,
            initialPreampDb = equalizerPreampDb,
            initialBassBoost = bassBoostStrength,
            initialVirtualizer = virtualizerStrength,
            onPresetSelected = { preset -> playerViewModel.setEqualizerPreset(preset) },
            onEqChanged = { enabled, gains, preamp -> playerViewModel.setEqualizer(enabled, gains, preamp) },
            onPreampChanged = { playerViewModel.setEqualizerPreamp(it) },
            onBassBoostChanged = { playerViewModel.setBassBoostStrength(it) },
            onVirtualizerChanged = { playerViewModel.setVirtualizerStrength(it) },
            onDismiss = { playerViewModel.closeEqualizerSheet() }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            remainingMs = sleepTimerRemainingMs,
            endOfTrack = sleepTimerEndOfTrack,
            onSelect = { playerViewModel.setSleepTimer(it) },
            onDismiss = { playerViewModel.closeSleepTimerSheet() }
        )
    }

    if (showPlaybackSpeedSheet) {
        PlaybackSpeedSheet(
            currentSpeed = speed,
            onSpeedSelected = { playerViewModel.setPlaybackSpeed(it) },
            currentPitch = playbackPitch,
            onPitchSelected = { playerViewModel.setPlaybackPitch(it) },
            onDismiss = { playerViewModel.closePlaybackSpeedSheet() }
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
            audioDelayMs = audioDelayMs,
            onSelectSubtitle = { playerViewModel.selectSubtitle(it) },
            onSelectSecondarySubtitle = { playerViewModel.selectSecondarySubtitle(it) },
            onLoadLocalSrt = { name, content -> playerViewModel.loadLocalSrtFile(name, content) },
            onLoadLocalSubtitleBytes = { name, bytes -> playerViewModel.loadLocalSubtitleBytes(name, bytes) },
            onAdjustSubtitleDelay = { playerViewModel.adjustSubtitleDelay(it) },
            onSelectAudioTrack = { playerViewModel.selectAudioTrack(it) },
            onVolumeChange = { playerViewModel.setVolume(it) },
            onAudioDelayChange = { playerViewModel.setAudioDelay(it) },
            onDismiss = { playerViewModel.closeAudioSubSheet() }
        )
    }

    if (showVaultPinDialog) {
        PrivateVaultDialog(
            hasPin = hasVaultPin,
            onUnlock = { pin ->
                val check = vaultViewModel.attemptUnlockVault(pin)
                if (check is PinCheck.Ok) {
                    navController.navigate(Routes.VAULT) { launchSingleTop = true }
                }
                check
            },
            onCreatePin = { pin, onDone ->
                vaultViewModel.createVaultPin(pin) { ok ->
                    if (ok) navController.navigate(Routes.VAULT) { launchSingleTop = true }
                    onDone(ok)
                }
            },
            biometricEnabled = container.vaultSession.isUnlocked.value || false,
            biometricAvailable = biometricAvailable,
            onBiometricUnlock = { promptBiometricUnlock() },
            onBiometricEnabledChange = { vaultViewModel.setVaultBiometricEnabled(it) },
            onDismiss = { vaultViewModel.closeVaultPinDialog() }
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
                playerViewModel.seekTo(target)
                showStudyNotes = false
            },
            onAddNote = { pos, text ->
                media?.let { playerViewModel.addStudyNote(it.id, it.title, pos, text) }
            },
            onDeleteNote = { id -> playerViewModel.deleteStudyNote(id) },
            onExportMarkdown = { exportStudyNotes() },
            pomodoroState = pomodoroState,
            pomodoroAutoPause = pomodoroAutoPause,
            onPomodoroPreset = { playerViewModel.setPomodoroPreset(it) },
            onPomodoroStart = { playerViewModel.startPomodoro() },
            onPomodoroPause = { playerViewModel.pausePomodoro() },
            onPomodoroReset = { playerViewModel.resetPomodoro() },
            onPomodoroAutoPauseChanged = { playerViewModel.setPomodoroAutoPause(it) },
            onDismiss = { showStudyNotes = false }
        )
    }

    tagEditorItem?.let { item ->
        AudioTagEditorDialog(
            item = item,
            onSave = { title, artist, album ->
                playerViewModel.updateAudioTags(item, title, artist, album) { pending ->
                    if (pending != null) {
                        pendingTagSync = pending
                        runCatching {
                            tagSyncLauncher.launch(
                                IntentSenderRequest.Builder(pending.sender).build()
                            )
                        }.onFailure {
                            pendingTagSync = null
                            Toast.makeText(
                                context,
                                context.getString(R.string.audio_tags_media_store_prompt),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else {
                        Toast.makeText(
                            context,
                            context.getString(R.string.audio_tags_saved),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onDismiss = { playerViewModel.closeAudioTagEditor() }
        )
    }

    if (showTranscript) {
        TranscriptSheet(
            title = selectedSubtitle?.name ?: activeMediaItem?.title.orEmpty(),
            lines = selectedSubtitle?.srtLines ?: emptyList(),
            delayMs = subtitleDelayMs,
            onSeek = { target ->
                playerViewModel.seekTo(target)
                showTranscript = false
            },
            onExportSrt = { exportTranscript("SRT") },
            onExportVtt = { exportTranscript("VTT") },
            isTranscribing = transcriptionProgress != null,
            transcriptionProgress = transcriptionProgress,
            onTranscribe = {
                val unavailableText = context.getString(R.string.transcript_pcm_unavailable)
                val extractionFailedText = context.getString(R.string.transcript_extraction_failed)
                playerViewModel.transcribeActiveAudio(
                    onSuccess = { file ->
                        val content = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
                        playerViewModel.loadLocalSrtFile(file.name, content)
                        Toast.makeText(
                            context,
                            context.getString(R.string.transcript_saved_loaded, file.name),
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    onError = { error ->
                        Toast.makeText(
                            context,
                            if (error.message == "ON_DEVICE_SPEECH_UNAVAILABLE") unavailableText
                            else extractionFailedText,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
            },
            onCancelTranscribe = {
                playerViewModel.cancelTranscription()
                Toast.makeText(
                    context,
                    context.getString(R.string.transcript_cancelled),
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDismiss = { showTranscript = false }
        )
    }

    availableUpdate?.let { info ->
        UpdateAvailableDialog(
            info = info,
            currentVersion = settingsViewModel.updateManager.currentVersion,
            onDismiss = { settingsViewModel.dismissAvailableUpdate() }
        )
    }
}

private fun tabForRoute(routeBase: String?): NoorNavTab = when (routeBase) {
    Routes.VIDEOS -> NoorNavTab.VIDEOS
    Routes.MUSIC -> NoorNavTab.MUSIC
    Routes.LIBRARY, Routes.STREAMS, Routes.FOLDER -> NoorNavTab.LIBRARY
    else -> NoorNavTab.HOME
}

private fun NavGraphBuilder.libraryDestination(
    route: String,
    sectionResolver: (String?) -> LibrarySection,
    sectionArg: Boolean,
    content: @Composable (LibrarySection) -> Unit
) {
    composable(
        route = route,
        arguments = listOf(
            navArgument("section") {
                type = NavType.StringType
                defaultValue = LibrarySection.FOLDERS.name
                nullable = true
            }
        )
    ) { entry ->
        content(sectionResolver(entry.arguments?.getString("section")))
    }
}

@Composable
private fun LibraryContent(
    section: LibrarySection,
    libraryViewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    vaultViewModel: VaultViewModel,
    navController: NavHostController,
    openVault: () -> Unit,
    requestPermission: () -> Unit,
    onDeleteVideo: (MediaItemEntity) -> Unit
) {
    val context = LocalContext.current
    val videos by libraryViewModel.allVideos.collectAsStateWithLifecycle()
    val filteredVideos by libraryViewModel.filteredVideos.collectAsStateWithLifecycle()
    val favorites by libraryViewModel.favoriteVideos.collectAsStateWithLifecycle()
    val streams by libraryViewModel.networkStreams.collectAsStateWithLifecycle()
    val selectedFolder by libraryViewModel.selectedFolderName.collectAsStateWithLifecycle()
    val hasVideoPermission by libraryViewModel.hasVideoPermission.collectAsStateWithLifecycle()
    val isScanning by libraryViewModel.isScanning.collectAsStateWithLifecycle()

    NoorLibraryScreen(
        section = section,
        onSectionChange = { entry ->
            if (entry == LibrarySection.STREAMS) {
                navController.navigate(Routes.STREAMS) { launchSingleTop = true }
            } else {
                navController.navigate(Routes.library(entry)) { launchSingleTop = true }
            }
        },
        videos = videos,
        filteredVideos = filteredVideos,
        favorites = favorites,
        streams = streams,
        selectedFolder = selectedFolder,
        hasVideoPermission = hasVideoPermission,
        isScanning = isScanning,
        onFolderClick = { folder ->
            libraryViewModel.selectFolder(folder)
            navController.navigate(Routes.folder(folder))
        },
        onFolderBack = { navController.popBackStack() },
        onPlayVideo = { playerViewModel.playMedia(it) },
        onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
        onMoveToVault = { vaultViewModel.moveToVault(it) },
        onOpenInfo = { playerViewModel.openVideoInfo(it) },
        onDeleteVideo = onDeleteVideo,
        onPlayStream = { playerViewModel.playMedia(it) },
        onRemoveStream = { libraryViewModel.removeSavedStream(it) },
        onOpenNetworkStreamDialog = { playerViewModel.openNetworkStreamDialog() },
        onPlayUrl = { url, title -> playerViewModel.playNetworkStream(url, title) },
        onOpenVault = openVault,
        onRequestPermission = requestPermission,
        onRescan = { libraryViewModel.refreshLibrary() },
        formatTime = { libraryViewModel.formatTimeMs(it) },
        formatSize = { libraryViewModel.formatFileSize(it) }
    )
}
