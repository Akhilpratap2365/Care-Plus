package com.careplus.wellness.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.careplus.wellness.MainActivity
import com.careplus.wellness.R
import com.careplus.wellness.data.MedicineEntity

object NotificationHelper {
    const val CHANNEL_MED_FULLSCREEN = "careplus_med_fullscreen"
    const val CHANNEL_MED_MINIMAL = "careplus_med_minimal"
    const val CHANNEL_WATER = "careplus_water_msg"
    const val CHANNEL_YOGA = "careplus_yoga_msg"

    const val ACTION_TAKEN = "com.careplus.wellness.ACTION_DOSE_TAKEN"
    const val ACTION_SNOOZE = "com.careplus.wellness.ACTION_DOSE_SNOOZE"
    const val ACTION_SKIP = "com.careplus.wellness.ACTION_DOSE_SKIP"
    const val ACTION_REPOST_STICKY = "com.careplus.wellness.ACTION_REPOST_STICKY"
    const val ACTION_WATER_DRINK = "com.careplus.wellness.ACTION_WATER_DRINK"

    const val EXTRA_MED_ID = "extra_med_id"
    const val EXTRA_MED_NAME = "extra_med_name"
    const val EXTRA_SCHEDULED_TIME = "extra_scheduled_time"
    const val EXTRA_MEAL_TIMING = "extra_meal_timing"
    const val EXTRA_ALERT_MODE = "extra_alert_mode"
    const val EXTRA_SNOOZE_MIN = "extra_snooze_min"
    const val EXTRA_NOTIF_ID = "extra_notif_id"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val fullScreenChannel = NotificationChannel(
            CHANNEL_MED_FULLSCREEN,
            "Medicine Call-Like Alarms",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full-screen medication alarm notifications with snooze"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 250, 500, 250, 600)
            setSound(alarmSound, alarmAttrs)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        }

        val minimalChannel = NotificationChannel(
            CHANNEL_MED_MINIMAL,
            "Medicine Sticky Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Persistent non-swipeable medicine reminder notifications"
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val waterChannel = NotificationChannel(
            CHANNEL_WATER,
            "Water Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Lightweight message-style hydration reminders"
        }

        val yogaChannel = NotificationChannel(
            CHANNEL_YOGA,
            "Yoga & Pranayama Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Daily yoga and breathing practice reminders"
        }

        nm.createNotificationChannels(listOf(fullScreenChannel, minimalChannel, waterChannel, yogaChannel))
    }

    fun buildNotificationId(medId: Long, timeStr: String): Int {
        return ((medId * 31L) + timeStr.hashCode()).toInt().and(0x7FFFFFFF).coerceAtLeast(1000)
    }

    fun showMedicineNotification(
        context: Context,
        med: MedicineEntity,
        scheduledTime: String
    ) {
        createChannels(context)
        val notifId = buildNotificationId(med.id, scheduledTime)
        val isFullScreen = med.alertMode == "FULL_SCREEN"
        val channelId = if (isFullScreen) CHANNEL_MED_FULLSCREEN else CHANNEL_MED_MINIMAL

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context, notifId, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionIntent(action: String, reqOffset: Int): PendingIntent {
            val intent = Intent(context, NotificationActionReceiver::class.java).apply {
                this.action = action
                putExtra(EXTRA_MED_ID, med.id)
                putExtra(EXTRA_MED_NAME, med.name)
                putExtra(EXTRA_SCHEDULED_TIME, scheduledTime)
                putExtra(EXTRA_MEAL_TIMING, med.mealTiming)
                putExtra(EXTRA_ALERT_MODE, med.alertMode)
                putExtra(EXTRA_SNOOZE_MIN, med.snoozeMinutes)
                putExtra(EXTRA_NOTIF_ID, notifId)
            }
            return PendingIntent.getBroadcast(
                context,
                notifId + reqOffset,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val stockNote = if (med.trackStock) " • ${med.tabletsRemaining} left" else ""
        val subtitle = "${med.mealTiming} • $scheduledTime$stockNote"

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_careplus)
            .setContentTitle("Time for ${med.name}")
            .setContentText(subtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$subtitle\nTap Taken once you take your dose."))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(if (isFullScreen) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true) // Non-swipeable persistent notification
            .setAutoCancel(false)
            .setContentIntent(openPending)
            .setDeleteIntent(actionIntent(ACTION_REPOST_STICKY, 4000)) // Auto-repost if swiped on Android 14+
            .addAction(0, "✓ Taken", actionIntent(ACTION_TAKEN, 1000))
            .addAction(0, "Snooze ${med.snoozeMinutes}m", actionIntent(ACTION_SNOOZE, 2000))
            .addAction(0, "Skip", actionIntent(ACTION_SKIP, 3000))

        if (isFullScreen) {
            val fullIntent = Intent(context, FullScreenAlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
                putExtra(EXTRA_MED_ID, med.id)
                putExtra(EXTRA_MED_NAME, med.name)
                putExtra(EXTRA_SCHEDULED_TIME, scheduledTime)
                putExtra(EXTRA_MEAL_TIMING, med.mealTiming)
                putExtra(EXTRA_SNOOZE_MIN, med.snoozeMinutes)
                putExtra(EXTRA_NOTIF_ID, notifId)
            }
            val fullPending = PendingIntent.getActivity(
                context, notifId + 5000, fullIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setFullScreenIntent(fullPending, true)
        }

        val notification = builder.build().apply {
            flags = flags or Notification.FLAG_NO_CLEAR or Notification.FLAG_ONGOING_EVENT
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, notification)
    }

    fun showWaterNotification(context: Context, currentMl: Int, goalMl: Int) {
        createChannels(context)
        val drinkIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_WATER_DRINK
        }
        val drinkPending = PendingIntent.getBroadcast(
            context, 8801, drinkIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openIntent = Intent(context, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            context, 8802, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_WATER)
            .setSmallIcon(R.drawable.ic_notification_careplus)
            .setContentTitle("Stay Hydrated • Care+")
            .setContentText("Today: $currentMl / $goalMl ml. Take a glass of water!")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "+250 ml Drank", drinkPending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(8800, notif)
    }

    fun showYogaNotification(context: Context) {
        createChannels(context)
        val openIntent = Intent(context, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            context, 8901, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_YOGA)
            .setSmallIcon(R.drawable.ic_notification_careplus)
            .setContentTitle("Time for Yoga & Pranayama")
            .setContentText("Start your Anulom Vilom or daily yoga timer in Care+.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(8900, notif)
    }

    fun cancelNotification(context: Context, notifId: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(notifId)
    }
}
