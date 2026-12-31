package com.careplus.wellness.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.careplus.wellness.data.UserSettings
import com.careplus.wellness.data.YogaSessionEntity
import com.careplus.wellness.ui.components.CareSprings
import com.careplus.wellness.ui.components.ShadowGlassCard
import com.careplus.wellness.ui.components.WobblyPillButton
import com.careplus.wellness.ui.components.formatTo12Hour
import com.careplus.wellness.ui.components.openNativeTimePicker
import com.careplus.wellness.ui.theme.CareCyan
import com.careplus.wellness.ui.theme.CareEmerald
import com.careplus.wellness.ui.theme.CareMint
import com.careplus.wellness.ui.theme.LocalCarePalette
import kotlinx.coroutines.delay
import java.util.Locale

data class YogaPractice(
    val id: String,
    val name: String,
    val subtitle: String,
    val defaultMinutes: Int,
    val inhaleSec: Int,
    val holdSec: Int,
    val exhaleSec: Int
)

val YOGA_LIBRARY = listOf(
    YogaPractice("anulom", "Anulom Vilom", "Alternate nostril pranayama for calm & lung capacity", 5, 4, 4, 4),
    YogaPractice("kapalbhati", "Kapalbhati", "Energizing abdominal exhalation pranayama", 5, 1, 0, 1),
    YogaPractice("bhramari", "Bhramari Pranayama", "Humming bee breath for instant stress & headache relief", 5, 4, 0, 6),
    YogaPractice("bhastrika", "Bhastrika", "Vitality bellows breath to boost oxygen & focus", 3, 2, 0, 2),
    YogaPractice("surya", "Surya Namaskar", "12-posture Sun Salutation full-body morning flow", 10, 5, 2, 5),
    YogaPractice("478", "4-7-8 Sleep Breathing", "Deep nervous system relaxation before bedtime", 4, 4, 7, 8),
    YogaPractice("box", "Box Breathing", "4-4-4-4 rhythmic breathing for clarity & composure", 4, 4, 4, 4),
    YogaPractice("tadasana", "Tadasana & Vrikshasana", "Mountain & Tree pose for posture and balance", 5, 4, 2, 4),
    YogaPractice("bhujangasana", "Bhujangasana", "Cobra stretch for spine mobility & back tension", 4, 4, 2, 4),
    YogaPractice("shavasana", "Shavasana", "Guided deep corpse-pose relaxation", 8, 5, 0, 6),
    YogaPractice("eye20", "20-20-20 Eye Break", "Look 20 ft away for 20s to relieve screen eye strain", 1, 4, 0, 4)
)

