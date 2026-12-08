package `in`.satishyadav.epustak.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import `in`.satishyadav.epustak.domain.model.EPustakThemeId
import `in`.satishyadav.epustak.domain.model.ReaderSettings
import `in`.satishyadav.epustak.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.epustakDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "epustak_settings"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT_MULTIPLIER = floatPreferencesKey("line_height_multiplier")
        val HORIZONTAL_MARGIN_DP = floatPreferencesKey("horizontal_margin_dp")
        val USE_SERIF_FONT = booleanPreferencesKey("use_serif_font")
        val SCREEN_PRIVACY_ENABLED = booleanPreferencesKey("screen_privacy_enabled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    }

    val settingsFlow: Flow<ReaderSettings> = context.epustakDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            ReaderSettings(
                themeId = EPustakThemeId.fromKey(prefs[Keys.THEME_ID]),
                themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
                fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 18f).coerceIn(13f, 30f),
                lineHeightMultiplier = (prefs[Keys.LINE_HEIGHT_MULTIPLIER] ?: 1.55f).coerceIn(1.2f, 2.2f),
                horizontalMarginDp = (prefs[Keys.HORIZONTAL_MARGIN_DP] ?: 22f).coerceIn(8f, 48f),
                useSerifFont = prefs[Keys.USE_SERIF_FONT] ?: true,
                screenPrivacyEnabled = prefs[Keys.SCREEN_PRIVACY_ENABLED] ?: false,
                keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false
            )
        }

    suspend fun setThemeId(themeId: EPustakThemeId) {
        context.epustakDataStore.edit { it[Keys.THEME_ID] = themeId.storageKey }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        context.epustakDataStore.edit { it[Keys.THEME_MODE] = themeMode.storageKey }
    }

    suspend fun setFontSizeSp(fontSizeSp: Float) {
        context.epustakDataStore.edit { it[Keys.FONT_SIZE_SP] = fontSizeSp.coerceIn(13f, 30f) }
    }

    suspend fun setLineHeightMultiplier(multiplier: Float) {
        context.epustakDataStore.edit { it[Keys.LINE_HEIGHT_MULTIPLIER] = multiplier.coerceIn(1.2f, 2.2f) }
    }

    suspend fun setHorizontalMarginDp(marginDp: Float) {
        context.epustakDataStore.edit { it[Keys.HORIZONTAL_MARGIN_DP] = marginDp.coerceIn(8f, 48f) }
    }

    suspend fun setUseSerifFont(useSerif: Boolean) {
        context.epustakDataStore.edit { it[Keys.USE_SERIF_FONT] = useSerif }
    }

    suspend fun setScreenPrivacyEnabled(enabled: Boolean) {
        context.epustakDataStore.edit { it[Keys.SCREEN_PRIVACY_ENABLED] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.epustakDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }
}
