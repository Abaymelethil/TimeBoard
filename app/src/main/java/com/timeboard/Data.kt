package com.timeboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

val DAYS = listOf("MON", "TUE", "WED", "THU", "FRI")

enum class WidgetTheme(val label: String) {
    BLACK("Black"),
    WHITE("White"),
    TRANSPARENT("Transparent"),
    TRANSLUCENT("Translucent")
}

data class Exam(val id: Long, val name: String, val at: Long, val cancelled: Boolean = false)
data class PeriodSlot(val startMin: Int = -1, val endMin: Int = -1)
data class Timetable(
    val periods: Int,
    val cells: List<List<String>>, // [day][period]
    val slots: List<PeriodSlot> = List(periods) { PeriodSlot() }
)

object Store {
    private fun p(c: Context) = c.getSharedPreferences("timeboard", Context.MODE_PRIVATE)

    fun loadTable(c: Context): Timetable {
        val s = p(c).getString("table", null) ?: return Timetable(6, List(5) { List(6) { "" } })
        val o = JSONObject(s); val n = o.getInt("periods"); val a = o.getJSONArray("cells")
        val sa = o.optJSONArray("slots")
        val slots = List(n) { i ->
            val pair = sa?.optJSONArray(i)
            if (pair != null && pair.length() >= 2) PeriodSlot(pair.optInt(0, -1), pair.optInt(1, -1))
            else PeriodSlot()
        }
        return Timetable(n, List(5) { d -> val r = a.getJSONArray(d); List(n) { r.optString(it, "") } }, slots)
    }

    fun saveTable(c: Context, t: Timetable) {
        val o = JSONObject().put("periods", t.periods)
            .put("cells", JSONArray(t.cells.map { JSONArray(it) }))
            .put("slots", JSONArray(t.slots.map { JSONArray(listOf(it.startMin, it.endMin)) }))
        p(c).edit().putString("table", o.toString()).apply()
    }

    fun loadExams(c: Context): List<Exam> {
        val a = JSONArray(p(c).getString("exams", "[]"))
        return List(a.length()) {
            val o = a.getJSONObject(it)
            Exam(o.getLong("id"), o.getString("name"), o.getLong("at"), o.optBoolean("cancelled"))
        }.sortedBy { it.at }
    }

    fun saveExams(c: Context, list: List<Exam>) {
        val a = JSONArray(list.map {
            JSONObject().put("id", it.id).put("name", it.name).put("at", it.at).put("cancelled", it.cancelled)
        })
        p(c).edit().putString("exams", a.toString()).apply()
    }

    /** Earliest exam that is still in the future and not cancelled. */
    fun nextExam(c: Context): Exam? =
        loadExams(c).filter { !it.cancelled && it.at > System.currentTimeMillis() }.minByOrNull { it.at }

    fun loadTheme(c: Context, key: String): WidgetTheme =
        p(c).getString(key, null)?.let { name -> WidgetTheme.entries.firstOrNull { it.name == name } }
            ?: WidgetTheme.BLACK

    fun saveTheme(c: Context, key: String, theme: WidgetTheme) {
        p(c).edit().putString(key, theme.name).apply()
    }
}
