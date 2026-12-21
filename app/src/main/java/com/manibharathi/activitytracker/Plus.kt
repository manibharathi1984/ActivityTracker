package com.manibharathi.activitytracker

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.CountDownTimer
import org.json.JSONArray
import java.util.Calendar

object Plus {
    private fun p(c: Context) = c.getSharedPreferences("activity", 0)
    private fun habits(c: Context): List<Pair<Long, String>> {
        val a = JSONArray(p(c).getString("items", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }.map { it.getLong("id") to it.getString("name") }
    }
    private fun done(c: Context) = p(c).getStringSet("done", emptySet()) ?: emptySet()

    fun schedule(c: Context) {
        val pi = PendingIntent.getBroadcast(c, 5200, Intent(c, PlusReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 60000, AlarmManager.INTERVAL_FIFTEEN_MINUTES, pi)
    }

    private fun send(c: Context, id: Int, title: String, text: String) {
        val m = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        m.createNotificationChannel(NotificationChannel("plus", "Reminders", NotificationManager.IMPORTANCE_DEFAULT))
        m.notify(id, Notification.Builder(c, "plus").setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(title).setContentText(text).build())
    }

    fun tick(c: Context) {
        val now = Calendar.getInstance()
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val today = TrackerPrefs.today()
        val prefs = p(c)

        habits(c).forEach { (id, name) ->
            val at = prefs.getInt("remind|$id", -1)
            if (at >= 0 && minute - at in 0..120 && "$id|$today" !in done(c) && Last.due(c, id, today) && prefs.getString("sent|$id", "") != today) {
                send(c, id.toInt(), "Habit reminder", name)
                prefs.edit().putString("sent|$id", today).apply()
            }
        }

        if (prefs.getBoolean("idle_on", false) && TrackerPrefs.inWindow(c)) {
            val time = System.currentTimeMillis()
            val steps = TrackerPrefs.steps(c)
            val gap = time - prefs.getLong("idle_tick", 0L) > 45 * 60000
            val e = prefs.edit().putLong("idle_tick", time)
            val moved = steps - prefs.getInt("idle_steps", 0)
            if (gap || moved >= 50 || moved < 0) e.putInt("idle_steps", steps).putLong("idle_time", time)
            else if (time - prefs.getLong("idle_time", time) >= 60 * 60000) {
                send(c, 73, "Time to move", "Very few steps in the last hour")
                e.putLong("idle_time", time)
            }
            e.apply()
        }

        if (now.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY && minute >= 20 * 60 && prefs.getString("week_sent", "") != today) {
            val steps = (0..6).sumOf { TrackerPrefs.history(c, it) }
            val days = (0..6).map { o -> Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -o) } }
                .map { String.format(java.util.Locale.US, "%tF", it) }
            val count = done(c).count { it.substringAfter('|') in days }
            send(c, 74, "Weekly summary", "$steps steps, $count habits completed")
            prefs.edit().putString("week_sent", today).apply()
        }
    }

    fun reminder(c: Context, id: Long) {
        AlertDialog.Builder(c).setTitle("Reminder")
            .setPositiveButton("Set time") { _, _ ->
                TimePickerDialog(c, { _, h, m -> p(c).edit().putInt("remind|$id", h * 60 + m).remove("sent|$id").apply(); schedule(c) }, 7, 0, false).show()
            }
            .setNegativeButton("Turn off") { _, _ -> p(c).edit().remove("remind|$id").apply() }.show()
    }

    private fun number(text: String, other: Int) = Regex("\\d+").find(text)?.value?.toIntOrNull()?.takeIf { it > 0 } ?: other

    fun count(c: Context, id: Long, date: String, target: String, finished: () -> Unit) {
        val key = "count|$id|$date"
        val goal = number(target, 8)
        val n = p(c).getInt(key, 0)
        AlertDialog.Builder(c).setTitle("Count").setMessage("$n / $goal")
            .setPositiveButton("+1") { _, _ ->
                p(c).edit().putInt(key, n + 1).apply()
                if (n + 1 >= goal) finished() else count(c, id, date, target, finished)
            }
            .setNegativeButton("Close", null).show()
    }

    fun timer(c: Context, target: String, finished: () -> Unit) {
        val d = AlertDialog.Builder(c).setTitle("Timer (keep this open)").setMessage("Starting")
            .setNegativeButton("Stop", null).setCancelable(false).show()
        val t = object : CountDownTimer(number(target, 30) * 60000L, 1000L) {
            override fun onTick(ms: Long) { d.setMessage("%02d:%02d".format(ms / 60000, ms / 1000 % 60)) }
            override fun onFinish() { d.dismiss(); finished() }
        }.start()
        d.setOnDismissListener { t.cancel() }
    }

    fun skip(c: Context, id: Long, date: String) {
        val set = (p(c).getStringSet("skip", emptySet()) ?: emptySet()).toMutableSet()
        set.add("$id|$date")
        p(c).edit().putStringSet("skip", set).apply()
    }
    fun skipped(c: Context, id: Long, date: String) = !Last.due(c, id, date) || p(c).getStringSet("skip", emptySet())?.contains("$id|$date") == true

    fun dashboard(c: Context) {
        val today = TrackerPrefs.today()
        val items = habits(c)
        val tap = c.getSharedPreferences("tap_activity", 0)
        val water = c.getSharedPreferences("activity_tracker", 0).getInt("water_$today", 0)
        AlertDialog.Builder(c).setTitle("Today").setMessage("Steps: ${TrackerPrefs.steps(c)} / ${TrackerPrefs.goal(c)}\nHabits: ${items.count { "${it.first}|$today" in done(c) }} / ${items.size}\nTap: ${tap.getInt("single", 0)} single, ${tap.getInt("parent", 0)} parent\nWater: $water glasses")
            .setPositiveButton("OK", null).show()
    }

    fun toggleIdle(c: Context) {
        val on = !p(c).getBoolean("idle_on", false)
        p(c).edit().putBoolean("idle_on", on).remove("idle_tick").apply()
        schedule(c)
        android.widget.Toast.makeText(c, if (on) "Inactivity alert ON" else "Inactivity alert OFF", android.widget.Toast.LENGTH_SHORT).show()
    }
}

class PlusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { Plus.tick(context) }
}
