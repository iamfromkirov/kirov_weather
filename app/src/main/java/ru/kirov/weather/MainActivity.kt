package ru.kirov.weather

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val scope = MainScope()
    private val cards = mutableMapOf<String, View>()
    private var job: Job? = null
    private var lastRefresh = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val list = findViewById<LinearLayout>(R.id.list)
        CITIES.forEach { city ->
            val card = layoutInflater.inflate(R.layout.card, list, false)
            card.findViewById<TextView>(R.id.name).apply {
                text = city.name
                setTypeface(typeface, Typeface.BOLD)
            }
            card.setOnClickListener { ForecastActivity.open(this, city) }
            list.addView(card)
            cards[city.name] = card
        }
        findViewById<View>(R.id.refresh).setOnClickListener { refresh() }
        UpdateWorker.schedule(this)
    }

    override fun onStart() {
        super.onStart()
        // При возврате из прогноза не перезагружаем всё заново
        if (System.currentTimeMillis() - lastRefresh > 10 * 60_000) refresh()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun refresh() {
        if (job?.isActive == true) return
        lastRefresh = System.currentTimeMillis()
        CITIES.forEach { show(it, "обновляется…") }
        job = scope.launch {
            Loader.refreshAll(this@MainActivity) { city, ok ->
                show(city, if (ok) null else "не удалось обновить")
            }
        }
    }

    /** «−20° (По ощущениям −27°)» */
    private fun temperature(w: Weather): CharSequence {
        val text = SpannableStringBuilder()
        fun add(part: String, vararg spans: Any) {
            val start = text.length
            text.append(part)
            spans.forEach { text.setSpan(it, start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        }
        add(Parser.degrees(w.temp), StyleSpan(Typeface.BOLD), ForegroundColorSpan(Parser.color(w.temp)))
        w.feels?.let {
            add(" (")
            add("По ощущениям ", RelativeSizeSpan(0.65f))
            add(Parser.degrees(it), ForegroundColorSpan(Color.BLACK))
            add(")")
        }
        return text
    }

    private fun show(city: City, status: String?) {
        val card = cards[city.name] ?: return
        val w = Store.load(this, city.name)
        fun set(id: Int, value: CharSequence) { card.findViewById<TextView>(id).text = value }

        if (w == null) {
            set(R.id.temp, "—")
            set(R.id.details, "")
            set(R.id.status, status ?: "нет данных")
            return
        }
        set(R.id.temp, temperature(w))
        set(
            R.id.details,
            "${w.condition}\n" +
                "Ветер: ${w.windSpeed} м/с, ${w.windDir}\n" +
                "Влажность: ${w.humidity}%\n" +
                "Геомагнитная активность: ${w.geomagnetic.ifEmpty { "—" }} из 9"
        )
        val time = SimpleDateFormat("dd.MM HH:mm", Locale("ru")).format(Date(w.time))
        set(R.id.status, "данные от $time" + status?.let { " · $it" }.orEmpty())
    }
}
