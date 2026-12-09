package com.manibharathi.activitytracker

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var stepsText: TextView
    private lateinit var goalText: TextView
    private lateinit var statusText: TextView
    private lateinit var scheduleText: TextView
    private lateinit var distanceText: TextView
    private lateinit var caloriesText: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() { updateDashboard(); handler.postDelayed(this, 3000) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNeededPermissions()
        buildUi()
        ScheduleManager.apply(this)
        handler.post(refresh)
    }

    override fun onResume() {
        super.onResume()
        updateDashboard()
        ScheduleManager.apply(this)
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        super.onDestroy()
    }

    private fun requestNeededPermissions() {
        val needed = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.ACTIVITY_RECOGNITION)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        if (needed.isNotEmpty()) requestPermissions(needed.toTypedArray(), 12)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 12) {
            if (grantResults.any { it != PackageManager.PERMISSION_GRANTED }) {
                Toast.makeText(this, "Allow Activity Recognition and notifications for scheduled tracking.", Toast.LENGTH_LONG).show()
            } else ScheduleManager.apply(this)
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 30, 24, 24)
            setBackgroundColor(Color.rgb(246, 248, 252))
        }
        val title = text("Activity Tracker", 27f, Color.rgb(25, 35, 55), true)
        root.addView(title)
        root.addView(text("Phone-only • Offline step tracking", 14f, Color.GRAY, false))
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(20, 26, 20, 26)
            setBackgroundColor(Color.WHITE)
        }
        val label = text("TODAY'S STEPS", 14f, Color.DKGRAY, true)
        stepsText = text("0", 48f, Color.rgb(20, 145, 105), true)
        goalText = text("Goal: 10,000", 15f, Color.DKGRAY, false)
        card.addView(label); card.addView(stepsText); card.addView(goalText)
        root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 24 })
        statusText = text("Tracking status", 17f, Color.rgb(30, 50, 70), true)
        scheduleText = text("Schedule", 15f, Color.DKGRAY, false)
        distanceText = text("Distance: 0.00 km", 16f, Color.DKGRAY, false)
        caloriesText = text("Calories: 0 kcal (estimate)", 16f, Color.DKGRAY, false)
        root.addView(statusText); root.addView(scheduleText); root.addView(distanceText); root.addView(caloriesText)

        val settings = text("TRACKING SCHEDULE", 18f, Color.rgb(25, 35, 55), true)
        settings.setPadding(0, 28, 0, 10); root.addView(settings)
        root.addView(button("Change start time") { pickTime(true) })
        root.addView(button("Change end time") { pickTime(false) })
        root.addView(button("Daily step goal") { pickGoal() })
        root.addView(button("Enable / Disable tracking") {
            TrackerPrefs.setEnabled(this, !TrackerPrefs.enabled(this))
            ScheduleManager.apply(this, true); updateDashboard()
        })
        root.addView(button("Refresh tracking now") { ScheduleManager.apply(this); updateDashboard() })
        val note = text("Tracking runs only inside your selected time window. Screen-off tracking uses Android Step Counter and an ongoing notification. Steps outside the window are not added.", 13f, Color.GRAY, false)
        note.setPadding(0, 18, 0, 0); root.addView(note)
        setContentView(root)
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply { text = value; textSize = size; setTextColor(color); if (bold) setTypeface(null, 1); setPadding(0, 7, 0, 7) }

    private fun button(value: String, action: () -> Unit): Button =
        Button(this).apply { text = value; isAllCaps = false; setOnClickListener { action() } }

    private fun pickTime(isStart: Boolean) {
        val current = if (isStart) TrackerPrefs.startMinute(this) else TrackerPrefs.endMinute(this)
        TimePickerDialog(this, { _, hour, minute ->
            val v = hour * 60 + minute
            if (isStart) TrackerPrefs.setStart(this, v) else TrackerPrefs.setEnd(this, v)
            ScheduleManager.apply(this, true); updateDashboard()
        }, current / 60, current % 60, false).show()
    }

    private fun pickGoal() {
        val options = arrayOf("5,000", "7,500", "10,000", "12,500", "15,000", "20,000")
        android.app.AlertDialog.Builder(this).setTitle("Daily step goal").setItems(options) { _, which ->
            TrackerPrefs.setGoal(this, options[which].replace(",", "").toInt())
            updateDashboard()
        }.show()
    }

    private fun updateDashboard() {
        val count = TrackerPrefs.steps(this)
        val goal = TrackerPrefs.goal(this)
        stepsText.text = String.format(Locale.getDefault(), "%,d", count)
        goalText.text = "Goal: " + String.format(Locale.getDefault(), "%,d", goal) + " • " + (count * 100 / goal.coerceAtLeast(1)) + "%"
        statusText.text = if (TrackerPrefs.inWindow(this)) "● Tracking is ON" else "○ Tracking is OFF"
        statusText.setTextColor(if (TrackerPrefs.inWindow(this)) Color.rgb(20, 145, 105) else Color.GRAY)
        scheduleText.text = "Daily schedule: " + TrackerPrefs.formatMinute(TrackerPrefs.startMinute(this)) + " – " + TrackerPrefs.formatMinute(TrackerPrefs.endMinute(this))
        distanceText.text = String.format(Locale.getDefault(), "Distance: %.2f km (estimated)", count * 0.75 / 1000.0)
        caloriesText.text = String.format(Locale.getDefault(), "Calories: %.0f kcal (estimated)", count * 0.04)
    }
}
