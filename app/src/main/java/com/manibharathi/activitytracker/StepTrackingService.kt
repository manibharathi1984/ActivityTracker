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

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(71, notification())
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val permissionMissing = Build.VERSION.SDK_INT >= 29 &&
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        if (!TrackerPrefs.inWindow(this) || permissionMissing) {
            stopSelf()
            return START_NOT_STICKY
        }
        val counter = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (counter == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!registered) registered = sensorManager.registerListener(this, counter, SensorManager.SENSOR_DELAY_NORMAL)
        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER || !TrackerPrefs.inWindow(this)) return
        val total = event.values.firstOrNull() ?: return
        val last = TrackerPrefs.lastTotal(this)
        if (last < 0f || total < last) {
            TrackerPrefs.saveTotal(this, total)
            return
        }
        val delta = (total - last).toInt()
        if (delta > 0) TrackerPrefs.addSteps(this, delta)
        TrackerPrefs.saveTotal(this, total)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onDestroy() {
        if (registered) sensorManager.unregisterListener(this)
        registered = false
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("step_tracking", "Step tracking", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }
    private fun notification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "step_tracking") else Notification.Builder(this)
        return builder.setContentTitle("Activity Tracker")
            .setContentText("Counting steps only during your scheduled hours")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true).build()
    }
}
