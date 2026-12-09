package com.manibharathi.activitytracker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object TrackerPrefs {
    private const val FILE = "activity_tracker"
    private fun p(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    fun startMinute(c: Context) = p(c).getInt("start_minute", 6 * 60)
    fun endMinute(c: Context) = p(c).getInt("end_minute", 18 * 60)
    fun goal(c: Context) = p(c).getInt("goal", 10000)
    fun enabled(c: Context) = p(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) { p(c).edit().putBoolean("enabled", v).apply() }
    fun setStart(c: Context, v: Int) { p(c).edit().putInt("start_minute", v).apply() }
    fun setEnd(c: Context, v: Int) { p(c).edit().putInt("end_minute", v).apply() }
    fun setGoal(c: Context, v: Int) { p(c).edit().putInt("goal", v).apply() }
    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    fun steps(c: Context): Int {
        val prefs = p(c)
        if (prefs.getString("day", "") != today()) return 0
        return prefs.getInt("steps", 0)
    }
    fun addSteps(c: Context, amount: Int) {
        if (amount <= 0) return
        val prefs = p(c)
        val day = today()
        val old = if (prefs.getString("day", "") == day) prefs.getInt("steps", 0) else 0
        prefs.edit().putString("day", day).putInt("steps", old + amount).apply()
    }
    fun resetBaseline(c: Context) { p(c).edit().putFloat("last_total", -1f).apply() }
    fun lastTotal(c: Context) = p(c).getFloat("last_total", -1f)
    fun saveTotal(c: Context, v: Float) { p(c).edit().putFloat("last_total", v).apply() }
    fun inWindow(c: Context, now: Calendar = Calendar.getInstance()): Boolean {
        if (!enabled(c)) return false
        val current = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val start = startMinute(c); val end = endMinute(c)
        if (start == end) return false
        return if (start < end) current >= start && current < end else current >= start || current < end
    }
    fun formatMinute(value: Int): String {
        val h = value / 60; val m = value % 60
        val suffix = if (h < 12) "AM" else "PM"
        val hour = when (h % 12) { 0 -> 12; else -> h % 12 }
        return String.format(Locale.getDefault(), "%02d:%02d %s", hour, m, suffix)
    }
}

object ScheduleManager {
    const val ACTION_REFRESH = "com.manibharathi.activitytracker.REFRESH"
    const val ACTION_WINDOW_START = "com.manibharathi.activitytracker.WINDOW_START"
    const val ACTION_WINDOW_END = "com.manibharathi.activitytracker.WINDOW_END"
    private const val REQ = 4102

    fun apply(context: Context, resetIfStarting: Boolean = false) {
        val c = context.applicationContext
        val now = Calendar.getInstance()
        val start = TrackerPrefs.startMinute(c); val end = TrackerPrefs.endMinute(c)
        if (TrackerPrefs.enabled(c) && start != end) {
            if (TrackerPrefs.inWindow(c)) {
                if (resetIfStarting) TrackerPrefs.resetBaseline(c)
                startService(c)
            } else stopService(c)
        } else stopService(c)
        scheduleNext(c, now)
    }

    private fun startService(c: Context) {
        val i = Intent(c, StepTrackingService::class.java)
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
    }
    private fun stopService(c: Context) { c.stopService(Intent(c, StepTrackingService::class.java)) }

    private fun scheduleNext(c: Context, now: Calendar) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val start = TrackerPrefs.startMinute(c); val end = TrackerPrefs.endMinute(c)
        val candidates = ArrayList<Pair<Long, String>>()
        for (dayOffset in 0..1) {
            for (item in listOf(Pair(start, ACTION_WINDOW_START), Pair(end, ACTION_WINDOW_END))) {
                val t = Calendar.getInstance().apply {
                    timeInMillis = now.timeInMillis
                    add(Calendar.DAY_OF_YEAR, dayOffset)
                    set(Calendar.HOUR_OF_DAY, item.first / 60)
                    set(Calendar.MINUTE, item.first % 60)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                if (t.timeInMillis > now.timeInMillis) candidates.add(Pair(t.timeInMillis, item.second))
            }
        }
        val next = candidates.minByOrNull { it.first } ?: return
        val intent = Intent(c, ScheduleReceiver::class.java).setAction(next.second)
        val pi = PendingIntent.getBroadcast(c, REQ, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.first, pi)
        else am.set(AlarmManager.RTC_WAKEUP, next.first, pi)
    }
}

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ScheduleManager.ACTION_WINDOW_START -> TrackerPrefs.resetBaseline(context)
            ScheduleManager.ACTION_WINDOW_END -> context.stopService(Intent(context, StepTrackingService::class.java))
        }
        ScheduleManager.apply(context)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ScheduleManager.apply(context)
    }
}
