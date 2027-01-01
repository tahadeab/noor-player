package com.tahadeab.noorplayer.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tahadeab.noorplayer.AppContainer
import com.tahadeab.noorplayer.R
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
