package `in`.satishyadav.epustak

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import `in`.satishyadav.epustak.core.time.DayNightScheduleCalculator
import `in`.satishyadav.epustak.core.time.DayNightScheduler
import `in`.satishyadav.epustak.domain.model.EPustakThemeId
import `in`.satishyadav.epustak.domain.model.ThemeMode
import `in`.satishyadav.epustak.presentation.theme.EPustakPalettes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ThemeSchedulerTest {

    @Test
    fun `boundary times 05_59 06_00 17_59 and 18_00 switch correctly across all 7 themes`() {
        val isNightAt0559 = DayNightScheduleCalculator.isNightTime(LocalTime.of(5, 59))
        val isNightAt0600 = DayNightScheduleCalculator.isNightTime(LocalTime.of(6, 0))
        val isNightAt1759 = DayNightScheduleCalculator.isNightTime(LocalTime.of(17, 59))
        val isNightAt1800 = DayNightScheduleCalculator.isNightTime(LocalTime.of(18, 0))

        assertTrue(isNightAt0559)
        assertFalse(isNightAt0600)
        assertFalse(isNightAt1759)
        assertTrue(isNightAt1800)

        assertEquals(7, EPustakThemeId.entries.size)
        for (themeId in EPustakThemeId.entries) {
            val paletteAt0559 = EPustakPalettes.resolve(
                themeId,
                DayNightScheduleCalculator.resolveIsNight(ThemeMode.AUTO, isNightAt0559)
            )
            val paletteAt0600 = EPustakPalettes.resolve(
                themeId,
                DayNightScheduleCalculator.resolveIsNight(ThemeMode.AUTO, isNightAt0600)
            )
            val paletteAt1759 = EPustakPalettes.resolve(
                themeId,
                DayNightScheduleCalculator.resolveIsNight(ThemeMode.AUTO, isNightAt1759)
            )
            val paletteAt1800 = EPustakPalettes.resolve(
                themeId,
                DayNightScheduleCalculator.resolveIsNight(ThemeMode.AUTO, isNightAt1800)
            )

            assertEquals(paletteAt0600, paletteAt1759)
            assertEquals(paletteAt0559, paletteAt1800)
            if (themeId.supportsNightVariant) {
                assertNotEquals(paletteAt0600.background, paletteAt1800.background)
            } else {
                // Sepia E-Ink stays flat matte paper
                assertTrue(paletteAt0600.isFlatMatte)
                assertEquals(paletteAt0600.background, paletteAt1800.background)
            }

            // Manual overrides override schedule regardless of time of day
            val forcedDay = EPustakPalettes.resolve(
                themeId,
                DayNightScheduleCalculator.resolveIsNight(ThemeMode.DAY, scheduledIsNight = true)
            )
            val forcedNight = EPustakPalettes.resolve(
                themeId,
                DayNightScheduleCalculator.resolveIsNight(ThemeMode.NIGHT, scheduledIsNight = false)
            )
            assertEquals(paletteAt0600, forcedDay)
            assertEquals(paletteAt1800, forcedNight)
        }
    }

    @Test
    fun `DayNightScheduler handles time timezone and date broadcast receivers cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val scheduler = DayNightScheduler(context, scope)
        scheduler.start()

        context.sendBroadcast(Intent(Intent.ACTION_TIME_CHANGED))
        context.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
        context.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))

        assertTrue(scheduler.nextTransitionLabel.value.isNotBlank())
        scheduler.stop()
        scope.cancel()
    }
}
