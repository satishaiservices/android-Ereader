package `in`.satishyadav.epustak

import android.app.Application
import `in`.satishyadav.epustak.core.di.AppContainer
import kotlinx.coroutines.launch

class EPustakApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.dayNightScheduler.start()
        // Pre-install dictionary.db atomically to noBackupFilesDir on first launch
        container.appScope.launch {
            container.dictionaryRepository.ensureReady()
        }
    }
}
