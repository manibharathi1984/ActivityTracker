package com.manibharathi.activitytracker

import android.app.Activity
import android.app.Application
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.WeakHashMap

/** Turns the plain stacked feature buttons into a titled two-column tile grid. */
class App : Application(), Application.ActivityLifecycleCallbacks {
    private val watched = WeakHashMap<Activity, Boolean>()
    private val tiles = mapOf(
        "View a past day" to ("📅" to "Past day"),
        "Walk session" to ("🚶" to "Walk session"),
        "Monthly report" to ("📊" to "Monthly report"),
        "Water tracker" to ("💧" to "Water"),
        "Badges" to ("🏅" to "Badges"),
        "Today dashboard" to ("🗂️" to "Today"),
        "Inactivity alert on/off" to ("⏰" to "Move alert"),
        "Dark mode on/off" to ("🌙" to "Dark mode"),
        "Change theme colour" to ("🎨" to "Theme colour"),
        "Auto start: set battery to Unrestricted" to ("🔋" to "Auto start"),
        "Height & Weight" to ("📏" to "Height & weight"),
        "Backup data" to ("💾" to "Backup"),
        "Restore data" to ("♻️" to "Restore"),
        "Export CSV" to ("📤" to "Export CSV"),
        "My counters" to ("🔢" to "My counters")
    )

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityResumed(activity: Activity) {
        if (watched.put(activity, true) != null) return
        val root = activity.window.decorView
        root.viewTreeObserver.addOnGlobalLayoutListener { arrange(root) }
    }

    private fun arrange(view: View) {
        if (view !is ViewGroup) return
        if (view is LinearLayout && view.orientation == LinearLayout.VERTICAL) group(view)
        for (i in 0 until view.childCount) arrange(view.getChildAt(i))
    }

    private fun group(parent: LinearLayout) {
        val found = (0 until parent.childCount).map { parent.getChildAt(it) }
            .filterIsInstance<Button>().filter { tiles.containsKey(it.text.toString()) }
        if (found.isEmpty()) return
        val first = found[0].text.toString()
        val start = parent.indexOfChild(found[0])
        found.forEach { button ->
            val i = parent.indexOfChild(button)
            parent.removeViewAt(i)
            if (i < parent.childCount && parent.getChildAt(i).javaClass == View::class.java) parent.removeViewAt(i)
        }
        val c = parent.context
        val d = c.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val block = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        val title = TextView(c).apply {
            text = when (first) { "Dark mode on/off" -> "Preferences & data"; "My counters" -> "Counters"; else -> "Explore" }
            textSize = 17f
            setTextColor(Color.rgb(25, 31, 61))
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(5), dp(18), 0, dp(8))
        }
        block.addView(title)
        found.chunked(2).forEach { pair ->
            val row = LinearLayout(c)
            pair.forEach { button ->
                val tile = tiles.getValue(button.text.toString())
                button.text = "${tile.first}\n${tile.second}"
                button.textSize = 14f
                button.gravity = Gravity.CENTER
                button.setTextColor(Color.rgb(25, 31, 61))
                button.typeface = Typeface.DEFAULT_BOLD
                button.setLineSpacing(dp(6).toFloat(), 1f)
                button.setPadding(dp(8), dp(10), dp(8), dp(10))
                button.background = GradientDrawable().apply {
                    setColor(Color.WHITE)
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(1), Color.rgb(222, 218, 250))
                }
                row.addView(button, LinearLayout.LayoutParams(0, dp(92), 1f).apply { setMargins(dp(5), dp(5), dp(5), dp(5)) })
            }
            block.addView(row, LinearLayout.LayoutParams(-1, -2))
        }
        parent.addView(block, start, LinearLayout.LayoutParams(-1, -2))
    }

    override fun onActivityCreated(activity: Activity, state: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}
}