@Composable
fun YogaScreen(
    settings: UserSettings,
    recentSessions: List<YogaSessionEntity>,
    onCompleteSession: (String, Int) -> Unit,
    onUpdateYogaReminder: (Boolean, String) -> Unit
) {
    val palette = LocalCarePalette.current
    val context = LocalContext.current

    var selectedPractice by remember { mutableStateOf(YOGA_LIBRARY.first()) }
    var targetMinutes by remember { mutableIntStateOf(selectedPractice.defaultMinutes) }
    var customMinInput by remember { mutableStateOf(selectedPractice.defaultMinutes.toString()) }
    var remainingSeconds by remember { mutableIntStateOf(selectedPractice.defaultMinutes * 60) }
    var isRunning by remember { mutableStateOf(false) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var phaseText by remember { mutableStateOf("Ready") }
    var orbTargetScale by remember { mutableStateOf(0.84f) }

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.US
                tts = engine
            }
        }
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    val orbScale by animateFloatAsState(
        targetValue = orbTargetScale,
        animationSpec = CareSprings.WobblyFloat,
        label = "yoga_orb_wobble"
    )

    LaunchedEffect(isRunning, selectedPractice, targetMinutes) {
        if (!isRunning) {
            phaseText = "Ready"
            orbTargetScale = 0.84f
            return@LaunchedEffect
        }
        val cycleLen = (selectedPractice.inhaleSec + selectedPractice.holdSec + selectedPractice.exhaleSec).coerceAtLeast(2)
        var elapsed = 0
        var lastPhase = ""
        val tone = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 55) }.getOrNull()

        try {
            while (isRunning && remainingSeconds > 0) {
                val pos = elapsed % cycleLen
                val phase = when {
                    pos < selectedPractice.inhaleSec -> "Inhale"
                    pos < selectedPractice.inhaleSec + selectedPractice.holdSec -> "Hold"
                    else -> "Exhale"
                }
                if (phase != lastPhase) {
                    lastPhase = phase
                    phaseText = phase
                    orbTargetScale = when (phase) {
                        "Inhale" -> 1.18f
                        "Hold" -> 1.12f
                        else -> 0.74f
                    }
                    if (voiceEnabled && selectedPractice.inhaleSec >= 2) {
                        tts?.speak(phase, TextToSpeech.QUEUE_FLUSH, null, "phase_$elapsed")
                    } else if (voiceEnabled) {
                        tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 60)
                    }
                }
                delay(1000L)
                elapsed++
                remainingSeconds = (remainingSeconds - 1).coerceAtLeast(0)
            }
            if (remainingSeconds == 0 && isRunning) {
                isRunning = false
                phaseText = "Completed ✓"
                orbTargetScale = 1.0f
                tone?.startTone(ToneGenerator.TONE_PROP_ACK, 250)
                if (voiceEnabled) tts?.speak("Session complete. Well done!", TextToSpeech.QUEUE_FLUSH, null, "done")
                onCompleteSession(selectedPractice.name, targetMinutes * 60)
            }
        } finally {
            tone?.release()
        }
    }

    fun applyDuration(mins: Int) {
        val clamped = mins.coerceIn(1, 120)
        isRunning = false
        targetMinutes = clamped
        customMinInput = clamped.toString()
        remainingSeconds = clamped * 60
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Yoga & Pranayama", color = palette.primaryText, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                TextButton(onClick = { voiceEnabled = !voiceEnabled }) {
                    Text(if (voiceEnabled) "Voice: ON" else "Voice: OFF", color = CareMint, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Interactive Wobbly Breathing Timer Card with Custom User-Set Timer
        item {
            ShadowGlassCard(accentTint = CareEmerald) {
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(selectedPractice.name, color = palette.primaryText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(selectedPractice.subtitle, color = palette.secondaryText, fontSize = 12.5.sp)
                    Spacer(Modifier.height(18.dp))

                    Box(
                        modifier = Modifier
                            .size(164.dp)
                            .scale(orbScale)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(CareEmerald.copy(alpha = 0.45f), CareCyan.copy(alpha = 0.14f))))
                            .border(2.dp, CareMint.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60),
                                color = palette.primaryText,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(phaseText, color = CareMint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Custom Timer Duration Control (Any minutes from 1 to 120!)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WobblyPillButton(
                            text = "-1m",
                            containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                            contentColor = palette.primaryText,
                            onClick = { applyDuration(targetMinutes - 1) }
                        )
                        OutlinedTextField(
                            value = customMinInput,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(3)
                                customMinInput = digits
                                digits.toIntOrNull()?.let { if (it in 1..120) { isRunning = false; targetMinutes = it; remainingSeconds = it * 60 } }
                            },
                            label = { Text("Minutes") },
                            modifier = Modifier.width(104.dp),
                            singleLine = true
                        )
                        WobblyPillButton(
                            text = "+1m",
                            containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                            contentColor = palette.primaryText,
                            onClick = { applyDuration(targetMinutes + 1) }
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        WobblyPillButton(
                            text = if (isRunning) "Pause" else "Start Timer",
                            icon = Icons.Rounded.PlayArrow,
                            onClick = {
                                if (remainingSeconds == 0) remainingSeconds = targetMinutes * 60
                                isRunning = !isRunning
                            }
                        )
                        WobblyPillButton(
                            text = "Reset",
                            icon = Icons.Rounded.Refresh,
                            containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                            contentColor = palette.primaryText,
                            onClick = {
                                isRunning = false
                                remainingSeconds = targetMinutes * 60
                            }
                        )
                    }
                }
            }
        }

        // Custom Daily Yoga Notification Time (Native Clock Picker!)
        item {
            ShadowGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Notifications, null, tint = CareMint)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Daily Yoga Reminder", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                            Text("Every day at ${formatTo12Hour(settings.yogaReminderTime)}", color = CareMint, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Switch(
                        checked = settings.yogaReminderEnabled,
                        onCheckedChange = { onUpdateYogaReminder(it, settings.yogaReminderTime) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CareEmerald)
                    )
                }
                Spacer(Modifier.height(10.dp))
                WobblyPillButton(
                    text = "Pick Custom Yoga Time (${formatTo12Hour(settings.yogaReminderTime)})",
                    icon = Icons.Rounded.DateRange,
                    containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                    contentColor = palette.primaryText,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        openNativeTimePicker(context, settings.yogaReminderTime) { picked ->
                            onUpdateYogaReminder(true, picked)
                        }
                    }
                )
            }
        }

        item {
            Text("Choose Practice (${YOGA_LIBRARY.size})", color = palette.primaryText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }

        items(YOGA_LIBRARY, key = { it.id }) { practice ->
            val isSelected = practice.id == selectedPractice.id
            ShadowGlassCard(
                accentTint = if (isSelected) CareEmerald else null,
                onClick = {
                    selectedPractice = practice
                    applyDuration(practice.defaultMinutes)
                }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Star, null, tint = CareMint, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(practice.name, color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                            Text(practice.subtitle, color = palette.secondaryText, fontSize = 12.sp)
                        }
                    }
                    Text("${practice.defaultMinutes}m", color = CareMint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        if (recentSessions.isNotEmpty()) {
            item {
                ShadowGlassCard {
                    Text("Recent Sessions", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(Modifier.height(6.dp))
                    recentSessions.take(5).forEach { s ->
                        Text("• ${s.dateStr} — ${s.yogaName} (${(s.durationSeconds / 60).coerceAtLeast(1)} min)", color = palette.secondaryText, fontSize = 12.5.sp)
                    }
                }
            }
        }
    }
}
