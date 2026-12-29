package com.careplus.wellness.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.careplus.wellness.R
import com.careplus.wellness.data.AppPreferences
import com.careplus.wellness.data.CarePlusDatabase
import com.careplus.wellness.data.WaterLogEntity
import com.careplus.wellness.health.HealthConnectManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class WaterWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_ADD_WATER) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = CarePlusDatabase.getInstance(context)
                    db.dao().insertWaterLog(WaterLogEntity(dateStr = LocalDate.now().toString(), amountMl = 250))
                    HealthConnectManager(context).writeHydration(250)
                    updateAll(context)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_ADD_WATER = "com.careplus.wellness.ACTION_WIDGET_ADD_WATER"

        fun updateAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, WaterWidgetProvider::class.java))
                if (ids.isEmpty()) return@launch
                val total = CarePlusDatabase.getInstance(context).dao().getWaterTotalForDate(LocalDate.now().toString())
                val goal = AppPreferences(context).getSnapshot().waterGoalMl

                val addIntent = Intent(context, WaterWidgetProvider::class.java).apply { action = ACTION_ADD_WATER }
                val addPi = PendingIntent.getBroadcast(
                    context, 7701, addIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                for (id in ids) {
                    val views = RemoteViews(context.packageName, R.layout.widget_water).apply {
                        setTextViewText(R.id.widget_water_progress, "$total / $goal ml")
                        setOnClickPendingIntent(R.id.widget_water_add_btn, addPi)
                    }
                    manager.updateAppWidget(id, views)
                }
            }
        }
    }
}
