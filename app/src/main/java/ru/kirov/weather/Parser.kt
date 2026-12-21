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
    val time: Long = 0L
)

/** Разбор блока «Сейчас» со страницы Gismeteo /now/ */
object Parser {
    fun parse(html: String, time: Long = 0L): Weather? {
        val now = Jsoup.parse(html).selectFirst("div.widget.now") ?: return null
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
            time = time
        )
    }

    fun degrees(v: Int): String = when {
        v > 0 -> "+$v°"
        v < 0 -> "−${-v}°"
        else -> "0°"
    }
}
