package com.careplus.wellness.alarm

import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.careplus.wellness.R

class FullScreenAlarmActivity : ComponentActivity() {
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        )

        val medId = intent.getLongExtra(NotificationHelper.EXTRA_MED_ID, -1L)
        val medName = intent.getStringExtra(NotificationHelper.EXTRA_MED_NAME) ?: "Medicine Reminder"
        val scheduledTime = intent.getStringExtra(NotificationHelper.EXTRA_SCHEDULED_TIME) ?: ""
        val mealTiming = intent.getStringExtra(NotificationHelper.EXTRA_MEAL_TIMING) ?: ""
        val snoozeMin = intent.getIntExtra(NotificationHelper.EXTRA_SNOOZE_MIN, 10)
        val notifId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIF_ID, -1)

        startAlarmFeedback()

        setContent {
            BackHandler(enabled = true) { }
            FullScreenAlarmUI(
                medName = medName,
                subtitle = "$mealTiming • $scheduledTime",
                defaultSnooze = snoozeMin,
                onTaken = {
                    stopAlarmFeedback()
                    dispatchAction(NotificationHelper.ACTION_TAKEN, medId, medName, scheduledTime, snoozeMin, notifId)
                    finish()
                },
                onSnooze = { mins ->
                    stopAlarmFeedback()
                    dispatchAction(NotificationHelper.ACTION_SNOOZE, medId, medName, scheduledTime, mins, notifId)
                    finish()
                },
                onSkip = {
                    stopAlarmFeedback()
                    dispatchAction(NotificationHelper.ACTION_SKIP, medId, medName, scheduledTime, snoozeMin, notifId)
                    finish()
                }
            )
        }
    }

    private fun startAlarmFeedback() {
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
                play()
            }
        }
        runCatching {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 400, 600), 0))
        }
    }

    private fun stopAlarmFeedback() {
        runCatching { ringtone?.stop() }
        runCatching { vibrator?.cancel() }
    }

    private fun dispatchAction(
        action: String,
        medId: Long,
        medName: String,
        timeStr: String,
        snoozeMin: Int,
        notifId: Int
    ) {
        val intent = Intent(this, NotificationActionReceiver::class.java).apply {
            this.action = action
            putExtra(NotificationHelper.EXTRA_MED_ID, medId)
            putExtra(NotificationHelper.EXTRA_MED_NAME, medName)
            putExtra(NotificationHelper.EXTRA_SCHEDULED_TIME, timeStr)
            putExtra(NotificationHelper.EXTRA_SNOOZE_MIN, snoozeMin)
            putExtra(NotificationHelper.EXTRA_NOTIF_ID, notifId)
        }
        sendBroadcast(intent)
    }

    override fun onDestroy() {
        stopAlarmFeedback()
        super.onDestroy()
    }
}

@Composable
private fun FullScreenAlarmUI(
    medName: String,
    subtitle: String,
    defaultSnooze: Int,
    onTaken: () -> Unit,
    onSnooze: (Int) -> Unit,
    onSkip: () -> Unit
) {
    val pulse by rememberInfiniteTransition(label = "alarm_pulse").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF000000), Color(0xFF04221D), Color(0xFF000000))
                )
            )
            .padding(28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(36.dp))
                Text(
                    text = "CARE+ MEDICINE ALARM",
                    color = Color(0xFF34D399),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(32.dp))
                Box(
                    modifier = Modifier
                        .size(144.dp)
                        .scale(pulse)
                        .clip(CircleShape)
                        .background(Color(0x2210B981))
                        .border(2.dp, Color(0x8834D399), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.careplus_logo),
                        contentDescription = "Care+",
                        modifier = Modifier.size(92.dp)
                    )
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    text = medName,
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    color = Color(0xFFA7F3D0),
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Button(
                    onClick = onTaken,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp),
                    shape = RoundedCornerShape(31.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text(
                        text = "✓  I TOOK IT JUST NOW",
                        color = Color.Black,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(5, defaultSnooze, 15).distinct().forEach { mins ->
                        OutlinedButton(
                            onClick = { onSnooze(mins) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF99F6E4))
                        ) {
                            Text("Snooze ${mins}m", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                OutlinedButton(
                    onClick = onSkip,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(23.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5))
                ) {
                    Text("Skip This Dose", fontSize = 14.sp)
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
