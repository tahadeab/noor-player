package com.tahadeab.noorplayer

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.tahadeab.noorplayer.ui.viewmodel.LibraryViewModel
import com.tahadeab.noorplayer.ui.viewmodel.PlayerViewModel
import com.tahadeab.noorplayer.ui.viewmodel.SettingsViewModel
import com.tahadeab.noorplayer.ui.viewmodel.VaultViewModel
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppContainerTest {

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun containerExposesSingletonInstances() {
        val container = AppContainer(app)
        assertSame(container.database, container.database)
        assertSame(container.mediaRepository, container.mediaRepository)
        assertSame(container.vaultRepository, container.vaultRepository)
        assertSame(container.updateManager, container.updateManager)
        assertSame(container.aiModelManager, container.aiModelManager)
        assertSame(container.vaultSession, container.vaultSession)
    }

    @Test
    fun viewModelFactoryWiresAllFourViewModels() {
        val container = AppContainer(app)
        val factory = AppViewModelFactory(container)
        assertTrue(factory.create(LibraryViewModel::class.java) is LibraryViewModel)
        assertTrue(factory.create(PlayerViewModel::class.java) is PlayerViewModel)
        assertTrue(factory.create(VaultViewModel::class.java) is VaultViewModel)
        assertTrue(factory.create(SettingsViewModel::class.java) is SettingsViewModel)
    }

    @Test
    fun viewModelFactoryRejectsUnknownViewModel() {
        val factory = AppViewModelFactory(AppContainer(app))
        assertThrows(IllegalArgumentException::class.java) {
            factory.create(UnknownViewModel::class.java)
        }
    }

    private class UnknownViewModel : androidx.lifecycle.ViewModel()
}
