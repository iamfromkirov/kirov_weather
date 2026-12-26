package ru.kirov.weather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

/** Виджет 1x1: значок, температура, название пункта */
class WeatherWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { render(context, manager, it, wide = false) }
        UpdateWorker.schedule(context)
        UpdateWorker.once(context)
    }

    override fun onDeleted(context: Context, ids: IntArray) = forget(context, ids)

    companion object {
        /** Какой это виджет — по провайдеру, под которым он добавлен */
        private fun isWide(manager: AppWidgetManager, id: Int) =
            manager.getAppWidgetInfo(id)?.provider?.className == WeatherWidgetWide::class.java.name

        fun update(c: Context, manager: AppWidgetManager, id: Int) =
            render(c, manager, id, isWide(manager, id))

        fun updateAll(c: Context) {
            val manager = AppWidgetManager.getInstance(c)
            manager.getAppWidgetIds(ComponentName(c, WeatherWidget::class.java))
                .forEach { render(c, manager, it, wide = false) }
            manager.getAppWidgetIds(ComponentName(c, WeatherWidgetWide::class.java))
                .forEach { render(c, manager, it, wide = true) }
        }

        fun forget(c: Context, ids: IntArray) {
            val edit = Store.prefs(c).edit()
            ids.forEach { edit.remove("widget_$it") }
            edit.apply()
        }

        fun render(c: Context, manager: AppWidgetManager, id: Int, wide: Boolean) {
            val city = Store.prefs(c).getString("widget_$id", null) ?: return
            val w = Store.load(c, city)
            val views = RemoteViews(c.packageName, if (wide) R.layout.widget_wide else R.layout.widget)
            views.setTextViewText(R.id.widget_name, city)
            views.setTextViewText(R.id.widget_temp, w?.let { Parser.degrees(it.temp) } ?: "—")

            // Значок занимает не более половины виджета: 1x1 — половину высоты, 2x1 — половину ширины
            val icon = w?.let {
                if (wide) WeatherIcons.bitmap(c, it.icon, 230, 210)
                else WeatherIcons.bitmap(c, it.icon, 200, 130)
            }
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
    }
}

/** Виджет 2x1: значок слева, справа температура и название пункта */
class WeatherWidgetWide : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { WeatherWidget.render(context, manager, it, wide = true) }
        UpdateWorker.schedule(context)
        UpdateWorker.once(context)
    }

    override fun onDeleted(context: Context, ids: IntArray) = WeatherWidget.forget(context, ids)
}
