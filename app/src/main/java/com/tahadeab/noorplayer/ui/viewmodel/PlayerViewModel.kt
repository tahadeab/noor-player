package com.tahadeab.noorplayer.ui.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Bundle
import com.tahadeab.noorplayer.ai.AudioPcmExtractor
import com.tahadeab.noorplayer.ai.TranscriptionPipeline
import com.tahadeab.noorplayer.ai.UnavailableOnDeviceSpeechRecognizer
import com.tahadeab.noorplayer.playback.CrossfadeOptions
import com.tahadeab.noorplayer.security.MediaTagSync
import com.tahadeab.noorplayer.security.PendingMediaTagSync
import com.tahadeab.noorplayer.study.PomodoroLogic
import com.tahadeab.noorplayer.study.PomodoroPreset
import com.tahadeab.noorplayer.study.PomodoroState
import java.io.File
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
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.AppSettingsEntity
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.db.StudyNoteEntity
import com.tahadeab.noorplayer.data.db.VaultEntryEntity
import com.tahadeab.noorplayer.data.model.AspectRatioType
import com.tahadeab.noorplayer.data.model.AudioTrackInfo
import com.tahadeab.noorplayer.data.model.DecoderType
import com.tahadeab.noorplayer.data.model.SrtLine
import com.tahadeab.noorplayer.data.model.SubtitleTrack
import com.tahadeab.noorplayer.data.repository.MediaRepository
import com.tahadeab.noorplayer.playback.AbLoopLogic
import com.tahadeab.noorplayer.playback.AbLoopState
import com.tahadeab.noorplayer.playback.DecoderDiagnosticsState
import com.tahadeab.noorplayer.playback.PlaybackDiagnostics
import com.tahadeab.noorplayer.playback.PlaybackService
import com.tahadeab.noorplayer.playback.dsp.Biquad
import com.tahadeab.noorplayer.playback.subtitles.SubtitleParser
import com.tahadeab.noorplayer.security.VaultRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns the MediaController connection, playback state, tracks, subtitles (embedded/external/dual),
 * equalizer, volume boost, speed, decoder mode, study notes and the in-player sheets.
 */
