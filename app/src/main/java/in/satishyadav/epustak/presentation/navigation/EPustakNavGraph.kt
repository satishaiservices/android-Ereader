package `in`.satishyadav.epustak.presentation.navigation

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import `in`.satishyadav.epustak.core.di.AppContainer
import `in`.satishyadav.epustak.core.time.DayNightScheduleCalculator
import `in`.satishyadav.epustak.domain.model.AnnotationMode
import `in`.satishyadav.epustak.domain.model.ReaderSettings
import `in`.satishyadav.epustak.domain.model.ThemeMode
import `in`.satishyadav.epustak.presentation.components.AboutDeveloperDialog
import `in`.satishyadav.epustak.presentation.components.KindleMinimalTopBar
import `in`.satishyadav.epustak.presentation.components.OpenFileOrFolderDialog
import `in`.satishyadav.epustak.presentation.components.TextAndDisplaySettingsSheet
import `in`.satishyadav.epustak.presentation.components.ThemeSelectorModalSheet
import `in`.satishyadav.epustak.presentation.dictionary.DictionaryViewModel
import `in`.satishyadav.epustak.presentation.library.LibraryScreen
import `in`.satishyadav.epustak.presentation.library.LibraryViewModel
import `in`.satishyadav.epustak.presentation.reader.ReaderScreen
import `in`.satishyadav.epustak.presentation.reader.ReaderViewModel
import kotlinx.coroutines.launch

object Routes {
    const val LIBRARY = "library"
    const val READER = "reader/{fileHash}"
    fun reader(fileHash: String) = "reader/$fileHash"
}

