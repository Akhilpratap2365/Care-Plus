package com.careplus.wellness.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.careplus.wellness.data.AppPreferences
import com.careplus.wellness.data.CarePlusDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val type = intent.getStringExtra(AlarmScheduler.EXTRA_ALARM_TYPE) ?: AlarmScheduler.TYPE_MEDICINE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = CarePlusDatabase.getInstance(context)
                val prefs = AppPreferences(context).getSnapshot()
                val todayStr = LocalDate.now().toString()

                when (type) {
                    AlarmScheduler.TYPE_MEDICINE -> {
                        val medId = intent.getLongExtra(NotificationHelper.EXTRA_MED_ID, -1L)
                        val timeStr = intent.getStringExtra(NotificationHelper.EXTRA_SCHEDULED_TIME) ?: "08:00"
                        val med = db.dao().getMedicineById(medId)
                        if (med != null && !med.isPaused && !AlarmScheduler.isCourseCompleted(med)) {
                            val existing = db.dao().findDoseLog(med.id, todayStr, timeStr)
                            if (existing == null) {
                                NotificationHelper.showMedicineNotification(context, med, timeStr)
                            }
                            // Immediately queue next occurrence so it never misses even if app stays closed
                            AlarmScheduler.scheduleMedicineAlarms(context, med)
                        }
                    }
                    AlarmScheduler.TYPE_WATER -> {
                        if (prefs.waterRemindersEnabled) {
                            val total = db.dao().getWaterTotalForDate(todayStr)
                            if (total < prefs.waterGoalMl) {
                                NotificationHelper.showWaterNotification(context, total, prefs.waterGoalMl)
                            }
                            AlarmScheduler.scheduleNextWaterReminder(
                                context, prefs.waterIntervalMinutes, prefs.sleepStartHour, prefs.sleepEndHour
                            )
                        }
                    }
                    AlarmScheduler.TYPE_YOGA -> {
                        if (prefs.yogaReminderEnabled) {
                            NotificationHelper.showYogaNotification(context)
                            AlarmScheduler.scheduleYogaReminder(context, prefs.yogaReminderTime)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
