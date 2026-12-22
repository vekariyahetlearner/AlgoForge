package com.algoforge.dsa

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.*
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.*

private const val REMINDER_CHANNEL = "study_reminders"
private const val REMINDER_REQUEST = 4042
private const val REMINDER_NOTIF_ID = 4043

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
    fun ensureChannel(context: Context) {
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        val ch = NotificationChannel(REMINDER_CHANNEL, "Study reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Optional streak-at-risk and due-revision nudges"
        }
        mgr.createNotificationChannel(ch)
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, REMINDER_REQUEST,
        Intent(context, ReminderReceiver::class.java).setAction("com.algoforge.dsa.REMINDER_TICK"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun scheduleNext(context: Context, hour: Int, minute: Int) {
        ensureChannel(context)
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val next = nextReminder(ZonedDateTime.now(), hour, minute)
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), pendingIntent(context))
    }

    fun cancel(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        alarm.cancel(pendingIntent(context))
    }

    fun hasPermission(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun canPost(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return hasPermission(context) && manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(REMINDER_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun show(context: Context, title: String, body: String, shortcut: String) {
        if (!canPost(context)) return
        ensureChannel(context)
        val open = Intent(context, MainActivity::class.java).apply {
            action = "com.algoforge.dsa.ACTION_SHORTCUT"
            putExtra("shortcut", shortcut)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(context, 4044, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(context, REMINDER_CHANNEL)
            .setSmallIcon(R.drawable.forge_mark)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        context.getSystemService(NotificationManager::class.java)?.notify(REMINDER_NOTIF_ID, notif)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("reminders_v1", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("enabled", false)) return
        val hour = prefs.getInt("hour", 20)
        val minute = prefs.getInt("minute", 0)
        ReminderScheduler.scheduleNext(context, hour, minute)
        if (intent.action != "com.algoforge.dsa.REMINDER_TICK" || !ReminderScheduler.canPost(context)) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as AlgoForgeApplication
                val dao = app.repository.dao
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone)
                val attempts = dao.attempts().first()
                val challenges = dao.challengeAttempts().first()
                val completed = context.getSharedPreferences("reading_tools", 0).all
                    .filterKeys { it.startsWith("done/") }.values.filterIsInstance<Long>()
                val quizDays = context.getSharedPreferences("study_sessions", 0)
                    .getStringSet("quizDays", emptySet()).orEmpty()
                    .mapNotNull { runCatching { LocalDate.parse(it.substringBefore('/')) }.getOrNull() }
                val activeDates = (attempts.map { it.at } + challenges.map { it.at } + completed)
                    .map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.toSet() + quizDays
                val calendar = app.leetCode.profile?.calendar
                val utc = LocalDate.now(ZoneOffset.UTC)
                if (today in activeDates || calendar?.counts?.containsKey(utc) == true) return@launch
                val currentStreak = calendar?.let { streak(utc, it.counts.keys) } ?: streak(today, activeDates)
                val manual = dao.revisions().first()
                val auto = context.getSharedPreferences("learning_v1", 0).getBoolean("automaticReviews", true)
                val reviews = learningReviews(attempts, manual, auto)
                val revisit = dao.progress().first().filter { it.status == "REVISIT" }.map { it.problemId }
                val dueCount = pendingIds(reviews, revisit, System.currentTimeMillis()).size

                when {
                    currentStreak > 0 ->
                        ReminderScheduler.show(context, "Keep your $currentStreak-day streak alive",
                            if (calendar == null) "Log one problem, chapter, or quiz today."
                            else "Submit a solution on LeetCode today.", "daily")
                    dueCount > 0 ->
                        ReminderScheduler.show(context, "$dueCount ${if (dueCount == 1) "review" else "reviews"} ready",
                            "Quick recall checks are waiting for you.", "pending")
                    else ->
                        ReminderScheduler.show(context, "Ready for 10 minutes of DSA?",
                            "Pick up a guided session or today’s daily challenge.", "session")
                }
            } finally {
                pending.finish()
            }
        }
    }
}
