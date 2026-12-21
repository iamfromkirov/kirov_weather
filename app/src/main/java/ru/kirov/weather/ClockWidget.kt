package ru.kirov.weather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.widget.RemoteViews

/** Виджет 4x1: слева часы, справа температура выбранного пункта */
class ClockWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
        UpdateWorker.schedule(context)
        UpdateWorker.once(context)
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val edit = Store.prefs(context).edit()
        ids.forEach { edit.remove("widget_$it") }
        edit.apply()
    }

    companion object {
        fun update(c: Context, manager: AppWidgetManager, id: Int) {
            val city = Store.prefs(c).getString("widget_$id", null) ?: return
            val w = Store.load(c, city)
            val views = RemoteViews(c.packageName, R.layout.widget_clock)
            views.setTextViewText(R.id.clock_city, city)
            views.setTextViewText(R.id.clock_temp, w?.let { Parser.degrees(it.temp) } ?: "—")

            val alarm = PendingIntent.getActivity(
                c, 1, Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val app = PendingIntent.getActivity(
                c, 0, Intent(c, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.clock_area, alarm)
            views.setOnClickPendingIntent(R.id.temp_area, app)
            manager.updateAppWidget(id, views)
        }

        fun updateAll(c: Context) {
            val manager = AppWidgetManager.getInstance(c)
            manager.getAppWidgetIds(ComponentName(c, ClockWidget::class.java))
                .forEach { update(c, manager, it) }
        }
    }
}
