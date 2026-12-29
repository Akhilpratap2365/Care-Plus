package com.careplus.wellness.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.careplus.wellness.data.UserSettings
import com.careplus.wellness.data.VitalLogEntity
import com.careplus.wellness.health.DoctorPdfExporter
import com.careplus.wellness.health.HealthConnectSummary
import com.careplus.wellness.ui.components.ShadowGlassCard
import com.careplus.wellness.ui.components.WobblyPillButton
import com.careplus.wellness.ui.theme.CareCoral
import com.careplus.wellness.ui.theme.CareCyan
import com.careplus.wellness.ui.theme.CareEmerald
import com.careplus.wellness.ui.theme.CareMint
import com.careplus.wellness.ui.theme.LocalCarePalette
import kotlinx.coroutines.launch

@Composable
fun WellnessScreen(
    settings: UserSettings,
    todayWaterMl: Int,
    todaySteps: Int,
    hcSummary: HealthConnectSummary,
    vitals: List<VitalLogEntity>,
    onAddWater: (Int) -> Unit,
    onUpdateWaterSettings: (Int, Int, Boolean) -> Unit,
    onUpdateSleepHours: (Int, Int) -> Unit,
    onAddVital: (String, Double, Double?, String, String) -> Unit
) {
    val palette = LocalCarePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedVitalType by remember { mutableStateOf("BP") }
    var primaryInput by remember { mutableStateOf("") }
    var secondaryInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    val waterProgress = (todayWaterMl.toFloat() / settings.waterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Water, Vitals & Reports",
                    color = palette.primaryText,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Water Tracker (Message-like reminders only + Daily Limit)
        item {
            ShadowGlassCard(accentTint = CareCyan) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WaterDrop, null, tint = CareCyan)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Water Tracker", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("Message reminders only • Pauses during sleep", color = palette.secondaryText, fontSize = 11.5.sp)
                        }
                    }
                    Switch(
                        checked = settings.waterRemindersEnabled,
                        onCheckedChange = { onUpdateWaterSettings(settings.waterGoalMl, settings.waterIntervalMinutes, it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CareCyan)
                    )
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "$todayWaterMl / ${settings.waterGoalMl} ml",
                    color = palette.primaryText,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { waterProgress },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                    color = CareCyan,
                    trackColor = CareCyan.copy(alpha = 0.2f)
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(150, 250, 500).forEach { ml ->
                        WobblyPillButton(
                            text = "+$ml ml",
                            containerColor = CareCyan,
                            contentColor = Color.Black,
                            modifier = Modifier.weight(1f),
                            onClick = { onAddWater(ml) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Daily Water Limit", color = palette.secondaryText, fontSize = 12.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(2000, 2500, 3000, 3500).forEach { goal ->
                        FilterChip(
                            selected = settings.waterGoalMl == goal,
                            onClick = { onUpdateWaterSettings(goal, settings.waterIntervalMinutes, settings.waterRemindersEnabled) },
                            label = { Text("${goal / 1000.0}L") }
                        )
                    }
                }
            }
        }

        // Sleep Quiet Hours & Hardware Steps + Health Connect Snapshot
        item {
            ShadowGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.DirectionsWalk, null, tint = CareMint)
                    Spacer(Modifier.width(8.dp))
                    Text("Steps & Sleep Routine", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Spacer(Modifier.height(8.dp))
                val mergedSteps = maxOf(todaySteps.toLong(), hcSummary.todaySteps)
                Text("Today's Steps: $mergedSteps / ${settings.stepGoal}", color = CareMint, fontWeight = FontWeight.Bold)
                if (hcSummary.lastSleepMinutes > 0) {
                    val h = hcSummary.lastSleepMinutes / 60
                    val m = hcSummary.lastSleepMinutes % 60
                    Text("Health Connect Sleep: ${h}h ${m}m", color = palette.secondaryText, fontSize = 13.sp)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Bedtime, null, tint = CareCyan)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Quiet Hours: ${settings.sleepStartHour}:00 – ${settings.sleepEndHour}:00",
                        color = palette.secondaryText,
                        fontSize = 13.sp
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf((22 to 7) to "10 PM–7 AM", (23 to 7) to "11 PM–7 AM", (22 to 6) to "10 PM–6 AM").forEach { (pair, label) ->
                        FilterChip(
                            selected = settings.sleepStartHour == pair.first && settings.sleepEndHour == pair.second,
                            onClick = { onUpdateSleepHours(pair.first, pair.second) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // Vitals Log + Compose Canvas Trend Graph
        item {
            ShadowGlassCard {
                Text("Vitals Log & Trends", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("BP" to "BP", "SUGAR" to "Sugar", "WEIGHT" to "Weight", "SPO2" to "SpO2").forEach { (k, label) ->
                        FilterChip(
                            selected = selectedVitalType == k,
                            onClick = {
                                selectedVitalType = k
                                primaryInput = ""
                                secondaryInput = ""
                            },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = primaryInput,
                        onValueChange = { primaryInput = it },
                        label = {
                            Text(
                                when (selectedVitalType) {
                                    "BP" -> "Systolic (120)"
                                    "SUGAR" -> "mg/dL (98)"
                                    "WEIGHT" -> "kg (68.5)"
                                    else -> "SpO2 % (98)"
                                }
                            )
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    if (selectedVitalType == "BP") {
                        OutlinedTextField(
                            value = secondaryInput,
                            onValueChange = { secondaryInput = it },
                            label = { Text("Diastolic (80)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text("Optional Note (e.g., Fasting / Evening)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                WobblyPillButton(
                    text = "Log $selectedVitalType Reading",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val p = primaryInput.toDoubleOrNull()
                        if (p == null) {
                            Toast.makeText(context, "Enter a valid numeric reading", Toast.LENGTH_SHORT).show()
                            return@WobblyPillButton
                        }
                        val s = if (selectedVitalType == "BP") secondaryInput.toDoubleOrNull() else null
                        val unit = when (selectedVitalType) {
                            "BP" -> "mmHg"
                            "SUGAR" -> "mg/dL"
                            "WEIGHT" -> "kg"
                            else -> "%"
                        }
                        onAddVital(selectedVitalType, p, s, unit, noteInput.trim())
                        primaryInput = ""
                        secondaryInput = ""
                        noteInput = ""
                        Toast.makeText(context, "Vital logged & synced!", Toast.LENGTH_SHORT).show()
                    }
                )

                val typedVitals = vitals.filter { it.type == selectedVitalType }.take(10).reversed()
                if (typedVitals.size >= 2) {
                    Spacer(Modifier.height(14.dp))
                    Text("Recent $selectedVitalType Trend", color = palette.secondaryText, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp)
                    ) {
                        val values = typedVitals.map { it.primaryValue.toFloat() }
                        val minV = (values.minOrNull() ?: 0f) - 2f
                        val maxV = (values.maxOrNull() ?: 1f) + 2f
                        val range = (maxV - minV).coerceAtLeast(1f)
                        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

                        val path = Path()
                        values.forEachIndexed { i, v ->
                            val x = i * stepX
                            val y = size.height - ((v - minV) / range) * size.height
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            drawCircle(color = CareMint, radius = 5f, center = Offset(x, y))
                        }
                        drawPath(path = path, color = CareEmerald, style = Stroke(width = 4f, cap = StrokeCap.Round))
                    }
                }

                if (typedVitals.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    typedVitals.reversed().take(4).forEach { v ->
                        val str = if (v.secondaryValue != null) "${v.primaryValue.toInt()}/${v.secondaryValue.toInt()} ${v.unit}" else "${v.primaryValue} ${v.unit}"
                        Text("• ${v.dateStr}: $str ${v.note}", color = palette.secondaryText, fontSize = 12.5.sp)
                    }
                }
            }
        }

        // 1-Tap Doctor Visit PDF Export
        item {
            ShadowGlassCard(accentTint = CareCoral) {
                Text("Doctor Visit PDF Report", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Export your active prescriptions, adherence percentage, and recent vitals into a clean PDF ready to share.",
                    color = palette.secondaryText,
                    fontSize = 12.5.sp
                )
                Spacer(Modifier.height(12.dp))
                WobblyPillButton(
                    text = "Export & Share Doctor PDF",
                    icon = Icons.Rounded.PictureAsPdf,
                    containerColor = CareEmerald,
                    contentColor = Color.Black,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            val ok = DoctorPdfExporter.exportAndShare(context)
                            if (!ok) Toast.makeText(context, "Could not generate PDF", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }
}
