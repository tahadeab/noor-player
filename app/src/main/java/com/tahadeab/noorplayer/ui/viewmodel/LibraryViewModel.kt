package com.tahadeab.noorplayer.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.data.db.MediaItemEntity
import com.tahadeab.noorplayer.data.db.PlaylistEntity
import com.tahadeab.noorplayer.data.repository.MediaRepository
import com.tahadeab.noorplayer.security.MediaDeleter
import com.tahadeab.noorplayer.security.VaultRepository
import kotlinx.coroutines.Dispatchers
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

/**
 * Owns library state: media scan, videos/audio flows, folders, playlists, favourites, search,
 * sorting and safe MediaStore deletion.
 */
class LibraryViewModel(
    application: Application,
    private val repository: MediaRepository,
    private val vaultRepository: VaultRepository
) : AndroidViewModel(application) {

    val allVideos: StateFlow<List<MediaItemEntity>> = repository.allVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAudio: StateFlow<List<MediaItemEntity>> = repository.allAudio
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val networkStreams: StateFlow<List<MediaItemEntity>> = repository.networkStreams
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteVideos: StateFlow<List<MediaItemEntity>> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _hasVideoPermission = MutableStateFlow(false)
    val hasVideoPermission: StateFlow<Boolean> = _hasVideoPermission.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFolderName = MutableStateFlow<String?>(null)
    val selectedFolderName: StateFlow<String?> = _selectedFolderName.asStateFlow()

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

    /** Persisted home section order/visibility keys (CSV in app_settings.homeSections). */
    val homeSections: StateFlow<List<String>> = repository.appSettings
        .map { settings -> parseHomeSections(settings?.homeSections) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DEFAULT_HOME_SECTIONS)

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFolder(folderName: String?) {
        _selectedFolderName.value = folderName
    }

    fun setSortOption(option: String) {
        _sortOption.value = option
    }

    fun toggleFavorite(item: MediaItemEntity) {
        viewModelScope.launch { repository.toggleFavorite(item.id, !item.isFavorite) }
    }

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

    private fun updateSettings(transform: (com.tahadeab.noorplayer.data.db.AppSettingsEntity) -> com.tahadeab.noorplayer.data.db.AppSettingsEntity) {
        viewModelScope.launch {
            val current = repository.appSettings.filterNotNull().first()
            repository.updateSettings(transform(current))
        }
    }

    // --- Safe deletion with confirmation ---

    /**
     * Local files on Android 11+ require a system confirmation IntentSender; the database record is
     * only removed after a confirmed result. Non-file entries (saved streams) are removed
     * immediately after this method is called from a confirmed dialog.
     */
    fun prepareDelete(item: MediaItemEntity, vaultEntryId: String? = null): DeleteOutcome {
        val isLocal = MediaDeleter.isLocalMediaUri(item.uri)
        if (!isLocal) {
            viewModelScope.launch {
                repository.deleteMediaRecord(item.id)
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
            if (vaultEntryId != null) vaultRepository.markOriginalDeleted(vaultEntryId)
        }
    }

    fun onDeleteCancelled() { /* keep all records and files */ }

    /** Kept for compatibility with existing confirmation dialogs (routed through prepareDelete). */
    fun deleteMediaItem(item: MediaItemEntity): DeleteOutcome = prepareDelete(item)

    fun removeSavedStream(item: MediaItemEntity) {
        viewModelScope.launch { repository.deleteMediaRecord(item.id) }
    }

    fun formatTimeMs(ms: Long): String {
        val totalSecs = (ms / 1000).toInt()
        val hours = totalSecs / 3600
        val mins = (totalSecs % 3600) / 60
        val secs = totalSecs % 60
        return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        else String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0) return getApplication<Application>().getString(R.string.unknown_size)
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

    override fun onCleared() {
        super.onCleared()
    }

    init {
        viewModelScope.launch {
            repository.prepareInitialData()
            refreshLibrary()
        }
    }
}

val DEFAULT_HOME_SECTIONS = listOf(
    "continue_watching",
    "recently_added",
    "continue_listening",
    "quick_actions"
)
