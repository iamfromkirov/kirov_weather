package ru.kirov.weather

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object Store {
    fun prefs(c: Context) = c.getSharedPreferences("weather", Context.MODE_PRIVATE)

    fun save(c: Context, city: String, w: Weather) {
        val j = JSONObject()
            .put("temp", w.temp).put("feels", w.feels ?: JSONObject.NULL)
            .put("condition", w.condition).put("windSpeed", w.windSpeed)
            .put("windDir", w.windDir).put("humidity", w.humidity)
            .put("geo", w.geomagnetic).put("pressure", w.pressure).put("icon", w.icon).put("time", w.time)
        prefs(c).edit().putString("w_$city", j.toString()).apply()
    }

    fun saveForecast(c: Context, city: String, page: Int, points: List<Point>) {
        val array = JSONArray()
        points.forEach { p ->
            array.put(
                JSONObject()
                    .put("time", p.time).put("offset", p.offset).put("temp", p.temp)
                    .put("condition", p.condition).put("windSpeed", p.windSpeed)
                    .put("windDir", p.windDir).put("gust", p.gust)
                    .put("mm", p.precipitation).put("mmText", p.precipitationText)
            )
        }
        val j = JSONObject().put("loaded", System.currentTimeMillis()).put("points", array)
        prefs(c).edit().putString("f_${city}_$page", j.toString()).apply()
    }

    /** Возвращает время загрузки и точки прогноза */
    fun loadForecast(c: Context, city: String, page: Int): Pair<Long, List<Point>>? {
        val s = prefs(c).getString("f_${city}_$page", null) ?: return null
        val j = JSONObject(s)
        val array = j.getJSONArray("points")
        val points = (0 until array.length()).map { i ->
            val p = array.getJSONObject(i)
            Point(
                p.getLong("time"), p.getInt("offset"), p.getInt("temp"),
                p.getString("condition"), p.getString("windSpeed"), p.getString("windDir"),
                p.getString("gust"), p.getDouble("mm"), p.getString("mmText")
            )
        }
        return j.getLong("loaded") to points
    }

    fun load(c: Context, city: String): Weather? {
        val s = prefs(c).getString("w_$city", null) ?: return null
        val j = JSONObject(s)
        return Weather(
            j.getInt("temp"), if (j.isNull("feels")) null else j.getInt("feels"),
            j.getString("condition"), j.getString("windSpeed"), j.getString("windDir"),
            j.getString("humidity"), j.getString("geo"), j.optString("pressure"), j.getLong("time"), j.optString("icon")
        )
    }
}
