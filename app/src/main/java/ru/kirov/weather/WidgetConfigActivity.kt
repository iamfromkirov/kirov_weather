package ru.kirov.weather

import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle

class WidgetConfigActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val id = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()

        AlertDialog.Builder(this)
            .setTitle("Населённый пункт")
            .setItems(CITIES.map { it.name }.toTypedArray()) { _, i ->
                Store.prefs(this).edit().putString("widget_$id", CITIES[i].name).apply()
                val manager = AppWidgetManager.getInstance(this)
                if (manager.getAppWidgetInfo(id)?.provider?.className == ClockWidget::class.java.name) {
                    ClockWidget.update(this, manager, id)
                } else {
                    WeatherWidget.update(this, manager, id)
                }
                UpdateWorker.schedule(this)
                UpdateWorker.once(this)
                setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                finish()
            }
            .setOnCancelListener { finish() }
            .show()
    }
}
