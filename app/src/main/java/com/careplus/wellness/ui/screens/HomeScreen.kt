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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Star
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
import com.careplus.wellness.ui.components.formatTo12Hour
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
    onTogglePausePrescription: (String, Boolean) -> Unit,
    onDeletePrescription: (String) -> Unit,
    onQuickAddWater: (Int) -> Unit,
    onGoToYoga: () -> Unit
) {
    val palette = LocalCarePalette.current
    val today = remember { LocalDate.now() }
    var showQuickManageSheet by remember { mutableStateOf(false) }
    var doubleDoseTarget by remember { mutableStateOf<ScheduledDoseItem?>(null) }
    var deleteConfirmRx by remember { mutableStateOf<String?>(null) }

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

    val groupedRx = remember(medicines) {
        medicines.groupBy { it.prescriptionName.ifBlank { "My Prescription" } }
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
        // Clean Branded Header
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
                        modifier = Modifier.size(42.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Care+", color = palette.primaryText, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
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
                        text = if (totalDue == 0) "All Clear" else "$takenCount/$totalDue Taken",
                        color = CareMint,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Direct 2-Button Prescription Action Bar
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    icon = Icons.Rounded.Edit,
                    containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                    contentColor = palette.primaryText,
                    modifier = Modifier.weight(1f),
                    onClick = { showQuickManageSheet = !showQuickManageSheet }
                )
            }
        }

        // Quick Pause / Resume / Remove Prescriptions right from Home (grouped by Prescription!)
        item {
            AnimatedVisibility(visible = showQuickManageSheet, enter = fadeIn() + scaleIn(initialScale = 0.95f)) {
                ShadowGlassCard(accentTint = CareCyan) {
                    Text(
                        text = "Your Prescriptions (${groupedRx.size})",
                        color = palette.primaryText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    if (groupedRx.isEmpty()) {
                        Text(
                            text = "No prescriptions yet. Tap '${strings.addPrescription}' to add one or multiple medicines.",
                            color = palette.secondaryText,
                            fontSize = 13.sp
                        )
                    } else {
                        groupedRx.forEach { (rxName, meds) ->
                            val allPaused = meds.all { it.isPaused }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rxName, color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                                    Text(
                                        text = "${meds.size} med${if (meds.size == 1) "" else "s"} • " +
                                            if (allPaused) "${strings.paused} (Alarms off)" else strings.active,
                                        color = if (allPaused) CareAmber else CareMint,
                                        fontSize = 12.sp
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = !allPaused,
                                        onCheckedChange = { active -> onTogglePausePrescription(rxName, !active) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CareEmerald)
                                    )
                                    IconButton(onClick = { deleteConfirmRx = rxName }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove Prescription", tint = CareCoral)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Clean Glanceable Water & Yoga/Steps Cards
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ShadowGlassCard(modifier = Modifier.weight(1f), accentTint = CareCyan, onClick = { onQuickAddWater(250) }) {
                    Text(strings.waterToday, color = palette.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("$todayWaterMl / ${settings.waterGoalMl} ml", color = palette.primaryText, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { waterProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = CareCyan,
                        trackColor = CareCyan.copy(alpha = 0.2f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Tap for +250 ml", color = CareCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }

                ShadowGlassCard(modifier = Modifier.weight(1f), accentTint = CareEmerald, onClick = onGoToYoga) {
                    Text("${strings.stepsToday} • Yoga", color = palette.secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("$todaySteps steps", color = palette.primaryText, fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { stepProgress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = CareEmerald,
                        trackColor = CareEmerald.copy(alpha = 0.2f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text("Yoga: ${todayYogaMinutes}m • Start →", color = CareMint, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Today's Medicines Section
        item {
            Text(
                text = strings.todaysMedicines,
                color = palette.primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        if (todayDoses.isEmpty()) {
            item {
                ShadowGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Notifications, null, tint = CareMint, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Nothing due today", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                            Text("Tap '${strings.addPrescription}' above to scan a medicine or set custom reminder times.", color = palette.secondaryText, fontSize = 12.5.sp)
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
                val durationLabel = if (med.durationDays > 0) "Day $dayNum/${med.durationDays}" else "Ongoing"
                val scheduleTag = if (med.scheduleType == "WEEKLY") "Weekly (${med.weeklyDaysCsv})" else durationLabel

                ShadowGlassCard(
                    accentTint = if (isTaken) CareEmerald else null,
                    onClick = {
                        if (isTaken) doubleDoseTarget = item
                        else onTapTakeDose(med, item.scheduledTime)
                    }
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
                                Icon(Icons.Rounded.Favorite, null, tint = CareMint, modifier = Modifier.size(26.dp))
                            }
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(med.prescriptionName, color = CareMint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(med.name, color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 16.5.sp)
                            Text(
                                text = "${formatTo12Hour(item.scheduledTime)} • ${med.mealTiming} • $scheduleTag",
                                color = palette.secondaryText,
                                fontSize = 12.sp
                            )
                            if (med.trackStock) {
                                val low = med.tabletsRemaining <= med.lowStockThreshold
                                Text(
                                    text = if (low) "Low stock: ${med.tabletsRemaining} left" else "${med.tabletsRemaining} left",
                                    color = if (low) CareCoral else CareMint,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (isTaken && item.log != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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

    doubleDoseTarget?.let { target ->
        val fmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
        val takenStr = target.log?.let { fmt.format(Date(it.actionTimestamp)) } ?: "earlier today"
        AlertDialog(
            onDismissRequest = { doubleDoseTarget = null },
            title = { Text("Already Taken Today") },
            text = { Text("You already marked ${target.medicine.name} (${formatTo12Hour(target.scheduledTime)}) as taken at $takenStr.") },
            confirmButton = {
                TextButton(onClick = { doubleDoseTarget = null }) {
                    Text("Keep Logged", color = CareEmerald, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                target.log?.let { log ->
                    TextButton(onClick = {
                        onUndoDose(log, target.medicine)
                        doubleDoseTarget = null
                    }) { Text("Undo Taken", color = CareCoral) }
                }
            }
        )
    }

    deleteConfirmRx?.let { rxName ->
        AlertDialog(
            onDismissRequest = { deleteConfirmRx = null },
            title = { Text("Remove '$rxName'?") },
            text = { Text("This removes all medicines in '$rxName' and cancels their alarms.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePrescription(rxName)
                    deleteConfirmRx = null
                }) { Text("Remove", color = CareCoral, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmRx = null }) { Text("Cancel") }
            }
        )
    }
}
