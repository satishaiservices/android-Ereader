package `in`.satishyadav.epustak.domain.repository

import `in`.satishyadav.epustak.domain.model.EPustakThemeId
import `in`.satishyadav.epustak.domain.model.ReaderSettings
import `in`.satishyadav.epustak.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    val settings: Flow<ReaderSettings>
    suspend fun setThemeId(themeId: EPustakThemeId)
    suspend fun setThemeMode(themeMode: ThemeMode)
    suspend fun setFontSizeSp(fontSizeSp: Float)
    suspend fun setLineHeightMultiplier(multiplier: Float)
    suspend fun setHorizontalMarginDp(marginDp: Float)
    suspend fun setUseSerifFont(useSerif: Boolean)
    suspend fun setScreenPrivacyEnabled(enabled: Boolean)
    suspend fun setKeepScreenOn(enabled: Boolean)
}
