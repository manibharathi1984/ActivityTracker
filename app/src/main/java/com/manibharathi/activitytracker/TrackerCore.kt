package com.manibharathi.activitytracker

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
    fun autoRefreshSeconds(c: Context) = p(c).getInt("auto_refresh_seconds", 10).coerceIn(5, 300)
    fun setAutoRefreshSeconds(c: Context, value: Int) { p(c).edit().putInt("auto_refresh_seconds", value.coerceIn(5, 300)).apply() }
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
        prefs.edit().putString("day", day).putInt("steps", old + amount).putInt("history_" + day, old + amount).apply()
    }
    fun history(c: Context, offset: Int): Int { val cal=Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR,-offset) }; val key=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(cal.time); return p(c).getInt("history_"+key,0) }
    fun resetBaseline(c: Context) { p(c).edit().putFloat("last_total", -1f).apply() }
    fun lastTotal(c: Context) = p(c).getFloat("last_total", -1f)
    fun saveTotal(c: Context, v: Float) { p(c).edit().putFloat("last_total", v).apply() }
    fun sensorStatus(c: Context) = p(c).getString("sensor_status", "Waiting for step sensor") ?: "Waiting for step sensor"
    fun setSensorStatus(c: Context, value: String) { p(c).edit().putString("sensor_status", value).apply() }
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
        val permissionMissing = Build.VERSION.SDK_INT >= 29 &&
            c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        if (!TrackerPrefs.enabled(c)) {
            TrackerPrefs.setSensorStatus(c, "Step tracking is turned off in Settings")
            c.stopService(Intent(c, StepTrackingService::class.java))
        } else if (!TrackerPrefs.inWindow(c)) {
            TrackerPrefs.setSensorStatus(c, "Outside the selected tracking hours")
            c.stopService(Intent(c, StepTrackingService::class.java))
        } else if (permissionMissing) {
            TrackerPrefs.setSensorStatus(c, "Allow Activity recognition permission")
            c.stopService(Intent(c, StepTrackingService::class.java))
        } else {
            if (resetIfStarting) TrackerPrefs.resetBaseline(c)
            val i = Intent(c, StepTrackingService::class.java)
            runCatching { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i) }
        }
        scheduleNext(c, Calendar.getInstance())
    }

    private fun scheduleNext(c: Context, now: Calendar) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val actions = listOf(ACTION_WINDOW_START, ACTION_WINDOW_END)
        actions.forEachIndexed { index, action ->
            val old = PendingIntent.getBroadcast(c, REQ + index, Intent(c, ScheduleReceiver::class.java).setAction(action),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            if (old != null) { am.cancel(old); old.cancel() }
        }
        if (!TrackerPrefs.enabled(c) || TrackerPrefs.startMinute(c) == TrackerPrefs.endMinute(c)) return
        val candidates = ArrayList<Pair<Long, String>>()
        for (dayOffset in 0..1) {
            for (item in listOf(Pair(TrackerPrefs.startMinute(c), ACTION_WINDOW_START), Pair(TrackerPrefs.endMinute(c), ACTION_WINDOW_END))) {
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
        val request = if (next.second == ACTION_WINDOW_START) REQ else REQ + 1
        val pi = PendingIntent.getBroadcast(c, request, Intent(c, ScheduleReceiver::class.java).setAction(next.second),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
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
        Plus.schedule(context)
        ScheduleManager.apply(context)
    }
}
