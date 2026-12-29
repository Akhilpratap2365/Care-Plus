package com.careplus.wellness.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.careplus.wellness.MainActivity
import com.careplus.wellness.data.AppPreferences
import com.careplus.wellness.data.CarePlusDatabase
import com.careplus.wellness.data.MedicineEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object AlarmScheduler {
    const val TYPE_MEDICINE = "MEDICINE"
    const val TYPE_WATER = "WATER"
    const val TYPE_YOGA = "YOGA"

    const val EXTRA_ALARM_TYPE = "extra_alarm_type"

    suspend fun rescheduleAll(context: Context) {
        val db = CarePlusDatabase.getInstance(context)
        val prefs = AppPreferences(context).getSnapshot()
        val medicines = db.dao().getAllMedicines()

        for (med in medicines) {
            if (med.isPaused || isCourseCompleted(med)) {
                cancelMedicineAlarms(context, med)
            } else {
                scheduleMedicineAlarms(context, med)
            }
        }

        if (prefs.waterRemindersEnabled) {
            scheduleNextWaterReminder(context, prefs.waterIntervalMinutes, prefs.sleepStartHour, prefs.sleepEndHour)
        } else {
            cancelWaterReminder(context)
        }

        if (prefs.yogaReminderEnabled) {
            scheduleYogaReminder(context, prefs.yogaReminderTime)
        } else {
            cancelYogaReminder(context)
        }
    }

    fun isCourseCompleted(med: MedicineEntity): Boolean {
        if (med.durationDays <= 0) return false
        val today = LocalDate.now().toEpochDay()
        return today >= (med.startDateEpochDay + med.durationDays)
    }

    fun isScheduledForDate(med: MedicineEntity, date: LocalDate): Boolean {
        if (med.isPaused) return false
        if (med.durationDays > 0) {
            val day = date.toEpochDay()
            if (day < med.startDateEpochDay || day >= med.startDateEpochDay + med.durationDays) {
                return false
            }
        }
        if (med.scheduleType == "WEEKLY") {
            val allowed = parseWeeklyDays(med.weeklyDaysCsv)
            return allowed.contains(date.dayOfWeek)
        }
        return true
    }

    fun parseWeeklyDays(csv: String): Set<DayOfWeek> {
        return csv.split(",").mapNotNull { token ->
            when (token.trim().uppercase()) {
                "MON" -> DayOfWeek.MONDAY
                "TUE" -> DayOfWeek.TUESDAY
                "WED" -> DayOfWeek.WEDNESDAY
                "THU" -> DayOfWeek.THURSDAY
                "FRI" -> DayOfWeek.FRIDAY
                "SAT" -> DayOfWeek.SATURDAY
                "SUN" -> DayOfWeek.SUNDAY
                else -> null
            }
        }.toSet().ifEmpty { setOf(DayOfWeek.SUNDAY) }
    }

    fun scheduleMedicineAlarms(context: Context, med: MedicineEntity) {
        if (med.isPaused || isCourseCompleted(med)) {
            cancelMedicineAlarms(context, med)
            return
        }
        val times = med.timesCsv.split(",").map { it.trim() }.filter { it.contains(":") }
        for (timeStr in times) {
            val triggerMillis = computeNextTriggerMillis(med, timeStr) ?: continue
            val reqCode = buildMedRequestCode(med.id, timeStr)
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                putExtra(EXTRA_ALARM_TYPE, TYPE_MEDICINE)
                putExtra(NotificationHelper.EXTRA_MED_ID, med.id)
                putExtra(NotificationHelper.EXTRA_SCHEDULED_TIME, timeStr)
            }
            scheduleExactClock(context, reqCode, triggerMillis, intent)
        }
    }

    fun scheduleSnooze(context: Context, medId: Long, scheduledTime: String, snoozeMinutes: Int) {
        val triggerMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
        val reqCode = buildMedRequestCode(medId, scheduledTime) + 50000
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_TYPE, TYPE_MEDICINE)
            putExtra(NotificationHelper.EXTRA_MED_ID, medId)
            putExtra(NotificationHelper.EXTRA_SCHEDULED_TIME, scheduledTime)
        }
        scheduleExactClock(context, reqCode, triggerMillis, intent)
    }

    fun cancelMedicineAlarms(context: Context, med: MedicineEntity) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val times = med.timesCsv.split(",").map { it.trim() }.filter { it.contains(":") }
        for (timeStr in times) {
            val reqCode = buildMedRequestCode(med.id, timeStr)
            val intent = Intent(context, AlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                am.cancel(pi)
                pi.cancel()
            }
            NotificationHelper.cancelNotification(context, NotificationHelper.buildNotificationId(med.id, timeStr))
        }
    }

    fun scheduleNextWaterReminder(context: Context, intervalMinutes: Int, sleepStartHour: Int, sleepEndHour: Int) {
        var next = LocalDateTime.now().plusMinutes(intervalMinutes.toLong())
        // Respect sleep quiet hours
        var safety = 0
        while (isInQuietHours(next.hour, sleepStartHour, sleepEndHour) && safety < 24) {
            next = next.plusHours(1).withMinute(0)
            safety++
        }
        val triggerMillis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_TYPE, TYPE_WATER)
        }
        scheduleInexactOrExact(context, 91001, triggerMillis, intent)
    }

    fun cancelWaterReminder(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, 91001, Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        pi?.let { am.cancel(it); it.cancel() }
    }

    fun scheduleYogaReminder(context: Context, timeStr: String) {
        val parts = timeStr.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 7
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
        var target = LocalDate.now().atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (!target.isAfter(LocalDateTime.now())) {
            target = target.plusDays(1)
        }
        val triggerMillis = target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(EXTRA_ALARM_TYPE, TYPE_YOGA)
        }
        scheduleInexactOrExact(context, 92001, triggerMillis, intent)
    }

    fun cancelYogaReminder(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, 92001, Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        pi?.let { am.cancel(it); it.cancel() }
    }

    private fun computeNextTriggerMillis(med: MedicineEntity, timeStr: String): Long? {
        val parts = timeStr.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val min = parts.getOrNull(1)?.toIntOrNull() ?: return null
        val localTime = LocalTime.of(hour.coerceIn(0, 23), min.coerceIn(0, 59))
        val now = LocalDateTime.now()
        var candidateDate = LocalDate.now()

        for (offset in 0..14) {
            val checkDate = candidateDate.plusDays(offset.toLong())
            if (!isScheduledForDate(med, checkDate)) continue
            val candidateDt = checkDate.atTime(localTime)
            if (candidateDt.isAfter(now.plusSeconds(5))) {
                return candidateDt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }
        return null
    }

    private fun isInQuietHours(hour: Int, start: Int, end: Int): Boolean {
        return if (start > end) {
            hour >= start || hour < end
        } else {
            hour in start until end
        }
    }

    private fun buildMedRequestCode(medId: Long, timeStr: String): Int {
        return ((medId * 97L) + timeStr.hashCode()).toInt().and(0x00FFFFFF)
    }

    private fun scheduleExactClock(context: Context, reqCode: Int, triggerMillis: Long, intent: Intent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val showPi = PendingIntent.getActivity(
            context, reqCode, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            } else {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMillis, showPi), pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        }
    }

    private fun scheduleInexactOrExact(context: Context, reqCode: Int, triggerMillis: Long, intent: Intent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
        }
    }
}
