package com.manibharathi.activitytracker
import android.Manifest
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.location.*
import android.os.*
import android.hardware.*
import org.json.JSONObject
class ActivitySessionService:Service(),LocationListener,SensorEventListener{
 private lateinit var lm:LocationManager;private lateinit var sm:SensorManager;private var registered=false;private var previous:Location?=null
 override fun onCreate(){super.onCreate();lm=getSystemService(LOCATION_SERVICE) as LocationManager;sm=getSystemService(SENSOR_SERVICE) as SensorManager;val ch=NotificationChannel("activity_session","Activity session",NotificationManager.IMPORTANCE_LOW);getSystemService(NotificationManager::class.java).createNotificationChannel(ch);startForeground(72,Notification.Builder(this,"activity_session").setContentTitle("Activity session active").setContentText("Your session is being recorded").setSmallIcon(android.R.drawable.ic_menu_compass).setOngoing(true).build())}
 override fun onStartCommand(i:Intent?,f:Int,id:Int):Int{if(i?.getStringExtra("type")=="running")gps();val s=sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);if(s!=null&&Build.VERSION.SDK_INT>=29&&checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)==PackageManager.PERMISSION_GRANTED)registered=sm.registerListener(this,s,SensorManager.SENSOR_DELAY_NORMAL);return START_STICKY}
 private fun gps(){if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED)return;try{lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,2000L,2f,this)}catch(_:Exception){};try{lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,5000L,5f,this)}catch(_:Exception){}}
 override fun onLocationChanged(loc:Location){val p=getSharedPreferences("session_active",0);val old=previous;if(old!=null){val d=old.distanceTo(loc);if(d>=2f&&d<=100f){p.edit().putFloat("route_km",p.getFloat("route_km",0f)+d/1000f).apply();val arr=org.json.JSONArray(p.getString("route_points","[]"));arr.put(JSONObject().put("lat",loc.latitude).put("lon",loc.longitude).put("time",loc.time));p.edit().putString("route_points",arr.toString()).apply()}};previous=loc}
 override fun onSensorChanged(e:SensorEvent){if(e.sensor.type==Sensor.TYPE_STEP_COUNTER){val p=getSharedPreferences("session_active",0);val n=e.values[0];val old=p.getFloat("session_sensor_total",-1f);if(old>=0&&n>=old)p.edit().putInt("session_steps",p.getInt("session_steps",0)+(n-old).toInt()).apply();p.edit().putFloat("session_sensor_total",n).apply()}}
 override fun onAccuracyChanged(s:Sensor?,a:Int){};override fun onProviderEnabled(p:String){};override fun onProviderDisabled(p:String){};override fun onStatusChanged(p:String?,s:Int,e:Bundle?){}
 override fun onDestroy(){try{lm.removeUpdates(this)}catch(_:Exception){};if(registered)sm.unregisterListener(this);super.onDestroy()}
 override fun onBind(i:Intent?):IBinder?=null
}
object SessionStore{
 fun list(c:android.content.Context)=org.json.JSONArray(c.getSharedPreferences("session_history",0).getString("items","[]"))
 fun add(c:android.content.Context,type:String,minutes:Int,steps:Int,km:Double){val old=list(c);val a=org.json.JSONArray();a.put(org.json.JSONObject().put("type",type).put("minutes",minutes).put("steps",steps).put("km",km).put("date",java.text.SimpleDateFormat("d MMM yyyy, h:mm a",java.util.Locale.getDefault()).format(java.util.Date())));for(i in 0 until old.length())a.put(old.getJSONObject(i));c.getSharedPreferences("session_history",0).edit().putString("items",a.toString()).apply()}
}