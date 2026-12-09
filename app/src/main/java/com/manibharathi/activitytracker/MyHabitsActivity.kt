package com.manibharathi.activitytracker

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.*

private data class HabitItem(val id:Long,val name:String,val category:String,val target:String,val frequency:String)
class MyHabitsActivity:Activity(){
 private val pref by lazy{getSharedPreferences("activity",Context.MODE_PRIVATE)}
 private val ink=Color.rgb(18,22,58);private val purple=Color.rgb(100,58,242);private val blue=Color.rgb(21,154,242);private val muted=Color.rgb(104,112,142);private val green=Color.rgb(25,184,117);private val white=Color.WHITE
 private lateinit var content:LinearLayout
 private var report=false;private var range=0;private var date=todayKey()
 private val done=mutableSetOf<String>()
 override fun onCreate(b:Bundle?){super.onCreate(b);window.statusBarColor=Color.rgb(246,246,255);window.navigationBarColor=white;if(android.os.Build.VERSION.SDK_INT>=23)window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;done.addAll(pref.getStringSet("done",emptySet())?:emptySet());render()}
 override fun onResume(){super.onResume();if(::content.isInitialized)render()}
 private fun render(){
  val root=LinearLayout(this).apply{orientation=1;setBackgroundColor(Color.rgb(246,246,255))}
  val scroll=ScrollView(this);content=LinearLayout(this).apply{orientation=1;setPadding(dp(18),dp(27),dp(18),dp(24))}
  scroll.addView(content);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
  val nav=LinearLayout(this).apply{gravity=Gravity.CENTER;setBackgroundColor(white);setPadding(dp(12),dp(9),dp(12),dp(9));elevation=dp(8).toFloat()}
  nav.addView(navItem("My Habits",!report){report=false;render()},LinearLayout.LayoutParams(0,dp(52),1f))
  nav.addView(navItem("Report",report){report=true;render()},LinearLayout.LayoutParams(0,dp(52),1f))
  root.addView(nav);setContentView(root)
  if(report)reportPage() else homePage()
 }
 private fun homePage(){
  header("My Habits","Plan • Track • Achieve")
  val list=load()
  val completed=list.count{isDone(it.id,date)};val pct=if(list.isEmpty())0 else completed*100/list.size
  val hero=LinearLayout(this).apply{orientation=1;setPadding(dp(19),dp(19),dp(19),dp(18));background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(purple,blue)).apply{cornerRadius=dp(25).toFloat()}}
  hero.addView(label("TODAY  •  "+display(date),10f,Color.rgb(235,232,255),true))
  hero.addView(label(if(pct==100&&list.isNotEmpty())"Day completed. Nice work!" else if(completed>0)"Keep going! You're doing great!" else "Ready for a productive day?",18f,white,true))
  hero.addView(label("Your progress for today",11f,Color.rgb(225,235,255),false))
  hero.addView(label("$pct%  •  $completed / ${list.size} completed",14f,white,true))
  val bar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=pct;progressTintList=android.content.res.ColorStateList.valueOf(white)}
  hero.addView(bar,LinearLayout.LayoutParams(-1,dp(7)).apply{topMargin=dp(8)})
  content.addView(hero,lp().apply{bottomMargin=dp(14)})
  val row=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  val dateButton=button("▣  "+display(date),white,ink){pickDate()}
  row.addView(dateButton,LinearLayout.LayoutParams(0,dp(48),1f).apply{rightMargin=dp(5)})
  val filter=button("Filter: All",white,purple){filterDialog()}
  row.addView(filter,LinearLayout.LayoutParams(dp(116),dp(48)).apply{leftMargin=dp(5)})
  content.addView(row);content.addView(space(12))
  content.addView(button("＋   Add Activity",purple,white){addDialog(null)})
  content.addView(space(17));content.addView(label("Today",21f,ink,true));content.addView(label("${list.size} activities  •  $completed completed",11f,muted,false));content.addView(space(8))
  val f=pref.getString("filter","All")?:"All"
  val shown=list.filter{f=="All"||(f=="Completed"&&isDone(it.id,date))||(f=="Pending"&&!isDone(it.id,date))}
  shown.forEach{item->
   val c=card();val r=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
   val left=LinearLayout(this).apply{orientation=1}
   left.addView(label(item.name,14f,ink,true));left.addView(label(item.target.ifBlank{"No target"}+"  •  "+item.frequency+"  •  "+item.category,10f,muted,false))
   r.addView(left,LinearLayout.LayoutParams(0,-2,1f))
   r.addView(button(if(isDone(item.id,date))"✓ Done" else "○ Pending",if(isDone(item.id,date))Color.rgb(221,248,233) else Color.rgb(232,240,255),if(isDone(item.id,date))green else blue){toggle(item.id);render()})
   c.addView(r);c.addView(space(4))
   val actions=LinearLayout(this).apply{gravity=Gravity.END}
   actions.addView(textButton("Edit"){addDialog(item)})
   actions.addView(textButton("Delete"){AlertDialog.Builder(this@MyHabitsActivity).setMessage("Delete ${item.name}?").setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->save(load().filterNot{it.id==item.id});done.removeAll{it.startsWith(item.id.toString()+"|")};persistDone();render()}.show()})
   c.addView(actions);content.addView(c);content.addView(space(9))
  }
  if(shown.isEmpty()){val c=card();c.gravity=Gravity.CENTER;c.addView(label("Build your day",19f,ink,true));c.addView(label("Add your first activity and start tracking.",12f,muted,false));content.addView(c)}
  val quick=card();quick.addView(label("Quick Insights",17f,ink,true));quick.addView(label("Today's activity snapshot",10f,muted,false));quick.addView(label("Total  ${list.size}       Completed  $completed       Pending  ${list.size-completed}       Success  $pct%",12f,purple,true));quick.addView(button("View Report  →",purple,white){report=true;render()});content.addView(space(8));content.addView(quick)
 }
 private fun reportPage(){
  header("My Habits Report","Your consistency at a glance.")
  val segmented=LinearLayout(this).apply{background=shape(Color.rgb(237,235,250),17);setPadding(dp(4),dp(4),dp(4),dp(4))}
  segmented.addView(button("Today",if(range==0)white else Color.TRANSPARENT,if(range==0)ink else muted){range=0;render()},LinearLayout.LayoutParams(0,dp(42),1f))
  segmented.addView(button("Weekly",if(range==1)white else Color.TRANSPARENT,if(range==1)ink else muted){range=1;render()},LinearLayout.LayoutParams(0,dp(42),1f))
  content.addView(segmented);content.addView(space(12))
  val list=load();val dates=rangeDates();val possible=list.size*dates.size;val completed=dates.sumOf{d->list.count{isDone(it.id,d)}};val pending=possible-completed;val pct=if(possible==0)0 else completed*100/possible
  val summary=card();summary.addView(label(if(range==0)"Today's Performance" else "Weekly Performance",18f,ink,true));summary.addView(label(if(range==0)display(todayKey()) else "Last 7 days",10f,muted,false));summary.addView(space(8))
  val p=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=pct;progressTintList=android.content.res.ColorStateList.valueOf(purple)}
  summary.addView(p,LinearLayout.LayoutParams(-1,dp(9)))
  summary.addView(label("$pct%  Overall Performance",17f,purple,true));summary.addView(label("$completed completed  •  $pending pending  •  ${dates.size} days",11f,muted,false));summary.addView(label("🔥  ${streak()} day streak",12f,Color.rgb(240,139,55),true));content.addView(summary)
  content.addView(space(12));val chart=card();chart.addView(label(if(range==0)"Today's Activity" else "Last 7 Days",16f,ink,true))
  val counts=dates.map{d->list.count{isDone(it.id,d)}};val peak=maxOf(1,list.size)
  val bars=LinearLayout(this).apply{gravity=Gravity.BOTTOM}
  counts.forEachIndexed{i,n->val col=LinearLayout(this).apply{orientation=1;gravity=Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL}
   col.addView(label(n.toString(),9f,muted,false))
   col.addView(View(this).apply{background=shape(if(i==counts.lastIndex)purple else Color.rgb(190,179,247),8)},LinearLayout.LayoutParams(dp(22),(dp(82)*n/peak).coerceAtLeast(dp(5))).apply{topMargin=dp(5);bottomMargin=dp(5)})
   col.addView(label(if(range==0)"Today" else SimpleDateFormat("EE",Locale.getDefault()).format(parseDate(dates[i])).take(1),9f,muted,true))
   bars.addView(col,LinearLayout.LayoutParams(0,-2,1f))
  }
  chart.addView(bars);content.addView(chart)
  content.addView(space(12));val breakdown=card();breakdown.addView(label("Performance Breakdown",16f,ink,true))
  metric(breakdown,"Completed",completed.toString(),green);metric(breakdown,"Pending",pending.toString(),blue);metric(breakdown,"Completion Rate","$pct%",purple);metric(breakdown,"Days in Range",dates.size.toString(),Color.rgb(240,139,55));content.addView(breakdown)
  content.addView(space(12));content.addView(button("Save PDF Report",purple,white){savePdf(list,dates,pct,completed,pending)})
  content.addView(space(7));content.addView(button("Share Report",white,purple){val reportText=buildString{append("MY HABITS REPORT\n$completed completed • $pending pending • $pct%\n");list.forEach{append(it.name+": "+if(dates.any{d->isDone(it.id,d)})"Completed" else "Pending").append("\n")}};startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,reportText)},"Share My Habits Report"))})
 }
 private fun metric(c:LinearLayout,name:String,value:String,color:Int){val r=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(0,dp(7),0,dp(7))};r.addView(label("●  $name",12f,muted,false),LinearLayout.LayoutParams(0,-2,1f));r.addView(label(value,14f,color,true));c.addView(r)}
 private fun datesRange():List<String> = rangeDates()
 private fun rangeDates():List<String>{if(range==0)return listOf(todayKey());return (6 downTo 0).map{off->Calendar.getInstance().apply{add(Calendar.DAY_OF_YEAR,-off)}.let{SimpleDateFormat("yyyy-MM-dd",Locale.US).format(it.time)}}}
 private fun savePdf(list:List<HabitItem>,dates:List<String>,pct:Int,completed:Int,pending:Int){
  val doc=PdfDocument();val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,1).create());val canvas=page.canvas;val paint=Paint(3)
  paint.color=ink;paint.textSize=25f;paint.typeface=Typeface.DEFAULT_BOLD;canvas.drawText("My Habits Report",40f,60f,paint)
  paint.textSize=12f;paint.typeface=Typeface.DEFAULT;canvas.drawText("Activity Tracker  •  ${dates.first()} to ${dates.last()}",40f,86f,paint)
  paint.textSize=17f;paint.typeface=Typeface.DEFAULT_BOLD;canvas.drawText("$pct% Overall Performance",40f,135f,paint)
  paint.textSize=12f;paint.typeface=Typeface.DEFAULT;canvas.drawText("$completed completed  •  $pending pending",40f,160f,paint)
  var y=210f;list.forEach{item->if(y>790f)return@forEach;val n=dates.count{d->isDone(item.id,d)};paint.textSize=13f;paint.typeface=Typeface.DEFAULT_BOLD;canvas.drawText(item.name,45f,y,paint);paint.textSize=10f;paint.typeface=Typeface.DEFAULT;canvas.drawText("${item.category} • ${item.target} • ${item.frequency} • $n/${dates.size} days",45f,y+17f,paint);y+=42f}
  doc.finishPage(page);val bytes=java.io.ByteArrayOutputStream().also{doc.writeTo(it)}.toByteArray();doc.close()
  val uri=android.content.ContentValues().let{v->v.put(android.provider.MediaStore.Downloads.DISPLAY_NAME,"My-Habits-Report.pdf");v.put(android.provider.MediaStore.Downloads.MIME_TYPE,"application/pdf");if(android.os.Build.VERSION.SDK_INT>=29)contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,v)else null}
  if(uri!=null){contentResolver.openOutputStream(uri)?.use{it.write(bytes)};Toast.makeText(this,"PDF saved to Downloads",Toast.LENGTH_LONG).show()}else Toast.makeText(this,"Unable to save PDF",Toast.LENGTH_LONG).show()
 }
 private fun addDialog(existing:HabitItem?){
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(20),dp(8),dp(20),0)}
  fun field(h:String,v:String=""):EditText=EditText(this).apply{hint=h;setText(v);textSize=14f}
  val name=field("Activity name",existing?.name?:"");val cat=field("Category (Fitness, Health, Personal, Study)",existing?.category?:"Fitness");val target=field("Target / Goal",existing?.target?:"");val freq=field("Frequency (Daily / Weekly)",existing?.frequency?:"Daily")
  listOf(name,cat,target,freq).forEach{box.addView(it)}
  AlertDialog.Builder(this).setTitle(if(existing==null)"Add Activity" else "Edit Activity").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->if(name.text.isNotBlank()){val item=HabitItem(existing?.id?:System.currentTimeMillis(),name.text.toString(),cat.text.toString().ifBlank{"Other"},target.text.toString(),freq.text.toString().ifBlank{"Daily"});val old=load().toMutableList();if(existing==null)old.add(item)else{val i=old.indexOfFirst{it.id==existing.id};if(i>=0)old[i]=item};save(old);render()}}.show()
 }
 private fun filterDialog(){val opts=arrayOf("All","Completed","Pending");AlertDialog.Builder(this).setTitle("Show activities").setItems(opts){_,which->pref.edit().putString("filter",opts[which]).apply();render()}.show()}
 private fun pickDate(){val c=Calendar.getInstance();DatePickerDialog(this,{_,y,m,d->date=String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d);render()},c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show()}
 private fun toggle(id:Long){val key="$id|$date";if(!done.add(key))done.remove(key);persistDone()}
 private fun persistDone(){pref.edit().putStringSet("done",done).apply()}
 private fun isDone(id:Long,d:String)=done.contains("$id|$d")
 private fun load():List<HabitItem>{val raw=pref.getString("items",null)?:return emptyList();return runCatching{val a=org.json.JSONArray(raw);(0 until a.length()).map{val o=a.getJSONObject(it);HabitItem(o.getLong("id"),o.getString("name"),o.getString("category"),o.optString("target"),o.optString("frequency","Daily"))}}.getOrDefault(emptyList())}
 private fun save(list:List<HabitItem>){val a=org.json.JSONArray();list.forEach{val o=org.json.JSONObject();o.put("id",it.id);o.put("name",it.name);o.put("category",it.category);o.put("target",it.target);o.put("frequency",it.frequency);a.put(o)};pref.edit().putString("items",a.toString()).apply()}
 private fun streak():Int{var n=0;val c=Calendar.getInstance();while(n<366){val d=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(c.time);if(done.any{it.endsWith("|$d")}){n++;c.add(Calendar.DAY_OF_YEAR,-1)}else break};return n}
 private fun header(t:String,s:String){content.addView(label("ACTIVITY TRACKER",10f,purple,true));content.addView(label(t,28f,ink,true));content.addView(label(s,12f,muted,false));content.addView(space(14))}
 private fun navItem(t:String,selected:Boolean,on:()->Unit)=button(if(selected)"●  $t" else "○  $t",if(selected)Color.rgb(238,232,255)else white,if(selected)purple else muted,on)
 private fun card()=LinearLayout(this).apply{orientation=1;setPadding(dp(16),dp(15),dp(16),dp(15));background=shape(white,20);elevation=dp(2).toFloat()}
 private fun button(t:String,bg:Int,fg:Int,on:()->Unit)=TextView(this).apply{text=t;textSize=12f;gravity=Gravity.CENTER;setTextColor(fg);typeface=Typeface.DEFAULT_BOLD;background=shape(bg,16);setPadding(dp(8),dp(8),dp(8),dp(8));setOnClickListener{on()}}
 private fun textButton(t:String,on:()->Unit)=TextView(this).apply{text=t;textSize=11f;setTextColor(purple);setPadding(dp(10),dp(7),dp(10),dp(7));setOnClickListener{on()}}
 private fun label(t:String,size:Float,color:Int,bold:Boolean)=TextView(this).apply{text=t;textSize=size;setTextColor(color);if(bold)typeface=Typeface.DEFAULT_BOLD;includeFontPadding=false;setPadding(0,dp(4),0,dp(4))}
 private fun shape(color:Int,r:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat()}
 private fun space(h:Int)=View(this).apply{layoutParams=LinearLayout.LayoutParams(1,dp(h))}
 private fun lp()=LinearLayout.LayoutParams(-1,-2)
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 private fun todayKey()=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
 private fun parseDate(s:String)=SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(s)?:Date()
 private fun display(s:String)=runCatching{SimpleDateFormat("EEE, MMM d",Locale.US).format(parseDate(s))}.getOrDefault(s)
}