@Composable
fun EPustakNavGraph(
    container: AppContainer,
    themeMode: ThemeMode,
    onCycleThemeMode: () -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val settings by container.preferencesRepository.settings
        .collectAsStateWithLifecycle(initialValue = ReaderSettings())
    val isScheduledNight by container.dayNightScheduler.isScheduledNight
        .collectAsStateWithLifecycle()
    val nextTransitionLabel by container.dayNightScheduler.nextTransitionLabel
        .collectAsStateWithLifecycle()

    val effectiveIsNight = DayNightScheduleCalculator.resolveIsNight(themeMode, isScheduledNight)

    var showAboutDialog by rememberSaveable { mutableStateOf(false) }
    var showThemeSheet by rememberSaveable { mutableStateOf(false) }
    var showDisplaySettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showOpenDialog by rememberSaveable { mutableStateOf(false) }

    val singleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                container.importBookUseCase(uri.toString())
                    .onSuccess { book ->
                        navController.navigate(Routes.reader(book.fileHash)) {
                            launchSingleTop = true
                        }
                    }
                    .onFailure { err ->
                        Toast.makeText(context, err.message ?: "Import failed", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }

    val multiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val res = container.importMultipleBooksUseCase.fromFiles(uris.map { it.toString() })
                Toast.makeText(context, "Imported ${res.importedBooks.size} book(s)", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            scope.launch {
                val res = container.importMultipleBooksUseCase.fromFolderTree(treeUri.toString())
                Toast.makeText(context, "Folder scan imported ${res.importedBooks.size} book(s)", Toast.LENGTH_SHORT).show()
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY,
        modifier = Modifier.fillMaxSize()
    ) {
        composable(Routes.LIBRARY) {
            val libraryVm: LibraryViewModel = viewModel(
                factory = LibraryViewModel.Factory(
                    observeLibraryUseCase = container.observeLibraryUseCase,
                    importBookUseCase = container.importBookUseCase,
                    importMultipleBooksUseCase = container.importMultipleBooksUseCase,
                    bookRepository = container.bookRepository
                )
            )
            val dictVm: DictionaryViewModel = viewModel(
                factory = DictionaryViewModel.Factory(
                    dictionaryRepository = container.dictionaryRepository
                )
            )
            Column(modifier = Modifier.fillMaxSize()) {
                KindleMinimalTopBar(
                    title = "ePustak",
                    themeMode = themeMode,
                    activePenColorId = null,
                    activePenMode = AnnotationMode.INK_STROKE,
                    activeHighlightColorId = null,
                    isBookOpen = false,
                    isBookFavorite = false,
                    onCycleThemeMode = onCycleThemeMode,
                    onSelectPenColor = {
                        Toast.makeText(context, "Open a book to use Pen / Pencil", Toast.LENGTH_SHORT).show()
                    },
                    onSelectPenMode = {},
                    onSelectHighlightColor = {
                        Toast.makeText(context, "Open a book to choose a Highlight color", Toast.LENGTH_SHORT).show()
                    },
                    onOpenAbout = { showAboutDialog = true },
                    onMenuHome = {},
                    onMenuOpenFileOrFolder = { showOpenDialog = true },
                    onMenuGoTo = {},
                    onMenuToggleFavorite = {},
                    onMenuExportAnnotatedPdf = {},
                    onMenuUndoHighlighting = {},
                    onMenuUndoComments = {},
                    onMenuSelectTheme = { showThemeSheet = true },
                    onMenuTextAndDisplaySettings = { showDisplaySettingsSheet = true }
                )

                LibraryScreen(
                    viewModel = libraryVm,
                    dictionaryViewModel = dictVm,
                    onOpenBook = { fileHash ->
                        navController.navigate(Routes.reader(fileHash))
                    }
                )
            }
        }

        composable(
            route = Routes.READER,
            arguments = listOf(
                navArgument("fileHash") { type = NavType.StringType }
            )
        ) { entry ->
            val fileHash = entry.arguments?.getString("fileHash").orEmpty()
            val readerVm: ReaderViewModel = viewModel(
                factory = ReaderViewModel.Factory(
                    fileHash = fileHash,
                    appScope = container.appScope,
                    bookRepository = container.bookRepository,
                    preferencesRepository = container.preferencesRepository,
                    dictionaryRepository = container.dictionaryRepository,
                    openBookContentUseCase = container.openBookContentUseCase,
                    updateReadingProgressUseCase = container.updateReadingProgressUseCase
                )
            )
            ReaderScreen(
                viewModel = readerVm,
                themeMode = themeMode,
                onCycleThemeMode = onCycleThemeMode,
                onOpenAbout = { showAboutDialog = true },
                onOpenFileOrFolder = { showOpenDialog = true },
                onOpenSelectTheme = { showThemeSheet = true },
                onOpenTextAndDisplaySettings = { showDisplaySettingsSheet = true },
                onHome = {
                    navController.popBackStack(Routes.LIBRARY, inclusive = false)
                }
            )
        }
    }

    if (showAboutDialog) {
        AboutDeveloperDialog(onDismiss = { showAboutDialog = false })
    }

    if (showOpenDialog) {
        OpenFileOrFolderDialog(
            onPickSingleFile = { singleFileLauncher.launch(arrayOf("*/*")) },
            onPickMultipleFiles = { multiFileLauncher.launch(arrayOf("*/*")) },
            onPickFolderTree = { folderTreeLauncher.launch(null) },
            onDismiss = { showOpenDialog = false }
        )
    }

    if (showThemeSheet) {
        ThemeSelectorModalSheet(
            selectedThemeId = settings.themeId,
            themeMode = settings.themeMode,
            effectiveIsNight = effectiveIsNight,
            nextTransitionLabel = nextTransitionLabel,
            onSelectTheme = { id -> scope.launch { container.preferencesRepository.setThemeId(id) } },
            onSelectThemeMode = { mode -> scope.launch { container.preferencesRepository.setThemeMode(mode) } },
            onDismiss = { showThemeSheet = false }
        )
    }

    if (showDisplaySettingsSheet) {
        TextAndDisplaySettingsSheet(
            settings = settings,
            onFontSizeChange = { sp -> scope.launch { container.preferencesRepository.setFontSizeSp(sp) } },
            onLineHeightChange = { lh -> scope.launch { container.preferencesRepository.setLineHeightMultiplier(lh) } },
            onHorizontalMarginChange = { m -> scope.launch { container.preferencesRepository.setHorizontalMarginDp(m) } },
            onUseSerifChange = { serif -> scope.launch { container.preferencesRepository.setUseSerifFont(serif) } },
            onKeepScreenOnChange = { on -> scope.launch { container.preferencesRepository.setKeepScreenOn(on) } },
            onScreenPrivacyChange = { sec -> scope.launch { container.preferencesRepository.setScreenPrivacyEnabled(sec) } },
            onDismiss = { showDisplaySettingsSheet = false }
        )
    }
}
