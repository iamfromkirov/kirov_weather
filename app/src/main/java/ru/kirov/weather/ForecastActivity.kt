package ru.kirov.weather

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private const val CACHE_MS = 3 * 60 * 60 * 1000L

class ForecastActivity : Activity() {
    private val scope = MainScope()
    private val titles = listOf("Сегодня", "Завтра", "Третий день")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val city = CITIES.firstOrNull { it.name == intent.getStringExtra("city") }
            ?: return finish()
        setContentView(R.layout.activity_forecast)
        findViewById<TextView>(R.id.title).text = city.name
        findViewById<View>(R.id.back).setOnClickListener { finish() }

        val list = findViewById<LinearLayout>(R.id.list)
        // Три блока создаются сразу, чтобы порядок дней не менялся
        val sections = titles.map { title ->
            val section = layoutInflater.inflate(R.layout.day, list, false) as LinearLayout
            section.findViewById<TextView>(R.id.day_title).text = title
            list.addView(section)
            section
        }

        scope.launch {
            // Строго по очереди: сегодня, завтра, третий день
            sections.forEachIndexed { page, section -> load(city, page, section) }
        }
    }

    private suspend fun load(city: City, page: Int, section: LinearLayout) {
        val cached = Store.loadForecast(this, city.name, page)
        if (cached != null && isFresh(cached.first, cached.second, page)) {
            show(section, page, cached.second, "из кэша, загружено ${clock(cached.first)}")
            return
        }
        status(section, "загружается…")
        val points = Loader.forecast(this, city, page)
        when {
            points != null -> {
                Store.saveForecast(this, city.name, page, points)
                show(section, page, points, "загружено ${clock(System.currentTimeMillis())}")
            }
            cached != null -> show(
                section, page, cached.second,
                "не удалось обновить, данные от ${clock(cached.first)}"
            )
            else -> status(section, "не удалось загрузить")
        }
    }

    /** Кэш не старше 3 часов и относится к нужному дню */
    private fun isFresh(loaded: Long, points: List<Point>, page: Int): Boolean {
        val now = System.currentTimeMillis()
        val first = points.firstOrNull() ?: return false
        val expected = (now / 1000 + first.offset * 3600L) / 86400 + page
        return now - loaded in 0..CACHE_MS && first.time / 86400 == expected
    }

    private fun show(section: LinearLayout, page: Int, points: List<Point>, note: String) {
        status(section, note)
        val date = utcFormat("EEEE, d MMMM").format(Date(points.first().time * 1000))
        section.findViewById<TextView>(R.id.day_title).text = "${titles[page]} · $date"

        val rows = section.findViewById<LinearLayout>(R.id.rows)
        rows.removeAllViews()
        points.forEach { p ->
            val row = layoutInflater.inflate(R.layout.hour, rows, false)
            fun set(id: Int, value: String) { row.findViewById<TextView>(id).text = value }

            set(R.id.time, utcFormat("HH:mm").format(Date(p.time * 1000)))
            set(R.id.temp, Parser.degrees(p.temp))
            row.findViewById<TextView>(R.id.temp).setTextColor(Parser.color(p.temp))
            set(R.id.condition, p.condition.replaceFirstChar { it.uppercase() })
            val gust = if (p.gust.isEmpty()) "" else ", порывы до ${p.gust} м/с"
            set(R.id.wind, "Ветер: ${p.windSpeed} м/с ${p.windDir}$gust")
            set(R.id.rain_value, "${p.precipitationText} мм")
            // Шкала 0..10 мм, max = 1000
            row.findViewById<ProgressBar>(R.id.rain_bar).progress =
                (p.precipitation * 100).roundToInt().coerceIn(0, 1000)
            rows.addView(row)
        }
    }

    private fun status(section: LinearLayout, text: String) {
        section.findViewById<TextView>(R.id.day_status).text = text
    }

    private fun utcFormat(pattern: String) = SimpleDateFormat(pattern, Locale("ru"))
        .apply { timeZone = TimeZone.getTimeZone("UTC") }

    private fun clock(ms: Long) = SimpleDateFormat("HH:mm", Locale("ru")).format(Date(ms))

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun open(c: Context, city: City) =
            c.startActivity(Intent(c, ForecastActivity::class.java).putExtra("city", city.name))
    }
}
