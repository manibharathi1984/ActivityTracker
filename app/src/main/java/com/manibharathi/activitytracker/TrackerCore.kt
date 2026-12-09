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
import java.util.*
object TrackerPrefs {
 private const val FILE="activity_tracker"; private fun p(c:Context)=c.getSharedPreferences(FILE,Context.MODE_PRIVATE)
 fun startMinute(c:Context)=p(c).getInt("start_minute",360); fun endMinute(c:Context)=p(c).getInt("end_minute",1080)
 fun goal(c:Context)=p(c).getInt("goal",10000); fun enabled(c:Context)=p(c).getBoolean("enabled",true)
 fun setEnabled(c:Context,v:Boolean){p(c).edit().putBoolean("enabled",v).apply()}
 fun setStart(c:Context,v:Int){p(c).edit().putInt("start_minute",v).apply()};fun setEnd(c:Context,v:Int){p(c).edit().putInt("end_minute",v).apply()}
 fun setGoal(c:Context,v:Int){p(c).edit().putInt("goal",v).apply()}
 fun today()=SimpleDateFormat("yyyyMMdd",Locale.US).format(Date())
 fun steps(c:Context):Int{val x=p(c);return if(x.getString("day","")!=today())0 else x.getInt("steps",0)}
 fun addSteps(c:Context,n:Int){if(n<=0)return;val x=p(c);val day=today();val v=(if(x.getString("day","")==day)x.getInt("steps",0)else 0)+n;x.edit().putString("day",day).putInt("steps",v).putInt("history_"+day,v).apply()}
 fun resetBaseline(c:Context){p(c).edit().putFloat("last_total",-1f).apply()};fun lastTotal(c:Context)=p(c).getFloat("last_total",-1f);fun saveTotal(c:Context,v:Float){p(c).edit().putFloat("last_total",v).apply()}
 fun inWindow(c:Context,now:Calendar=Calendar.getInstance()):Boolean{if(!enabled(c))return false;val v=now.get(Calendar.HOUR_OF_DAY)*60+now.get(Calendar.MINUTE);val s=startMinute(c);val e=endMinute(c);if(s==e)return false;return if(s<e)v>=s&&v<e else v>=s||v<e}
 fun formatMinute(v:Int):String{val h=v/60;val m=v%60;val suffix=if(h<12)"AM" else "PM";val hour=when(h%12){0->12;else->h%12};return String.format(Locale.getDefault(),"%02d:%02d %s",hour,m,suffix)}
}
object ScheduleManager{
 const val ACTION_WINDOW_START="com.manibharathi.activitytracker.WINDOW_START";const val ACTION_WINDOW_END="com.manibharathi.activitytracker.WINDOW_END";private const val REQ=4102
 fun apply(context:Context,resetIfStarting:Boolean=false){val c=context.applicationContext;val missing=Build.VERSION.SDK_INT>=29&&c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED
 if(!TrackerPrefs.enabled(c)||!TrackerPrefs.inWindow(c)||missing)c.stopService(Intent(c,StepTrackingService::class.java))else{if(resetIfStarting)TrackerPrefs.resetBaseline(c);val i=Intent(c,StepTrackingService::class.java);if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i)else c.startService(i)};schedule(c,Calendar.getInstance())}
 private fun schedule(c:Context,now:Calendar){val am=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager;listOf(ACTION_WINDOW_START,ACTION_WINDOW_END).forEachIndexed{i,a->val old=PendingIntent.getBroadcast(c,REQ+i,Intent(c,ScheduleReceiver::class.java).setAction(a),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE);if(old!=null){am.cancel(old);old.cancel()}}
 if(!TrackerPrefs.enabled(c)||TrackerPrefs.startMinute(c)==TrackerPrefs.endMinute(c))return
 val candidates=ArrayList<Pair<Long,String>>();for(offset in 0..1)for(item in listOf(TrackerPrefs.startMinute(c) to ACTION_WINDOW_START,TrackerPrefs.endMinute(c) to ACTION_WINDOW_END)){val t=Calendar.getInstance().apply{timeInMillis=now.timeInMillis;add(Calendar.DAY_OF_YEAR,offset);set(Calendar.HOUR_OF_DAY,item.first/60);set(Calendar.MINUTE,item.first%60);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)};if(t.timeInMillis>now.timeInMillis)candidates.add(t.timeInMillis to item.second)}
 val next=candidates.minByOrNull{it.first}?:return;val req=if(next.second==ACTION_WINDOW_START)REQ else REQ+1;val pi=PendingIntent.getBroadcast(c,req,Intent(c,ScheduleReceiver::class.java).setAction(next.second),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE);if(Build.VERSION.SDK_INT>=23)am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.first,pi)else am.set(AlarmManager.RTC_WAKEUP,next.first,pi)}
}
class ScheduleReceiver:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){when(intent.action){ScheduleManager.ACTION_WINDOW_START->TrackerPrefs.resetBaseline(context);ScheduleManager.ACTION_WINDOW_END->context.stopService(Intent(context,StepTrackingService::class.java))};ScheduleManager.apply(context)}}
class BootReceiver:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){ScheduleManager.apply(context)}}
