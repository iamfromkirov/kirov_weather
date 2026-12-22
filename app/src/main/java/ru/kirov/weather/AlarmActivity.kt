package ru.kirov.weather

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.AlarmClock
import android.widget.Toast

/** Промежуточный экран без интерфейса: открывает список будильников и сразу закрывается */
class AlarmActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!open(Intent(AlarmClock.ACTION_SHOW_ALARMS))) {
            // запасной вариант: приложение «Часы» производителя
            val packages = listOf(
                "com.android.deskclock", "com.google.android.deskclock",
                "com.sec.android.app.clockpackage", "com.huawei.deskclock"
            )
            val opened = packages.any { pkg ->
                packageManager.getLaunchIntentForPackage(pkg)?.let { open(it) } ?: false
            }
            if (!opened) Toast.makeText(this, "Не найдено приложение «Часы»", Toast.LENGTH_LONG).show()
        }
        finish()
    }

    private fun open(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }
}
