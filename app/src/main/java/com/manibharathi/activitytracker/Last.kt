package com.manibharathi.activitytracker

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.view.View
import android.widget.EditText
import android.widget.RemoteViews
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

object Last {
    private fun p(c: Context) = c.getSharedPreferences("activity", 0)

    fun due(c: Context, id: Long, date: String): Boolean {
        val set = p(c).getStringSet("days|$id", null) ?: return true
        val cal = Calendar.getInstance()
        cal.time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date) ?: return true
        return cal.get(Calendar.DAY_OF_WEEK).toString() in set
    }

    fun days(c: Context, id: Long, saved: () -> Unit) {
        val names = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
        val set = p(c).getStringSet("days|$id", null)
        val checked = BooleanArray(7) { set == null || "${it + 1}" in set }
        AlertDialog.Builder(c).setTitle("Repeat on").setMultiChoiceItems(names, checked) { _, i, v -> checked[i] = v }
            .setNegativeButton("Cancel", null).setPositiveButton("Save") { _, _ ->
                val chosen = (0..6).filter { checked[it] }.map { "${it + 1}" }.toSet()
                val e = p(c).edit()
                if (chosen.isEmpty() || chosen.size == 7) e.remove("days|$id") else e.putStringSet("days|$id", chosen)
                e.apply()
                saved()
            }.show()
    }

    fun counters(c: Context) {
        val prefs = c.getSharedPreferences("tap_activity", 0)
        val all = JSONObject(prefs.getString("counters", "{}") ?: "{}")
        val names = all.keys().asSequence().toList()
        val rows = names.map { "$it: ${all.getInt(it)}" } + "+ Add new" + "History (7 days)"
        AlertDialog.Builder(c).setTitle("My counters").setItems(rows.toTypedArray()) { _, i ->
            when {
                i < names.size -> counter(c, names[i])
                i == names.size -> {
                    val field = EditText(c).apply { hint = "Name" }
                    AlertDialog.Builder(c).setTitle("New counter").setView(field).setPositiveButton("Add") { _, _ ->
                        val n = field.text.toString().trim()
                        if (n.isNotEmpty() && !all.has(n)) prefs.edit().putString("counters", all.put(n, 0).toString()).apply()
                        counters(c)
                    }.show()
                }
                else -> {
                    val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val text = (0..6).joinToString("\n") { o ->
                        val d = f.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -o) }.time)
                        "$d: ${prefs.getInt("taph|$d", 0)}"
                    }
                    AlertDialog.Builder(c).setTitle("Counter taps").setMessage(text).setPositiveButton("OK", null).show()
                }
            }
        }.setNegativeButton("Close", null).show()
    }

    private fun counter(c: Context, name: String) {
        val prefs = c.getSharedPreferences("tap_activity", 0)
        val all = JSONObject(prefs.getString("counters", "{}") ?: "{}")
        fun save() = prefs.edit().putString("counters", all.toString()).apply()
        AlertDialog.Builder(c).setTitle(name).setMessage("${all.getInt(name)}")
            .setPositiveButton("+1") { _, _ ->
                all.put(name, all.getInt(name) + 1); save()
                val key = "taph|" + TrackerPrefs.today()
                prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
                counter(c, name)
            }
            .setNeutralButton("Delete") { _, _ -> all.remove(name); save(); counters(c) }
            .setNegativeButton("Back") { _, _ -> counters(c) }.show()
    }

    private fun look(c: Context) = c.getSharedPreferences("activity_tracker", 0)
    fun toggleDark(a: Activity) { look(a).edit().putBoolean("dark", !look(a).getBoolean("dark", false)).apply(); a.recreate() }
    fun nextColor(a: Activity) { look(a).edit().putInt("theme", (look(a).getInt("theme", 0) + 1) % 3).apply(); a.recreate() }

    fun theme(a: Activity, root: View) {
        val dark = look(a).getBoolean("dark", false)
        val color = look(a).getInt("theme", 0)
        if (!dark && color == 0) return
        // Channel rotation changes the accent colour and leaves white and grey as they are.
        val v = FloatArray(20)
        for (row in 0..2) v[row * 5 + (row + 3 - color) % 3] = 1f
        v[18] = 1f
        val m = ColorMatrix(v)
        // Lightness inversion that keeps hues.
        if (dark) m.postConcat(ColorMatrix(floatArrayOf(
            .333f, -.667f, -.667f, 0f, 255f,
            -.667f, .333f, -.667f, 0f, 255f,
            -.667f, -.667f, .333f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f)))
        root.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = ColorMatrixColorFilter(m) })
        if (dark) {
            a.window.statusBarColor = Color.BLACK
            a.window.navigationBarColor = Color.BLACK
            a.window.decorView.systemUiVisibility = 0
        }
    }
}

class StepWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) { refresh(context) }
    companion object {
        fun refresh(c: Context) {
            val views = RemoteViews(c.packageName, R.layout.widget_steps)
            views.setTextViewText(R.id.widget_text, "${TrackerPrefs.steps(c)} steps\nGoal ${TrackerPrefs.goal(c)}")
            views.setOnClickPendingIntent(R.id.widget_text, PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            AppWidgetManager.getInstance(c).updateAppWidget(ComponentName(c, StepWidget::class.java), views)
        }
    }
}
