package `in`.satishyadav.epustak.presentation

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import `in`.satishyadav.epustak.EPustakApplication
import `in`.satishyadav.epustak.core.time.DayNightScheduleCalculator
import `in`.satishyadav.epustak.domain.model.ReaderSettings
import `in`.satishyadav.epustak.domain.model.ThemeMode
import `in`.satishyadav.epustak.presentation.navigation.EPustakNavGraph
import `in`.satishyadav.epustak.presentation.theme.EPustakTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as EPustakApplication).container

        setContent {
            val settings by container.preferencesRepository.settings
                .collectAsStateWithLifecycle(initialValue = ReaderSettings())
            val isScheduledNight by container.dayNightScheduler.isScheduledNight
                .collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()

            // Dynamically enforce FLAG_SECURE screen-capture privacy option
            LaunchedEffect(settings.screenPrivacyEnabled) {
                if (settings.screenPrivacyEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val effectiveIsNight = DayNightScheduleCalculator.resolveIsNight(
                themeMode = settings.themeMode,
                scheduledIsNight = isScheduledNight
            )

            EPustakTheme(
                themeId = settings.themeId,
                isNight = effectiveIsNight
            ) {
                EPustakNavGraph(
                    container = container,
                    themeMode = settings.themeMode,
                    onCycleThemeMode = {
                        val nextMode = when (settings.themeMode) {
                            ThemeMode.AUTO -> ThemeMode.DAY
                            ThemeMode.DAY -> ThemeMode.NIGHT
                            ThemeMode.NIGHT -> ThemeMode.AUTO
                        }
                        scope.launch {
                            container.preferencesRepository.setThemeMode(nextMode)
                        }
                    }
                )
            }
        }
    }
}
