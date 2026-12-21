package ru.kirov.weather

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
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
    private val rowViews = mutableListOf<Pair<View, Point>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val city = CITIES.firstOrNull { it.name == intent.getStringExtra("city") }
            ?: return finish()
        setContentView(R.layout.activity_forecast)
        findViewById<TextView>(R.id.title).text = city.name
        findViewById<View>(R.id.back).setOnClickListener { finish() }

        val list = findViewById<LinearLayout>(R.id.list)
        // Три блока создаются сразу, чтобы порядок дней не менялся
        val sections = (0..2).map { page ->
            val section = layoutInflater.inflate(R.layout.day, list, false) as LinearLayout
            section.findViewById<TextView>(R.id.day_title).text =
                dayTitle(System.currentTimeMillis() + 3 * 3600_000L + page * 86400_000L)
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
        section.findViewById<TextView>(R.id.day_title).text = dayTitle(points.first().time * 1000)

        val rows = section.findViewById<LinearLayout>(R.id.rows)
        rowViews.removeAll { it.first.parent === rows }
        rows.removeAllViews()
        points.forEach { p ->
            val row = layoutInflater.inflate(R.layout.hour, rows, false)
            fun set(id: Int, value: String) { row.findViewById<TextView>(id).text = value }

            set(R.id.time, utcFormat("HH:mm").format(Date(p.time * 1000)))
            set(R.id.temp, Parser.degrees(p.temp))
            set(R.id.condition, p.condition.replaceFirstChar { it.uppercase() })
            val gust = if (p.gust.isEmpty()) "" else ", порывы до ${p.gust} м/с"
            set(R.id.wind, "Ветер: ${p.windSpeed} м/с ${p.windDir}$gust")
            set(R.id.rain_value, "${mmText(p.precipitation)} мм")
            setRain(row.findViewById(R.id.rain_bar), p.precipitation)
            rows.addView(row)
            rowViews.add(row to p)
            style(row, p)
        }
    }

    /** Прошедшие интервалы серым, текущий — на голубом фоне */
    private fun style(row: View, p: Point) {
        val now = System.currentTimeMillis() / 1000 + p.offset * 3600L
        val past = now >= p.time + 3 * 3600
        val current = !past && now >= p.time
        row.setBackgroundResource(if (current) R.drawable.card_now else R.drawable.card_bg)

        val gray = 0xFF9A9A9A.toInt()
        fun color(id: Int, normal: Long) {
            row.findViewById<TextView>(id).setTextColor(if (past) gray else normal.toInt())
        }
        color(R.id.time, 0xFF111111)
        color(R.id.condition, 0xFF333333)
        color(R.id.wind, 0xFF333333)
        color(R.id.rain_label, 0xFF333333)
        color(R.id.rain_value, 0xFF111111)
        row.findViewById<TextView>(R.id.temp)
            .setTextColor(if (past) gray else Parser.color(p.temp))
        row.findViewById<View>(R.id.rain_bar).backgroundTintList =
            ColorStateList.valueOf(if (past) gray else 0xFF1E88E5.toInt())
    }

    override fun onResume() {
        super.onResume()
        rowViews.forEach { style(it.first, it.second) }
    }

    private fun dayTitle(ms: Long) = utcFormat("d MMMM, EEEE").format(Date(ms))

    /** Подпись строим из числа: текст внутри элемента страницы в WebView может быть пустым */
    private fun mmText(mm: Double): String = when {
        mm <= 0.0 -> "0"
        mm < 0.1 -> "< 0,1"
        else -> String.format(Locale("ru"), "%.1f", mm).removeSuffix(",0")
    }

    /** Шкала 0..10 мм шириной 150dp; любое ненулевое значение — не уже 10dp */
    private fun setRain(bar: View, mm: Double) {
        val dp = if (mm <= 0.0) 0.0 else 10 + 140 * (mm.coerceAtMost(10.0) / 10)
        bar.layoutParams = bar.layoutParams.apply {
            width = (dp * resources.displayMetrics.density).roundToInt()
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
