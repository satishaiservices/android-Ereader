package `in`.satishyadav.epustak.presentation.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import `in`.satishyadav.epustak.core.di.AppContainer
import `in`.satishyadav.epustak.domain.model.ThemeMode
import `in`.satishyadav.epustak.presentation.components.EPustakLogo
import `in`.satishyadav.epustak.presentation.dictionary.DictionaryScreen
import `in`.satishyadav.epustak.presentation.dictionary.DictionaryViewModel
import `in`.satishyadav.epustak.presentation.library.LibraryScreen
import `in`.satishyadav.epustak.presentation.library.LibraryViewModel
import `in`.satishyadav.epustak.presentation.reader.ReaderScreen
import `in`.satishyadav.epustak.presentation.reader.ReaderViewModel
import `in`.satishyadav.epustak.presentation.settings.SettingsScreen
import `in`.satishyadav.epustak.presentation.settings.SettingsViewModel
import `in`.satishyadav.epustak.presentation.theme.EPustakTheme

object Routes {
    const val LIBRARY = "library"
    const val DICTIONARY = "dictionary"
    const val SETTINGS = "settings"
    const val READER = "reader/{fileHash}"
    fun reader(fileHash: String) = "reader/$fileHash"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EPustakNavGraph(
    container: AppContainer,
    themeMode: ThemeMode,
    onCycleThemeMode: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isReaderRoute = currentDestination?.route?.startsWith("reader/") == true
    val palette = EPustakTheme.palette

    val topDestinations = listOf(
        Triple(Routes.LIBRARY, "Library", Icons.AutoMirrored.Rounded.MenuBook),
        Triple(Routes.DICTIONARY, "Dictionary", Icons.Rounded.Search),
        Triple(Routes.SETTINGS, "Settings", Icons.Rounded.Settings)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = palette.background,
            topBar = {
                if (!isReaderRoute) {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                EPustakLogo(size = 32.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "ePustak",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.text
                                )
                            }
                        },
                        actions = {
                            val modeIcon = when (themeMode) {
                                ThemeMode.AUTO -> Icons.Rounded.BrightnessAuto
                                ThemeMode.DAY -> Icons.Rounded.LightMode
                                ThemeMode.NIGHT -> Icons.Rounded.DarkMode
                            }
                            IconButton(onClick = onCycleThemeMode) {
                                Icon(
                                    imageVector = modeIcon,
                                    contentDescription = "Cycle Day/Night/Auto mode (${themeMode.label})",
                                    tint = palette.primary
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = palette.surface
                        )
                    )
                }
            },
            bottomBar = {
                if (!isReaderRoute && !useRail) {
                    NavigationBar(
                        containerColor = palette.surface,
                        tonalElevation = 0.dp
                    ) {
                        topDestinations.forEach { (route, label, icon) ->
                            val selected = currentDestination?.hierarchy?.any { it.route == route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (!isReaderRoute && useRail) {
                    NavigationRail(containerColor = palette.surface) {
                        topDestinations.forEach { (route, label, icon) ->
                            val selected = currentDestination?.hierarchy?.any { it.route == route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) }
                            )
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
                        LibraryScreen(
                            viewModel = libraryVm,
                            onOpenBook = { fileHash ->
                                navController.navigate(Routes.reader(fileHash))
                            }
                        )
                    }

                    composable(Routes.DICTIONARY) {
                        val dictVm: DictionaryViewModel = viewModel(
                            factory = DictionaryViewModel.Factory(
                                dictionaryRepository = container.dictionaryRepository
                            )
                        )
                        DictionaryScreen(viewModel = dictVm)
                    }

                    composable(Routes.SETTINGS) {
                        val settingsVm: SettingsViewModel = viewModel(
                            factory = SettingsViewModel.Factory(
                                preferencesRepository = container.preferencesRepository,
                                dayNightScheduler = container.dayNightScheduler
                            )
                        )
                        SettingsScreen(viewModel = settingsVm)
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
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
