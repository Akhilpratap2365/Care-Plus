package com.careplus.wellness.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.careplus.wellness.data.CarePlusDatabase
import com.careplus.wellness.data.DoseLogEntity
import com.careplus.wellness.data.WaterLogEntity
import com.careplus.wellness.health.HealthConnectManager
import com.careplus.wellness.widget.UpNextWidgetProvider
import com.careplus.wellness.widget.WaterWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val action = intent.action ?: return

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = CarePlusDatabase.getInstance(context)
                val todayStr = LocalDate.now().toString()
                val medId = intent.getLongExtra(NotificationHelper.EXTRA_MED_ID, -1L)
                val medName = intent.getStringExtra(NotificationHelper.EXTRA_MED_NAME) ?: "Medicine"
                val timeStr = intent.getStringExtra(NotificationHelper.EXTRA_SCHEDULED_TIME) ?: "08:00"
                val snoozeMin = intent.getIntExtra(NotificationHelper.EXTRA_SNOOZE_MIN, 10)
                val notifId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIF_ID, -1)

                when (action) {
                    NotificationHelper.ACTION_TAKEN -> {
                        if (medId > 0) {
                            val med = db.dao().getMedicineById(medId)
                            val existing = db.dao().findDoseLog(medId, todayStr, timeStr)
                            if (existing == null) {
                                db.dao().insertDoseLog(
                                    DoseLogEntity(
                                        medicineId = medId,
                                        medicineName = med?.name ?: medName,
                                        scheduledDate = todayStr,
                                        scheduledTime = timeStr,
                                        status = "TAKEN"
                                    )
                                )
                                if (med != null && med.trackStock) {
                                    db.dao().decrementStock(med.id, med.dosePerIntake)
                                }
                            }
                            if (notifId > 0) NotificationHelper.cancelNotification(context, notifId)
                            UpNextWidgetProvider.updateAll(context)
                        }
                    }
                    NotificationHelper.ACTION_SNOOZE -> {
                        if (medId > 0) {
                            AlarmScheduler.scheduleSnooze(context, medId, timeStr, snoozeMin)
                            if (notifId > 0) NotificationHelper.cancelNotification(context, notifId)
                        }
                    }
                    NotificationHelper.ACTION_SKIP -> {
                        if (medId > 0) {
                            val med = db.dao().getMedicineById(medId)
                            db.dao().insertDoseLog(
                                DoseLogEntity(
                                    medicineId = medId,
                                    medicineName = med?.name ?: medName,
                                    scheduledDate = todayStr,
                                    scheduledTime = timeStr,
                                    status = "SKIPPED"
                                )
                            )
                            if (notifId > 0) NotificationHelper.cancelNotification(context, notifId)
                            UpNextWidgetProvider.updateAll(context)
                        }
                    }
                    NotificationHelper.ACTION_REPOST_STICKY -> {
                        // Safeguard for Android 14+: if user swipes sticky medicine notification without acting, re-post it
                        if (medId > 0) {
                            val med = db.dao().getMedicineById(medId)
                            val existing = db.dao().findDoseLog(medId, todayStr, timeStr)
                            if (med != null && !med.isPaused && existing == null) {
                                NotificationHelper.showMedicineNotification(context, med, timeStr)
                            }
                        }
                    }
                    NotificationHelper.ACTION_WATER_DRINK -> {
                        db.dao().insertWaterLog(WaterLogEntity(dateStr = todayStr, amountMl = 250))
                        HealthConnectManager(context).writeHydration(250)
                        NotificationHelper.cancelNotification(context, 8800)
                        WaterWidgetProvider.updateAll(context)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
