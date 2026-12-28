package com.example.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import android.os.Bundle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.data.db.AppSettingsEntity
import com.example.data.db.MediaItemEntity
import com.example.data.model.AspectRatioType
import com.example.data.model.AudioTrackInfo
import com.example.data.model.DecoderType
import com.example.data.model.MXThemeMode
import com.example.data.model.SubtitleTrack
import com.example.data.repository.MediaRepository
import com.example.playback.PlaybackService
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MXPlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MediaRepository(application)

    private data class PendingPlay(val item: MediaItemEntity, val startPosMs: Long)

    // --- MediaSession connection (single playback engine lives in PlaybackService) ---
    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var pendingPlay: PendingPlay? = null

    private val controllerListener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            _isPlaying.value = playing
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _isBuffering.value = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_ENDED) {
                _isPlaying.value = false
                _controller.value?.seekTo(0L)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _playbackError.value = error.localizedMessage ?: getApplication<Application>().getString(com.example.R.string.player_playback_error_default)
            _isBuffering.value = false
        }
    }

    private fun connectToPlaybackService() {
        val context = getApplication<Application>()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            val c = runCatching { future.get() }.getOrNull() ?: return@addListener
            c.addListener(controllerListener)
            _controller.value = c
            applyEqToController(c)
            // Apply any play request that arrived before the service connected.
            pendingPlay?.let { pending ->
                pendingPlay = null
                startPlaybackOnController(c, pending.item, pending.startPosMs)
            }
        }, MoreExecutors.directExecutor())
    }

    private fun startPlaybackOnController(c: MediaController, item: MediaItemEntity, startPosMs: Long) {
        _playbackError.value = null
        _isBuffering.value = true
        c.setMediaItem(
            MediaItem.Builder()
                .setMediaId(item.id)
                .setUri(item.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(item.title).build())
                .build()
        )
        c.prepare()
        if (startPosMs > 0L) c.seekTo(startPosMs)
        c.setPlaybackSpeed(_playbackSpeed.value)
        applyBoostToController(c, _volumePercent.value)
        applyEqToController(c)
        c.play()
    }

    private fun applyBoostToController(c: MediaController, percent: Int) {
        runCatching {
            val args = Bundle().apply { putInt(PlaybackService.KEY_BOOST_PERCENT, percent) }
            c.sendCustomCommand(SessionCommand(PlaybackService.COMMAND_SET_BOOST, Bundle.EMPTY), args)
        }
    }

    private fun applyEqToController(c: MediaController) {
        runCatching {
            val args = Bundle().apply {
                putBoolean(PlaybackService.KEY_EQ_ENABLED, _equalizerEnabled.value)
                putFloatArray(PlaybackService.KEY_EQ_GAINS, _equalizerGainsDb.value)
            }
            c.sendCustomCommand(SessionCommand(PlaybackService.COMMAND_SET_EQ, Bundle.EMPTY), args)
        }
    }

    /** Applies real equalizer band gains (dB, 5 bands) to the active audio session. */
    fun setEqualizer(enabled: Boolean, gainsDb: FloatArray) {
        _equalizerEnabled.value = enabled
        _equalizerGainsDb.value = if (gainsDb.size == 5) gainsDb.copyOf() else FloatArray(5)
        _controller.value?.let { applyEqToController(it) }
    }

    override fun onCleared() {
        _controller.value?.removeListener(controllerListener)
        _controller.value = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onCleared()
    }

    /** Applies a change to the persisted settings row without overwriting other fields. */
    private fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        viewModelScope.launch {
            val current = repository.appSettings.filterNotNull().first()
            repository.updateSettings(transform(current))
        }
    }

    val allVideos: StateFlow<List<MediaItemEntity>> = repository.allVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAudio: StateFlow<List<MediaItemEntity>> = repository.allAudio
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultMedia: StateFlow<List<MediaItemEntity>> = repository.vaultMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val networkStreams: StateFlow<List<MediaItemEntity>> = repository.networkStreams
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _hasVideoPermission = MutableStateFlow(false)
    val hasVideoPermission: StateFlow<Boolean> = _hasVideoPermission.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    val appSettings: StateFlow<AppSettingsEntity?> = repository.appSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Search and Filter State
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedFolderName = MutableStateFlow<String?>(null)
    val selectedFolderName = _selectedFolderName.asStateFlow()

    // Sort option: "date" (newest first), "name", "size", "duration"
    private val _sortOption = MutableStateFlow("date")
    val sortOption: StateFlow<String> = _sortOption.asStateFlow()

    val filteredVideos: StateFlow<List<MediaItemEntity>> = combine(
        allVideos,
        searchQuery,
        selectedFolderName,
        sortOption
    ) { videos, query, folder, sort ->
        val filtered = videos.filter { video ->
            val matchesFolder = folder == null || video.folderName == folder
            val matchesQuery = query.isBlank() || video.title.contains(query, ignoreCase = true)
            matchesFolder && matchesQuery
        }
        when (sort) {
            "name" -> filtered.sortedBy { it.title.lowercase(Locale.ROOT) }
            "size" -> filtered.sortedByDescending { it.fileSize }
            "duration" -> filtered.sortedByDescending { it.durationMs }
            else -> filtered.sortedByDescending { it.dateAdded }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active Playback State
    private val _currentMediaItem = MutableStateFlow<MediaItemEntity?>(null)
    val currentMediaItem: StateFlow<MediaItemEntity?> = _currentMediaItem.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(1000L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private var lastPersistAtMs = 0L

    private val _decoderType = MutableStateFlow(DecoderType.HW_PLUS)
    val decoderType: StateFlow<DecoderType> = _decoderType.asStateFlow()

    private val _aspectRatio = MutableStateFlow(AspectRatioType.FIT)
    val aspectRatio: StateFlow<AspectRatioType> = _aspectRatio.asStateFlow()

    // HUD & Gestures
    private val _volumePercent = MutableStateFlow(100) // 0 - 200%
    val volumePercent: StateFlow<Int> = _volumePercent.asStateFlow()

    private val _brightnessPercent = MutableStateFlow(0.7f) // 0.0 - 1.0
    val brightnessPercent: StateFlow<Float> = _brightnessPercent.asStateFlow()

    private val _isScreenLocked = MutableStateFlow(false)
    val isScreenLocked: StateFlow<Boolean> = _isScreenLocked.asStateFlow()

    // Subtitles & Multi-Audio
    private val _availableSubtitles = MutableStateFlow<List<SubtitleTrack>>(emptyList())
    val availableSubtitles: StateFlow<List<SubtitleTrack>> = _availableSubtitles.asStateFlow()

    private val _selectedSubtitle = MutableStateFlow<SubtitleTrack?>(null)
    val selectedSubtitle: StateFlow<SubtitleTrack?> = _selectedSubtitle.asStateFlow()

    private val _subtitleDelayMs = MutableStateFlow(0L)
    val subtitleDelayMs: StateFlow<Long> = _subtitleDelayMs.asStateFlow()

    private val _availableAudioTracks = MutableStateFlow<List<AudioTrackInfo>>(emptyList())
    val availableAudioTracks: StateFlow<List<AudioTrackInfo>> = _availableAudioTracks.asStateFlow()

    private val _selectedAudioTrack = MutableStateFlow<AudioTrackInfo?>(null)
    val selectedAudioTrack: StateFlow<AudioTrackInfo?> = _selectedAudioTrack.asStateFlow()

    // Equalizer & Vault
    private val _equalizerPreset = MutableStateFlow("Flat")
    val equalizerPreset: StateFlow<String> = _equalizerPreset.asStateFlow()

    private val _equalizerEnabled = MutableStateFlow(true)
    val equalizerEnabled: StateFlow<Boolean> = _equalizerEnabled.asStateFlow()

    private val _equalizerGainsDb = MutableStateFlow(FloatArray(5))
    val equalizerGainsDb: StateFlow<FloatArray> = _equalizerGainsDb.asStateFlow()

    private val _isVaultUnlocked = MutableStateFlow(false)
    val isVaultUnlocked: StateFlow<Boolean> = _isVaultUnlocked.asStateFlow()

    // Modals & Dialogs UI State
    private val _showInfoModal = MutableStateFlow<MediaItemEntity?>(null)
    val showInfoModal: StateFlow<MediaItemEntity?> = _showInfoModal.asStateFlow()

    private val _showNetworkStreamDialog = MutableStateFlow(false)
    val showNetworkStreamDialog: StateFlow<Boolean> = _showNetworkStreamDialog.asStateFlow()

    private val _showEqualizerSheet = MutableStateFlow(false)
    val showEqualizerSheet: StateFlow<Boolean> = _showEqualizerSheet.asStateFlow()

    private val _showPlaybackSpeedSheet = MutableStateFlow(false)
    val showPlaybackSpeedSheet: StateFlow<Boolean> = _showPlaybackSpeedSheet.asStateFlow()

    private val _showAudioSubSheet = MutableStateFlow(false)
    val showAudioSubSheet: StateFlow<Boolean> = _showAudioSubSheet.asStateFlow()

    private val _showVaultPinDialog = MutableStateFlow(false)
    val showVaultPinDialog: StateFlow<Boolean> = _showVaultPinDialog.asStateFlow()

    // Theme Mode
    private val _themeMode = MutableStateFlow(MXThemeMode.DARK)
    val themeMode: StateFlow<MXThemeMode> = _themeMode.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFolder(folderName: String?) {
        _selectedFolderName.value = folderName
    }

    fun setSortOption(option: String) {
        _sortOption.value = option
    }

    fun playMedia(item: MediaItemEntity) {
        _currentMediaItem.value = item
        val startPos = if (item.durationMs > 0 && item.lastPositionMs >= item.durationMs - 3000L) {
            0L
        } else {
            item.lastPositionMs
        }
        _playbackPositionMs.value = startPos
        _isPlaying.value = true
        _durationMs.value = if (item.durationMs > 0) item.durationMs else 1000L

        // Real media has no fabricated subtitle or audio tracks.
        _availableSubtitles.value = emptyList()
        _selectedSubtitle.value = null
        _availableAudioTracks.value = emptyList()
        _selectedAudioTrack.value = null

        // Hand the item to the shared playback service.
        _playbackError.value = null
        _isBuffering.value = true
        val c = _controller.value
        if (c != null) {
            startPlaybackOnController(c, item, startPos)
        } else {
            pendingPlay = PendingPlay(item, startPos)
        }
    }

    fun togglePlayPause() {
        val c = _controller.value
        if (c == null) {
            _isPlaying.value = !_isPlaying.value
            return
        }
        if (c.isPlaying) c.pause() else c.play()
        _isPlaying.value = !_isPlaying.value
    }

    fun setPlaying(playing: Boolean) {
        val c = _controller.value
        if (c == null) {
            _isPlaying.value = playing
            return
        }
        if (playing) c.play() else c.pause()
        _isPlaying.value = playing
    }

    /** Stops playback, saves the final position and closes the active player screen. */
    fun closePlayer() {
        val c = _controller.value
        val item = _currentMediaItem.value
        val pos = c?.currentPosition?.coerceAtLeast(0L) ?: _playbackPositionMs.value
        if (item != null) {
            viewModelScope.launch {
                repository.updatePlaybackPosition(item.id, pos)
            }
        }
        c?.stop()
        c?.clearMediaItems()
        pendingPlay = null
        _currentMediaItem.value = null
        _isPlaying.value = false
        _isScreenLocked.value = false
        _isBuffering.value = false
        _playbackError.value = null
        _playbackPositionMs.value = 0L
    }

    /** User-initiated seek (slider, double tap, buttons): updates state, engine and storage. */
    fun seekTo(positionMs: Long) {
        val newPos = positionMs.coerceIn(0L, _durationMs.value.coerceAtLeast(1L))
        _playbackPositionMs.value = newPos
        _controller.value?.seekTo(newPos)
        _currentMediaItem.value?.let { item ->
            viewModelScope.launch {
                repository.updatePlaybackPosition(item.id, newPos)
            }
        }
    }

    /** Position report from the UI (e.g. on exit); persists immediately. */
    fun reportPlaybackPosition(positionMs: Long) {
        _playbackPositionMs.value = positionMs
        persistPositionNow(positionMs)
    }

    fun reportDuration(durationMs: Long) {
        if (durationMs > 0L && durationMs != _durationMs.value) {
            _durationMs.value = durationMs
        }
    }

    /** Persist the final position immediately. */
    fun persistPositionNow(positionMs: Long) {
        _playbackPositionMs.value = positionMs
        val item = _currentMediaItem.value ?: return
        viewModelScope.launch {
            repository.updatePlaybackPosition(item.id, positionMs)
        }
    }

    private fun persistPositionThrottled(positionMs: Long) {
        val now = System.currentTimeMillis()
        if (now - lastPersistAtMs >= 2000L) {
            lastPersistAtMs = now
            persistPositionNow(positionMs)
        }
    }

    fun seekByOffset(offsetMs: Long) {
        seekTo(_playbackPositionMs.value + offsetMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed
        _controller.value?.setPlaybackSpeed(speed)
    }

    fun setDecoderType(decoder: DecoderType) {
        _decoderType.value = decoder
        updateSettings { it.copy(defaultDecoder = decoder.name) }
    }

    fun cycleAspectRatio() {
        val next = when (_aspectRatio.value) {
            AspectRatioType.FIT -> AspectRatioType.FILL
            AspectRatioType.FILL -> AspectRatioType.STRETCH
            AspectRatioType.STRETCH -> AspectRatioType.CROP
            AspectRatioType.CROP -> AspectRatioType.RATIO_16_9
            AspectRatioType.RATIO_16_9 -> AspectRatioType.RATIO_4_3
            AspectRatioType.RATIO_4_3 -> AspectRatioType.ORIGINAL
            AspectRatioType.ORIGINAL -> AspectRatioType.FIT
        }
        _aspectRatio.value = next
    }

    fun setVolume(volume: Int) {
        val v = volume.coerceIn(0, 200)
        _volumePercent.value = v
        _controller.value?.let { applyBoostToController(it, v) }
    }

    fun adjustVolumeBy(delta: Int) {
        setVolume(_volumePercent.value + delta)
    }

    fun setBrightness(brightness: Float) {
        _brightnessPercent.value = brightness.coerceIn(0.0f, 1.0f)
    }

    fun adjustBrightnessBy(delta: Float) {
        setBrightness(_brightnessPercent.value + delta)
    }

    fun toggleScreenLock() {
        _isScreenLocked.value = !_isScreenLocked.value
    }

    fun selectSubtitle(track: SubtitleTrack?) {
        _selectedSubtitle.value = track
    }

    fun loadLocalSrtFile(fileName: String, srtContent: String) {
        val lines = parseSrtContent(srtContent)
        if (lines.isEmpty()) return
        val track = SubtitleTrack(
            id = "local_${System.currentTimeMillis()}",
            name = fileName,
            language = "SRT",
            isExternal = true,
            srtLines = lines
        )
        _availableSubtitles.value = _availableSubtitles.value + track
        _selectedSubtitle.value = track
    }

    private fun parseSrtContent(content: String): List<com.example.data.model.SrtLine> {
        val result = mutableListOf<com.example.data.model.SrtLine>()
        try {
            val blocks = content.replace("\r\n", "\n").split(Regex("\\n\\s*\\n"))
            for (block in blocks) {
                val parts = block.trim().split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                if (parts.size >= 3) {
                    val timeParts = parts[1].split("-->")
                    if (timeParts.size == 2) {
                        val startMs = parseSrtTimestamp(timeParts[0].trim())
                        val endMs = parseSrtTimestamp(timeParts[1].trim())
                        val text = parts.subList(2, parts.size).joinToString(" ")
                        if (startMs >= 0 && endMs > startMs) {
                            result.add(com.example.data.model.SrtLine(startMs, endMs, text))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }

    private fun parseSrtTimestamp(timestamp: String): Long {
        return try {
            val clean = timestamp.replace(',', '.')
            val parts = clean.split(":")
            val hours = parts[0].toLong()
            val minutes = parts[1].toLong()
            val secMs = parts[2].split(".")
            val seconds = secMs[0].toLong()
            val millis = secMs.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLong() ?: 0L
            (hours * 3600 + minutes * 60 + seconds) * 1000 + millis
        } catch (e: Exception) {
            -1L
        }
    }

    fun adjustSubtitleDelay(deltaMs: Long) {
        _subtitleDelayMs.value += deltaMs
    }

    fun selectAudioTrack(track: AudioTrackInfo?) {
        _selectedAudioTrack.value = track
    }

    fun setEqualizerPreset(preset: String) {
        _equalizerPreset.value = preset
        updateSettings { it.copy(equalizerPreset = preset) }
    }

    fun toggleFavorite(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(item.id, !item.isFavorite)
        }
    }

    fun moveToVault(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.toggleVaultHidden(item.id, true)
        }
    }

    fun removeFromVault(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.toggleVaultHidden(item.id, false)
        }
    }

    fun deleteMediaItem(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.deleteMedia(item.id)
            if (_currentMediaItem.value?.id == item.id) {
                closePlayer()
            }
        }
    }

    fun removeSavedStream(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.deleteMedia(item.id)
        }
    }

    fun playNetworkStream(url: String, title: String = "") {
        viewModelScope.launch {
            val newItem = repository.addNewMediaStream(
                title = title.ifBlank { getApplication<Application>().getString(com.example.R.string.network_stream) },
                streamUrl = url
            )
            playMedia(newItem)
            _showNetworkStreamDialog.value = false
        }
    }

    fun unlockVault(pin: String): Boolean {
        val settings = appSettings.value
        val correctPin = settings?.vaultPin?.takeIf { it.isNotBlank() } ?: "1234"
        return if (pin == correctPin) {
            _isVaultUnlocked.value = true
            _showVaultPinDialog.value = false
            true
        } else {
            false
        }
    }

    fun lockVault() {
        _isVaultUnlocked.value = false
    }

    fun setThemeMode(mode: MXThemeMode) {
        _themeMode.value = mode
        updateSettings { it.copy(themeMode = mode.name) }
    }

    // Modal Triggers
    fun openVideoInfo(item: MediaItemEntity) { _showInfoModal.value = item }
    fun closeVideoInfo() { _showInfoModal.value = null }

    fun openNetworkStreamDialog() { _showNetworkStreamDialog.value = true }
    fun closeNetworkStreamDialog() { _showNetworkStreamDialog.value = false }

    fun openEqualizerSheet() { _showEqualizerSheet.value = true }
    fun closeEqualizerSheet() { _showEqualizerSheet.value = false }

    fun openPlaybackSpeedSheet() { _showPlaybackSpeedSheet.value = true }
    fun closePlaybackSpeedSheet() { _showPlaybackSpeedSheet.value = false }

    fun openAudioSubSheet() { _showAudioSubSheet.value = true }
    fun closeAudioSubSheet() { _showAudioSubSheet.value = false }

    fun openVaultPinDialog() { _showVaultPinDialog.value = true }
    fun closeVaultPinDialog() { _showVaultPinDialog.value = false }

    fun formatTimeMs(ms: Long): String {
        val totalSecs = (ms / 1000).toInt()
        val hours = totalSecs / 3600
        val mins = (totalSecs % 3600) / 60
        val secs = totalSecs % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return getApplication<Application>().getString(com.example.R.string.unknown_size)
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.1f KB", kb)
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(getApplication(), permission) == PackageManager.PERMISSION_GRANTED

    /** Called whenever permissions may have changed: rescans real device media from MediaStore. */
    fun refreshLibrary() {
        val videoAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val audioAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        _hasVideoPermission.value = videoAllowed
        _hasAudioPermission.value = audioAllowed
        if (!videoAllowed && !audioAllowed) return
        viewModelScope.launch {
            _isScanning.value = true
            withContext(Dispatchers.IO) {
                runCatching { repository.refreshLibrary(videoAllowed, audioAllowed) }
            }
            _isScanning.value = false
        }
    }

    // Declared at the bottom so every StateFlow above is initialised before the init block runs.
    init {
        viewModelScope.launch {
            repository.prepareInitialData()
            refreshLibrary()
        }
        // Restore persisted player preferences (theme, decoder, equalizer preset).
        viewModelScope.launch {
            val settings = repository.appSettings.filterNotNull().first()
            val restoredTheme = when (settings.themeMode) {
                "AMOLED", "AMOLED_BLACK" -> MXThemeMode.AMOLED
                "LIGHT", "LIGHT_BLUE" -> MXThemeMode.LIGHT
                else -> MXThemeMode.DARK
            }
            _themeMode.value = restoredTheme
            DecoderType.entries.firstOrNull { it.name == settings.defaultDecoder }?.let { _decoderType.value = it }
            if (settings.equalizerPreset.isNotBlank()) {
                _equalizerPreset.value = when (settings.equalizerPreset) {
                    "Normal" -> "Flat"
                    else -> settings.equalizerPreset
                }
            }
        }
        connectToPlaybackService()
        // Poll the shared player for position/duration while something is playing or paused.
        viewModelScope.launch {
            while (true) {
                val c = _controller.value
                val item = _currentMediaItem.value
                if (c != null && item != null) {
                    val state = c.playbackState
                    if (state != Player.STATE_IDLE && state != Player.STATE_ENDED) {
                        val pos = c.currentPosition.coerceAtLeast(0L)
                        if (kotlin.math.abs(pos - _playbackPositionMs.value) > 50L) {
                            _playbackPositionMs.value = pos
                        }
                        val d = c.duration
                        if (d > 0L && d != _durationMs.value) _durationMs.value = d
                        if (c.isPlaying) persistPositionThrottled(pos)
                    }
                }
                delay(400)
            }
        }
    }
}
