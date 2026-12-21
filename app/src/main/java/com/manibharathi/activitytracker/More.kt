package com.manibharathi.activitytracker

import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.widget.EditText

object More {
    private fun p(c: Context) = c.getSharedPreferences("activity_tracker", 0)
    private fun show(c: Context, title: String, message: String) {
        AlertDialog.Builder(c).setTitle(title).setMessage(message).setPositiveButton("OK", null).show()
    }
    private fun goal(c: Context) = TrackerPrefs.goal(c).coerceAtLeast(1)

    fun stepStreak(c: Context): Int {
        var day = if (TrackerPrefs.history(c, 0) >= goal(c)) 0 else 1
        var n = 0
        while (TrackerPrefs.history(c, day) >= goal(c)) { n++; day++ }
        return n
    }

    fun monthly(c: Context) {
        val days = (0..29).map { TrackerPrefs.history(c, it) }
        val active = days.count { it > 0 }
        show(c, "Last 30 days", "Total: ${days.sum()} steps\nActive days: $active\nAverage: ${if (active == 0) 0 else days.sum() / active}\nBest day: ${days.maxOrNull() ?: 0}\nGoal streak: ${stepStreak(c)} days")
    }

    fun badges(c: Context) {
        val all = p(c).all.filterKeys { it.startsWith("history_") }.values.filterIsInstance<Int>()
        fun mark(ok: Boolean) = if (ok) "🏅" else "🔒"
        show(c, "Badges", "${mark(all.any { it >= 10000 })} 10,000 steps in a day\n${mark(stepStreak(c) >= 7)} 7 day goal streak\n${mark(all.sum() >= 100000)} 1,00,000 total steps")
    }

    fun water(c: Context) {
        val key = "water_" + TrackerPrefs.today()
        val n = p(c).getInt(key, 0)
        AlertDialog.Builder(c).setTitle("Water today").setMessage("$n glasses")
            .setPositiveButton("+1 glass") { _, _ -> p(c).edit().putInt(key, n + 1).apply(); water(c) }
            .setNeutralButton("Undo") { _, _ -> p(c).edit().putInt(key, (n - 1).coerceAtLeast(0)).apply(); water(c) }
            .setNegativeButton("Close", null).show()
    }

    fun walk(c: Context) {
        val start = p(c).getLong("walk_start", 0L)
        val b = AlertDialog.Builder(c).setTitle("Walk session").setNegativeButton("Close", null)
        if (start == 0L) {
            b.setMessage("Start a new walk. Steps count only during your tracking hours.")
                .setPositiveButton("Start") { _, _ -> p(c).edit().putLong("walk_start", System.currentTimeMillis()).putInt("walk_steps", TrackerPrefs.steps(c)).putString("walk_day", TrackerPrefs.today()).apply() }
        } else {
            val sameDay = p(c).getString("walk_day", "") == TrackerPrefs.today()
            val steps = (TrackerPrefs.steps(c) - if (sameDay) p(c).getInt("walk_steps", 0) else 0).coerceAtLeast(0)
            b.setMessage("$steps steps\n${(System.currentTimeMillis() - start) / 60000} min")
                .setPositiveButton("Stop") { _, _ -> p(c).edit().remove("walk_start").apply() }
        }
        b.show()
    }

    fun note(c: Context, id: Long, date: String) {
        val prefs = c.getSharedPreferences("activity", 0)
        val key = "note|$id|$date"
        val field = EditText(c).apply { setText(prefs.getString(key, "")) }
        AlertDialog.Builder(c).setTitle("Note for $date").setView(field).setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ -> prefs.edit().putString(key, field.text.toString()).apply() }.show()
    }

    fun goalCheck(c: Context) {
        val today = TrackerPrefs.today()
        if (TrackerPrefs.steps(c) < goal(c) || p(c).getString("goal_notified", "") == today) return
        p(c).edit().putString("goal_notified", today).apply()
        val m = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        m.createNotificationChannel(NotificationChannel("goal", "Goal reached", NotificationManager.IMPORTANCE_DEFAULT))
        m.notify(72, Notification.Builder(c, "goal").setSmallIcon(android.R.drawable.star_on)
            .setContentTitle("Goal reached!").setContentText("Streak: ${stepStreak(c)} days").build())
    }
}
