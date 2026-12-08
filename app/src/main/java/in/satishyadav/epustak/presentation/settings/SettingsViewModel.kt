package `in`.satishyadav.epustak.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.satishyadav.epustak.core.time.DayNightScheduleCalculator
import `in`.satishyadav.epustak.core.time.DayNightScheduler
import `in`.satishyadav.epustak.domain.model.EPustakThemeId
import `in`.satishyadav.epustak.domain.model.ReaderSettings
import `in`.satishyadav.epustak.domain.model.ThemeMode
import `in`.satishyadav.epustak.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: ReaderSettings = ReaderSettings(),
    val isScheduledNight: Boolean = false,
    val effectiveIsNight: Boolean = false,
    val nextTransitionLabel: String = ""
)

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    dayNightScheduler: DayNightScheduler
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.settings,
        dayNightScheduler.isScheduledNight,
        dayNightScheduler.nextTransitionLabel
    ) { settings, scheduledNight, nextLabel ->
        SettingsUiState(
            settings = settings,
            isScheduledNight = scheduledNight,
            effectiveIsNight = DayNightScheduleCalculator.resolveIsNight(
                settings.themeMode,
                scheduledNight
            ),
            nextTransitionLabel = nextLabel
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun selectTheme(themeId: EPustakThemeId) {
        viewModelScope.launch {
            preferencesRepository.setThemeId(themeId)
        }
    }

    fun selectThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setFontSize(sizeSp: Float) {
        viewModelScope.launch {
            preferencesRepository.setFontSizeSp(sizeSp)
        }
    }

    fun setLineHeight(multiplier: Float) {
        viewModelScope.launch {
            preferencesRepository.setLineHeightMultiplier(multiplier)
        }
    }

    fun setUseSerif(useSerif: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setUseSerifFont(useSerif)
        }
    }

    fun setScreenPrivacy(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setScreenPrivacyEnabled(enabled)
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setKeepScreenOn(enabled)
        }
    }

    class Factory(
        private val preferencesRepository: PreferencesRepository,
        private val dayNightScheduler: DayNightScheduler
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(preferencesRepository, dayNightScheduler) as T
        }
    }
}
