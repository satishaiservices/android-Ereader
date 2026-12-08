package `in`.satishyadav.epustak.data.repository

import `in`.satishyadav.epustak.data.local.preferences.SettingsDataStore
import `in`.satishyadav.epustak.domain.model.EPustakThemeId
import `in`.satishyadav.epustak.domain.model.ReaderSettings
import `in`.satishyadav.epustak.domain.model.ThemeMode
import `in`.satishyadav.epustak.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow

class PreferencesRepositoryImpl(
    private val dataStore: SettingsDataStore
) : PreferencesRepository {

    override val settings: Flow<ReaderSettings> = dataStore.settingsFlow

    override suspend fun setThemeId(themeId: EPustakThemeId) = dataStore.setThemeId(themeId)

    override suspend fun setThemeMode(themeMode: ThemeMode) = dataStore.setThemeMode(themeMode)

    override suspend fun setFontSizeSp(fontSizeSp: Float) = dataStore.setFontSizeSp(fontSizeSp)

    override suspend fun setLineHeightMultiplier(multiplier: Float) =
        dataStore.setLineHeightMultiplier(multiplier)

    override suspend fun setHorizontalMarginDp(marginDp: Float) =
        dataStore.setHorizontalMarginDp(marginDp)

    override suspend fun setUseSerifFont(useSerif: Boolean) = dataStore.setUseSerifFont(useSerif)

    override suspend fun setScreenPrivacyEnabled(enabled: Boolean) =
        dataStore.setScreenPrivacyEnabled(enabled)

    override suspend fun setKeepScreenOn(enabled: Boolean) = dataStore.setKeepScreenOn(enabled)
}
