package com.careplus.wellness.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.careplus.wellness.R
import com.careplus.wellness.alarm.AlarmScheduler
import com.careplus.wellness.data.DoseLogEntity
import com.careplus.wellness.data.MedicineEntity
import com.careplus.wellness.data.UserSettings
import com.careplus.wellness.ui.components.ShadowGlassCard
import com.careplus.wellness.ui.components.WobblyPillButton
import com.careplus.wellness.ui.theme.CareAmber
import com.careplus.wellness.ui.theme.CareCoral
import com.careplus.wellness.ui.theme.CareCyan
import com.careplus.wellness.ui.theme.CareEmerald
import com.careplus.wellness.ui.theme.CareMint
import com.careplus.wellness.ui.theme.CareStrings
import com.careplus.wellness.ui.theme.LocalCarePalette
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

data class ScheduledDoseItem(
    val medicine: MedicineEntity,
    val scheduledTime: String,
    val log: DoseLogEntity?
)

@Composable
fun HomeScreen(
    strings: CareStrings,
    settings: UserSettings,
    medicines: List<MedicineEntity>,
    todayDoseLogs: List<DoseLogEntity>,
    todayWaterMl: Int,
    todaySteps: Int,
    todayYogaMinutes: Int,
    onOpenAddMedicine: () -> Unit,
    onTapTakeDose: (MedicineEntity, String) -> Unit,
    onUndoDose: (DoseLogEntity, MedicineEntity) -> Unit,
    onTogglePauseMedicine: (MedicineEntity, Boolean) -> Unit,
    onDeleteMedicine: (MedicineEntity) -> Unit,
    onQuickAddWater: (Int) -> Unit,
    onGoToYoga: () -> Unit
) {
    val palette = LocalCarePalette.current
    val today = remember { LocalDate.now() }
    var showQuickManageSheet by remember { mutableStateOf(false) }
    var doubleDoseTarget by remember { mutableStateOf<ScheduledDoseItem?>(null) }
    var deleteConfirmMed by remember { mutableStateOf<MedicineEntity?>(null) }

    // Build today's scheduled doses list
    val todayDoses = remember(medicines, todayDoseLogs) {
        val list = mutableListOf<ScheduledDoseItem>()
        for (med in medicines) {
            if (!AlarmScheduler.isScheduledForDate(med, today)) continue
            val times = med.timesCsv.split(",").map { it.trim() }.filter { it.contains(":") }
            for (t in times) {
                val log = todayDoseLogs.firstOrNull { it.medicineId == med.id && it.scheduledTime == t }
                list.add(ScheduledDoseItem(med, t, log))
            }
        }
        list.sortedBy { it.scheduledTime }
    }

    val takenCount = todayDoses.count { it.log?.status == "TAKEN" }
    val totalDue = todayDoses.size
    val waterProgress = (todayWaterMl.toFloat() / settings.waterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)
    val stepProgress = (todaySteps.toFloat() / settings.stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Branded Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.careplus_logo),
                        contentDescription = "Care+",
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Care+",
                            color = palette.primaryText,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${today.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }}, ${today.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${today.dayOfMonth}",
                            color = palette.secondaryText,
                            fontSize = 12.5.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(CareEmerald.copy(alpha = 0.16f))
                        .border(1.dp, CareMint.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (totalDue == 0) "Ready" else "$takenCount/$totalDue Taken",
                        color = CareMint,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Direct Prescription Controls right on Home (Add / Pause / Remove)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WobblyPillButton(
                    text = strings.addPrescription,
                    icon = Icons.Rounded.Add,
                    containerColor = CareEmerald,
                    contentColor = Color.Black,
                    modifier = Modifier.weight(1.15f),
                    onClick = onOpenAddMedicine
                )
                WobblyPillButton(
                    text = strings.manageRx,
                    icon = Icons.Rounded.Tune,
                    containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                    contentColor = palette.primaryText,
                    modifier = Modifier.weight(1f),
                    onClick = { showQuickManageSheet = !showQuickManageSheet }
                )
            }
        }

        // Expandable Direct Pause / Resume / Remove Prescriptions Panel right on Home
        item {
            AnimatedVisibility(
                visible = showQuickManageSheet,
                enter = fadeIn() + scaleIn(initialScale = 0.94f)
            ) {
                ShadowGlassCard(accentTint = CareCyan) {
                    Text(
                        text = "Quick Manage Prescriptions (${medicines.size})",
                        color = palette.primaryText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    if (medicines.isEmpty()) {
                        Text(
                            text = "No prescriptions yet. Tap 'Add Prescription' to scan or register one.",
                            color = palette.secondaryText,
                            fontSize = 13.sp
                        )
                    } else {
                        medicines.forEach { med ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = med.name,
                                        color = palette.primaryText,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = if (med.isPaused) "${strings.paused} • Alarms off" else "${strings.active} • ${med.timesCsv}",
                                        color = if (med.isPaused) CareAmber else CareMint,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = !med.isPaused,
                                        onCheckedChange = { active -> onTogglePauseMedicine(med, !active) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.Black,
                                            checkedTrackColor = CareEmerald
                                        )
                                    )
                                    IconButton(onClick = { deleteConfirmMed = med }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove Prescription",
                                            tint = CareCoral
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compact Daily Summary Row: Water + Steps + Yoga
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShadowGlassCard(
                    modifier = Modifier.weight(1f),
                    accentTint = CareCyan,
                    onClick = { onQuickAddWater(250) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WaterDrop, null, tint = CareCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.waterToday, color = palette.secondaryText, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "$todayWaterMl / ${settings.waterGoalMl} ml",
                        color = palette.primaryText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { waterProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = CareCyan,
                        trackColor = CareCyan.copy(alpha = 0.2f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Tap card for +250 ml", color = CareCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }

                ShadowGlassCard(
                    modifier = Modifier.weight(1f),
                    accentTint = CareEmerald,
                    onClick = onGoToYoga
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DirectionsWalk, null, tint = CareMint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.stepsToday, color = palette.secondaryText, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "$todaySteps steps",
                        color = palette.primaryText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { stepProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = CareEmerald,
                        trackColor = CareEmerald.copy(alpha = 0.2f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SelfImprovement, null, tint = CareMint, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Yoga: ${todayYogaMinutes}m", color = CareMint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Today's Medicines Section Header
        item {
            Text(
                text = strings.todaysMedicines,
                color = palette.primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (todayDoses.isEmpty()) {
            item {
                ShadowGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Medication, null, tint = CareMint, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "No medicines scheduled for today",
                                color = palette.primaryText,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Tap 'Add Prescription' above to scan a strip/bottle offline or add a schedule.",
                                color = palette.secondaryText,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }
        } else {
            items(todayDoses, key = { "${it.medicine.id}_${it.scheduledTime}" }) { item ->
                val isTaken = item.log?.status == "TAKEN"
                val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
                val med = item.medicine
                val dayNum = (today.toEpochDay() - med.startDateEpochDay + 1).coerceAtLeast(1)
                val durationLabel = if (med.durationDays > 0) "Day $dayNum of ${med.durationDays}" else "Ongoing"
                val scheduleTag = if (med.scheduleType == "WEEKLY") "Weekly (${med.weeklyDaysCsv})" else durationLabel

                ShadowGlassCard(
                    accentTint = if (isTaken) CareEmerald else null,
                    onClick = {
                        if (isTaken) {
                            doubleDoseTarget = item
                        } else {
                            onTapTakeDose(med, item.scheduledTime)
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Medicine Photo Thumbnail or Pill Icon
                        val photoBitmap = remember(med.photoPath) {
                            med.photoPath?.let { path ->
                                val f = File(path)
                                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
                            }
                        }
                        if (photoBitmap != null) {
                            Image(
                                bitmap = photoBitmap,
                                contentDescription = med.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, CareMint.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CareEmerald.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Medication, null, tint = CareMint, modifier = Modifier.size(28.dp))
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = med.name,
                                color = palette.primaryText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "${item.scheduledTime} • ${med.mealTiming} • $scheduleTag",
                                color = palette.secondaryText,
                                fontSize = 12.sp
                            )
                            if (med.trackStock) {
                                val low = med.tabletsRemaining <= med.lowStockThreshold
                                Text(
                                    text = if (low) "Low stock: ${med.tabletsRemaining} left — Refill soon" else "${med.tabletsRemaining} ${med.formType.lowercase()}s remaining",
                                    color = if (low) CareCoral else CareMint,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                Text(
                                    text = "${med.formType.lowercase().replaceFirstChar { it.uppercase() }} • No tablet count needed",
                                    color = palette.secondaryText,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isTaken && item.log != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = CareMint, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${strings.takenAt} ${timeFmt.format(Date(item.log.actionTimestamp))}",
                                    color = CareMint,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            }
                            TextButton(onClick = { onUndoDose(item.log, med) }) {
                                Text("Undo", color = palette.secondaryText, fontSize = 12.sp)
                            }
                        } else {
                            WobblyPillButton(
                                text = strings.tapIfTaken,
                                icon = Icons.Rounded.CheckCircle,
                                containerColor = CareEmerald,
                                contentColor = Color.Black,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { onTapTakeDose(med, item.scheduledTime) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Double-Dose Protection Dialog ("Wait, did I already take it?")
    doubleDoseTarget?.let { target ->
        val fmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
        val takenStr = target.log?.let { fmt.format(Date(it.actionTimestamp)) } ?: "earlier today"
        AlertDialog(
            onDismissRequest = { doubleDoseTarget = null },
            title = { Text("Already Taken Today") },
            text = {
                Text("You already marked ${target.medicine.name} (${target.scheduledTime}) as taken at $takenStr. This check prevents accidental double dosing.")
            },
            confirmButton = {
                TextButton(onClick = { doubleDoseTarget = null }) {
                    Text("Keep Logged (Safe)", color = CareEmerald, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                target.log?.let { log ->
                    TextButton(onClick = {
                        onUndoDose(log, target.medicine)
                        doubleDoseTarget = null
                    }) {
                        Text("Undo Taken", color = CareCoral)
                    }
                }
            }
        )
    }

    // Confirm Remove Prescription Dialog
    deleteConfirmMed?.let { med ->
        AlertDialog(
            onDismissRequest = { deleteConfirmMed = null },
            title = { Text("Remove ${med.name}?") },
            text = { Text("This will remove the prescription and cancel all its scheduled alarms.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteMedicine(med)
                    deleteConfirmMed = null
                }) {
                    Text("Remove", color = CareCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmMed = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
