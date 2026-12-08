package `in`.satishyadav.epustak

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import `in`.satishyadav.epustak.core.di.AppContainer
import kotlinx.coroutines.launch

class EPustakApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        configureDocumentToolkits()
        container = AppContainer(this)
        container.dayNightScheduler.start()
        // Pre-install dictionary.db atomically to noBackupFilesDir on first launch
        container.appScope.launch {
            container.dictionaryRepository.ensureReady()
        }
    }

    private fun configureDocumentToolkits() {
        runCatching {
            PDFBoxResourceLoader.init(applicationContext)
        }
        System.setProperty(
            "org.apache.poi.javax.xml.stream.XMLInputFactory",
            "com.fasterxml.aalto.stax.InputFactoryImpl"
        )
        System.setProperty(
            "org.apache.poi.javax.xml.stream.XMLOutputFactory",
            "com.fasterxml.aalto.stax.OutputFactoryImpl"
        )
        System.setProperty(
            "org.apache.poi.javax.xml.stream.XMLEventFactory",
            "com.fasterxml.aalto.stax.EventFactoryImpl"
        )
    }
}
