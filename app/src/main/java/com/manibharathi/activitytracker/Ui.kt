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
import android.view.ViewTreeObserver
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.WeakHashMap

/** Arranges feature tiles and keeps screens steady, before each frame is drawn. */
class App : Application(), Application.ActivityLifecycleCallbacks {
    private val watched = WeakHashMap<Activity, Boolean>()
    private val scrolls = HashMap<String, Pair<Int, Int>>() // page -> (view id, scroll position)

    private val tiles = mapOf(
        "View a past day" to ("📅" to "Past day"),
        "Walk session" to ("🚶" to "Walk session"),
        "Monthly report" to ("📊" to "Monthly report"),
        "Badges" to ("🏅" to "Badges"),
        "Change theme colour" to ("🎨" to "Theme colour"),
        "Height & Weight" to ("📏" to "Height & weight"),
        "Backup data" to ("💾" to "Backup"),
        "Restore data" to ("♻️" to "Restore"),
        "Export CSV" to ("📤" to "Export CSV")
    )
    private val removed = setOf("Water tracker", "Today dashboard", "Inactivity alert on/off",
        "Dark mode on/off", "Auto start: set battery to Unrestricted", "My counters")

    override fun onCreate() {
        super.onCreate()
        getSharedPreferences("activity", 0).edit().putBoolean("idle_on", false).apply()
        getSharedPreferences("activity_tracker", 0).edit().putBoolean("dark", false).apply()
        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityResumed(activity: Activity) {
        if (watched.put(activity, true) != null) return
        val root = activity.window.decorView
        root.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val changed = arrange(activity, root)
                if (!changed) keepScroll(root, 0)
                return !changed // skip the unfinished frame
            }
        })
    }

    private fun arrange(activity: Activity, view: View): Boolean {
        if (view is TextView && view !is Button && view.text.toString() == "Save PDF") {
            view.setOnClickListener { PdfReport.save(activity, hasText(activity.window.decorView, "Today performance")) }
        }
        if (view !is ViewGroup) return false
        var changed = view is LinearLayout && view.orientation == LinearLayout.VERTICAL && group(view)
        for (i in 0 until view.childCount) if (arrange(activity, view.getChildAt(i))) changed = true
        return changed
    }

    private fun hasText(view: View, text: String): Boolean =
        (view is TextView && view.text.toString() == text) ||
            (view is ViewGroup && (0 until view.childCount).any { hasText(view.getChildAt(it), text) })

    private fun firstText(view: View): String? {
        if (view is TextView) return view.text.toString()
        if (view is ViewGroup) for (i in 0 until view.childCount) firstText(view.getChildAt(i))?.let { return it }
        return null
    }

    private fun keepScroll(view: View, depth: Int) {
        if (view is ScrollView) {
            val key = "$depth:${firstText(view)}"
            val old = scrolls[key]
            val id = System.identityHashCode(view)
            if (old != null && old.first != id) view.scrollTo(0, old.second)
            scrolls[key] = id to view.scrollY
        }
        if (view is ViewGroup) for (i in 0 until view.childCount)
            keepScroll(view.getChildAt(i), if (view is ScrollView) depth + 1 else depth)
    }

    private fun group(parent: LinearLayout): Boolean {
        val found = (0 until parent.childCount).map { parent.getChildAt(it) }.filterIsInstance<Button>()
            .filter { it.text.toString() in removed || tiles.containsKey(it.text.toString()) }
        if (found.isEmpty()) return false
        val start = parent.indexOfChild(found[0])
        found.forEach { button ->
            val i = parent.indexOfChild(button)
            parent.removeViewAt(i)
            if (i < parent.childCount && parent.getChildAt(i).javaClass == View::class.java) parent.removeViewAt(i)
        }
        val kept = found.filter { tiles.containsKey(it.text.toString()) }
        if (kept.isEmpty()) return true
        val c = parent.context
        val d = c.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        val ink = Color.rgb(25, 31, 61)
        val block = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        block.addView(TextView(c).apply {
            text = if (kept[0].text.toString() == "View a past day") "Explore" else "Preferences & data"
            textSize = 17f
            setTextColor(ink)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(5), dp(18), 0, dp(8))
        })
        kept.chunked(2).forEach { pair ->
            val row = LinearLayout(c)
            pair.forEach { button ->
                val tile = tiles.getValue(button.text.toString())
                button.text = "${tile.first}\n${tile.second}"
                button.textSize = 14f
                button.gravity = Gravity.CENTER
                button.setTextColor(ink)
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
        return true
    }

    override fun onActivityCreated(activity: Activity, state: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}
}
