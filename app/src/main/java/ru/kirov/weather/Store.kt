package ru.kirov.weather

import android.content.Context
import org.json.JSONObject

object Store {
    fun prefs(c: Context) = c.getSharedPreferences("weather", Context.MODE_PRIVATE)

    fun save(c: Context, city: String, w: Weather) {
        val j = JSONObject()
            .put("temp", w.temp).put("feels", w.feels ?: JSONObject.NULL)
            .put("condition", w.condition).put("windSpeed", w.windSpeed)
            .put("windDir", w.windDir).put("humidity", w.humidity)
            .put("geo", w.geomagnetic).put("time", w.time)
        prefs(c).edit().putString("w_$city", j.toString()).apply()
    }

    fun load(c: Context, city: String): Weather? {
        val s = prefs(c).getString("w_$city", null) ?: return null
        val j = JSONObject(s)
        return Weather(
            j.getInt("temp"), if (j.isNull("feels")) null else j.getInt("feels"),
            j.getString("condition"), j.getString("windSpeed"), j.getString("windDir"),
            j.getString("humidity"), j.getString("geo"), j.getLong("time")
        )
    }
}
