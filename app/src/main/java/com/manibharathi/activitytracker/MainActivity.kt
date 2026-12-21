package com.manibharathi.activitytracker

import android.Manifest
import android.app.*
import android.content.*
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
import android.view.WindowInsets
import android.widget.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max

class MainActivity : Activity() {
    private val bg=Color.rgb(244,247,255); private val ink=Color.rgb(25,31, sixty())
    private val teal=Color.rgb(91,75,235); private val muted=Color.rgb(112,123,151)
    private fun sixty()=61
    private lateinit var body:LinearLayout
    private lateinit var pageScroll:ScrollView
    private var tab="Walking"; private var tapPage="Single Tap"
    private val taps by lazy { getSharedPreferences("tap_activity",0) }
    private val refreshHandler=Handler(Looper.getMainLooper())
    private val autoRefreshTask=object:Runnable{override fun run(){if(tab=="Walking"){ScheduleManager.apply(this@MainActivity);draw()};refreshHandler.postDelayed(this,TrackerPrefs.autoRefreshSeconds(this@MainActivity)*1000L)}}

    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.statusBarColor=bg;window.navigationBarColor=Color.WHITE;if(Build.VERSION.SDK_INT>=23)window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;ask();ScheduleManager.apply(this);draw()}
    @Deprecated("Deprecated in Android")
    override fun onBackPressed(){if(tab!="Walking"){tab="Walking";tapPage="Single Tap";draw()}else super.onBackPressed()}
    override fun onResume(){super.onResume();Plus.schedule(this);ScheduleManager.apply(this);if(::body.isInitialized)draw();refreshHandler.removeCallbacks(autoRefreshTask);refreshHandler.postDelayed(autoRefreshTask,TrackerPrefs.autoRefreshSeconds(this)*1000L)}
    override fun onPause(){refreshHandler.removeCallbacks(autoRefreshTask);super.onPause()}
    private fun ask(){val a=mutableListOf<String>();if(Build.VERSION.SDK_INT>=29&&checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)!=PackageManager.PERMISSION_GRANTED)a.add(Manifest.permission.ACTIVITY_RECOGNITION);if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)a.add(Manifest.permission.POST_NOTIFICATIONS);if(a.isNotEmpty())requestPermissions(a.toTypedArray(),7)}
    override fun onRequestPermissionsResult(r:Int,p:Array<out String>,g:IntArray){super.onRequestPermissionsResult(r,p,g);if(r==7){ScheduleManager.apply(this);draw()}}

    private fun draw(){
        val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(bg)}
        if(Build.VERSION.SDK_INT>=30){
            window.setDecorFitsSystemWindows(false)
            root.setOnApplyWindowInsetsListener{v,insets->
                val safe=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(0,safe.top,0,safe.bottom)
                insets
            }
        }else{root.fitsSystemWindows=true}
        val previousScroll=if(::pageScroll.isInitialized)pageScroll.scrollY else 0
        val scroll=ScrollView(this);pageScroll=scroll;body=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(20),dp(18),dp(24))}
        scroll.addView(body);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val nav=LinearLayout(this).apply{gravity=Gravity.CENTER;setBackgroundColor(Color.WHITE);setPadding(dp(10),dp(8),dp(10),dp(8));elevation=dp(10).toFloat()}
        nav.background=GradientDrawable().apply{setColor(Color.WHITE);cornerRadius=dp(24).toFloat();setStroke(dp(1),Color.rgb(232,237,250))}
        listOf("Walking","TAP","Habits","Settings").forEach{name->
            val selected=tab==name
            val item=LinearLayout(this).apply{
                orientation=1;gravity=Gravity.CENTER
                setPadding(dp(4),dp(5),dp(4),dp(5))
                background=if(selected)shape(Color.rgb(238,235,255),16)else shape(Color.TRANSPARENT,16)
                val image=ImageView(this@MainActivity).apply{
                    setImageResource(navIcon(name))
                    imageTintList=android.content.res.ColorStateList.valueOf(if(selected)teal else muted)
                    scaleType=ImageView.ScaleType.FIT_CENTER
                }
                addView(image,LinearLayout.LayoutParams(dp(25),dp(25)).apply{gravity=Gravity.CENTER})
                val label=txt(name,10f,if(selected)teal else muted,selected)
                label.gravity=Gravity.CENTER
                addView(label,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(3)})
                setOnClickListener{tab=name;draw()}
            }
            nav.addView(item,LinearLayout.LayoutParams(0,dp(62),1f).apply{leftMargin=dp(3);rightMargin=dp(3)})
        }
        root.addView(nav);setContentView(root);clearShadows(root);Last.theme(this,root);scroll.post{scroll.scrollTo(0,previousScroll)}
        when(tab){"Walking"->walking(); "TAP"->tapHome(); "Habits"->body.addView(MyHabitsPanel(this),lp()); else->settings()}
    }
    private fun navIcon(name:String):Int=when(name){
        "Walking"->R.drawable.ic_walk
        "TAP"->R.drawable.ic_touch
        "Habits"->R.drawable.ic_habits
        else->R.drawable.ic_settings
    }
    private fun walking(){
        header("Walking","", null,true)
        body.addView(stepTrackingStatus())
        val steps=TrackerPrefs.steps(this);val distance=steps*Body.stride(this)/1000.0;val calories=distance*Body.weight(this)*0.75;val goal=TrackerPrefs.goal(this).coerceAtLeast(1);val pct=(steps*100/goal).coerceAtMost(100);val remaining=(goal-steps).coerceAtLeast(0)
        val hero=LinearLayout(this).apply{orientation=1;setPadding(dp(22),dp(23),dp(22),dp(22));background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(88,76,239),Color.rgb(24,174,222))).apply{cornerRadius=dp(25).toFloat()}}
        hero.addView(txt("TODAY'S TOTAL STEPS",11f,Color.rgb(230,226,255),true))
        hero.addView(txt(String.format(Locale.getDefault(),"%,d",steps),48f,Color.WHITE,true))
        hero.addView(txt("$pct% of daily goal",13f,Color.WHITE,true))
        val goalBar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=pct;progressTintList=android.content.res.ColorStateList.valueOf(Color.WHITE)}
        hero.addView(goalBar,LinearLayout.LayoutParams(-1,dp(7)).apply{topMargin=dp(10)})
        hero.addView(txt("Steps recorded today",13f,Color.WHITE,false))
        body.addView(hero,lp().apply{topMargin=dp(18);bottomMargin=dp(18)})
        body.addView(section("Daily summary",""))
        val metrics=row()
        metrics.addView(metric("↗","DISTANCE",String.format(Locale.getDefault(),"%.2f km",distance),"Estimated"),LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=dp(6)})
        metrics.addView(metric("✦","CALORIES",String.format(Locale.getDefault(),"%.0f kcal",calories),""),LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=dp(6)})
        body.addView(metrics);body.addView(space(8))
        val extra=row()
        extra.addView(metric("◎","GOAL LEFT",String.format(Locale.getDefault(),"%,d",remaining),""),LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=dp(6)})
        extra.addView(metric("◷","ACTIVE TIME",String.format(Locale.getDefault(),"~%d min",steps/100),""),LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=dp(6)})
        body.addView(extra)
        body.addView(space(18))
        body.addView(section("Last 7 days",""));body.addView(chart());body.addView(space(8));actionButton("View a past day"){pastDay()};body.addView(space(8));actionButton("Walk session"){More.walk(this)};body.addView(space(8));actionButton("Monthly report"){More.monthly(this)};body.addView(space(8));actionButton("Water tracker"){More.water(this)};body.addView(space(8));actionButton("Badges"){More.badges(this)};body.addView(space(8));actionButton("Today dashboard"){Plus.dashboard(this)};body.addView(space(8));actionButton("Inactivity alert on/off"){Plus.toggleIdle(this)}
        body.addView(space(12))
        
    }
    private fun stepTrackingStatus():View {
        val manager = getSystemService(SENSOR_SERVICE) as android.hardware.SensorManager
        val hasSensor = manager.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_COUNTER) != null ||
            manager.getDefaultSensor(android.hardware.Sensor.TYPE_STEP_DETECTOR) != null
        val permissionMissing = Build.VERSION.SDK_INT >= 29 &&
            checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        val message = when {
            permissionMissing -> "Allow Physical activity permission to count your steps."
            !TrackerPrefs.enabled(this) -> "Step tracking is turned off. Enable it in Settings."
            !TrackerPrefs.inWindow(this) -> "Tracking is paused outside your selected hours. Change the schedule in Settings."
            !hasSensor -> "This phone does not expose a compatible step sensor."
            else -> TrackerPrefs.sensorStatus(this)
        }
        return txt(message,12f,if(message.contains("active",true)) Color.rgb(28,132,91) else muted,false)
            .apply { setPadding(dp(2),dp(8),dp(2),dp(8)) }
    }
    private fun tapHome(){
        header("TAP","A simple counter for every tap.")
        val tabs=row().apply{addView(pill("Single Tap",tapPage=="Single Tap"){tapPage="Single Tap";draw()},LinearLayout.LayoutParams(0,dp(46),1f).apply{rightMargin=dp(5)});addView(pill("Double Tap",tapPage=="Double Tap"){tapPage="Double Tap";draw()},LinearLayout.LayoutParams(0,dp(46),1f).apply{leftMargin=dp(5)})}
        body.addView(tabs);body.addView(space(16));actionButton("My counters"){Last.counters(this)};body.addView(space(8))
        if(tapPage=="Single Tap"){
            val count=taps.getInt("single",0)
            body.addView(counterCard("SINGLE TAP","$count","Tap the button to increase the count."){taps.edit().putInt("single",count+1).apply();draw()})
            body.addView(space(12));actionButton("Reset Single Tap"){taps.edit().putInt("single",0).apply();draw()}
        }else{
            val parent=taps.getInt("parent",0);val child=taps.getInt("child",0);val target=taps.getInt("target",10)
            body.addView(counterCard("PARENT TAP","$parent","Tap independently to increase parent count."){taps.edit().putInt("parent",parent+1).apply();draw()})
            body.addView(space(12))
            val c=card();c.addView(txt("CHILD TAP",10f,teal,true));c.addView(txt(child.toString(),40f,ink,true));c.addView(txt("$child / $target taps towards the next parent count",12f,muted,false))
            val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=target;this.progress=child;progressTintList=android.content.res.ColorStateList.valueOf(teal)}
            c.addView(progress,LinearLayout.LayoutParams(-1,dp(7)).apply{topMargin=dp(12);bottomMargin=dp(12)})
            val tap=Button(this).apply{text="CHILD TAP  +1";textSize=15f;setTextColor(Color.WHITE);isAllCaps=false;background=shape(teal,16);setPadding(dp(8),dp(13),dp(8),dp(13));setOnClickListener{it.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);val next=child+1;if(next>=target)taps.edit().putInt("child",0).putInt("parent",parent+1).apply()else taps.edit().putInt("child",next).apply();draw()}}
            c.addView(tap,lp());c.addView(setting("Child target",target.toString()+" taps"){targetPicker()});body.addView(c)
            body.addView(space(12));actionButton("Reset Child Count"){taps.edit().putInt("child",0).apply();draw()}
            body.addView(space(8));actionButton("Reset All TAP Counts"){AlertDialog.Builder(this).setTitle("Reset all TAP counts?").setMessage("This resets Single, Parent and Child counts.").setNegativeButton("Cancel",null).setPositiveButton("Reset"){_,_->taps.edit().putInt("single",0).putInt("parent",0).putInt("child",0).apply();draw()}.show()}
        }
    }
    private fun counterCard(title:String,value:String,subtitle:String,onTap:()->Unit):View{
        val c=card();c.gravity=Gravity.CENTER_HORIZONTAL;c.addView(txt(title,11f,teal,true));c.addView(txt(value,54f,ink,true));c.addView(txt(subtitle,12f,muted,false))
        val b=Button(this).apply{text="TAP  +1";textSize=16f;setTextColor(Color.WHITE);isAllCaps=false;background=shape(teal,17);setPadding(dp(25),dp(13),dp(25),dp(13));setOnClickListener{v->v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);onTap()}}
        c.addView(b,LinearLayout.LayoutParams(-1,dp(56)).apply{topMargin=dp(18)});return c
    }
    private fun targetPicker(){val v=EditText(this).apply{inputType=android.text.InputType.TYPE_CLASS_NUMBER;setText(taps.getInt("target",10).toString());hint="Enter target number"};AlertDialog.Builder(this).setTitle("Child tap target").setMessage("Parent count increases each time the child count reaches this number.").setView(v).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->val n=v.text.toString().toIntOrNull()?:10;if(n>0)taps.edit().putInt("target",n).putInt("child",0).apply();draw()}.show()}
    private fun settings(){
        header("Settings","Choose when your phone counts your steps.")
        val goalCard=card()
        goalCard.addView(txt("DAILY STEP GOAL",10f,teal,true))
        val goalRow=row()
        goalRow.addView(txt("Daily step goal",14f,ink,true),LinearLayout.LayoutParams(0,dp(48),1f))
        val goalInput=EditText(this).apply{
            inputType=android.text.InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            textSize=16f
            gravity=Gravity.CENTER
            setTextColor(teal)
            setTypeface(null,Typeface.BOLD)
            setText(TrackerPrefs.goal(this@MainActivity).toString())
            hint="10000"
            setSelectAllOnFocus(true)
            background=GradientDrawable().apply{setColor(Color.rgb(247,245,255));cornerRadius=dp(12).toFloat();setStroke(dp(1),Color.rgb(218,211,255))}
            setPadding(dp(8),dp(6),dp(8),dp(6))
        }
        goalInput.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){
                s?.toString()?.toIntOrNull()?.takeIf{it>0}?.let{TrackerPrefs.setGoal(this@MainActivity,it)}
            }
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        goalInput.setOnEditorActionListener{_,_,_->goalInput.clearFocus();true}
        goalRow.addView(goalInput,LinearLayout.LayoutParams(dp(116),dp(48)))
        goalRow.addView(txt(" steps",11f,muted,false))
        goalCard.addView(goalRow)
        goalCard.addView(txt("Type your daily target here.",10f,muted,false))
        body.addView(goalCard);body.addView(space(12))
        val c=card();c.addView(txt("WALKING TRACKING SCHEDULE",10f,teal,true));c.addView(txt("Screen-off tracking",18f,ink,true));
        c.addView(setting("Start time",TrackerPrefs.formatMinute(TrackerPrefs.startMinute(this))){pick(true)})
        c.addView(setting("End time",TrackerPrefs.formatMinute(TrackerPrefs.endMinute(this))){pick(false)})
        c.addView(trackingEnabledControl())
        c.addView(txt("When enabled, steps are counted only between the start and end times. Tracking stays OFF outside this schedule.",11f,muted,false))
        body.addView(c);body.addView(space(12))
        val refreshCard=card();refreshCard.addView(txt("AUTO REFRESH",10f,teal,true));refreshCard.addView(txt("Walking step display",17f,ink,true));
        val refreshRow=row();refreshRow.addView(txt("Refresh interval",13f,ink,true),LinearLayout.LayoutParams(0,dp(44),1f))
        val seconds=TextView(this).apply{text=TrackerPrefs.autoRefreshSeconds(this@MainActivity).toString()+" sec";textSize=14f;setTextColor(teal);gravity=Gravity.CENTER;setTypeface(null,Typeface.BOLD)}
        val minus=Button(this).apply{text="−";textSize=20f;isAllCaps=false;setTextColor(teal);background=shape(Color.rgb(239,235,255),12);setOnClickListener{TrackerPrefs.setAutoRefreshSeconds(this@MainActivity,TrackerPrefs.autoRefreshSeconds(this@MainActivity)-5);refreshHandler.removeCallbacks(autoRefreshTask);refreshHandler.postDelayed(autoRefreshTask,TrackerPrefs.autoRefreshSeconds(this@MainActivity)*1000L);draw()}}
        val plus=Button(this).apply{text="+";textSize=20f;isAllCaps=false;setTextColor(teal);background=shape(Color.rgb(239,235,255),12);setOnClickListener{TrackerPrefs.setAutoRefreshSeconds(this@MainActivity,TrackerPrefs.autoRefreshSeconds(this@MainActivity)+5);refreshHandler.removeCallbacks(autoRefreshTask);refreshHandler.postDelayed(autoRefreshTask,TrackerPrefs.autoRefreshSeconds(this@MainActivity)*1000L);draw()}}
        refreshRow.addView(minus,LinearLayout.LayoutParams(dp(44),dp(42)).apply{rightMargin=dp(5)});refreshRow.addView(seconds,LinearLayout.LayoutParams(dp(65),dp(42)));refreshRow.addView(plus,LinearLayout.LayoutParams(dp(44),dp(42)).apply{leftMargin=dp(5)});refreshCard.addView(refreshRow);refreshCard.addView(txt("Choose from 5 to 300 seconds. Default: 10 seconds.",10f,muted,false));body.addView(refreshCard);body.addView(space(12));extraSettings()
        
    }
    private fun extraSettings(){
        actionButton("Dark mode on/off"){Last.toggleDark(this)};body.addView(space(8));actionButton("Change theme colour"){Last.nextColor(this)};body.addView(space(8));actionButton("Auto start: set battery to Unrestricted"){startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))};body.addView(space(8));actionButton("Height & Weight"){bodyDialog()};body.addView(space(8))
        actionButton("Backup data"){createFile(21,"activity-backup.json","application/json")};body.addView(space(8))
        actionButton("Restore data"){startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),22)};body.addView(space(8))
        actionButton("Export CSV"){createFile(23,"activity.csv","text/csv")}
    }
    private fun createFile(code:Int,name:String,type:String){startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_TITLE,name),code)}
    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        val uri=data?.data?:return
        if(resultCode!=RESULT_OK)return
        fun done(ok:Boolean){Toast.makeText(this,if(ok)"Done" else "Failed",Toast.LENGTH_LONG).show()}
        if(requestCode==22){
            AlertDialog.Builder(this).setTitle("Restore data?").setMessage("Current data will be replaced.").setNegativeButton("Cancel",null).setPositiveButton("Restore"){_,_->
                done(runCatching{Backup.restore(this,contentResolver.openInputStream(uri)!!.bufferedReader().use{it.readText()});ScheduleManager.apply(this,true)}.isSuccess);draw()
            }.show()
        }else if(requestCode==21||requestCode==23){
            done(runCatching{val text=if(requestCode==21)Backup.export(this) else Backup.csv(this);contentResolver.openOutputStream(uri)!!.use{it.write(text.toByteArray())}}.isSuccess)
        }
    }
    private fun bodyDialog(){
        fun field(h:String,v:Int)=EditText(this).apply{inputType=android.text.InputType.TYPE_CLASS_NUMBER;hint=h;if(v>0)setText(v.toString())}
        val h=field("Height (cm)",Body.height(this));val w=field("Weight (kg)",Body.weight(this))
        val box=LinearLayout(this).apply{orientation=1;addView(h);addView(w)}
        AlertDialog.Builder(this).setTitle("Height & Weight").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->Body.save(this,h.text.toString().toIntOrNull()?:0,w.text.toString().toIntOrNull()?:70);draw()}.show()
    }
    private fun pastDay(){
        val now=Calendar.getInstance()
        DatePickerDialog(this,{_,y,m,d->
            val key=String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d)
            val s=getSharedPreferences("activity_tracker",0).getInt("history_"+key,0)
            AlertDialog.Builder(this).setTitle(key).setMessage("$s steps\n"+String.format(Locale.getDefault(),"%.2f km",s*Body.stride(this)/1000.0)).setPositiveButton("OK",null).show()
        },now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH)).show()
    }
    private fun chart():View{
        val c=card();val values=(6 downTo 0).map{TrackerPrefs.history(this,it)};val peak=max(1,values.maxOrNull()?:1);val bars=row().apply{gravity=Gravity.BOTTOM;setPadding(0,dp(8),0,dp(4))}
        values.forEachIndexed{i,v->val q=LinearLayout(this).apply{orientation=1;gravity=Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL}
            q.addView(txt(if(v>=1000)String.format(Locale.getDefault(),"%.1fk",v/1000f)else if(v>0)v.toString()else "–",9f,muted,false))
            q.addView(View(this).apply{background=shape(if(i==6)teal else Color.rgb(215,208,249),8)},LinearLayout.LayoutParams(dp(27),(dp(96)*v/peak).coerceAtLeast(dp(7))).apply{topMargin=dp(7);bottomMargin=dp(7)})
            val d=Calendar.getInstance().apply{add(Calendar.DAY_OF_YEAR,i-6)}
            q.addView(txt(SimpleDateFormat("EE",Locale.getDefault()).format(d.time).take(1),10f,muted,true))
            bars.addView(q,LinearLayout.LayoutParams(0,-2,1f))
        };c.addView(bars);return c
    }
    private fun editStepGoal(){
        val field=EditText(this).apply{
            inputType=android.text.InputType.TYPE_CLASS_NUMBER
            setText(TrackerPrefs.goal(this@MainActivity).toString())
            hint="Enter daily step goal"
        }
        AlertDialog.Builder(this).setTitle("Daily step goal")
            .setMessage("Set how many steps you want to complete each day.")
            .setView(field).setNegativeButton("Cancel",null)
            .setPositiveButton("Save"){_,_->
                val value=field.text.toString().toIntOrNull()
                if(value!=null&&value>0){TrackerPrefs.setGoal(this,value);draw()}
                else Toast.makeText(this,"Enter a valid step goal",Toast.LENGTH_SHORT).show()
            }.show()
    }
    private fun pick(start:Boolean){val v=if(start)TrackerPrefs.startMinute(this)else TrackerPrefs.endMinute(this);TimePickerDialog(this,{_,h,m->if(start)TrackerPrefs.setStart(this,h*60+m)else TrackerPrefs.setEnd(this,h*60+m);ScheduleManager.apply(this,true);draw()},v/60,v%60,false).show()}
    private fun header(title:String,sub:String,action:String?=null,refresh:Boolean=false,onAction:(()->Unit)?=null){
        val top=row()
        if(refresh){
            top.addView(txt(title,29f,ink,true),LinearLayout.LayoutParams(0,-2,1f))
            val r=ImageView(this).apply{
                setImageResource(R.drawable.ic_refresh)
                imageTintList=android.content.res.ColorStateList.valueOf(teal)
                scaleType=ImageView.ScaleType.CENTER
                background=shape(Color.TRANSPARENT,12)
                contentDescription="Refresh steps"
                setOnClickListener{
                    if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
                        ask()
                    } else {
                        ScheduleManager.apply(this@MainActivity)
                        Toast.makeText(this@MainActivity,"Step sensor checked. The count updates when the phone reports the next step.",Toast.LENGTH_LONG).show()
                    }
                    draw()
                }
            }
            top.addView(r,LinearLayout.LayoutParams(dp(34),dp(34)))
            body.addView(top)
        }else{
            body.addView(txt(title,29f,ink,true))
        }
    }
    private fun clearShadows(view:View){
        view.elevation=0f
        view.translationZ=0f
        if(view is Button){
            view.stateListAnimator=null
            view.elevation=0f
            view.translationZ=0f
            view.foreground=android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
            view.backgroundTintList=null
        }
        if(view is android.view.ViewGroup){
            for(i in 0 until view.childCount) clearShadows(view.getChildAt(i))
        }
    }
    private fun section(a:String,b:String)=row().apply{addView(txt(a,17f,ink,true),LinearLayout.LayoutParams(0,-2,1f))}
    private fun metric(i:String,l:String,v:String,h:String)=card().apply{
        orientation=0
        gravity=Gravity.CENTER_VERTICAL
        setPadding(dp(12),dp(15),dp(10),dp(15))
        val enlarged= l=="DISTANCE" || l=="GOAL LEFT" || l=="ACTIVE TIME"
        val iconView=txt(i,if(enlarged)38f else 32f,teal,true).apply{gravity=Gravity.CENTER}
        addView(iconView,LinearLayout.LayoutParams(dp(if(enlarged)62 else 54),dp(if(enlarged)66 else 58)))
        val details=LinearLayout(this@MainActivity).apply{
            orientation=1
            gravity=Gravity.CENTER_VERTICAL
            addView(txt(l,11f,muted,true))
            addView(txt(v,18f,ink,true))
        }
        addView(details,LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=dp(8)})
    }
    private fun trackingEnabledControl():View = row().apply {
        val labels = LinearLayout(this@MainActivity).apply {
            orientation = 1
            addView(txt("Tracking enabled",14f,ink,true))
            addView(txt("Master switch for the scheduled tracking hours",10f,muted,false))
        }
        addView(labels,LinearLayout.LayoutParams(0,-2,1f))
        val toggle = Switch(this@MainActivity).apply {
            isChecked = TrackerPrefs.enabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                TrackerPrefs.setEnabled(this@MainActivity, checked)
                ScheduleManager.apply(this@MainActivity, true)
                draw()
            }
        }
        addView(toggle)
        setPadding(0,dp(12),0,dp(12))
    }
    private fun setting(a:String,b:String,click:()->Unit)=row().apply{
        addView(txt(a,14f,ink,true),LinearLayout.LayoutParams(0,-2,1f))
        addView(txt(b,14f,teal,true).apply{gravity=Gravity.CENTER_VERTICAL})
        setPadding(0,dp(13),0,dp(13))
        setOnClickListener{click()}
    }
    private fun pill(s:String,selected:Boolean,click:()->Unit)=TextView(this).apply{text=s;textSize=13f;gravity=Gravity.CENTER;setTextColor(if(selected)Color.WHITE else ink);background=shape(if(selected)teal else Color.WHITE,14);setOnClickListener{click()}}
    private fun actionButton(s:String,click:()->Unit){val b=Button(this).apply{text=s;textSize=13f;isAllCaps=false;setTextColor(teal);background=shape(Color.WHITE,14);stateListAnimator=null;elevation=0f;translationZ=0f;foreground=android.graphics.drawable.ColorDrawable(Color.TRANSPARENT);backgroundTintList=null;setOnClickListener{click()}};body.addView(b,lp())}
    private fun card()=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(18),dp(18),dp(18));background=GradientDrawable().apply{setColor(Color.WHITE);cornerRadius=dp(22).toFloat();setStroke(dp(1),Color.rgb(232,237,250))};elevation=0f}
    private fun row()=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL}
    private fun txt(s:String,size:Float,color:Int,bold:Boolean)=TextView(this).apply{text=s;textSize=max(size,12f);setTextColor(color);if(bold)setTypeface(null,Typeface.BOLD);includeFontPadding=false;setPadding(0,dp(4),0,dp(4))}
    private fun shape(color:Int,radius:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(radius).toFloat()}
    private fun space(h:Int)=View(this).apply{layoutParams=LinearLayout.LayoutParams(1,dp(h))}
    private fun lp()=LinearLayout.LayoutParams(-1,-2)
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
}
