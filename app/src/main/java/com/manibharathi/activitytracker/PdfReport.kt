package com.manibharathi.activitytracker

import android.app.Activity
import android.content.ContentValues
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.*

object PdfReport {
    private val ink = Color.rgb(25, 31, 61)
    private val purple = Color.rgb(91, 75, 235)
    private val green = Color.rgb(24, 174, 119)
    private val muted = Color.rgb(112, 123, 151)
    private val soft = Color.rgb(244, 245, 253)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun box(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int) {
        paint.color = color
        c.drawRoundRect(x, y, x + w, y + h, 12f, 12f, paint)
    }
    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false) {
        paint.color = color
        paint.textSize = size
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        c.drawText(s, x, y, paint)
    }

    fun save(a: Activity, todayOnly: Boolean) {
        if (Build.VERSION.SDK_INT < 29) { Toast.makeText(a, "PDF needs Android 10 or later", Toast.LENGTH_LONG).show(); return }
        val ok = runCatching { write(a, todayOnly) }.isSuccess
        Toast.makeText(a, if (ok) "PDF saved to Downloads" else "Unable to save PDF", Toast.LENGTH_LONG).show()
    }

    private fun write(a: Activity, todayOnly: Boolean) {
        val prefs = a.getSharedPreferences("activity", 0)
        val json = JSONArray(prefs.getString("items", "[]"))
        val items = (0 until json.length()).map { json.getJSONObject(it) }
        val done = prefs.getStringSet("done", emptySet()) ?: emptySet()
        val iso = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dates = (if (todayOnly) 0 downTo 0 else 6 downTo 0).map {
            iso.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -it) }.time)
        }
        fun isDone(id: Long, d: String) = "$id|$d" in done
        fun counts(id: Long, d: String) = isDone(id, d) || Last.due(a, id, d)
        val possible = items.sumOf { h -> dates.count { counts(h.getLong("id"), it) } }
        val completed = items.sumOf { h -> dates.count { isDone(h.getLong("id"), it) } }
        val pct = if (possible == 0) 0 else completed * 100 / possible

        val doc = PdfDocument()
        var number = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, number).create())
        var c = page.canvas

        paint.shader = LinearGradient(0f, 0f, 595f, 150f, purple, Color.rgb(24, 174, 222), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 595f, 150f, paint)
        paint.shader = null
        text(c, "My Habits Report", 36f, 68f, 28f, Color.WHITE, true)
        text(c, if (todayOnly) dates[0] else "${dates.first()}  to  ${dates.last()}", 36f, 96f, 13f, Color.WHITE)
        text(c, "$pct%", 450f, 90f, 40f, Color.WHITE, true)

        listOf("Completed" to completed, "Pending" to possible - completed, "Habits" to items.size).forEachIndexed { i, s ->
            val x = 36f + i * 178f
            box(c, x, 170f, 167f, 70f, soft)
            text(c, s.second.toString(), x + 16f, 205f, 24f, if (i == 0) green else purple, true)
            text(c, s.first, x + 16f, 226f, 11f, muted)
        }
        text(c, "Habit details", 36f, 276f, 16f, ink, true)
        var y = 292f

        items.forEach { h ->
            if (y > 730f) {
                doc.finishPage(page)
                number++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, number).create())
                c = page.canvas
                y = 40f
            }
            val id = h.getLong("id")
            val total = dates.count { counts(id, it) }
            val n = dates.count { isDone(id, it) }
            val share = if (total == 0) 0 else n * 100 / total
            box(c, 36f, y, 523f, 74f, soft)
            text(c, h.getString("name").take(34), 52f, y + 26f, 14f, ink, true)
            text(c, "${h.optString("category")}  •  ${h.optString("target")}".take(45), 52f, y + 44f, 10f, muted)
            dates.forEachIndexed { i, d ->
                val x = 340f + i * 22f
                paint.color = if (isDone(id, d)) green else if (counts(id, d)) Color.rgb(214, 216, 232) else Color.WHITE
                c.drawCircle(x, y + 26f, 8f, paint)
                text(c, d.takeLast(2), x - 5f, y + 46f, 8f, muted)
            }
            box(c, 52f, y + 56f, 420f, 7f, Color.WHITE)
            if (share > 0) box(c, 52f, y + 56f, 4.2f * share, 7f, purple)
            text(c, "$share%", 500f, y + 64f, 12f, purple, true)
            y += 84f
        }
        if (items.isEmpty()) text(c, "No habits added yet.", 36f, 320f, 12f, muted)
        text(c, "Activity Tracker  •  Green = done, grey = missed", 36f, 820f, 9f, muted)
        doc.finishPage(page)

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "Habits-${dates.last()}.pdf")
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
        }
        val uri = a.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
        a.contentResolver.openOutputStream(uri)!!.use { doc.writeTo(it) }
        doc.close()
    }
}
