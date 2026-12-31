package com.tahadeab.noorplayer

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import coil.Coil
import coil.ImageLoader
import com.tahadeab.noorplayer.ai.AiModelManager
import com.tahadeab.noorplayer.data.db.AppDatabase
import com.tahadeab.noorplayer.data.repository.MediaRepository
import com.tahadeab.noorplayer.data.update.UpdateManager
import com.tahadeab.noorplayer.security.VaultRepository
import com.tahadeab.noorplayer.ui.components.ThumbnailCache
import com.tahadeab.noorplayer.ui.viewmodel.LibraryViewModel
import com.tahadeab.noorplayer.ui.viewmodel.PlayerViewModel
import com.tahadeab.noorplayer.ui.viewmodel.SettingsViewModel
import com.tahadeab.noorplayer.ui.viewmodel.VaultSession
import com.tahadeab.noorplayer.ui.viewmodel.VaultViewModel
import com.tahadeab.noorplayer.util.CacheManager
import java.io.File

/**
 * Manual dependency container owned by [NoorApplication]. Holds app-wide singletons so the
 * focused ViewModels share one database/repository/vault/update stack instead of each creating
 * their own instances.
 */
class AppContainer(val context: Context) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(context) }
    val mediaRepository: MediaRepository by lazy { MediaRepository(context) }
    val vaultRepository: VaultRepository by lazy { VaultRepository(context) }
    val updateManager: UpdateManager by lazy { UpdateManager(context) }
    val aiModelManager: AiModelManager by lazy {
        AiModelManager(File(context.filesDir, "ai_models"))
    }
    val vaultSession: VaultSession by lazy { VaultSession() }

    fun cacheManager(imageLoaderProvider: () -> ImageLoader? = {
        runCatching { Coil.imageLoader(context) }.getOrNull()
    }): CacheManager = CacheManager(
        memoryCacheClear = { imageLoaderProvider()?.memoryCache?.clear() },
        diskCacheClear = { imageLoaderProvider()?.diskCache?.clear() },
        legacyCacheClear = { ThumbnailCache.clear() },
        cacheDir = context.cacheDir
    )

    fun clearCaches() {
        cacheManager().clear()
    }
}

/** Factory wiring the four focused ViewModels to their dependencies in [AppContainer]. */
class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val app = container.context.applicationContext as? Application
            ?: Application()
        return when {
            modelClass.isAssignableFrom(LibraryViewModel::class.java) ->
                LibraryViewModel(app, container.mediaRepository, container.vaultRepository) as T
            modelClass.isAssignableFrom(PlayerViewModel::class.java) ->
                PlayerViewModel(app, container.mediaRepository, container.vaultRepository, container.vaultSession) as T
            modelClass.isAssignableFrom(VaultViewModel::class.java) ->
                VaultViewModel(app, container.mediaRepository, container.vaultRepository, container.vaultSession) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
                SettingsViewModel(app, container.mediaRepository, container.updateManager, container) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
