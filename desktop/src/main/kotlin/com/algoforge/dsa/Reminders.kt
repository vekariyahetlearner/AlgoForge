package com.algoforge.dsa

import android.content.Context
import android.widget.DesktopToastHost
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

internal class ReminderPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("reminders_v1", Context.MODE_PRIVATE)
    var enabled by mutableStateOf(prefs.getBoolean("enabled", false))
        private set
    var hour by mutableIntStateOf(prefs.getInt("hour", 20).coerceIn(0, 23))
        private set
    var minute by mutableIntStateOf(prefs.getInt("minute", 0).coerceIn(0, 59))
        private set

    fun set(enabled: Boolean, hour: Int, minute: Int, context: Context) {
        this.enabled = enabled
        this.hour = hour.coerceIn(0, 23)
        this.minute = minute.coerceIn(0, 59)
        prefs.edit().putBoolean("enabled", this.enabled).putInt("hour", this.hour).putInt("minute", this.minute).apply()
        if (this.enabled) ReminderScheduler.scheduleNext(context, this.hour, this.minute)
        else ReminderScheduler.cancel(context)
    }

    fun reloadFromPrefs() {
        enabled = prefs.getBoolean("enabled", false)
        hour = prefs.getInt("hour", 20).coerceIn(0, 23)
        minute = prefs.getInt("minute", 0).coerceIn(0, 59)
    }

    fun formattedTime(): String {
        val h12 = if (hour % 12 == 0) 12 else hour % 12
        val suffix = if (hour < 12) "AM" else "PM"
        return "$h12:${minute.toString().padStart(2, '0')} $suffix"
    }
}

internal fun nextReminder(now: ZonedDateTime, hour: Int, minute: Int): ZonedDateTime {
    val time = LocalTime.of(hour, minute)
    val today = now.toLocalDate()
    val candidate = today.atTime(time).atZone(now.zone)
    return if (candidate.isAfter(now)) candidate else today.plusDays(1).atTime(time).atZone(now.zone)
}

internal object ReminderScheduler {
    private val executor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "algoforge-reminder").apply { isDaemon = true }
    }
    private var scheduled: ScheduledFuture<*>? = null

    fun scheduleNext(context: Context, hour: Int, minute: Int) {
        cancel(context)
        val now = ZonedDateTime.now()
        val next = nextReminder(now, hour, minute)
        val delayMs = Duration.between(now, next).toMillis().coerceAtLeast(1000L)
        scheduled = executor.schedule({
            show(context, "Ready for 10 minutes of DSA?", "Pick up a guided session or today’s daily challenge.", "session")
            scheduleNext(context, hour, minute)
        }, delayMs, TimeUnit.MILLISECONDS)
    }

    fun cancel(@Suppress("UNUSED_PARAMETER") context: Context) {
        scheduled?.cancel(false)
        scheduled = null
    }

    fun hasPermission(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = true
    fun canPost(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = true

    fun show(@Suppress("UNUSED_PARAMETER") context: Context, title: String, body: String, @Suppress("UNUSED_PARAMETER") shortcut: String) {
        val os = System.getProperty("os.name").lowercase()
        val sent = if (os.contains("linux")) {
            runCatching {
                ProcessBuilder("notify-send", title, body).start()
                true
            }.getOrDefault(false)
        } else false
        if (!sent) DesktopToastHost.show("$title — $body")
    }
}
