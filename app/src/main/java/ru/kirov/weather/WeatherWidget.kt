package ru.kirov.weather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

class WeatherWidget : AppWidgetProvider() {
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
            val views = RemoteViews(c.packageName, R.layout.widget)
            views.setTextViewText(R.id.widget_name, city)
            views.setTextViewText(R.id.widget_temp, w?.let { Parser.degrees(it.temp) } ?: "—")
            w?.let { views.setTextColor(R.id.widget_temp, Parser.color(it.temp)) }
            val icon = w?.let { WeatherIcons.bitmap(c, it.icon, 190, 150, 0xFF3A5578.toInt()) }
            if (icon != null) {
                views.setImageViewBitmap(R.id.widget_icon, icon)
                views.setViewVisibility(R.id.widget_icon, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_icon, View.INVISIBLE)
            }
            val open = PendingIntent.getActivity(
                c, 0, Intent(c, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            manager.updateAppWidget(id, views)
        }

        fun updateAll(c: Context) {
            val manager = AppWidgetManager.getInstance(c)
            manager.getAppWidgetIds(ComponentName(c, WeatherWidget::class.java))
                .forEach { update(c, manager, it) }
            ClockWidget.updateAll(c)
        }
    }
}
