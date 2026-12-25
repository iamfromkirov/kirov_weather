package ru.kirov.weather

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

data class Weather(
    val temp: Int,
    val feels: Int?,
    val condition: String,
    val windSpeed: String,
    val windDir: String,
    val humidity: String,
    val geomagnetic: String,
    val pressure: String,
    val time: Long = 0L,
    val icon: String = ""   // "верхний|нижний" слой значка, например "n_c3|s1"
)

data class Point(
    val time: Long,          // секунды, уже в местном поясе пункта
    val offset: Int,
    val temp: Int,
    val condition: String,
    val windSpeed: String,
    val windDir: String,
    val gust: String,
    val precipitation: Double,
    val precipitationText: String
)

/** Разбор блока «Сейчас» со страницы Gismeteo /now/ */
object Parser {
    fun parse(html: String, time: Long = 0L): Weather? {
        val doc = Jsoup.parse(html)
        val now = doc.selectFirst("div.widget.now") ?: return null
        // Значок — на вкладке «Сейчас» (<use href="#n_c3">, снизу — осадки)
        val tab = doc.selectFirst(".weathertab.is-active") ?: doc.selectFirst(".weathertab")
        fun layer(css: String) = tab?.selectFirst(css)?.attr("href")?.removePrefix("#").orEmpty()
        val top = layer("svg.top-layer use")
        val icon = if (top.isEmpty()) "" else top + "|" + layer("svg.bottom-layer use")
        val temp = now.selectFirst(".now-weather temperature-value")
            ?.attr("value")?.toIntOrNull() ?: return null

        fun item(title: String): Element? = now.select(".now-info-item")
            .firstOrNull { it.selectFirst(".item-title")?.text() == title }

        val wind = item("Ветер")
        // Направление — текст в .item-measure без единиц измерения
        val dir = wind?.selectFirst(".item-measure")?.clone()
            ?.also { it.select("speed-value").remove() }?.text().orEmpty()

        return Weather(
            temp = temp,
            feels = now.selectFirst(".now-feel temperature-value")?.attr("value")?.toIntOrNull(),
            condition = now.selectFirst(".now-desc")?.text().orEmpty(),
            windSpeed = wind?.selectFirst(".item-value speed-value")?.attr("value").orEmpty(),
            windDir = dir,
            humidity = item("Влажность")?.selectFirst(".item-value")?.text().orEmpty(),
            geomagnetic = item("Г/м")?.selectFirst(".item-value")?.text().orEmpty(),
            pressure = item("Давление")?.selectFirst(".item-value pressure-value")
                ?.attr("value").orEmpty(),
            time = time,
            icon = icon
        )
    }

    /** Прогноз с интервалом 3 часа: страницы сегодня / завтра / 3-day */
    fun parseForecast(html: String): List<Point>? {
        val widget = Jsoup.parse(html).selectFirst("div.widget.widget-oneday") ?: return null
        fun cells(row: String) = widget.select(".widget-row[data-row=$row] > .row-item")

        val times = widget.select(".widget-row-datetime-time time-value")
        val temps = widget.select(".widget-row[data-row=temperature-air] .value temperature-value")
        val icons = cells("icon-tooltip")
        val winds = cells("wind")
        val rain = cells("precipitation-bars")

        return times.mapIndexedNotNull { i, t ->
            val stamp = t.attr("timestamp").toLongOrNull() ?: return@mapIndexedNotNull null
            val temp = temps.getOrNull(i)?.attr("value")?.toIntOrNull()
                ?: return@mapIndexedNotNull null
            // Смещение пояса: местный час на странице минус час UTC
            val localHour = t.text().substringBefore(':').trim().toIntOrNull()
            val utcHour = ((stamp / 3600) % 24).toInt()
            val offset = localHour?.let { (it - utcHour + 36) % 24 - 12 } ?: 3
            val wind = winds.getOrNull(i)
            val unit = rain.getOrNull(i)?.selectFirst(".item-unit")
            val mm = unit?.attr("value")?.toDoubleOrNull()
                ?: unit?.text()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0

            Point(
                time = stamp + offset * 3600L,
                offset = offset,
                temp = temp,
                condition = icons.getOrNull(i)?.attr("data-tooltip").orEmpty(),
                windSpeed = wind?.selectFirst(".wind-speed speed-value")?.attr("value") ?: "0",
                windDir = wind?.selectFirst(".wind-direction")?.text().orEmpty(),
                gust = wind?.selectFirst(".wind-gust speed-value")?.attr("value").orEmpty(),
                precipitation = mm,
                precipitationText = unit?.text()?.trim() ?: "0"
            )
        }.ifEmpty { null }
    }

    fun color(v: Int): Int = when {
        v <= -31 -> 0xFF0A1A66  // тёмно-синий
        v <= -21 -> 0xFF1A37C9  // синий
        v <= -11 -> 0xFF4F7DF9  // светло-синий
        v <= -1 -> 0xFF1FA8E0   // голубой
        v == 0 -> 0xFF2E9E44    // зелёный
        v <= 10 -> 0xFFEC5F99   // розовый
        v <= 20 -> 0xFFFF6257   // светло-красный
        v <= 30 -> 0xFFD32020   // красный
        else -> 0xFF8B0000      // тёмно-красный
    }.toInt()

    fun degrees(v: Int): String = when {
        v > 0 -> "+$v°"
        v < 0 -> "−${-v}°"
        else -> "0°"
    }
}
