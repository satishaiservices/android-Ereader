package `in`.satishyadav.epustak.core.di

import android.content.Context
import `in`.satishyadav.epustak.core.time.DayNightScheduler
import `in`.satishyadav.epustak.data.local.db.EPustakDatabase
import `in`.satishyadav.epustak.data.local.dictionary.OfflineDictionaryRepositoryImpl
import `in`.satishyadav.epustak.data.local.preferences.SettingsDataStore
import `in`.satishyadav.epustak.data.parser.DocumentParserEngine
import `in`.satishyadav.epustak.data.repository.BookRepositoryImpl
import `in`.satishyadav.epustak.data.repository.PreferencesRepositoryImpl
import `in`.satishyadav.epustak.domain.repository.DictionaryRepository
import `in`.satishyadav.epustak.domain.repository.PreferencesRepository
import `in`.satishyadav.epustak.domain.usecase.ImportBookUseCase
import `in`.satishyadav.epustak.domain.usecase.ImportMultipleBooksUseCase
import `in`.satishyadav.epustak.domain.usecase.ObserveLibraryUseCase
import `in`.satishyadav.epustak.domain.usecase.OpenBookContentUseCase
import `in`.satishyadav.epustak.domain.usecase.UpdateReadingProgressUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val database by lazy { EPustakDatabase.getInstance(appContext) }
    private val settingsDataStore by lazy { SettingsDataStore(appContext) }
    private val documentParserEngine by lazy { DocumentParserEngine(appContext) }

    val dayNightScheduler: DayNightScheduler by lazy {
        DayNightScheduler(appContext, appScope)
    }

    val bookRepository: BookRepositoryImpl by lazy {
        BookRepositoryImpl(
            context = appContext,
            bookDao = database.bookDao(),
            bookmarkDao = database.bookmarkDao(),
            highlightDao = database.highlightDao(),
            annotationNoteDao = database.annotationNoteDao(),
            parserEngine = documentParserEngine
        )
    }

    val dictionaryRepository: DictionaryRepository by lazy {
        OfflineDictionaryRepositoryImpl(appContext)
    }

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepositoryImpl(settingsDataStore)
    }

    val observeLibraryUseCase by lazy { ObserveLibraryUseCase(bookRepository) }
    val importBookUseCase by lazy { ImportBookUseCase(bookRepository) }
    val importMultipleBooksUseCase by lazy { ImportMultipleBooksUseCase(bookRepository) }
    val openBookContentUseCase by lazy { OpenBookContentUseCase(bookRepository) }
    val updateReadingProgressUseCase by lazy { UpdateReadingProgressUseCase(bookRepository) }
}
