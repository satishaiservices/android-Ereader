package `in`.satishyadav.epustak

import android.app.Application
import `in`.satishyadav.epustak.core.di.AppContainer

class EPustakApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.dayNightScheduler.start()
    }
}
