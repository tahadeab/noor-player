package com.tahadeab.noorplayer.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.tahadeab.noorplayer.data.db.AppSettingsEntity
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.db.VaultEntryEntity
import com.tahadeab.noorplayer.data.model.AspectRatioType
import com.tahadeab.noorplayer.data.model.AudioTrackInfo
import com.tahadeab.noorplayer.data.model.DecoderType
import com.tahadeab.noorplayer.data.model.MXThemeMode
import com.tahadeab.noorplayer.data.model.SrtLine
import com.tahadeab.noorplayer.data.model.SubtitleTrack
import com.tahadeab.noorplayer.data.repository.MediaRepository
import com.tahadeab.noorplayer.playback.DecoderDiagnosticsState
import com.tahadeab.noorplayer.playback.PlaybackDiagnostics
import com.tahadeab.noorplayer.playback.PlaybackService
import com.tahadeab.noorplayer.playback.subtitles.SubtitleParser
import com.tahadeab.noorplayer.security.MediaDeleter
import com.tahadeab.noorplayer.security.PinCheck
import com.tahadeab.noorplayer.security.VaultRepository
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

sealed interface DeleteOutcome {
    data class NeedsSystemConfirmation(
        val item: MediaItemEntity,
        val sender: IntentSender,
        val vaultEntryId: String? = null
    ) : DeleteOutcome
    data class Done(val item: MediaItemEntity, val vaultEntryId: String? = null) : DeleteOutcome
    data class Failed(val message: String) : DeleteOutcome
    data object Cancelled : DeleteOutcome
}

class MXPlayerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MediaRepository(application)
    private val vaultRepository = VaultRepository(application)

    private data class PendingPlay(val item: MediaItemEntity, val startPosMs: Long)
    private data class TrackRef(val group: Tracks.Group, val trackIndex: Int)

    // --- MediaSession connection (single playback engine lives in PlaybackService) ---
    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _playbackError = MutableStateFlow<String?>(null)
    val playbackError: StateFlow<String?> = _playbackError.asStateFlow()

    val decoderDiagnostics: StateFlow<DecoderDiagnosticsState> = PlaybackDiagnostics.state

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var pendingPlay: PendingPlay? = null
    private var latestSettings: AppSettingsEntity? = null
    private var restoredPreferencesOnce = false

    private val audioRefs = mutableMapOf<String, TrackRef>()
    private val textRefs = mutableMapOf<String, TrackRef>()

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

        override fun onTracksChanged(tracks: Tracks) {
            refreshTrackChoices(tracks)
        }

        override fun onCues(cueGroup: CueGroup) {
            _embeddedCueText.value = cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString("\n")
        }

        override fun onPlayerError(error: PlaybackException) {
            _playbackError.value = error.localizedMessage
                ?: getApplication<Application>().getString(com.tahadeab.noorplayer.R.string.player_playback_error_default)
            _isBuffering.value = false
        }
    }

    private fun refreshTrackChoices(tracks: Tracks) {
        val audio = mutableListOf<AudioTrackInfo>()
        val subs = mutableListOf<SubtitleTrack>()
        var selectedAudioId: String? = null
        var selectedTextId: String? = null
        audioRefs.clear()
        textRefs.clear()
        tracks.groups.forEachIndexed { gi, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (ti in 0 until group.length) {
                        if (!group.isTrackSupported(ti)) continue
                        val fmt = group.getTrackFormat(ti)
                        val id = "a:$gi:$ti"
                        val language = fmt.language ?: ""
                        val name = fmt.label?.takeIf { it.isNotBlank() }
                            ?: language.ifBlank { "Audio ${audio.size + 1}" }
                        val channels = when (fmt.channelCount) {
                            1 -> "Mono 1.0"
                            2 -> "Stereo 2.0"
                            6 -> "5.1"
                            8 -> "7.1"
                            else -> if (fmt.channelCount > 0) "${fmt.channelCount} ch" else ""
                        }
                        val bitrate = if (fmt.bitrate > 0) "${fmt.bitrate / 1000} kbps" else ""
                        val info = AudioTrackInfo(id, name, language, channels, bitRate = bitrate)
                        audio.add(info)
                        audioRefs[id] = TrackRef(group, ti)
                        if (group.isTrackSelected(ti)) selectedAudioId = id
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (ti in 0 until group.length) {
                        if (!group.isTrackSupported(ti)) continue
                        val fmt = group.getTrackFormat(ti)
                        val id = "t:$gi:$ti"
                        val language = fmt.language ?: ""
                        val name = fmt.label?.takeIf { it.isNotBlank() }
                            ?: language.ifBlank { "Subtitle ${subs.size + 1}" }
                        val track = SubtitleTrack(
                            id = id,
                            name = name,
                            language = language.ifBlank { "UND" },
                            isExternal = false,
                            srtLines = emptyList()
                        )
                        subs.add(track)
                        textRefs[id] = TrackRef(group, ti)
                        if (group.isTrackSelected(ti)) selectedTextId = id
                    }
                }
            }
        }
        _availableAudioTracks.value = audio
        _selectedAudioTrack.value = audio.firstOrNull { it.id == selectedAudioId }
        // Keep externally loaded (file/paste) subtitles visible alongside embedded tracks.
        val external = _availableSubtitles.value.filter { it.isExternal }
        _availableSubtitles.value = subs + external
        val selectedExternal = _selectedSubtitle.value?.takeIf { it.isExternal }
        if (selectedExternal != null) {
            _selectedSubtitle.value = selectedExternal
        } else {
            val currentId = selectedTextId ?: _selectedSubtitle.value?.id
            _selectedSubtitle.value = subs.firstOrNull { it.id == currentId }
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
            applyBoostToController(c, _volumePercent.value)
            applyDecoderToController(c, _decoderType.value)
            pendingPlay?.let { pending ->
                pendingPlay = null
                startPlaybackOnController(c, pending.item, pending.startPosMs)
            }
        }, MoreExecutors.directExecutor())
    }

    private fun mediaItemFor(item: MediaItemEntity): MediaItem {
        val builder = MediaItem.Builder()
            .setMediaId(item.id)
            .setUri(item.uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(item.title).build())
        val lower = item.uri.lowercase()
        when {
            lower.contains(".m3u8") -> builder.setMimeType("application/x-mpegURL")
            lower.contains(".mpd") -> builder.setMimeType("application/dash+xml")
            lower.startsWith("rtsp://") -> builder.setMimeType("application/x-rtsp")
            lower.startsWith("rtmp://") -> builder.setMimeType("application/x-rtmp")
            item.id.startsWith("vault_") || lower.startsWith("content://") -> builder.setMimeType(item.mimeType)
        }
        return builder.build()
    }

    private fun startPlaybackOnController(c: MediaController, item: MediaItemEntity, startPosMs: Long) {
        _playbackError.value = null
        _isBuffering.value = true
        PlaybackDiagnostics.resetForNewMedia()
        c.setMediaItem(mediaItemFor(item))
        c.prepare()
        if (startPosMs > 0L) c.seekTo(startPosMs)
        c.setPlaybackSpeed(_playbackSpeed.value)
        applyBoostToController(c, _volumePercent.value)
        applyEqToController(c)
        applyDecoderToController(c, _decoderType.value)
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

    private fun applyDecoderToController(c: MediaController, type: DecoderType) {
        runCatching {
            val args = Bundle().apply { putString(PlaybackService.KEY_DECODER_NAME, type.name) }
            c.sendCustomCommand(SessionCommand(PlaybackService.COMMAND_SET_DECODER, Bundle.EMPTY), args)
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
            val current = latestSettings ?: repository.appSettings.filterNotNull().first()
            val updated = transform(current)
            latestSettings = updated
            repository.updateSettings(updated)
        }
    }

    val allVideos: StateFlow<List<MediaItemEntity>> = repository.allVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAudio: StateFlow<List<MediaItemEntity>> = repository.allAudio
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Legacy hidden items (pre-v1.5 flag) - kept visible in the vault only as a migration list.
    val vaultMedia: StateFlow<List<MediaItemEntity>> = repository.vaultMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val networkStreams: StateFlow<List<MediaItemEntity>> = repository.networkStreams
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appSettings: StateFlow<AppSettingsEntity?> = repository.appSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val playlists: StateFlow<List<com.tahadeab.noorplayer.data.db.PlaylistEntity>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val studyNotes: StateFlow<List<com.tahadeab.noorplayer.data.db.StudyNoteEntity>> = repository.studyNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addStudyNote(mediaId: String, mediaTitle: String, positionMs: Long, note: String) {
        viewModelScope.launch { repository.addStudyNote(mediaId, mediaTitle, positionMs, note) }
    }

    fun deleteStudyNote(id: Long) {
        viewModelScope.launch { repository.deleteStudyNote(id) }
    }

    suspend fun getStudyNotesOnce(): List<com.tahadeab.noorplayer.data.db.StudyNoteEntity> =
        repository.getStudyNotesOnce()

    fun createPlaylist(name: String) {
        viewModelScope.launch { repository.createPlaylist(name) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repository.deletePlaylist(playlistId) }
    }

    fun addToPlaylist(playlistId: Long, mediaId: String) {
        viewModelScope.launch { repository.addToPlaylist(playlistId, mediaId) }
    }

    fun removeFromPlaylist(playlistId: Long, mediaId: String) {
        viewModelScope.launch { repository.removeFromPlaylist(playlistId, mediaId) }
    }

    fun loadPlaylistSongs(playlistId: Long, onLoaded: (List<MediaItemEntity>) -> Unit) {
        viewModelScope.launch {
            onLoaded(repository.getPlaylistMediaOnce(playlistId))
        }
    }

    val hasVaultPin: StateFlow<Boolean> = repository.appSettings
        .map { vaultRepository.isPinConfigured(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val vaultEntries: StateFlow<List<VaultEntryEntity>> = vaultRepository.entries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultPlayable: StateFlow<List<MediaItemEntity>> = vaultRepository.entries
        .map { list -> list.map { it.toPlayable(getApplication()) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _hasVideoPermission = MutableStateFlow(false)
    val hasVideoPermission: StateFlow<Boolean> = _hasVideoPermission.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    // Search and Filter State
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedFolderName = MutableStateFlow<String?>(null)
    val selectedFolderName = _selectedFolderName.asStateFlow()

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

    val favoriteVideos: StateFlow<List<MediaItemEntity>> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
    private val _volumePercent = MutableStateFlow(100)
    val volumePercent: StateFlow<Int> = _volumePercent.asStateFlow()

    private val _brightnessPercent = MutableStateFlow(0.7f)
    val brightnessPercent: StateFlow<Float> = _brightnessPercent.asStateFlow()

    private val _isScreenLocked = MutableStateFlow(false)
    val isScreenLocked: StateFlow<Boolean> = _isScreenLocked.asStateFlow()

    // Subtitles & Multi-Audio
    private val _availableSubtitles = MutableStateFlow<List<SubtitleTrack>>(emptyList())
    val availableSubtitles: StateFlow<List<SubtitleTrack>> = _availableSubtitles.asStateFlow()

    private val _selectedSubtitle = MutableStateFlow<SubtitleTrack?>(null)
    val selectedSubtitle: StateFlow<SubtitleTrack?> = _selectedSubtitle.asStateFlow()

    private val _secondarySubtitle = MutableStateFlow<SubtitleTrack?>(null)
    val secondarySubtitle: StateFlow<SubtitleTrack?> = _secondarySubtitle.asStateFlow()

    private val _subtitleDelayMs = MutableStateFlow(0L)
    val subtitleDelayMs: StateFlow<Long> = _subtitleDelayMs.asStateFlow()

    private val _embeddedCueText = MutableStateFlow("")
    val embeddedCueText: StateFlow<String> = _embeddedCueText.asStateFlow()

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

    private val _vaultMessage = MutableStateFlow<String?>(null)
    val vaultMessage: StateFlow<String?> = _vaultMessage.asStateFlow()

    private val _pendingVaultOriginalDelete = MutableStateFlow<MediaItemEntity?>(null)
    val pendingVaultOriginalDelete: StateFlow<MediaItemEntity?> = _pendingVaultOriginalDelete.asStateFlow()
    private var pendingVaultEntryId: String? = null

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
        if (item.id.startsWith("vault_") && !_isVaultUnlocked.value) return
        _currentMediaItem.value = item
        val startPos = if (item.durationMs > 0 && item.lastPositionMs >= item.durationMs - 3000L) 0L else item.lastPositionMs
        _playbackPositionMs.value = startPos
        _isPlaying.value = true
        _durationMs.value = if (item.durationMs > 0) item.durationMs else 1000L

        _availableSubtitles.value = emptyList()
        _selectedSubtitle.value = null
        _secondarySubtitle.value = null
        _embeddedCueText.value = ""
        _availableAudioTracks.value = emptyList()
        _selectedAudioTrack.value = null
        _subtitleDelayMs.value = 0L
        audioRefs.clear()
        textRefs.clear()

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

    fun closePlayer() {
        val c = _controller.value
        val item = _currentMediaItem.value
        val pos = c?.currentPosition?.coerceAtLeast(0L) ?: _playbackPositionMs.value
        if (item != null && !item.id.startsWith("vault_")) {
            viewModelScope.launch { repository.updatePlaybackPosition(item.id, pos) }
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
        _embeddedCueText.value = ""
    }

    fun seekTo(positionMs: Long) {
        val newPos = positionMs.coerceIn(0L, _durationMs.value.coerceAtLeast(1L))
        _playbackPositionMs.value = newPos
        _controller.value?.seekTo(newPos)
        _currentMediaItem.value?.takeIf { !it.id.startsWith("vault_") }?.let { item ->
            viewModelScope.launch { repository.updatePlaybackPosition(item.id, newPos) }
        }
    }

    fun reportPlaybackPosition(positionMs: Long) {
        _playbackPositionMs.value = positionMs
        persistPositionNow(positionMs)
    }

    fun reportDuration(durationMs: Long) {
        if (durationMs > 0L && durationMs != _durationMs.value) {
            _durationMs.value = durationMs
        }
    }

    fun persistPositionNow(positionMs: Long) {
        _playbackPositionMs.value = positionMs
        val item = _currentMediaItem.value?.takeIf { !it.id.startsWith("vault_") } ?: return
        viewModelScope.launch { repository.updatePlaybackPosition(item.id, positionMs) }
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
        _controller.value?.let { applyDecoderToController(it, decoder) }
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

    /** Chooses a second, independently rendered subtitle track (dual subtitles). */
    fun selectSecondarySubtitle(track: SubtitleTrack?) {
        _secondarySubtitle.value = track
    }

    fun selectSubtitle(track: SubtitleTrack?) {
        _selectedSubtitle.value = track
        val c = _controller.value ?: return
        val params = c.trackSelectionParameters.buildUpon()
        if (track == null || track.isExternal) {
            params.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            if (track == null) {
                params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                _embeddedCueText.value = ""
            } else {
                params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            }
        } else {
            val ref = textRefs[track.id]
            if (ref != null) {
                params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                params.setOverrideForType(TrackSelectionOverride(ref.group.mediaTrackGroup, ref.trackIndex))
            }
        }
        c.trackSelectionParameters = params.build()
    }

    /** Parses external subtitle files off the main thread using the robust Noor parser. */
    fun loadLocalSrtFile(fileName: String, srtContent: String) {
        viewModelScope.launch {
            val lines = withContext(Dispatchers.Default) { SubtitleParser.parse(srtContent, fileName) }
            if (lines.isEmpty()) {
                _vaultMessage.value = "Subtitle file has no valid cues"
                return@launch
            }
            attachExternalSubtitle(fileName, lines)
        }
    }

    fun loadLocalSubtitleBytes(fileName: String, bytes: ByteArray) {
        viewModelScope.launch {
            val lines = withContext(Dispatchers.Default) {
                SubtitleParser.parse(SubtitleParser.decodeBytes(bytes), fileName)
            }
            if (lines.isEmpty()) return@launch
            attachExternalSubtitle(fileName, lines)
        }
    }

    private fun attachExternalSubtitle(fileName: String, lines: List<SrtLine>) {
        val track = SubtitleTrack(
            id = "local_${System.currentTimeMillis()}",
            name = fileName,
            language = when {
                fileName.lowercase().contains("ar") ||
                    lines.any { it.text.any { ch -> ch in '\u0600'..'\u06FF' } } -> "AR"
                else -> "SRT"
            },
            isExternal = true,
            srtLines = lines
        )
        _availableSubtitles.value = _availableSubtitles.value.filterNot { it.isExternal } + track
        _selectedSubtitle.value = track
        _embeddedCueText.value = ""
        _controller.value?.trackSelectionParameters = _controller.value?.trackSelectionParameters
            ?.buildUpon()?.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            ?.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)?.build()
            ?: return
    }

    fun adjustSubtitleDelay(deltaMs: Long) {
        _subtitleDelayMs.value = (_subtitleDelayMs.value + deltaMs).coerceIn(-60_000L, 60_000L)
    }

    fun selectAudioTrack(track: AudioTrackInfo?) {
        _selectedAudioTrack.value = track
        val c = _controller.value ?: return
        val params = c.trackSelectionParameters.buildUpon()
        if (track == null) {
            params.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        } else {
            val ref = audioRefs[track.id] ?: return
            params.setOverrideForType(TrackSelectionOverride(ref.group.mediaTrackGroup, ref.trackIndex))
        }
        c.trackSelectionParameters = params.build()
    }

    fun setEqualizerPreset(preset: String) {
        _equalizerPreset.value = preset
        updateSettings { it.copy(equalizerPreset = preset) }
    }

    fun toggleFavorite(item: MediaItemEntity) {
        viewModelScope.launch { repository.toggleFavorite(item.id, !item.isFavorite) }
    }

    // --- Encrypted vault ---

    /** Saves an encrypted copy of the media file; the original is untouched until the user confirms. */
    fun moveToVault(item: MediaItemEntity) {
        viewModelScope.launch {
            val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
            if (uri == null) {
                _vaultMessage.value = "Cannot read this item"
                return@launch
            }
            _vaultMessage.value = null
            val result = vaultRepository.importFromUri(
                sourceUri = uri,
                title = item.title,
                mimeType = item.mimeType,
                durationMs = item.durationMs,
                isVideo = item.isVideo,
                displayName = item.title
            )
            result.onSuccess { entry ->
                pendingVaultEntryId = entry.id
                _pendingVaultOriginalDelete.value = item
            }.onFailure {
                _vaultMessage.value = "Vault import failed: ${it.message ?: "unknown error"}"
            }
        }
    }

    fun migrateLegacyHidden(item: MediaItemEntity) {
        viewModelScope.launch {
            val result = vaultRepository.importLegacyHidden(item)
            result.onSuccess { entry ->
                pendingVaultEntryId = entry.id
                _pendingVaultOriginalDelete.value = item
            }.onFailure {
                _vaultMessage.value = "Vault migration failed: ${it.message ?: "unknown error"}"
            }
        }
    }

    fun dismissVaultOriginalDelete() {
        val item = _pendingVaultOriginalDelete.value
        _pendingVaultOriginalDelete.value = null
        pendingVaultEntryId = null
        // If a legacy hidden item was migrated and the user keeps the original, it becomes visible again.
        if (item != null && item.isHiddenInVault) {
            viewModelScope.launch { repository.toggleVaultHidden(item.id, false) }
        }
    }

    fun playVaultEntry(entry: VaultEntryEntity) {
        playMedia(entry.toPlayable(getApplication()))
    }

    fun confirmDeleteVaultOriginal(): DeleteOutcome? {
        val item = _pendingVaultOriginalDelete.value ?: return null
        val entryId = pendingVaultEntryId
        _pendingVaultOriginalDelete.value = null
        return prepareDelete(item, entryId)
    }

    /** Restores a vault entry as a decrypted copy in the app's external Movies/Music folder. */
    fun exportVaultEntry(entry: VaultEntryEntity) {
        viewModelScope.launch {
            val base = getApplication<Application>().getExternalFilesDir(if (entry.isVideo) "Movies" else "Music")
            if (base == null) {
                _vaultMessage.value = "External storage unavailable"
                return@launch
            }
            val dir = java.io.File(base, "NoorExports").apply { mkdirs() }
            val outFile = java.io.File(dir, entry.fileName.ifBlank { entry.title })
            val ok = outFile.outputStream().use { out -> vaultRepository.exportTo(entry, out) }
            if (ok) {
                _vaultMessage.value = "Exported to ${outFile.absolutePath}"
            } else {
                outFile.delete()
                _vaultMessage.value = "Export failed"
            }
        }
    }

    fun deleteVaultEntry(entry: VaultEntryEntity, deleteEncryptedFile: Boolean = true) {
        viewModelScope.launch {
            vaultRepository.deleteEntry(entry.id, deleteEncryptedFile)
            if (_currentMediaItem.value?.id == "vault_${entry.id}") closePlayer()
        }
    }

    fun clearVaultMessage() { _vaultMessage.value = null }

    /** Returns a PinCheck synchronously; on success the vault session is unlocked. */
    fun attemptUnlockVault(pin: String): PinCheck {
        val settings = latestSettings ?: appSettings.value
        val check = vaultRepository.verifyPin(settings, pin)
        if (check is PinCheck.Ok) {
            _isVaultUnlocked.value = true
            _showVaultPinDialog.value = false
        }
        return check
    }

    fun createVaultPin(pin: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val settings = latestSettings ?: repository.appSettings.filterNotNull().first()
            val ok = vaultRepository.createPin(settings, pin)
            if (ok) {
                latestSettings = settings.copy(vaultPin = "", vaultPinSalt = "", vaultPinHash = "set")
                _isVaultUnlocked.value = true
                _showVaultPinDialog.value = false
            }
            onDone(ok)
        }
    }

    fun lockVault() {
        _isVaultUnlocked.value = false
    }

    fun setThemeMode(mode: MXThemeMode) {
        _themeMode.value = mode
        updateSettings { it.copy(themeMode = mode.name) }
    }

    /** Persisted home section order/visibility keys (CSV in app_settings.homeSections). */
    val homeSections: StateFlow<List<String>> = repository.appSettings
        .map { settings -> parseHomeSections(settings?.homeSections) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DEFAULT_HOME_SECTIONS)

    fun toggleHomeSection(section: String) {
        updateSettings { settings ->
            val current = parseHomeSections(settings.homeSections).toMutableList()
            if (section in current) current.remove(section) else current.add(section)
            settings.copy(homeSections = current.joinToString(","))
        }
    }

    fun resetHomeSections() {
        updateSettings { it.copy(homeSections = DEFAULT_HOME_SECTIONS.joinToString(",")) }
    }

    private fun parseHomeSections(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return DEFAULT_HOME_SECTIONS
        val valid = raw.split(",").map { it.trim() }.filter { it in DEFAULT_HOME_SECTIONS }
        return if (valid.isEmpty()) DEFAULT_HOME_SECTIONS else valid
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
    /** Biometric unlock is an optional convenience gate on top of the PIN; encryption keys stay in Keystore. */
    fun setVaultBiometricEnabled(enabled: Boolean) {
        updateSettings { it.copy(vaultBiometricEnabled = enabled) }
    }

    fun unlockVaultWithBiometric() {
        _isVaultUnlocked.value = true
        _showVaultPinDialog.value = false
    }

    fun openVaultPinDialog() { _showVaultPinDialog.value = true }
    fun closeVaultPinDialog() { _showVaultPinDialog.value = false }

    // --- Deletion with confirmation ---

    /**
     * Safe deletion flow. Local files on Android 11+ require a system confirmation IntentSender;
     * the database record is only removed after a confirmed result. Non-file entries (saved
     * streams) are removed immediately after this method is called from a confirmed dialog.
     */
    fun prepareDelete(item: MediaItemEntity, vaultEntryId: String? = null): DeleteOutcome {
        val isLocal = MediaDeleter.isLocalMediaUri(item.uri)
        if (!isLocal) {
            viewModelScope.launch {
                repository.deleteMediaRecord(item.id)
                if (_currentMediaItem.value?.id == item.id) closePlayer()
                if (vaultEntryId != null) vaultRepository.markOriginalDeleted(vaultEntryId)
            }
            return DeleteOutcome.Done(item, vaultEntryId)
        }
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
            ?: return DeleteOutcome.Failed("Invalid file URI")
        val sender = MediaDeleter.createDeleteRequest(getApplication(), listOf(uri))
        if (sender != null) return DeleteOutcome.NeedsSystemConfirmation(item, sender, vaultEntryId)
        val deleted = MediaDeleter.deleteDirect(getApplication(), uri)
        return if (deleted) {
            viewModelScope.launch {
                repository.deleteMediaRecord(item.id)
                if (_currentMediaItem.value?.id == item.id) closePlayer()
                if (vaultEntryId != null) vaultRepository.markOriginalDeleted(vaultEntryId)
            }
            DeleteOutcome.Done(item, vaultEntryId)
        } else {
            DeleteOutcome.Failed("The file could not be deleted")
        }
    }

    fun onDeleteConfirmed(item: MediaItemEntity, vaultEntryId: String? = null) {
        viewModelScope.launch {
            repository.deleteMediaRecord(item.id)
            if (_currentMediaItem.value?.id == item.id) closePlayer()
            if (vaultEntryId != null) vaultRepository.markOriginalDeleted(vaultEntryId)
        }
    }

    fun onDeleteCancelled() { /* keep all records and files */ }

    /** Kept for compatibility with existing confirmation dialogs (now routed through prepareDelete). */
    fun deleteMediaItem(item: MediaItemEntity): DeleteOutcome = prepareDelete(item)

    fun unhideLegacyItem(item: MediaItemEntity) {
        viewModelScope.launch { repository.toggleVaultHidden(item.id, false) }
    }

    fun removeSavedStream(item: MediaItemEntity) {
        viewModelScope.launch {
            repository.deleteMediaRecord(item.id)
        }
    }

    fun playNetworkStream(url: String, title: String = "") {
        viewModelScope.launch {
            val newItem = repository.addNewMediaStream(
                title = title.ifBlank { getApplication<Application>().getString(com.tahadeab.noorplayer.R.string.network_stream) },
                streamUrl = url
            )
            playMedia(newItem)
            _showNetworkStreamDialog.value = false
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    suspend fun importBackupJson(json: String): Boolean = repository.importBackupJson(json)

    fun formatTimeMs(ms: Long): String {
        val totalSecs = (ms / 1000).toInt()
        val hours = totalSecs / 3600
        val mins = (totalSecs % 3600) / 60
        val secs = totalSecs % 60
        return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        else String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return getApplication<Application>().getString(com.tahadeab.noorplayer.R.string.unknown_size)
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

    fun refreshLibrary() {
        val videoAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.READ_MEDIA_VIDEO)
        } else hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
        val audioAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.READ_MEDIA_AUDIO)
        } else hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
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

    init {
        viewModelScope.launch {
            repository.prepareInitialData()
            refreshLibrary()
        }
        viewModelScope.launch {
            repository.appSettings.filterNotNull().collect { settings ->
                latestSettings = settings
                if (!restoredPreferencesOnce) {
                    restoredPreferencesOnce = true
                    val restoredTheme = runCatching { MXThemeMode.valueOf(settings.themeMode) }.getOrElse {
                        when (settings.themeMode) {
                            "AMOLED", "AMOLED_BLACK" -> MXThemeMode.AMOLED
                            "LIGHT", "LIGHT_BLUE" -> MXThemeMode.LIGHT
                            else -> MXThemeMode.DARK
                        }
                    }
                    _themeMode.value = restoredTheme
                    DecoderType.entries.firstOrNull { it.name == settings.defaultDecoder }?.let {
                        _decoderType.value = it
                    }
                    if (settings.equalizerPreset.isNotBlank()) {
                        _equalizerPreset.value =
                            if (settings.equalizerPreset == "Normal") "Flat" else settings.equalizerPreset
                    }
                }
            }
        }
        connectToPlaybackService()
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

val DEFAULT_HOME_SECTIONS = listOf(
    "continue_watching",
    "recently_added",
    "continue_listening",
    "quick_actions"
)

fun VaultEntryEntity.toPlayable(context: android.content.Context): MediaItemEntity = MediaItemEntity(
    id = "vault_$id",
    title = title,
    uri = "content://${context.packageName}.vault/$id",
    folderName = "Vault",
    durationMs = durationMs,
    fileSize = sizeBytes,
    resolution = if (isVideo) "Private" else "Audio",
    isVideo = isVideo,
    mimeType = mimeType.ifBlank { if (isVideo) "video/mp4" else "audio/mpeg" },
    isHiddenInVault = true,
    dateAdded = createdAt
)
