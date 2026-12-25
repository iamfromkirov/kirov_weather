package ru.kirov.weather

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/** Виджет 4x1: слева часы (семисегментные цифры), справа температура выбранного пункта */
class ClockWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                updateAll(context)
                schedule(context)
            }
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
        schedule(context)
        UpdateWorker.schedule(context)
        UpdateWorker.once(context)
    }

    override fun onEnabled(context: Context) = schedule(context)

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(tickIntent(context))
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val edit = Store.prefs(context).edit()
        ids.forEach { edit.remove("widget_$it") }
        edit.apply()
    }

    companion object {
        private const val ACTION_TICK = "ru.kirov.weather.CLOCK_TICK"
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        private fun tickIntent(c: Context) = PendingIntent.getBroadcast(
            c, 2, Intent(c, ClockWidget::class.java).setAction(ACTION_TICK), FLAGS
        )

        /** Следующее обновление — на границе минуты, чтобы часы шли точно */
        fun schedule(c: Context) {
            val manager = AppWidgetManager.getInstance(c)
            if (manager.getAppWidgetIds(ComponentName(c, ClockWidget::class.java)).isEmpty()) return
            val am = c.getSystemService(AlarmManager::class.java)
            val next = (System.currentTimeMillis() / 60_000 + 1) * 60_000
            val pi = tickIntent(c)
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC, next, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC, next, pi)
            }
        }

        fun update(c: Context, manager: AppWidgetManager, id: Int) {
            val city = Store.prefs(c).getString("widget_$id", null) ?: return
            val w = Store.load(c, city)
            val views = RemoteViews(c.packageName, R.layout.widget_clock)
            views.setImageViewBitmap(R.id.clock_image, clockBitmap(c))
            views.setTextViewText(R.id.clock_city, city)
            val icon = w?.let { WeatherIcons.bitmap(c, it.icon, 150, 110) }
            if (icon != null) {
                views.setImageViewBitmap(R.id.clock_icon, icon)
                views.setViewVisibility(R.id.clock_icon, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.clock_icon, View.GONE)
            }
            views.setTextViewText(R.id.clock_temp, w?.let { Parser.degrees(it.temp) } ?: "—")

            val alarm = PendingIntent.getActivity(
                c, 1, Intent(c, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS
            )
            val app = PendingIntent.getActivity(
                c, 0, Intent(c, MainActivity::class.java), FLAGS
            )
            views.setOnClickPendingIntent(R.id.clock_area, alarm)
            views.setOnClickPendingIntent(R.id.clock_image, alarm)
            views.setOnClickPendingIntent(R.id.temp_area, app)
            manager.updateAppWidget(id, views)
        }

        fun updateAll(c: Context) {
            val manager = AppWidgetManager.getInstance(c)
            manager.getAppWidgetIds(ComponentName(c, ClockWidget::class.java))
                .forEach { update(c, manager, it) }
        }

        /** Время цифрами DSEG7, нарисованное в картинку: шрифт в RemoteViews не поддерживается */
        private fun clockBitmap(c: Context): Bitmap {
            val w = 520
            val h = 130
            val text = SimpleDateFormat("HH:mm", Locale.US).format(Date())
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = c.resources.getFont(R.font.dseg7_bold)
                textSize = 100f
                color = 0xFF2EE6F2.toInt()
            }
            val r = Rect()
            paint.getTextBounds(text, 0, text.length, r)
            paint.textSize *= min((w - 40f) / r.width(), (h - 30f) / r.height())
            paint.getTextBounds(text, 0, text.length, r)

            val x = w / 2f - (r.left + r.right) / 2f
            val y = h / 2f - (r.top + r.bottom) / 2f

            // мягкое свечение под цифрами
            val glow = Paint(paint).apply {
                color = 0xB02EE6F2.toInt()
                maskFilter = BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawText(text, x, y, glow)
            canvas.drawText(text, x, y, paint)
            return bitmap
        }
    }
}
