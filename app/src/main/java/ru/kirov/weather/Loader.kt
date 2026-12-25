package ru.kirov.weather

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL

private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
    "(KHTML, like Gecko) Chrome/131.0 Safari/537.36"

object Loader {
    private val lock = Mutex()
    private val webLimit = Semaphore(2)

    /** Обновляет все пункты; onCity вызывается по мере загрузки. Возвращает число успешных. */
    suspend fun refreshAll(c: Context, onCity: (City, Boolean) -> Unit = { _, _ -> }): Int =
        lock.withLock {
            val app = c.applicationContext
            val limit = Semaphore(3)
            coroutineScope {
                CITIES.map { city ->
                    async(Dispatchers.Main) {
                        limit.withPermit {
                            val w = fetch(app, city.url, "div.widget.now") {
                                Parser.parse(it, System.currentTimeMillis())
                            }
                            if (w != null) {
                                Store.save(app, city.name, w)
                                WeatherWidget.updateAll(app)
                            }
                            onCity(city, w != null)
                            w != null
                        }
                    }
                }.awaitAll().count { it }
            }
        }

    suspend fun forecast(c: Context, city: City, page: Int): List<Point>? =
        fetch(c.applicationContext, city.forecastUrl(page), "div.widget.widget-oneday") {
            Parser.parseForecast(it)
        }

    private suspend fun <T : Any> fetch(
        c: Context, url: String, selector: String, parse: (String) -> T?
    ): T? = try {
        val direct = withContext(Dispatchers.IO) { http(url) }
        direct?.let(parse)
            // Сайт не отдал данные обычному запросу — открываем в скрытом WebView
            ?: withContext(Dispatchers.Main) {
                webLimit.withPermit { web(c, url, selector) }
            }?.let(parse)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private fun http(url: String): String? = try {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = 15000
        con.readTimeout = 15000
        con.setRequestProperty("User-Agent", UA)
        con.setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9")
        try {
            if (con.responseCode == 200) con.inputStream.bufferedReader().use { it.readText() } else null
        } finally {
            con.disconnect()
        }
    } catch (e: Exception) {
        null
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun web(c: Context, url: String, selector: String): String? {
        val view = WebView(c)
        try {
            view.settings.javaScriptEnabled = true
            view.settings.domStorageEnabled = true
            view.settings.blockNetworkImage = true
            view.settings.userAgentString = UA
            view.webViewClient = WebViewClient()
            view.loadUrl(url)
            repeat(40) {
                delay(700)
                val result = CompletableDeferred<String?>()
                view.evaluateJavascript(
                    "(function(){var e=document.querySelector('$selector');if(!e)return null;" +
                        "var t=document.querySelector('.weathertab.is-active');return e.outerHTML+(t?t.outerHTML:'')})()"
                ) { result.complete(it) }
                val value = withTimeoutOrNull(2000) { result.await() }
                if (value != null && value != "null") return JSONTokener(value).nextValue() as? String
            }
            return null
        } finally {
            view.stopLoading()
            view.destroy()
        }
    }
}
