package com.manibharathi.activitytracker

import android.Manifest
import android.app.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max

class MainActivity : Activity() {
    private val bg=Color.rgb(245,248,252); private val ink=Color.rgb(20,35,55)
    private val muted=Color.rgb(119,135,153); private val teal=Color.rgb(0,157,137)
    private lateinit var body: LinearLayout
    private var tab="Today"
    private val handler=Handler(Looper.getMainLooper())
    private val ticker=object:Runnable{override fun run(){if(tab=="Today")show();handler.postDelayed(this,5000)}}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.statusBarColor=bg;window.navigationBarColor=Color.WHITE;if(Build.VERSION.SDK_INT>=23)window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;permissions();ScheduleManager.apply(this);show();handler.postDelayed(ticker,5000)}
    override fun onResume(){super.onResume();ScheduleManager.apply(this);show()}
    override fun onDestroy(){handler.removeCallbacks(ticker);super.onDestroy()}
    private fun permissions(){val p= arrayListOf<String>();if(Build.VERSION.SDK_INT>=29&&checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.ACTIVITY_RECOGNITION);if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.POST_NOTIFICATIONS);if(p.isNotEmpty())requestPermissions(p.toTypedArray(),5)}
    override fun onRequestPermissionsResult(r:Int,p:Array<out String>,g:IntArray){super.onRequestPermissionsResult(r,p,g);if(r==5)ScheduleManager.apply(this)}
    private fun show(){
        val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(bg)}
        val scroll=ScrollView(this).apply{isFillViewport=true;isVerticalScrollBarEnabled=false}
        body=LinearLayout(this).apply{orientation=1;setPadding(d(20),d(16),d(20),d(20))}
        scroll.addView(body);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val bottom=LinearLayout(this).apply{setBackgroundColor(Color.WHITE);gravity=Gravity.CENTER;setPadding(d(5),d(9),d(5),d(9));elevation=d(10).toFloat()}
        listOf("Today" to "⌂","Activities" to "✦","Reports" to "▥","Settings" to "⚙").forEach{(name,ico)->val v=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER;setOnClickListener{tab=name;show()};addView(t(ico,22f,if(tab==name)teal else muted,true));addView(t(name,10f,if(tab==name)teal else muted,true))};bottom.addView(v,LinearLayout.LayoutParams(0,-2,1f))}
        root.addView(bottom);when(tab){"Today"->dashboard();"Activities"->activities();"Reports"->reports();else->settings()};setContentView(root)
    }
    private fun dashboard(){
        val h=row();val brand=col();brand.addView(t("ACTIVITY TRACKER",10f,teal,true));brand.addView(t("Your day, in motion.",26f,ink,true));h.addView(brand,LinearLayout.LayoutParams(0,-2,1f));h.addView(pill(if(TrackerPrefs.inWindow(this))"● LIVE" else "○ PAUSED"));body.addView(h)
        body.addView(t(SimpleDateFormat("EEEE, d MMMM",Locale.getDefault()).format(Date()),13f,muted,false).also{it.setPadding(0,d(5),0,d(18))})
        val n=TrackerPrefs.steps(this);val goal=TrackerPrefs.goal(this);val pct=(n*100/max(1,goal)).coerceAtMost(100)
        val hero=LinearLayout(this).apply{orientation=1;setPadding(d(22),d(22),d(22),d(20));background=grad();elevation=d(4).toFloat()}
        hero.addView(t("TODAY'S STEPS",11f,Color.rgb(188,216,225),true))
        hero.addView(t(String.format(Locale.getDefault(),"%,d",n),48f,Color.WHITE,true).also{it.setPadding(0,d(8),0,0)})
        hero.addView(t("of "+String.format(Locale.getDefault(),"%,d",goal)+" steps",13f,Color.rgb(190,215,222),false))
        val track=FrameLayout(this).apply{background=shape(Color.argb(60,255,255,255),20);addView(View(this@MainActivity).apply{background=shape(Color.rgb(192,241,101),20)},FrameLayout.LayoutParams(-1,d(8)).apply{width=(resources.displayMetrics.widthPixels*.78*pct/100).toInt().coerceAtLeast(d(4))})}
        hero.addView(track,LinearLayout.LayoutParams(-1,d(8)).apply{topMargin=d(18)})
        val foot=row();foot.addView(t(pct.toString()+"% completed",12f,Color.WHITE,true),LinearLayout.LayoutParams(0,-2,1f));foot.addView(t(if(pct==100)"Goal reached ✓" else (goal-n).coerceAtLeast(0).toString()+" to go",12f,Color.rgb(195,241,105),true));hero.addView(foot.apply{setPadding(0,d(12),0,0)})
        body.addView(hero,lp().apply{bottomMargin=d(18)})
        body.addView(section("Your movement","TODAY"))
        val stats=row();stats.addView(stat("↗","DISTANCE",String.format(Locale.getDefault(),"%.2f km",n*.75/1000),"Stride estimate"),LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=d(6)});stats.addView(stat("◉","CALORIES",(n*.04).toInt().toString()+" kcal","Energy estimate"),LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=d(6)});body.addView(stats);body.addView(space(18))
        body.addView(section("Start an activity","QUICK START"))
        val quick=row();listOf("🚶" to "Walk","🏃" to "Run","◌" to "Move").forEach{(ic,name)->quick.addView(tile(ic,name){startSession(name.lowercase())},LinearLayout.LayoutParams(0,d(92),1f).apply{leftMargin=d(4);rightMargin=d(4)})};body.addView(quick);body.addView(space(18))
        body.addView(section("This week","7 DAY OVERVIEW"));body.addView(chart());body.addView(space(18))
        body.addView(section("More for your day","TOOLS"));body.addView(tool("📍","Parking tracker","Save a parking reminder"){parking()});body.addView(tool("▥","Full activity report","Review your weekly progress"){tab="Reports";show()})
    }
    private fun activities(){header("Activity hub","Choose how you want to move today.");activity("🚶","Walking","Track your everyday steps","Uses your phone's step counter"){startSession("walking")};activity("🏃","Running","Start and save a focused session","Timer + step difference; GPS pace not measured"){startSession("running")};activity("◌","Movement","Keep track of your active time","Daily movement and step goals"){startSession("movement")};activity("📍","Parking tracker","Save a parking time reminder","Add your own floor or landmark note"){parking()};activity("🎯","Daily step goal","Choose a personal target","Set 5,000 to 20,000 steps"){goalPicker()};body.addView(space(8));body.addView(t("Built for phone-only tracking",18f,ink,true));body.addView(t("No smartwatch required. Background step tracking uses the built-in Android step-counter sensor during your chosen schedule.",13f,muted,false))}
    private fun reports(){header("Your reports","A clearer picture of your activity and consistency.");val n=TrackerPrefs.steps(this);val goal=TrackerPrefs.goal(this);body.addView(stat("✦","TODAY",String.format(Locale.getDefault(),"%,d steps",n),(n*100/max(1,goal)).toString()+"% of daily goal"));body.addView(space(14));body.addView(section("Weekly steps","LAST 7 DAYS"));body.addView(chart());body.addView(space(14));body.addView(section("Fitness summary","ESTIMATES"));val r=row();r.addView(stat("↗","DISTANCE",String.format(Locale.getDefault(),"%.2f km",n*.75/1000),"Based on step count"),LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=d(6)});r.addView(stat("◉","CALORIES",(n*.04).toInt().toString()+" kcal","Rough estimate"),LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=d(6)});body.addView(r);body.addView(space(16));body.addView(t("About these estimates",17f,ink,true));body.addView(t("Distance uses an approximate 0.75 m stride and calories use a simple step multiplier. These are not medical measurements. Accurate route distance, pace and heart-rate require additional sensors or GPS tracking.",13f,muted,false))}
    private fun settings(){header("Settings","Your schedule. Your goals. Your control.");val c=card();c.addView(t("BACKGROUND TRACKING",11f,teal,true));c.addView(t("Scheduled step tracking",18f,ink,true).also{it.setPadding(0,d(8),0,d(5))});c.addView(t("Step counting runs only inside the time window below, including when the screen is off.",13f,muted,false));c.addView(space(10));c.addView(setting("Start time",TrackerPrefs.formatMinute(TrackerPrefs.startMinute(this))){pickTime(true)});c.addView(setting("End time",TrackerPrefs.formatMinute(TrackerPrefs.endMinute(this))){pickTime(false)});c.addView(setting("Tracking switch",if(TrackerPrefs.enabled(this))"Enabled" else "Disabled"){TrackerPrefs.setEnabled(this,!TrackerPrefs.enabled(this));ScheduleManager.apply(this,true);show()});body.addView(c);body.addView(space(12));val g=card();g.addView(t("DAILY TARGET",11f,teal,true));g.addView(setting("Step goal",String.format(Locale.getDefault(),"%,d steps",TrackerPrefs.goal(this))){goalPicker()});body.addView(g);body.addView(space(12));val about=card();about.addView(t("ABOUT ACTIVITY TRACKER",11f,teal,true));about.addView(t("Offline • Phone only • No watch needed",16f,ink,true).also{it.setPadding(0,d(8),0,d(5))});about.addView(t("Keep notifications allowed for the foreground tracking service. Android battery optimisation or force-stopping the app may interrupt background tracking.",13f,muted,false));body.addView(about)}
    private fun header(a:String,b:String){body.addView(t("ACTIVITY TRACKER",10f,teal,true));body.addView(t(a,28f,ink,true));body.addView(t(b,13f,muted,false).also{it.setPadding(0,d(4),0,d(18))})}
    private fun section(a:String,b:String):View{val r=row();r.addView(t(a,18f,ink,true),LinearLayout.LayoutParams(0,-2,1f));r.addView(t(b,9f,muted,true));return r.apply{setPadding(0,0,0,d(10))}}
    private fun stat(ic:String,label:String,value:String,hint:String):View{val c=card();c.addView(t(ic,20f,teal,true));c.addView(t(label,9f,muted,true).also{it.setPadding(0,d(5),0,d(2))});c.addView(t(value,19f,ink,true));c.addView(t(hint,10f,muted,false));return c}
    private fun tile(ic:String,label:String,act:()->Unit):View{val c=card();c.gravity=Gravity.CENTER;c.addView(t(ic,25f,teal,true));c.addView(t(label,12f,ink,true));c.setOnClickListener{act()};return c}
    private fun activity(ic:String,name:String,desc:String,detail:String,act:()->Unit){val c=card();val r=row();r.addView(t(ic,28f,teal,true),LinearLayout.LayoutParams(d(46),-2));val q=col();q.addView(t(name,17f,ink,true));q.addView(t(desc,12f,muted,false));q.addView(t(detail,10f,teal,false).also{it.setPadding(0,d(4),0,0)});r.addView(q,LinearLayout.LayoutParams(0,-2,1f));r.addView(t("›",26f,teal,true));c.addView(r);c.setOnClickListener{act()};body.addView(c);body.addView(space(9))}
    private fun tool(ic:String,name:String,desc:String,act:()->Unit){val c=card();val r=row();r.addView(t(ic,24f,teal,true),LinearLayout.LayoutParams(d(44),-2));val q=col();q.addView(t(name,15f,ink,true));q.addView(t(desc,11f,muted,false));r.addView(q,LinearLayout.LayoutParams(0,-2,1f));r.addView(t("›",24f,teal,true));c.addView(r);c.setOnClickListener{act()};body.addView(c);body.addView(space(8))}
    private fun setting(a:String,b:String,act:()->Unit):View{val r=row();val q=col();q.addView(t(a,14f,ink,true));q.addView(t(b,11f,muted,false));r.addView(q,LinearLayout.LayoutParams(0,-2,1f));r.addView(t("›",23f,teal,true));r.setPadding(0,d(13),0,d(13));r.setOnClickListener{act()};return r}
    private fun chart():View{val c=card();val days=arrayOf("M","T","W","T","F","S","S");val values=(0..6).map{i->if(i==6)TrackerPrefs.steps(this) else getSharedPreferences("activity_tracker",0).getInt("history_"+dateKey(-(6-i)),0)};val maxV=max(1,values.maxOrNull()?:1);val bars=row().apply{gravity=Gravity.BOTTOM};values.forEachIndexed{i,v->val q=col().apply{gravity=Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL};q.addView(t(if(v>0)(v/1000).toString()+"k" else "—",9f,muted,false));q.addView(View(this).apply{background=shape(if(i==6)teal else Color.rgb(211,225,234),9)},LinearLayout.LayoutParams(d(19),(d(76)*v/maxV).coerceAtLeast(d(5))).apply{topMargin=d(7);bottomMargin=d(7)});q.addView(t(days[i],10f,muted,true));bars.addView(q,LinearLayout.LayoutParams(0,-2,1f))};c.addView(bars);c.addView(t("Daily step totals • phone sensor",10f,muted,false));return c}
    private fun startSession(kind:String){val p=getSharedPreferences("sessions",0);if(!p.getString("active","").isNullOrBlank()){AlertDialog.Builder(this).setMessage("Finish the current activity first.").setPositiveButton("OK",null).show();return};p.edit().putString("active",kind).putLong("started",System.currentTimeMillis()).putInt("base",TrackerPrefs.steps(this)).apply();AlertDialog.Builder(this).setTitle(kind.replaceFirstChar{it.uppercase()}+" started").setMessage("Session timer is running. Step difference will be recorded when you finish.").setPositiveButton("Finish"){_,_->finishSession()}.setNegativeButton("Continue",null).show()}
    private fun finishSession(){val p=getSharedPreferences("sessions",0);val k=p.getString("active","")?:return;if(k.isBlank())return;val mins=((System.currentTimeMillis()-p.getLong("started",System.currentTimeMillis()))/60000).toInt();val steps=(TrackerPrefs.steps(this)-p.getInt("base",0)).coerceAtLeast(0);p.edit().remove("active").remove("started").remove("base").putString("last","$k | $mins min | $steps steps").apply();Toast.makeText(this,"Saved: $mins min, $steps steps",Toast.LENGTH_LONG).show();show()}
    private fun parking(){val stamp=SimpleDateFormat("h:mm a, d MMM",Locale.getDefault()).format(Date());getSharedPreferences("sessions",0).edit().putString("parking","Parked at $stamp").apply();AlertDialog.Builder(this).setTitle("Parking reminder saved").setMessage("Saved at $stamp. Add your floor or landmark to your phone notes.").setPositiveButton("Done",null).show()}
    private fun pickTime(start:Boolean){val v=if(start)TrackerPrefs.startMinute(this)else TrackerPrefs.endMinute(this);TimePickerDialog(this,{_,h,m->if(start)TrackerPrefs.setStart(this,h*60+m)else TrackerPrefs.setEnd(this,h*60+m);ScheduleManager.apply(this,true);show()},v/60,v%60,false).show()}
    private fun goalPicker(){val a=arrayOf("5,000","7,500","10,000","12,500","15,000","20,000");AlertDialog.Builder(this).setTitle("Daily step goal").setItems(a){_,i->TrackerPrefs.setGoal(this,a[i].replace(",","").toInt());show()}.show()}
    private fun dateKey(offset:Int):String{val c=Calendar.getInstance();c.add(Calendar.DAY_OF_YEAR,offset);return SimpleDateFormat("yyyyMMdd",Locale.US).format(c.time)}
    private fun card()=LinearLayout(this).apply{orientation=1;setPadding(d(16),d(15),d(16),d(15));background=shape(Color.WHITE,19);elevation=d(2).toFloat()}
    private fun row()=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
    private fun col()=LinearLayout(this).apply{orientation=1}
    private fun t(s:String,z:Float,c:Int,b:Boolean)=TextView(this).apply{text=s;textSize=z;setTextColor(c);if(b)setTypeface(null,Typeface.BOLD);includeFontPadding=false}
    private fun pill(s:String)=TextView(this).apply{text=s;textSize=9f;setTextColor(if(TrackerPrefs.inWindow(this@MainActivity))teal else muted);setPadding(d(10),d(8),d(10),d(8));background=shape(Color.WHITE,30)}
    private fun shape(c:Int,r:Int)=GradientDrawable().apply{setColor(c);cornerRadius=d(r).toFloat()}
    private fun grad()=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(10,30,56),Color.rgb(14,85,91))).apply{cornerRadius=d(25).toFloat()}
    private fun lp()=LinearLayout.LayoutParams(-1,-2)
    private fun space(h:Int)=View(this).apply{layoutParams=LinearLayout.LayoutParams(1,d(h))}
    private fun d(v:Int)=(v*resources.displayMetrics.density).toInt()
}
