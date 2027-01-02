package com.tahadeab.noorplayer.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tahadeab.noorplayer.AppContainer
import com.tahadeab.noorplayer.R
import com.tahadeab.noorplayer.ai.LocalModelInfo
import com.tahadeab.noorplayer.playback.CrossfadeOptions
import java.io.File
import com.tahadeab.noorplayer.data.db.AppSettingsEntity
import com.tahadeab.noorplayer.data.model.DecoderType
import com.tahadeab.noorplayer.data.model.MXThemeMode
import com.tahadeab.noorplayer.data.repository.MediaRepository
import com.tahadeab.noorplayer.data.update.UpdateInfo
import com.tahadeab.noorplayer.data.update.UpdateManager
import com.tahadeab.noorplayer.data.update.VersionUtils
import com.tahadeab.noorplayer.ui.theme.NoorAccent
import com.tahadeab.noorplayer.ui.theme.NoorAppearance
import com.tahadeab.noorplayer.util.AppLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns settings state: theme, accent, language, default decoder persistence, JSON backup/restore,
 * cache clearing and GitHub release update checks.
 */
class SettingsViewModel(
    application: Application,
    private val repository: MediaRepository,
    val updateManager: UpdateManager,
    private val container: AppContainer
) : AndroidViewModel(application) {

    private var latestSettings: AppSettingsEntity? = null

    private val _themeMode = MutableStateFlow(MXThemeMode.DARK)
    val themeMode: StateFlow<MXThemeMode> = _themeMode.asStateFlow()

    private val _accent = MutableStateFlow(NoorAppearance.getAccent(application))
    val accent: StateFlow<NoorAccent> = _accent.asStateFlow()

    private val _language = MutableStateFlow(AppLocale.getLanguage(application))
    val language: StateFlow<String> = _language.asStateFlow()

    private val _checkingUpdates = MutableStateFlow(false)
    val checkingUpdates: StateFlow<Boolean> = _checkingUpdates.asStateFlow()

    private val _updateMessage = MutableStateFlow<String?>(null)
    val updateMessage: StateFlow<String?> = _updateMessage.asStateFlow()

    private val _availableUpdate = MutableStateFlow<UpdateInfo?>(null)
    val availableUpdate: StateFlow<UpdateInfo?> = _availableUpdate.asStateFlow()

    private val playbackPrefs = application.getSharedPreferences("noor_playback_prefs", android.content.Context.MODE_PRIVATE)

    private val _autoFrameRate = MutableStateFlow(playbackPrefs.getBoolean("auto_frame_rate", true))
    val autoFrameRate: StateFlow<Boolean> = _autoFrameRate.asStateFlow()

    fun setAutoFrameRate(enabled: Boolean) {
        _autoFrameRate.value = enabled
        playbackPrefs.edit().putBoolean("auto_frame_rate", enabled).apply()
    }

    private val _crossfadeSeconds = MutableStateFlow(
        CrossfadeOptions.sanitize(playbackPrefs.getInt("crossfade_seconds", CrossfadeOptions.DEFAULT_SECONDS))
    )
    val crossfadeSeconds: StateFlow<Int> = _crossfadeSeconds.asStateFlow()

    fun setCrossfadeSeconds(seconds: Int) {
        val sanitized = CrossfadeOptions.sanitize(seconds)
        _crossfadeSeconds.value = sanitized
        playbackPrefs.edit().putInt("crossfade_seconds", sanitized).apply()
    }

    private val _models = MutableStateFlow<List<LocalModelInfo>>(emptyList())
    val models: StateFlow<List<LocalModelInfo>> = _models.asStateFlow()

    fun refreshModels() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                runCatching { container.aiModelManager.listModels() }.getOrDefault(emptyList())
            }
            _models.value = list
        }
    }

    fun importModel(uri: Uri, onResult: (Boolean, String?) -> Unit = { _, _ -> }) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    var displayName = "model.bin"
                    runCatching {
                        app.contentResolver.query(
                            uri,
                            arrayOf(OpenableColumns.DISPLAY_NAME),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                            }
                        }
                    }
                    val safeName = displayName.substringAfterLast('/').substringAfterLast('\\').ifBlank { "model.bin" }
                    val temp = File(app.cacheDir, "import_${System.currentTimeMillis()}_$safeName")
                    try {
                        val input = app.contentResolver.openInputStream(uri) ?: error("Could not open the selected file")
                        input.use { src -> temp.outputStream().use { dst -> src.copyTo(dst) } }
                        container.aiModelManager.importModel(temp).getOrThrow()
                    } finally {
                        runCatching { temp.delete() }
                    }
                }
            }
            result.onSuccess { info ->
                refreshModels()
                onResult(true, info.displayName)
            }.onFailure { error ->
                onResult(false, error.message)
            }
        }
    }

    fun deleteModel(id: String, onDeleted: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) {
                runCatching { container.aiModelManager.deleteModel(id) }.getOrDefault(false)
            }
            refreshModels()
            onDeleted(deleted)
        }
    }

    fun setThemeMode(mode: MXThemeMode) {
        _themeMode.value = mode
        updateSettings { it.copy(themeMode = mode.name) }
    }

    fun setAccent(accent: NoorAccent) {
        NoorAppearance.setAccent(getApplication(), accent)
        _accent.value = accent
    }

    fun setLanguage(language: String) {
        AppLocale.setLanguage(getApplication(), language)
        _language.value = language
    }

    fun setDefaultDecoder(decoder: DecoderType) {
        updateSettings { it.copy(defaultDecoder = decoder.name) }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    suspend fun importBackupJson(json: String): Boolean = repository.importBackupJson(json)

    fun clearCache(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { container.clearCaches() }
            onDone()
        }
    }

    /**
     * Checks GitHub releases. Auto-checks run at most once every 12 hours and stay silent on
     * failure; manual checks surface status text. Nothing is uploaded.
     */
    fun checkForUpdate(manual: Boolean = false) {
        val app = getApplication<Application>()
        if (!manual && !UpdateManager.shouldAutoCheck(app)) return
        if (_checkingUpdates.value) return
        _checkingUpdates.value = true
        if (manual) _updateMessage.value = null
        viewModelScope.launch {
            updateManager.fetchLatestRelease()
                .onSuccess { info ->
                    if (!manual) UpdateManager.markChecked(app)
                    if (info == null) {
                        if (manual) _updateMessage.value = app.getString(R.string.update_none)
                    } else if (VersionUtils.isNewer(info.version, updateManager.currentVersion)) {
                        _availableUpdate.value = info
                        if (manual) {
                            _updateMessage.value = app.getString(R.string.update_available, info.version)
                        }
                    } else if (manual) {
                        _updateMessage.value = app.getString(R.string.update_latest)
                    }
                }
                .onFailure {
                    if (manual) {
                        _updateMessage.value = app.getString(
                            R.string.update_failed,
                            it.message ?: app.getString(R.string.network_error)
                        )
                    }
                }
            _checkingUpdates.value = false
        }
    }

    fun dismissAvailableUpdate() {
        _availableUpdate.value = null
    }

    private fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        viewModelScope.launch {
            val current = latestSettings ?: repository.appSettings.filterNotNull().first()
            val updated = transform(current)
            latestSettings = updated
            repository.updateSettings(updated)
        }
    }

    init {
        refreshModels()
        viewModelScope.launch {
            var restored = false
            repository.appSettings.filterNotNull().collect { settings ->
                latestSettings = settings
                if (!restored) {
                    restored = true
                    _themeMode.value = runCatching { MXThemeMode.valueOf(settings.themeMode) }.getOrElse {
                        when (settings.themeMode) {
                            "AMOLED", "AMOLED_BLACK" -> MXThemeMode.AMOLED
                            "LIGHT", "LIGHT_BLUE" -> MXThemeMode.LIGHT
                            else -> MXThemeMode.DARK
                        }
                    }
                }
            }
        }
    }
}
