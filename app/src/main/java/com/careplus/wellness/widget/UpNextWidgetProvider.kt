package com.careplus.wellness.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.careplus.wellness.MainActivity
import com.careplus.wellness.R
import com.careplus.wellness.alarm.AlarmScheduler
import com.careplus.wellness.data.CarePlusDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class UpNextWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context)
    }

    companion object {
        fun updateAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, UpNextWidgetProvider::class.java))
                if (ids.isEmpty()) return@launch

                val db = CarePlusDatabase.getInstance(context)
                val today = LocalDate.now()
                val todayStr = today.toString()
                val activeMeds = db.dao().getAllMedicines().filter { AlarmScheduler.isScheduledForDate(it, today) }

                var nextTitle = "All doses on track ✓"
                var nextSub = "Tap to open Care+"
                for (med in activeMeds) {
                    val times = med.timesCsv.split(",").map { it.trim() }.filter { it.contains(":") }.sorted()
                    for (t in times) {
                        val logged = db.dao().findDoseLog(med.id, todayStr, t)
                        if (logged == null) {
                            nextTitle = med.name
                            nextSub = "${med.mealTiming} • $t"
                            break
                        }
                    }
                    if (nextTitle != "All doses on track ✓") break
                }

                val openPi = PendingIntent.getActivity(
                    context, 7801, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                for (id in ids) {
                    val views = RemoteViews(context.packageName, R.layout.widget_up_next).apply {
                        setTextViewText(R.id.widget_next_med, nextTitle)
                        setTextViewText(R.id.widget_next_time, nextSub)
                        setOnClickPendingIntent(R.id.widget_up_next_root, openPi)
                    }
                    manager.updateAppWidget(id, views)
                }
            }
        }
    }
}
