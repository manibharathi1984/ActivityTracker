package com.manibharathi.activitytracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object Body {
    private fun p(c: Context) = c.getSharedPreferences("activity_tracker", 0)
    fun height(c: Context) = p(c).getInt("height_cm", 0)
    fun weight(c: Context) = p(c).getInt("weight_kg", 70)
    fun stride(c: Context) = if (height(c) > 0) height(c) * 0.00414 else 0.75
    fun save(c: Context, h: Int, w: Int) { p(c).edit().putInt("height_cm", h).putInt("weight_kg", w).apply() }
}

object Backup {
    private val files = listOf("activity_tracker", "activity", "tap_activity")

    fun export(c: Context): String {
        val root = JSONObject()
        files.forEach { f ->
            val o = JSONObject()
            c.getSharedPreferences(f, 0).all.forEach { (k, v) ->
                val type = when (v) { is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is Set<*> -> "set"; else -> "s" }
                o.put(k, JSONArray().put(type).put(if (v is Set<*>) JSONArray(v.toList()) else v))
            }
            root.put(f, o)
        }
        return root.toString()
    }

    fun restore(c: Context, text: String) {
        val root = JSONObject(text)
        require(files.all { root.has(it) })
        files.forEach { f ->
            val o = root.getJSONObject(f)
            val e = c.getSharedPreferences(f, 0).edit().clear()
            o.keys().forEach { k ->
                val a = o.getJSONArray(k)
                when (a.getString(0)) {
                    "b" -> e.putBoolean(k, a.getBoolean(1))
                    "i" -> e.putInt(k, a.getInt(1))
                    "l" -> e.putLong(k, a.getLong(1))
                    "f" -> e.putFloat(k, a.getDouble(1).toFloat())
                    "set" -> { val s = a.getJSONArray(1); e.putStringSet(k, (0 until s.length()).map { s.getString(it) }.toSet()) }
                    else -> e.putString(k, a.getString(1))
                }
            }
            e.apply()
        }
        TrackerPrefs.resetBaseline(c)
    }

    fun csv(c: Context): String {
        val p = c.getSharedPreferences("activity", 0)
        val items = JSONArray(p.getString("items", "[]"))
        val names = (0 until items.length()).map { items.getJSONObject(it) }.associate { it.getLong("id").toString() to it.getString("name") }
        val out = StringBuilder("date,type,value\n")
        c.getSharedPreferences("activity_tracker", 0).all.toSortedMap().forEach { (k, v) ->
            if (k.startsWith("history_")) out.append("${k.removePrefix("history_")},steps,$v\n")
        }
        (p.getStringSet("done", emptySet()) ?: emptySet()).sortedBy { it.substringAfter('|') }.forEach {
            val name = names[it.substringBefore('|')]
            if (name != null) out.append("${it.substringAfter('|')},habit,\"${name.replace("\"", "\"\"")}\"\n")
        }
        return out.toString()
    }
}
