package com.manibharathi.activitytracker

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder

class StepTrackingService : Service(), SensorEventListener {
    private lateinit var sensorManager: SensorManager
    private var registered = false
    private var activeSensorType = -1

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(71, notification())
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val permissionMissing = Build.VERSION.SDK_INT >= 29 &&
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        if (permissionMissing) {
            TrackerPrefs.setSensorStatus(this, "Activity recognition permission is not allowed")
            stopSelf()
            return START_NOT_STICKY
        }
        if (!TrackerPrefs.inWindow(this)) {
            TrackerPrefs.setSensorStatus(this, "Tracking is outside the selected time range")
            stopSelf()
            return START_NOT_STICKY
        }
        if (registered) return START_STICKY
        val counter = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val detector = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        val selected = counter ?: detector
        if (selected == null) {
            TrackerPrefs.setSensorStatus(this, "This phone does not provide a step counter sensor")
            stopSelf()
            return START_NOT_STICKY
        }
        activeSensorType = selected.type
        registered = sensorManager.registerListener(this, selected, SensorManager.SENSOR_DELAY_UI)
        TrackerPrefs.setSensorStatus(this, if (registered) "Step sensor is active" else "Could not start the step sensor")
        if (!registered) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!TrackerPrefs.inWindow(this)) {
            TrackerPrefs.setSensorStatus(this, "Tracking is OFF outside the selected schedule")
            stopSelf()
            return
        }
        if (event.sensor.type == Sensor.TYPE_STEP_DETECTOR) {
            TrackerPrefs.addSteps(this, 1); refreshNotification()
            TrackerPrefs.setSensorStatus(this, "Step sensor is active")
            return
        }
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        val total = event.values.firstOrNull() ?: return
        val last = TrackerPrefs.lastTotal(this)
        if (last < 0f || total < last) {
            TrackerPrefs.saveTotal(this, total)
            TrackerPrefs.setSensorStatus(this, "Step sensor is active")
            return
        }
        val delta = (total - last).toInt()
        if (delta > 0) { TrackerPrefs.addSteps(this, delta); refreshNotification() }
        TrackerPrefs.saveTotal(this, total)
        TrackerPrefs.setSensorStatus(this, "Step sensor is active")
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onDestroy() {
        if (registered) sensorManager.unregisterListener(this)
        registered = false
        activeSensorType = -1
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    private fun refreshNotification() {
        More.goalCheck(this); StepWidget.refresh(this)
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(71, notification())
    }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("step_tracking", "Step tracking", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }
    private fun notification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "step_tracking") else Notification.Builder(this)
        return builder.setContentTitle("Activity Tracker")
            .setContentText("Today: ${TrackerPrefs.steps(this)} steps").setOnlyAlertOnce(true)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true).build()
    }
}
