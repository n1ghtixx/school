package dev.n1ghtixx.schedule

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateSingleWidget(context, appWidgetManager, id)
    }

    companion object {
        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            for (id in ids) updateSingleWidget(context, manager, id)
        }

        private fun updateSingleWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val state = AppRepository.load(context)
            val s = state.settings
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)

            val bgRes = when (s.widgetBgStyle) {
                1 -> R.drawable.widget_bg_amoled
                2 -> R.drawable.widget_bg_indigo
                else -> R.drawable.widget_bg_dark
            }
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

            val padPx = (s.widgetPaddingDp * context.resources.displayMetrics.density).toInt()
            views.setViewPadding(R.id.widget_root, padPx, padPx, padPx, padPx)

            val slotIds = listOf(R.id.tv_slot_1, R.id.tv_slot_2, R.id.tv_slot_3, R.id.tv_slot_4, R.id.tv_slot_5)
            val baseSizes = listOf(11f, 18f, 12f, 12f, 11f)

            for (i in slotIds.indices) {
                val viewId = slotIds[i]
                if (i < s.widgetBlocks.size) {
                    val (text, colorHex) = AppRepository.resolveBlockText(context, state, s.widgetBlocks[i])
                    views.setViewVisibility(viewId, View.VISIBLE)
                    views.setTextViewText(viewId, text)
                    views.setTextColor(viewId, Color.parseColor(colorHex))
                    views.setTextViewTextSize(viewId, TypedValue.COMPLEX_UNIT_SP, baseSizes[i] * s.widgetFontScale)
                } else {
                    views.setViewVisibility(viewId, View.GONE)
                }
            }

            val intent = Intent(context, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
