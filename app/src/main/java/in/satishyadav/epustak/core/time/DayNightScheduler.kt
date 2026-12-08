package `in`.satishyadav.epustak.core.time

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import `in`.satishyadav.epustak.domain.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Pure schedule rules for 06:00 (Day) and 18:00 (Night) local device time transitions.
 */
object DayNightScheduleCalculator {
    const val DAY_START_HOUR = 6
    const val NIGHT_START_HOUR = 18

    /**
     * Day: 06:00 to 17:59 local time.
     * Night: 18:00 to 05:59 local time.
     */
    fun isNightTime(localTime: LocalTime): Boolean {
        val hour = localTime.hour
        return hour < DAY_START_HOUR || hour >= NIGHT_START_HOUR
    }

    fun nextBoundary(now: ZonedDateTime): ZonedDateTime {
        val today = now.toLocalDate()
        val hour = now.hour
        return when {
            hour < DAY_START_HOUR -> today.atTime(DAY_START_HOUR, 0).atZone(now.zone)
            hour < NIGHT_START_HOUR -> today.atTime(NIGHT_START_HOUR, 0).atZone(now.zone)
            else -> today.plusDays(1).atTime(DAY_START_HOUR, 0).atZone(now.zone)
        }
    }

    fun millisUntilNextBoundary(now: ZonedDateTime): Long {
        val next = nextBoundary(now)
        return Duration.between(now, next).toMillis().coerceAtLeast(1_000L)
    }

    fun resolveIsNight(themeMode: ThemeMode, scheduledIsNight: Boolean): Boolean = when (themeMode) {
        ThemeMode.AUTO -> scheduledIsNight
        ThemeMode.DAY -> false
        ThemeMode.NIGHT -> true
    }
}

/**
 * Combines coroutine boundary timers with system time/timezone/date BroadcastReceivers
 * to reliably transition between Day (06:00) and Night (18:00) palettes.
 */
class DayNightScheduler(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _isScheduledNight = MutableStateFlow(
        DayNightScheduleCalculator.isNightTime(LocalTime.now())
    )
    val isScheduledNight: StateFlow<Boolean> = _isScheduledNight.asStateFlow()

    private val _nextTransitionLabel = MutableStateFlow(formatNextTransition())
    val nextTransitionLabel: StateFlow<String> = _nextTransitionLabel.asStateFlow()

    private var timerJob: Job? = null
    private var receiverRegistered = false

    private val timeChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_DATE_CHANGED -> reschedule()
            }
        }
    }

    fun start() {
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_DATE_CHANGED)
            }
            ContextCompat.registerReceiver(
                context,
                timeChangeReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
        reschedule()
    }

    fun reschedule() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                val now = ZonedDateTime.now()
                _isScheduledNight.value = DayNightScheduleCalculator.isNightTime(now.toLocalTime())
                _nextTransitionLabel.value = formatNextTransition(now)
                val waitMillis = DayNightScheduleCalculator.millisUntilNextBoundary(now)
                delay(waitMillis)
            }
        }
    }

    fun stop() {
        timerJob?.cancel()
        timerJob = null
        if (receiverRegistered) {
            try {
                context.unregisterReceiver(timeChangeReceiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            receiverRegistered = false
        }
    }

    private fun formatNextTransition(now: ZonedDateTime = ZonedDateTime.now()): String {
        val next = DayNightScheduleCalculator.nextBoundary(now)
        val targetLabel = if (next.hour == DayNightScheduleCalculator.DAY_START_HOUR) "Day" else "Night"
        val timeText = next.format(DateTimeFormatter.ofPattern("HH:mm"))
        return "$targetLabel at $timeText"
    }
}
