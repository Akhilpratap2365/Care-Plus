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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.careplus.wellness.ui.components.formatHourTo12
import com.careplus.wellness.ui.components.openNativeTimePicker
import com.careplus.wellness.ui.theme.CareCoral
import com.careplus.wellness.ui.theme.CareCyan
import com.careplus.wellness.ui.theme.CareEmerald
import com.careplus.wellness.ui.theme.CareMint
import com.careplus.wellness.ui.theme.LocalCarePalette
import kotlinx.coroutines.launch
import java.util.Locale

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

    // Clean 3-section switcher so the screen never feels crowded!
    var subTab by remember { mutableIntStateOf(0) } // 0 = Water, 1 = Vitals, 2 = Sleep & Reports

    var selectedVitalType by remember { mutableStateOf("BP") }
    var primaryInput by remember { mutableStateOf("") }
    var secondaryInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }

    var customWaterGoal by remember(settings.waterGoalMl) { mutableStateOf(settings.waterGoalMl.toString()) }
    var customWaterInterval by remember(settings.waterIntervalMinutes) { mutableStateOf(settings.waterIntervalMinutes.toString()) }

    val waterProgress = (todayWaterMl.toFloat() / settings.waterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Wellness & Vitals", color = palette.primaryText, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }

        // Clean Segmented Pills
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Water", 1 to "Vitals", 2 to "Sleep & PDF").forEach { (idx, label) ->
                    FilterChip(selected = subTab == idx, onClick = { subTab = idx }, label = { Text(label) })
                }
            }
        }

        if (subTab == 0) {
            item {
                ShadowGlassCard(accentTint = CareCyan) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Water Tracker", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("Message reminders only • Respects sleep hours", color = palette.secondaryText, fontSize = 12.sp)
                        }
                        Switch(
                            checked = settings.waterRemindersEnabled,
                            onCheckedChange = { onUpdateWaterSettings(settings.waterGoalMl, settings.waterIntervalMinutes, it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CareCyan)
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Text("$todayWaterMl / ${settings.waterGoalMl} ml", color = palette.primaryText, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { waterProgress },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                        color = CareCyan,
                        trackColor = CareCyan.copy(alpha = 0.2f)
                    )
                    Spacer(Modifier.height(14.dp))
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
                }
            }

            // Custom Water Goal & Custom Reminder Interval
            item {
                ShadowGlassCard {
                    Text("Custom Water Limit & Reminder Interval", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = customWaterGoal,
                            onValueChange = { customWaterGoal = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Daily Goal (ml)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = customWaterInterval,
                            onValueChange = { customWaterInterval = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("Every (min)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    WobblyPillButton(
                        text = "Save Custom Water Schedule",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val g = (customWaterGoal.toIntOrNull() ?: 2500).coerceIn(1000, 6000)
                            val iv = (customWaterInterval.toIntOrNull() ?: 90).coerceIn(15, 240)
                            onUpdateWaterSettings(g, iv, settings.waterRemindersEnabled)
                            Toast.makeText(context, "Water goal ${g}ml • Every ${iv}m saved!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        if (subTab == 1) {
            item {
                ShadowGlassCard {
                    Text("Log Vitals & View Trends", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("BP" to "BP", "SUGAR" to "Sugar", "WEIGHT" to "Weight", "SPO2" to "SpO2").forEach { (k, label) ->
                            FilterChip(
                                selected = selectedVitalType == k,
                                onClick = { selectedVitalType = k; primaryInput = ""; secondaryInput = "" },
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
                                        "BP" -> "Systolic"
                                        "SUGAR" -> "mg/dL"
                                        "WEIGHT" -> "kg"
                                        else -> "SpO2 %"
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
                                label = { Text("Diastolic") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Optional Note") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    WobblyPillButton(
                        text = "Save $selectedVitalType Reading",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val p = primaryInput.toDoubleOrNull()
                            if (p == null) {
                                Toast.makeText(context, "Enter a valid number", Toast.LENGTH_SHORT).show()
                                return@WobblyPillButton
                            }
                            val s = if (selectedVitalType == "BP") secondaryInput.toDoubleOrNull() else null
                            val unit = when (selectedVitalType) {
                                "BP" -> "mmHg"; "SUGAR" -> "mg/dL"; "WEIGHT" -> "kg"; else -> "%"
                            }
                            onAddVital(selectedVitalType, p, s, unit, noteInput.trim())
                            primaryInput = ""; secondaryInput = ""; noteInput = ""
                            Toast.makeText(context, "Vital saved & synced!", Toast.LENGTH_SHORT).show()
                        }
                    )

                    val typedVitals = vitals.filter { it.type == selectedVitalType }.take(10).reversed()
                    if (typedVitals.size >= 2) {
                        Spacer(Modifier.height(14.dp))
                        Canvas(modifier = Modifier.fillMaxWidth().height(90.dp)) {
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
                        typedVitals.reversed().take(5).forEach { v ->
                            val str = if (v.secondaryValue != null) "${v.primaryValue.toInt()}/${v.secondaryValue.toInt()} ${v.unit}" else "${v.primaryValue} ${v.unit}"
                            Text("• ${v.dateStr}: $str ${v.note}", color = palette.secondaryText, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }

        if (subTab == 2) {
            item {
                ShadowGlassCard {
                    Text("Steps & Sleep Quiet Hours", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(6.dp))
                    val mergedSteps = maxOf(todaySteps.toLong(), hcSummary.todaySteps)
                    Text("Today's Steps: $mergedSteps / ${settings.stepGoal}", color = CareMint, fontWeight = FontWeight.Bold)
                    if (hcSummary.lastSleepMinutes > 0) {
                        Text("Health Connect Sleep: ${hcSummary.lastSleepMinutes / 60}h ${hcSummary.lastSleepMinutes % 60}m", color = palette.secondaryText, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Tap to set custom Sleep & Wake times (pauses water pings):", color = palette.secondaryText, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WobblyPillButton(
                            text = "Bedtime: ${formatHourTo12(settings.sleepStartHour)}",
                            icon = Icons.Rounded.DateRange,
                            containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                            contentColor = palette.primaryText,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                openNativeTimePicker(context, String.format(Locale.US, "%02d:00", settings.sleepStartHour)) { picked ->
                                    val h = picked.substringBefore(":").toIntOrNull() ?: settings.sleepStartHour
                                    onUpdateSleepHours(h, settings.sleepEndHour)
                                }
                            }
                        )
                        WobblyPillButton(
                            text = "Wake: ${formatHourTo12(settings.sleepEndHour)}",
                            icon = Icons.Rounded.DateRange,
                            containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                            contentColor = palette.primaryText,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                openNativeTimePicker(context, String.format(Locale.US, "%02d:00", settings.sleepEndHour)) { picked ->
                                    val h = picked.substringBefore(":").toIntOrNull() ?: settings.sleepEndHour
                                    onUpdateSleepHours(settings.sleepStartHour, h)
                                }
                            }
                        )
                    }
                }
            }

            item {
                ShadowGlassCard(accentTint = CareCoral) {
                    Text("Doctor Visit PDF Report", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Share your prescriptions, adherence %, and vitals as a clean PDF.", color = palette.secondaryText, fontSize = 12.5.sp)
                    Spacer(Modifier.height(12.dp))
                    WobblyPillButton(
                        text = "Export & Share Doctor PDF",
                        icon = Icons.Rounded.Share,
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
}
