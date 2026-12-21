package com.manibharathi.activitytracker

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.res.ColorStateList
import android.widget.PopupMenu
import android.widget.FrameLayout
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.*

private data class HabitRow(val id:Long,val name:String,val category:String,val target:String,val frequency:String)

/** My Habits is rendered inside MainActivity; it never opens a second Activity or replaces the app navigation. */
class MyHabitsPanel(private val host:Activity):LinearLayout(host){
 private val prefs=host.getSharedPreferences("activity",Context.MODE_PRIVATE)
 private val ink=Color.rgb(25,31,61);private val purple=Color.rgb(91,75,235);private val blue=Color.rgb(25,157,224);private val muted=Color.rgb(112,123,151);private val green=Color.rgb(24,174,119);private val white=Color.WHITE;private val surface=Color.rgb(255,255,255);private val fieldBg=Color.rgb(247,247,253)
 private var report=false;private var range=0;private var date=today();private var filter="All"
 private val done=mutableSetOf<String>()
 private lateinit var page:LinearLayout
 init{orientation=VERTICAL;setBackgroundColor(Color.rgb(247,247,253));done.addAll(prefs.getStringSet("done",emptySet())?:emptySet());render()}
 private fun render(){
  removeAllViews()
  val scroll=ScrollView(host);page=LinearLayout(host).apply{orientation=VERTICAL;setPadding(dp(8),dp(20),dp(8),dp(26))}
  scroll.addView(page);addView(scroll,LayoutParams(-1,-1))
  if(report)reportPage()else homePage()
 }
 private fun homePage(){
  headingAction("My Habits"){report=true;render()}
  val items=load().filter{Last.due(host,it.id,date)};val completed=items.count{isDone(it.id,date)};val pct=if(items.isEmpty())0 else completed*100/items.size
  val hero=LinearLayout(host).apply{orientation=VERTICAL;setPadding(dp(22),dp(25),dp(22),dp(24));background=gradient()}
  hero.addView(label("TODAY  •  ${pretty(date)}",10f,Color.rgb(239,235,255),true))
  hero.addView(label(if(items.isNotEmpty()&&pct==100)"All done. Great work!" else "Today's progress",20f,white,true))
  hero.addView(label("$pct% complete  •  $completed of ${items.size} activities",12f,white,false))
  val progress=ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;this.progress=pct;progressTintList=android.content.res.ColorStateList.valueOf(white)}
  hero.addView(progress,LayoutParams(-1,dp(7)).apply{topMargin=dp(12)})
  page.addView(hero,LayoutParams(-1,-2).apply{bottomMargin=dp(15)})
  val controls=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL}
  controls.addView(datePickerAction(),LayoutParams(0,dp(46),1f).apply{rightMargin=dp(5)})
  controls.addView(action("$filter  ▾",if(filter=="All")white else Color.rgb(235,231,255),if(filter=="All")purple else Color.rgb(75,58,205)){filterDialog()},LayoutParams(dp(112),dp(46)).apply{leftMargin=dp(5)})
  page.addView(controls);page.addView(space(18))
  page.addView(action("＋   Add Activity",purple,white){editDialog(null)},LayoutParams(-1,dp(48)))
  page.addView(space(22));page.addView(label("Your activities",19f,ink,true));page.addView(space(12))
  val visible=items.filter{filter=="All"||(filter=="Completed"&&isDone(it.id,date))||(filter=="Pending"&&!isDone(it.id,date))}
  visible.forEach{item->
   val itemCard=card().apply{setPadding(dp(16),dp(16),dp(16),dp(16))}
   val line=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL}
   line.addView(categoryIcon(item.category),LayoutParams(dp(52),dp(52)).apply{rightMargin=dp(8)})
   val info=LinearLayout(host).apply{orientation=VERTICAL}
   info.addView(label(item.name,14f,ink,true))
   if(item.target.isNotBlank())info.addView(label(item.target,10f,muted,false))
   info.addView(label("Streak: ${habitStreak(item.id)} days",10f,green,false))
   line.addView(info,LayoutParams(0,-2,1f))
   val isCompleted=isDone(item.id,date)
   val status=ImageView(host).apply{
    setImageResource(if(isCompleted)R.drawable.ic_status_done else R.drawable.ic_status_pending)
    imageTintList=ColorStateList.valueOf(if(isCompleted)green else blue)
    scaleType=ImageView.ScaleType.CENTER
    background=shape(if(isCompleted)Color.rgb(221,248,233) else Color.rgb(232,240,255),50)
    contentDescription=if(isCompleted)"Completed" else "Pending"
    setOnClickListener{toggle(item.id);render()}
   }
   line.addView(status,LayoutParams(dp(46),dp(46)).apply{leftMargin=dp(4)})
   val more=TextView(host).apply{
      text="⋮";textSize=25f;gravity=Gravity.CENTER;setTextColor(muted)
      setPadding(dp(7),0,dp(2),0);contentDescription="More activity options"
   }
   line.addView(more,LayoutParams(dp(38),dp(44)))
   more.setOnClickListener{val menu=PopupMenu(host,more)
      menu.menu.add("Reminder").setOnMenuItemClickListener{Plus.reminder(host,item.id);true}
      menu.menu.add("Count").setOnMenuItemClickListener{Plus.count(host,item.id,date,item.target){markDone(item.id)};true}
      menu.menu.add("Timer").setOnMenuItemClickListener{Plus.timer(host,item.target){markDone(item.id)};true}
      menu.menu.add("Skip this day").setOnMenuItemClickListener{Plus.skip(host,item.id,date);render();true}
      menu.menu.add("Days").setOnMenuItemClickListener{Last.days(host,item.id){render()};true}
      menu.menu.add("Note").setOnMenuItemClickListener{More.note(host,item.id,date);true}
      menu.menu.add("Move Up").setOnMenuItemClickListener{moveUp(item.id);true}
      menu.menu.add("Edit Activity").setOnMenuItemClickListener{editDialog(item);true}
      menu.menu.add("Delete Activity").setOnMenuItemClickListener{confirmDelete(item);true}
      menu.show()
   }
   itemCard.addView(line);page.addView(itemCard);page.addView(space(13))
  }
  if(visible.isEmpty()){val empty=card();empty.gravity=Gravity.CENTER;empty.addView(label("No activities",17f,ink,true));page.addView(empty)}
  
 }
 private fun reportPage(){
  headingAction("Habit report")
  val seg=LinearLayout(host).apply{background=shape(Color.rgb(237,234,251),16);setPadding(dp(5),dp(5),dp(5),dp(5))}
  seg.addView(switchButton("Today",range==0){range=0;render()},LayoutParams(0,dp(46),1f));seg.addView(switchButton("Last 7 days",range==1){range=1;render()},LayoutParams(0,dp(46),1f));page.addView(seg);page.addView(space(20))
  val items=load();val dates=rangeDates();val possible=dates.sumOf{d->items.count{Last.due(host,it.id,d)||isDone(it.id,d)}};val completed=dates.sumOf{d->items.count{isDone(it.id,d)}};val pending=possible-completed;val pct=if(possible==0)0 else completed*100/possible
  val summary=card().apply{setPadding(dp(24),dp(28),dp(24),dp(28));minimumHeight=dp(230);gravity=Gravity.CENTER_VERTICAL}
  summary.background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(88,76,239),Color.rgb(24,174,222))).apply{
   cornerRadius=dp(22).toFloat()
  }
  summary.addView(label(if(range==0)"Today performance" else "Weekly performance",18f,white,true))
  val p=ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=pct;progressTintList=android.content.res.ColorStateList.valueOf(white)}
  summary.addView(p,LayoutParams(-1,dp(10)).apply{topMargin=dp(12);bottomMargin=dp(10)});summary.addView(label("$pct%",38f,white,true));summary.addView(space(5));summary.addView(label("$completed completed  •  $pending pending",12f,white,false));summary.addView(label("${streak()} day activity streak",12f,white,true));page.addView(summary);page.addView(space(18))
  val chart=card().apply{setPadding(dp(20),dp(20),dp(20),dp(20))};chart.addView(label("Completion trend",16f,ink,true))
  val counts=dates.map{d->items.count{isDone(it.id,d)}};val peak=maxOf(1,items.size);val bars=LinearLayout(host).apply{gravity=Gravity.BOTTOM;setPadding(0,dp(8),0,dp(4))}
  counts.forEachIndexed{i,n->val col=LinearLayout(host).apply{orientation=VERTICAL;gravity=Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL}
   col.addView(label(n.toString(),9f,muted,false));col.addView(View(host).apply{background=shape(if(i==counts.lastIndex)purple else Color.rgb(205,197,247),8)},LayoutParams(dp(27),(dp(100)*n/peak).coerceAtLeast(dp(7))).apply{topMargin=dp(5);bottomMargin=dp(5)})
   col.addView(label(if(range==0)"Today" else SimpleDateFormat("EE",Locale.getDefault()).format(parse(dates[i])).take(1),9f,muted,true));bars.addView(col,LayoutParams(0,-2,1f))
  };chart.addView(bars);page.addView(chart)
  page.addView(space(18));val breakdown=card().apply{setPadding(dp(20),dp(20),dp(20),dp(20))};breakdown.addView(label("Performance",16f,ink,true));page.addView(space(6));metric(breakdown,"Completed",completed.toString(),green);page.addView(space(7));metric(breakdown,"Pending",pending.toString(),blue);page.addView(space(7));metric(breakdown,"Completion rate","$pct%",purple);page.addView(space(7));metric(breakdown,"Days tracked",dates.size.toString(),ink);page.addView(breakdown)
  page.addView(space(12));page.addView(action("Save PDF",purple,white){savePdf(items,dates,pct,completed,pending)},LayoutParams(-1,dp(48)))
  page.addView(space(8));page.addView(action("Share report",white,purple){share(items,dates,pct,completed,pending)},LayoutParams(-1,dp(48)))

 }
 private fun metric(c:LinearLayout,k:String,v:String,color:Int){val r=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL};r.addView(label(k,12f,muted,false),LayoutParams(0,-2,1f));r.addView(label(v,13f,color,true));c.addView(r)}
 private fun editDialog(old:HabitRow?){
  val form=LinearLayout(host).apply{
   orientation=VERTICAL
   setPadding(dp(20),dp(10),dp(20),dp(4))
  }
  fun field(hintText:String,value:String)=EditText(host).apply{
   hint=hintText;setText(value);textSize=14f
   setSingleLine(true)
   setPadding(dp(13),dp(11),dp(13),dp(11))
   background=shape(fieldBg,14)
  }
  fun fieldLabel(text:String){form.addView(label(text,12f,ink,true));}
  fieldLabel("Activity Name *")
  val name=field("e.g. Morning Exercise",old?.name?:"")
  form.addView(name,LayoutParams(-1,dp(50)).apply{bottomMargin=dp(10)})
  fieldLabel("Category")
  val categories=listOf("Fitness","Health","Personal","Study","Work","Finance","Other")
  val category=Spinner(host).apply{
   adapter=ArrayAdapter(host,android.R.layout.simple_spinner_dropdown_item,categories)
   setSelection((categories.indexOf(old?.category?: "Fitness")).coerceAtLeast(0))
   background=shape(Color.rgb(247,247,253),14)
  }
  form.addView(category,LayoutParams(-1,dp(48)).apply{bottomMargin=dp(10)})
  fieldLabel("Target / Goal")
  val target=field("e.g. 30 min",old?.target?:"")
  form.addView(target,LayoutParams(-1,dp(50)).apply{bottomMargin=dp(10)})
  fieldLabel("Frequency")
  val frequencies=listOf("Daily","Weekly","Custom")
  val frequency=Spinner(host).apply{
   adapter=ArrayAdapter(host,android.R.layout.simple_spinner_dropdown_item,frequencies)
   setSelection((frequencies.indexOf(old?.frequency?: "Daily")).coerceAtLeast(0))
   background=shape(Color.rgb(247,247,253),14)
  }
  form.addView(frequency,LayoutParams(-1,dp(48)))
  val dialog=AlertDialog.Builder(host).create()
  val content=LinearLayout(host).apply{orientation=VERTICAL;setPadding(dp(16),dp(14),dp(16),dp(14));setBackgroundColor(surface)}
  content.addView(label(if(old==null)"Add Activity" else "Edit Activity",21f,ink,true))
  
  content.addView(space(8));content.addView(form)
  val buttons=LinearLayout(host).apply{gravity=Gravity.CENTER;orientation=HORIZONTAL}
  buttons.addView(action("Cancel",Color.rgb(247,247,253),purple){dialog.dismiss()},
    LayoutParams(0,dp(48),1f).apply{rightMargin=dp(6)})
  buttons.addView(action("Save",purple,white){
   if(name.text.isNotBlank()){
    val value=HabitRow(old?.id?:System.currentTimeMillis(),name.text.toString(),
     category.selectedItem.toString(),target.text.toString(),frequency.selectedItem.toString())
    val all=load().toMutableList();val i=all.indexOfFirst{it.id==value.id}
    if(i<0)all.add(value)else all[i]=value
    save(all);dialog.dismiss();render()
   }else{name.error="Enter activity name"}
  },LayoutParams(0,dp(48),1f).apply{leftMargin=dp(6)})
  content.addView(space(12));content.addView(buttons)
  dialog.setView(content);dialog.show()
  dialog.window?.setBackgroundDrawable(GradientDrawable().apply{setColor(surface);cornerRadius=dp(24).toFloat()})
  dialog.window?.setLayout((host.resources.displayMetrics.widthPixels*0.90f).toInt(),-2)
 }
 private fun confirmDelete(item:HabitRow){AlertDialog.Builder(host).setTitle("Delete activity?").setMessage("Remove ${item.name} and its completion history?").setNegativeButton("Cancel",null).setPositiveButton("Delete"){_,_->save(load().filterNot{it.id==item.id});done.removeAll{it.startsWith("${item.id}|")};persistDone();render()}.show()}
 private fun filterDialog(){val opts=arrayOf("All","Completed","Pending");val selected=opts.indexOf(filter).coerceAtLeast(0);AlertDialog.Builder(host).setTitle("Filter activities").setSingleChoiceItems(opts,selected){dialog,i->filter=opts[i];dialog.dismiss();render()}.setNegativeButton("Cancel",null).show()}
 private fun datePickerAction():View{
  val control=LinearLayout(host).apply{
   orientation=HORIZONTAL;gravity=Gravity.CENTER_VERTICAL
   background=shape(white,16)
   setPadding(dp(14),0,dp(10),0)
   setOnClickListener{pickDate()}
  }
  val icon=ImageView(host).apply{
   setImageResource(R.drawable.ic_calendar)
   imageTintList=ColorStateList.valueOf(purple)
   scaleType=ImageView.ScaleType.CENTER_INSIDE
   contentDescription="Choose date"
  }
  control.addView(icon,LayoutParams(dp(22),dp(22)).apply{rightMargin=dp(9)})
  control.addView(label(pretty(date),13f,ink,true),LayoutParams(-1,-2))
  return control
 }
 private fun pickDate(){val c=Calendar.getInstance();DatePickerDialog(host,{_,y,m,d->date=String.format(Locale.US,"%04d-%02d-%02d",y,m+1,d);render()},c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show()}
 private fun toggle(id:Long){val k="$id|$date";if(!done.add(k))done.remove(k);persistDone()}
 private fun persistDone(){prefs.edit().putStringSet("done",done).apply()}
 private fun isDone(id:Long,d:String)=done.contains("$id|$d")
 private fun load():List<HabitRow>{val raw=prefs.getString("items",null)?:return emptyList();return runCatching{val a=org.json.JSONArray(raw);(0 until a.length()).map{val o=a.getJSONObject(it);HabitRow(o.getLong("id"),o.getString("name"),o.getString("category"),o.optString("target"),o.optString("frequency","Daily"))}}.getOrDefault(emptyList())}
 private fun save(list:List<HabitRow>){val a=org.json.JSONArray();list.forEach{val o=org.json.JSONObject();o.put("id",it.id);o.put("name",it.name);o.put("category",it.category);o.put("target",it.target);o.put("frequency",it.frequency);a.put(o)};prefs.edit().putString("items",a.toString()).apply()}
 private fun habitStreak(id:Long):Int{val c=Calendar.getInstance();val f=SimpleDateFormat("yyyy-MM-dd",Locale.US);if(!isDone(id,f.format(c.time)))c.add(Calendar.DAY_OF_YEAR,-1);var n=0;while(isDone(id,f.format(c.time))||Plus.skipped(host,id,f.format(c.time))){if(isDone(id,f.format(c.time)))n++;c.add(Calendar.DAY_OF_YEAR,-1)};return n}
 private fun markDone(id:Long){if(done.add("$id|$date"))persistDone();render()}
 private fun moveUp(id:Long){val all=load().toMutableList();val i=all.indexOfFirst{it.id==id};if(i>0){Collections.swap(all,i,i-1);save(all);render()}}
 private fun streak():Int{var n=0;val c=Calendar.getInstance();while(n<366){val d=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(c.time);if(done.any{it.endsWith("|$d")}){n++;c.add(Calendar.DAY_OF_YEAR,-1)}else break};return n}
 private fun rangeDates():List<String> = if(range==0)listOf(today()) else (6 downTo 0).map{o->Calendar.getInstance().apply{add(Calendar.DAY_OF_YEAR,-o)}.let{SimpleDateFormat("yyyy-MM-dd",Locale.US).format(it.time)}}
 private fun savePdf(items:List<HabitRow>,dates:List<String>,pct:Int,completed:Int,pending:Int){
  val doc=PdfDocument();val page=doc.startPage(PdfDocument.PageInfo.Builder(595,842,1).create());val c=page.canvas;val p=Paint(3);p.color=ink;p.textSize=25f;p.typeface=Typeface.DEFAULT_BOLD;c.drawText("My Habits Report",40f,60f,p);p.textSize=12f;p.typeface=Typeface.DEFAULT;c.drawText("${dates.first()} to ${dates.last()}",40f,86f,p);p.textSize=17f;p.typeface=Typeface.DEFAULT_BOLD;c.drawText("$pct% completion",40f,135f,p);p.textSize=12f;p.typeface=Typeface.DEFAULT;c.drawText("$completed completed • $pending pending",40f,160f,p);var y=210f
  items.forEach{item->if(y<790f){val n=dates.count{d->isDone(item.id,d)};p.textSize=13f;p.typeface=Typeface.DEFAULT_BOLD;c.drawText(item.name,45f,y,p);p.textSize=10f;p.typeface=Typeface.DEFAULT;c.drawText("${item.category} • ${item.target} • $n/${dates.size} days",45f,y+17,p);y+=42f}}
  doc.finishPage(page);val bytes=java.io.ByteArrayOutputStream().also{doc.writeTo(it)}.toByteArray();doc.close()
  val values=android.content.ContentValues().apply{put(android.provider.MediaStore.Downloads.DISPLAY_NAME,"My-Habits-Report.pdf");put(android.provider.MediaStore.Downloads.MIME_TYPE,"application/pdf")}
  val uri=if(android.os.Build.VERSION.SDK_INT>=29)host.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,values)else null
  if(uri!=null){host.contentResolver.openOutputStream(uri)?.use{it.write(bytes)};Toast.makeText(host,"PDF saved to Downloads",Toast.LENGTH_LONG).show()}else Toast.makeText(host,"Unable to save PDF",Toast.LENGTH_LONG).show()
 }
 private fun share(items:List<HabitRow>,dates:List<String>,pct:Int,completed:Int,pending:Int){val text=buildString{append("MY HABITS REPORT\n$pct% • $completed completed • $pending pending\n");items.forEach{append(it.name).append(": ").append(dates.count{d->isDone(it.id,d)}).append("/").append(dates.size).append(" days\n")}};host.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,text)},"Share habit report"))}
 private fun headingAction(title:String,click:()->Unit = {}){
  val top=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL}
  top.addView(label(title,27f,ink,true),LayoutParams(0,-2,1f))
  val iconView=ImageView(host).apply{
   setImageResource(R.drawable.ic_report)
   imageTintList=ColorStateList.valueOf(purple)
   scaleType=ImageView.ScaleType.CENTER
   contentDescription="Open habit report"
   background=shape(Color.TRANSPARENT,12)
   setOnClickListener{click()}
  }
  top.addView(iconView,LayoutParams(dp(36),dp(36)))
  page.addView(top);page.addView(space(13))
 }
 private fun switchButton(t:String,selected:Boolean,click:()->Unit)=action(t,if(selected)white else Color.TRANSPARENT,if(selected)purple else muted,click)
 private fun action(t:String,bg:Int,fg:Int,click:()->Unit)=TextView(host).apply{text=t;textSize=14f;gravity=Gravity.CENTER;setTextColor(fg);typeface=Typeface.DEFAULT_BOLD;background=shape(bg,16);setPadding(dp(9),dp(8),dp(9),dp(8));setOnClickListener{click()}}
 private fun categoryStyle(category:String):Triple<Int,Int,Int> = when(category){
  "Fitness"->Triple(R.drawable.ic_category_fitness,Color.rgb(221,249,236),green)
  "Health"->Triple(R.drawable.ic_category_health,Color.rgb(228,244,255),blue)
  "Personal"->Triple(R.drawable.ic_category_personal,Color.rgb(255,230,235),Color.rgb(230,79,105))
  "Study"->Triple(R.drawable.ic_category_study,Color.rgb(232,227,255),purple)
  "Work"->Triple(R.drawable.ic_category_work,Color.rgb(255,239,216),Color.rgb(240,139,55))
  "Finance"->Triple(R.drawable.ic_category_finance,Color.rgb(255,239,216),Color.rgb(190,130,35))
  else->Triple(R.drawable.ic_category_other,Color.rgb(239,236,255),purple)
 }
 private fun categoryIcon(category:String):View{
  val (res,bgColor,tint)=categoryStyle(category)
  return FrameLayout(host).apply{
   background=shape(bgColor,50)
   val image=ImageView(host).apply{setImageResource(res);imageTintList=ColorStateList.valueOf(tint);scaleType=ImageView.ScaleType.CENTER_INSIDE}
   addView(image,FrameLayout.LayoutParams(dp(43),dp(43),Gravity.CENTER))
  }
 }
 private fun textAction(t:String,click:()->Unit)=TextView(host).apply{text=t;textSize=12f;setTextColor(purple);setPadding(dp(10),dp(8),dp(10),dp(5));setOnClickListener{click()}}
 private fun label(t:String,s:Float,c:Int,b:Boolean)=TextView(host).apply{text=t;textSize=maxOf(s,12f);setTextColor(c);if(b)typeface=Typeface.DEFAULT_BOLD;includeFontPadding=false;setPadding(0,dp(4),0,dp(4))}
 private fun card()=LinearLayout(host).apply{orientation=VERTICAL;setPadding(dp(12),dp(11),dp(12),dp(10));background=GradientDrawable().apply{setColor(surface);cornerRadius=dp(22).toFloat();setStroke(dp(1),Color.rgb(232,237,250))}}
 private fun shape(color:Int,r:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat()}
 private fun gradient()=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(Color.rgb(88,76,239),Color.rgb(24,174,222))).apply{cornerRadius=dp(23).toFloat()}
 private fun space(h:Int)=View(host).apply{layoutParams=LayoutParams(1,dp(h))}
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 private fun today()=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
 private fun parse(s:String)=SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(s)?:Date()
 private fun pretty(s:String)=SimpleDateFormat("EEE, MMM d",Locale.US).format(parse(s))
}