class PlayerViewModel(
    application: Application,
    private val repository: MediaRepository,
    private val vaultRepository: VaultRepository,
    private val vaultSession: VaultSession
) : AndroidViewModel(application) {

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
                // Sleep timer set to "end of track": stop here instead of advancing.
                if (_sleepTimerEndOfTrack.value) {
                    _sleepTimerEndOfTrack.value = false
                    sleepTimerJob?.cancel()
                    sleepTimerJob = null
                    _sleepTimerRemainingMs.value = null
                    _isPlaying.value = false
                    _controller.value?.pause()
                    return
                }
                val next = _queue.value.firstOrNull()
                val c = _controller.value
                if (next != null && c != null) {
                    _queue.value = _queue.value.drop(1)
                    _currentMediaItem.value = next
                    _playbackPositionMs.value = 0L
                    _durationMs.value = if (next.durationMs > 0L) next.durationMs else 1000L
                    _isPlaying.value = true
                    startPlaybackOnController(c, next, 0L)
                } else {
                    _isPlaying.value = false
                    c?.seekTo(0L)
                }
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
                ?: getApplication<Application>().getString(R.string.player_playback_error_default)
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
            applySkipSilenceToController(c, _skipSilenceEnabled.value)
            applyPlaybackParamsToController(c)
            applyAudioDelayToController(c, _audioDelayMs.value)
            applyBassBoostToController(c, _bassBoostStrength.value)
            applyVirtualizerToController(c, _virtualizerStrength.value)
            applyAutoFrameRateToController(c, _autoFrameRate.value)
            applyCrossfadeToController(c, _crossfadeSeconds.value)
            pendingPlay?.let { pending ->
                pendingPlay = null
                startPlaybackOnController(c, pending.item, pending.startPosMs)
            }
        }, MoreExecutors.directExecutor())
    }

    private fun mediaItemFor(item: MediaItemEntity): MediaItem {
        val artist = item.artist.ifBlank {
            val idx = item.title.indexOf(" - ")
            if (idx > 0) item.title.substring(0, idx).trim() else ""
        }
        val album = item.album.ifBlank { item.folderName }
        val metadata = MediaMetadata.Builder()
            .setTitle(item.title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setMediaType(
                if (item.isVideo) MediaMetadata.MEDIA_TYPE_VIDEO else MediaMetadata.MEDIA_TYPE_MUSIC
            )
            .build()
        val builder = MediaItem.Builder()
            .setMediaId(item.id)
            .setUri(item.uri)
            .setMediaMetadata(metadata)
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
        applyPlaybackParamsToController(c)
        applyBoostToController(c, _volumePercent.value)
        applyEqToController(c)
        applyDecoderToController(c, _decoderType.value)
        applySkipSilenceToController(c, _skipSilenceEnabled.value)
        applyAudioDelayToController(c, _audioDelayMs.value)
        applyBassBoostToController(c, _bassBoostStrength.value)
        applyVirtualizerToController(c, _virtualizerStrength.value)
        applyAutoFrameRateToController(c, _autoFrameRate.value)
        applyCrossfadeToController(c, _crossfadeSeconds.value)
        c.play()
    }

    private fun applyCrossfadeToController(c: MediaController, seconds: Int) {
        runCatching {
            val args = Bundle().apply { putInt(PlaybackService.KEY_CROSSFADE_SECONDS, seconds) }
            c.sendCustomCommand(
                SessionCommand(PlaybackService.COMMAND_SET_CROSSFADE, Bundle.EMPTY),
                args
            )
        }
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
                putFloat(PlaybackService.KEY_EQ_PREAMP, _equalizerPreampDb.value)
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

    private fun applySkipSilenceToController(c: MediaController, enabled: Boolean) {
        runCatching {
            val args = Bundle().apply { putBoolean(PlaybackService.KEY_SKIP_SILENCE, enabled) }
            c.sendCustomCommand(
                SessionCommand(PlaybackService.COMMAND_SET_SKIP_SILENCE, Bundle.EMPTY),
                args
            )
        }
    }

    private fun applyPlaybackParamsToController(c: MediaController) {
        runCatching {
            val args = Bundle().apply {
                putFloat(PlaybackService.KEY_PLAYBACK_SPEED, _playbackSpeed.value)
                putFloat(PlaybackService.KEY_PLAYBACK_PITCH, _playbackPitch.value)
            }
            c.sendCustomCommand(
                SessionCommand(PlaybackService.COMMAND_SET_PLAYBACK_PARAMS, Bundle.EMPTY),
                args
            )
        }
    }

    private fun applyAudioDelayToController(c: MediaController, delayMs: Int) {
        runCatching {
            val args = Bundle().apply { putInt(PlaybackService.KEY_AUDIO_DELAY_MS, delayMs) }
            c.sendCustomCommand(
                SessionCommand(PlaybackService.COMMAND_SET_AUDIO_DELAY, Bundle.EMPTY),
                args
            )
        }
    }

    private fun applyBassBoostToController(c: MediaController, strength: Int) {
        runCatching {
            val args = Bundle().apply { putInt(PlaybackService.KEY_STRENGTH, strength) }
            c.sendCustomCommand(
                SessionCommand(PlaybackService.COMMAND_SET_BASS_BOOST, Bundle.EMPTY),
                args
            )
        }
    }

    private fun applyVirtualizerToController(c: MediaController, strength: Int) {
        runCatching {
            val args = Bundle().apply { putInt(PlaybackService.KEY_STRENGTH, strength) }
            c.sendCustomCommand(
                SessionCommand(PlaybackService.COMMAND_SET_VIRTUALIZER, Bundle.EMPTY),
                args
            )
        }
    }

    private fun applyAutoFrameRateToController(c: MediaController, enabled: Boolean) {
        runCatching {
            val args = Bundle().apply { putBoolean(PlaybackService.KEY_AUTO_FRAME_RATE, enabled) }
            c.sendCustomCommand(
                SessionCommand(PlaybackService.COMMAND_SET_AUTO_FRAME_RATE, Bundle.EMPTY),
                args
            )
        }
    }

    /** Applies real 10-band DSP equalizer gains (dB) + preamp to the active audio pipeline. */
    fun setEqualizer(enabled: Boolean, gainsDb: FloatArray, preampDb: Float = _equalizerPreampDb.value) {
        _equalizerEnabled.value = enabled
        _equalizerPreampDb.value = preampDb.coerceIn(-12f, 12f)
        _equalizerGainsDb.value = FloatArray(Biquad.BAND_COUNT) { index ->
            gainsDb.getOrElse(index) { 0f }.coerceIn(-12f, 12f)
        }
        _controller.value?.let { applyEqToController(it) }
    }

    fun setEqualizerPreamp(preampDb: Float) {
        _equalizerPreampDb.value = preampDb.coerceIn(-12f, 12f)
        _controller.value?.let { applyEqToController(it) }
    }

    fun setBassBoostStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _bassBoostStrength.value = clamped
        _controller.value?.let { applyBassBoostToController(it, clamped) }
    }

    fun setVirtualizerStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _virtualizerStrength.value = clamped
        _controller.value?.let { applyVirtualizerToController(it, clamped) }
    }

    fun setAudioDelay(ms: Int) {
        val clamped = ms.coerceIn(-5000, 5000)
        _audioDelayMs.value = clamped
        _controller.value?.let { applyAudioDelayToController(it, clamped) }
    }

    fun adjustAudioDelayBy(deltaMs: Int) {
        setAudioDelay(_audioDelayMs.value + deltaMs)
    }

    fun setAutoFrameRate(enabled: Boolean) {
        _autoFrameRate.value = enabled
        playbackPrefs.edit().putBoolean("auto_frame_rate", enabled).apply()
        _controller.value?.let { applyAutoFrameRateToController(it, enabled) }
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

    // --- Study notes ---
    val studyNotes: StateFlow<List<StudyNoteEntity>> = repository.studyNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addStudyNote(mediaId: String, mediaTitle: String, positionMs: Long, note: String) {
        viewModelScope.launch { repository.addStudyNote(mediaId, mediaTitle, positionMs, note) }
    }

    fun deleteStudyNote(id: Long) {
        viewModelScope.launch { repository.deleteStudyNote(id) }
    }

    suspend fun getStudyNotesOnce(): List<StudyNoteEntity> = repository.getStudyNotesOnce()

    // --- Active playback state ---
    private val _currentMediaItem = MutableStateFlow<MediaItemEntity?>(null)
    val currentMediaItem: StateFlow<MediaItemEntity?> = _currentMediaItem.asStateFlow()

    private val _queue = MutableStateFlow<List<MediaItemEntity>>(emptyList())
    val queue: StateFlow<List<MediaItemEntity>> = _queue.asStateFlow()

    private val _backgroundAudioPlay = MutableStateFlow(false)
    val backgroundAudioPlay: StateFlow<Boolean> = _backgroundAudioPlay.asStateFlow()

    /** Inserts [item] at the front of the Up Next queue (deduplicated). */
    fun playNext(item: MediaItemEntity) {
        _queue.value = listOf(item) + _queue.value.filterNot { it.id == item.id }
    }

    fun clearQueue() {
        _queue.value = emptyList()
    }

    /** Moves a queued item from [from] to [to] (bounds-checked). */
    fun moveQueueItem(from: Int, to: Int) {
        val list = _queue.value.toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return
        val item = list.removeAt(from)
        list.add(to, item)
        _queue.value = list
    }

    fun removeFromQueue(item: MediaItemEntity) {
        _queue.value = _queue.value.filterNot { it.id == item.id }
    }

    /** Saves the current Up Next queue as a named playlist (persisted in Room). */
    fun saveQueueAsPlaylist(name: String, onResult: (Boolean) -> Unit = {}) {
        val items = _queue.value
        if (items.isEmpty() || name.isBlank()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val playlistId = repository.createPlaylist(name)
            if (playlistId <= 0L) {
                onResult(false)
                return@launch
            }
            items.forEach { item -> repository.addToPlaylist(playlistId, item.id) }
            onResult(true)
        }
    }

    /** Plays an item chosen from the Up Next queue and removes it from the queue. */
    fun playQueued(item: MediaItemEntity) {
        _queue.value = _queue.value.filterNot { it.id == item.id }
        playMedia(item)
    }

    fun toggleBackgroundAudioPlay() {
        val next = !_backgroundAudioPlay.value
        _backgroundAudioPlay.value = next
        updateSettings { it.copy(backgroundPlayMode = next) }
    }

    /**
     * Skips to the front of the Up Next queue, or falls back to the next item in [fallback]
     * (wrapping around) when the queue is empty.
     */
    fun skipNext(fallback: List<MediaItemEntity> = emptyList()) {
        val current = _currentMediaItem.value
        val queued = _queue.value.firstOrNull()
        val next = queued ?: run {
            if (fallback.isEmpty()) return
            val idx = fallback.indexOfFirst { it.id == current?.id }
            when {
                idx >= 0 && fallback.size > 1 -> fallback[(idx + 1) % fallback.size]
                idx < 0 -> fallback.first()
                else -> return
            }
        }
        if (queued != null) _queue.value = _queue.value.drop(1)
        playMedia(next)
    }

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(1000L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _playbackPitch = MutableStateFlow(1.0f)
    val playbackPitch: StateFlow<Float> = _playbackPitch.asStateFlow()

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

    // Equalizer
    private val _equalizerPreset = MutableStateFlow("Flat")
    val equalizerPreset: StateFlow<String> = _equalizerPreset.asStateFlow()

    private val _equalizerEnabled = MutableStateFlow(true)
    val equalizerEnabled: StateFlow<Boolean> = _equalizerEnabled.asStateFlow()

    private val _equalizerGainsDb = MutableStateFlow(FloatArray(Biquad.BAND_COUNT))
    val equalizerGainsDb: StateFlow<FloatArray> = _equalizerGainsDb.asStateFlow()

    private val _equalizerPreampDb = MutableStateFlow(0f)
    val equalizerPreampDb: StateFlow<Float> = _equalizerPreampDb.asStateFlow()

    private val _bassBoostStrength = MutableStateFlow(0)
    val bassBoostStrength: StateFlow<Int> = _bassBoostStrength.asStateFlow()

    private val _virtualizerStrength = MutableStateFlow(0)
    val virtualizerStrength: StateFlow<Int> = _virtualizerStrength.asStateFlow()

    private val _audioDelayMs = MutableStateFlow(0)
    val audioDelayMs: StateFlow<Int> = _audioDelayMs.asStateFlow()

    // Phase 3: Skip silence, A-B loop, sleep timer.
    private val playbackPrefs = getApplication<Application>()
        .getSharedPreferences("noor_playback_prefs", Context.MODE_PRIVATE)

    private val _crossfadeSeconds = MutableStateFlow(
        CrossfadeOptions.sanitize(playbackPrefs.getInt("crossfade_seconds", CrossfadeOptions.DEFAULT_SECONDS))
    )
    val crossfadeSeconds: StateFlow<Int> = _crossfadeSeconds.asStateFlow()

    fun setCrossfadeSeconds(seconds: Int) {
        val sanitized = CrossfadeOptions.sanitize(seconds)
        _crossfadeSeconds.value = sanitized
        playbackPrefs.edit().putInt("crossfade_seconds", sanitized).apply()
        _controller.value?.let { applyCrossfadeToController(it, sanitized) }
    }

    private val _skipSilenceEnabled = MutableStateFlow(playbackPrefs.getBoolean("skip_silence", false))
    val skipSilenceEnabled: StateFlow<Boolean> = _skipSilenceEnabled.asStateFlow()

    private val _autoFrameRate = MutableStateFlow(playbackPrefs.getBoolean("auto_frame_rate", true))
    val autoFrameRate: StateFlow<Boolean> = _autoFrameRate.asStateFlow()

    fun setSkipSilenceEnabled(enabled: Boolean) {
        _skipSilenceEnabled.value = enabled
        playbackPrefs.edit().putBoolean("skip_silence", enabled).apply()
        _controller.value?.let { applySkipSilenceToController(it, enabled) }
    }

    fun toggleSkipSilence() {
        setSkipSilenceEnabled(!_skipSilenceEnabled.value)
    }

    private val _abLoopState = MutableStateFlow(AbLoopState())
    val abLoopState: StateFlow<AbLoopState> = _abLoopState.asStateFlow()

    /** Cycles A-B loop: set A -> set B (active) -> clear. */
    fun cycleAbLoop() {
        _abLoopState.value = AbLoopLogic.next(_abLoopState.value, _playbackPositionMs.value)
    }

    fun clearAbLoop() {
        _abLoopState.value = AbLoopState()
    }

    private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()

    private val _sleepTimerEndOfTrack = MutableStateFlow(false)
    val sleepTimerEndOfTrack: StateFlow<Boolean> = _sleepTimerEndOfTrack.asStateFlow()

    private var sleepTimerJob: Job? = null

    private val _showSleepTimerSheet = MutableStateFlow(false)
    val showSleepTimerSheet: StateFlow<Boolean> = _showSleepTimerSheet.asStateFlow()

    fun openSleepTimerSheet() { _showSleepTimerSheet.value = true }
    fun closeSleepTimerSheet() { _showSleepTimerSheet.value = false }

    /**
     * Configures the sleep timer. [minutes] > 0 pauses after that many minutes,
     * `-1` pauses at the end of the current track, and `0` turns the timer off.
     */
    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        when {
            minutes == 0 -> {
                _sleepTimerRemainingMs.value = null
                _sleepTimerEndOfTrack.value = false
            }
            minutes < 0 -> {
                _sleepTimerRemainingMs.value = null
                _sleepTimerEndOfTrack.value = true
            }
            else -> {
                _sleepTimerEndOfTrack.value = false
                _sleepTimerRemainingMs.value = minutes * 60_000L
                sleepTimerJob = viewModelScope.launch {
                    while (true) {
                        delay(1000L)
                        val remaining = (_sleepTimerRemainingMs.value ?: 0L) - 1000L
                        if (remaining <= 0L) {
                            _sleepTimerRemainingMs.value = null
                            _sleepTimerEndOfTrack.value = false
                            setPlaying(false)
                            break
                        }
                        _sleepTimerRemainingMs.value = remaining
                    }
                }
            }
        }
        _showSleepTimerSheet.value = false
    }

    // Study Mode Pomodoro focus timer
    private val studyPrefs = getApplication<Application>()
        .getSharedPreferences("noor_study_prefs", Context.MODE_PRIVATE)

    private val _pomodoroState = MutableStateFlow(
        PomodoroState(
            preset = PomodoroPreset.entries.firstOrNull {
                it.name == studyPrefs.getString("pomodoro_preset", null)
            } ?: PomodoroPreset.FOCUS_25_5
        )
    )
    val pomodoroState: StateFlow<PomodoroState> = _pomodoroState.asStateFlow()

    private val _pomodoroAutoPause = MutableStateFlow(studyPrefs.getBoolean("pomodoro_auto_pause", false))
    val pomodoroAutoPause: StateFlow<Boolean> = _pomodoroAutoPause.asStateFlow()

    private var pomodoroJob: Job? = null

    fun setPomodoroPreset(preset: PomodoroPreset) {
        pomodoroJob?.cancel()
        pomodoroJob = null
        _pomodoroState.value = PomodoroLogic.setPreset(_pomodoroState.value, preset)
        studyPrefs.edit().putString("pomodoro_preset", preset.name).apply()
    }

    fun startPomodoro() {
        _pomodoroState.value = PomodoroLogic.start(_pomodoroState.value)
        if (pomodoroJob?.isActive == true) return
        pomodoroJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _pomodoroState.value
                if (!current.running) continue
                val tick = PomodoroLogic.tick(current, 1000L)
                _pomodoroState.value = tick.state
                if (tick.focusCompleted && _pomodoroAutoPause.value) {
                    setPlaying(false)
                }
            }
        }
    }

    fun pausePomodoro() {
        _pomodoroState.value = PomodoroLogic.pause(_pomodoroState.value)
    }

    fun resetPomodoro() {
        _pomodoroState.value = PomodoroLogic.reset(_pomodoroState.value)
    }

    fun setPomodoroAutoPause(enabled: Boolean) {
        _pomodoroAutoPause.value = enabled
        studyPrefs.edit().putBoolean("pomodoro_auto_pause", enabled).apply()
    }

    // Audio tag editor
    private val _tagEditorItem = MutableStateFlow<MediaItemEntity?>(null)
    val tagEditorItem: StateFlow<MediaItemEntity?> = _tagEditorItem.asStateFlow()

    fun openAudioTagEditor(item: MediaItemEntity) {
        _tagEditorItem.value = item
    }

    fun closeAudioTagEditor() {
        _tagEditorItem.value = null
    }

    fun updateAudioTags(
        item: MediaItemEntity,
        title: String,
        artist: String,
        album: String,
        onMediaStoreRequest: (PendingMediaTagSync?) -> Unit = {}
    ) {
        val cleanTitle = title.trim().ifBlank { item.title }
        val cleanArtist = artist.trim()
        val cleanAlbum = album.trim()
        viewModelScope.launch {
            val ok = runCatching {
                repository.updateAudioTags(item.id, cleanTitle, cleanArtist, cleanAlbum)
            }.isSuccess
            if (!ok) {
                onMediaStoreRequest(null)
                return@launch
            }
            val updated = item.copy(
                title = cleanTitle,
                artist = cleanArtist,
                album = cleanAlbum,
                folderName = cleanAlbum.ifBlank { item.folderName }
            )
            if (_currentMediaItem.value?.id == item.id) {
                _currentMediaItem.value = updated
            }
            _tagEditorItem.value = null
            val context = getApplication<Application>()
            val direct = withContext(Dispatchers.IO) {
                MediaTagSync.applyDirect(context, item.uri, cleanTitle, cleanArtist, cleanAlbum)
            }
            if (direct || !MediaTagSync.canSync(item.uri)) {
                onMediaStoreRequest(null)
            } else {
                val sender = MediaTagSync.createWriteRequest(context, item.uri)
                onMediaStoreRequest(
                    sender?.let {
                        PendingMediaTagSync(item.uri, cleanTitle, cleanArtist, cleanAlbum, it)
                    }
                )
            }
        }
    }

    // Offline audio -> SRT transcription
    private val _transcriptionProgress = MutableStateFlow<Float?>(null)
    val transcriptionProgress: StateFlow<Float?> = _transcriptionProgress.asStateFlow()

    private var transcriptionJob: Job? = null

    fun transcribeActiveAudio(
        onSuccess: (File) -> Unit = {},
        onError: (Throwable) -> Unit = {}
    ) {
        val item = _currentMediaItem.value ?: return
        if (item.id.startsWith("vault_")) {
            onError(IllegalStateException("VAULT_NOT_SUPPORTED"))
            return
        }
        if (transcriptionJob?.isActive == true) return
        val app = getApplication<Application>()
        transcriptionJob = viewModelScope.launch {
            _transcriptionProgress.value = 0f
            val pipeline = TranscriptionPipeline(
                extractor = AudioPcmExtractor(app),
                recognizer = UnavailableOnDeviceSpeechRecognizer
            )
            val result = try {
                pipeline.transcribe(
                    context = app,
                    uri = Uri.parse(item.uri),
                    baseName = item.title,
                    format = "SRT",
                    onProgress = { _transcriptionProgress.value = it }
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                _transcriptionProgress.value = null
                throw e
            }
            _transcriptionProgress.value = null
            result.onSuccess { onSuccess(it.file) }.onFailure { onError(it) }
        }
    }

    fun cancelTranscription() {
        transcriptionJob?.cancel()
        transcriptionJob = null
        _transcriptionProgress.value = null
    }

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

    fun playMedia(item: MediaItemEntity) {
        if (item.id.startsWith("vault_") && !vaultSession.isUnlocked.value) return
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

    fun playVaultEntry(entry: VaultEntryEntity) {
        playMedia(entry.toPlayable(getApplication()))
    }

    fun playNetworkStream(url: String, title: String = "") {
        viewModelScope.launch {
            val newItem = repository.addNewMediaStream(
                title = title.ifBlank { getApplication<Application>().getString(R.string.network_stream) },
                streamUrl = url
            )
            playMedia(newItem)
            _showNetworkStreamDialog.value = false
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
        _queue.value = emptyList()
        _abLoopState.value = AbLoopState()
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerRemainingMs.value = null
        _sleepTimerEndOfTrack.value = false
        _isPlaying.value = false
        _isScreenLocked.value = false
        _isBuffering.value = false
        _playbackError.value = null
        _playbackPositionMs.value = 0L
        _embeddedCueText.value = ""
    }

    /** Closes playback only if the given media id is the currently active item. */
    fun closeIfActive(mediaId: String) {
        if (_currentMediaItem.value?.id == mediaId) closePlayer()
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
        _playbackSpeed.value = speed.coerceIn(0.25f, 3.0f)
        _controller.value?.let { applyPlaybackParamsToController(it) }
    }

    fun setPlaybackPitch(pitch: Float) {
        _playbackPitch.value = pitch.coerceIn(0.5f, 2.0f)
        _controller.value?.let { applyPlaybackParamsToController(it) }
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
            if (lines.isEmpty()) return@launch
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

    init {
        viewModelScope.launch {
            repository.appSettings.filterNotNull().collect { settings ->
                latestSettings = settings
                if (!restoredPreferencesOnce) {
                    restoredPreferencesOnce = true
                    DecoderType.entries.firstOrNull { it.name == settings.defaultDecoder }?.let {
                        _decoderType.value = it
                    }
                    if (settings.equalizerPreset.isNotBlank()) {
                        _equalizerPreset.value =
                            if (settings.equalizerPreset == "Normal") "Flat" else settings.equalizerPreset
                    }
                    _backgroundAudioPlay.value = settings.backgroundPlayMode
                }
            }
        }
        connectToPlaybackService()
        // A-B loop enforcement runs at ~50 ms so the loop point is tight.
        viewModelScope.launch {
            while (true) {
                val state = _abLoopState.value
                val c = _controller.value
                if (state.isActive && c != null && c.isPlaying) {
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    AbLoopLogic.jumpTarget(state, pos)?.let { target ->
                        c.seekTo(target)
                        _playbackPositionMs.value = target
                    }
                }
                delay(50L)
            }
        }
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
