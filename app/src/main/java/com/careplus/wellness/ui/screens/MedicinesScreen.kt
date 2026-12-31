package com.careplus.wellness.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.careplus.wellness.alarm.NotificationHelper
import com.careplus.wellness.data.MedicineEntity
import com.careplus.wellness.ml.OfflineMedicineRecognizer
import com.careplus.wellness.ui.components.ShadowGlassCard
import com.careplus.wellness.ui.components.WobblyPillButton
import com.careplus.wellness.ui.components.formatTo12Hour
import com.careplus.wellness.ui.components.openNativeTimePicker
import com.careplus.wellness.ui.theme.CareAmber
import com.careplus.wellness.ui.theme.CareCoral
import com.careplus.wellness.ui.theme.CareCyan
import com.careplus.wellness.ui.theme.CareEmerald
import com.careplus.wellness.ui.theme.CareMint
import com.careplus.wellness.ui.theme.CareStrings
import com.careplus.wellness.ui.theme.LocalCarePalette
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@Composable
fun MedicinesScreen(
    strings: CareStrings,
    medicines: List<MedicineEntity>,
    onOpenAdd: () -> Unit,
    onTogglePause: (MedicineEntity, Boolean) -> Unit,
    onDelete: (MedicineEntity) -> Unit,
    onTogglePausePrescription: (String, Boolean) -> Unit,
    onDeletePrescription: (String) -> Unit,
    onRefillStock: (MedicineEntity, Int) -> Unit
) {
    val palette = LocalCarePalette.current
    val context = LocalContext.current
    var filter by remember { mutableStateOf("ALL") }
    var deleteTarget by remember { mutableStateOf<MedicineEntity?>(null) }
    var deleteRxTarget by remember { mutableStateOf<String?>(null) }

    val filtered = remember(medicines, filter) {
        when (filter) {
            "ACTIVE" -> medicines.filter { !it.isPaused }
            "PAUSED" -> medicines.filter { it.isPaused }
            else -> medicines
        }
    }

    val groupedByRx = remember(filtered) {
        filtered.groupBy { it.prescriptionName.ifBlank { "My Prescription" } }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Prescriptions", color = palette.primaryText, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                WobblyPillButton(text = "Add Rx", icon = Icons.Rounded.Add, onClick = onOpenAdd)
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All (${medicines.size})", "ACTIVE" to "Active", "PAUSED" to "Paused").forEach { (key, label) ->
                    FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                ShadowGlassCard {
                    Text("No prescriptions yet", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Tap 'Add Rx' to scan a strip or pick custom reminder times for one or multiple medicines.", color = palette.secondaryText, fontSize = 13.sp)
                }
            }
        } else {
            groupedByRx.forEach { (rxName, rxMeds) ->
                val allPaused = rxMeds.all { it.isPaused }
                item(key = "rx_header_$rxName") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rxName, color = CareMint, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold)
                            Text("${rxMeds.size} medicine${if (rxMeds.size == 1) "" else "s"}", color = palette.secondaryText, fontSize = 11.5.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onTogglePausePrescription(rxName, !allPaused) }) {
                                Text(
                                    text = if (allPaused) "Resume All" else "Pause All",
                                    color = if (allPaused) CareMint else CareAmber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(onClick = { deleteRxTarget = rxName }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove Prescription", tint = CareCoral)
                            }
                        }
                    }
                }

                items(rxMeds, key = { it.id }) { med ->
                    val prettyTimes = remember(med.timesCsv) {
                        med.timesCsv.split(",").filter { it.contains(":") }.joinToString(", ") { formatTo12Hour(it) }
                    }
                    ShadowGlassCard(accentTint = if (med.isPaused) CareAmber else CareEmerald) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            val bmp = remember(med.photoPath) {
                                med.photoPath?.let { p ->
                                    val f = File(p)
                                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
                                }
                            }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = med.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(med.name, color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 16.5.sp)
                                if (med.usage.isNotBlank()) {
                                    Text(med.usage, color = palette.secondaryText, fontSize = 12.sp, maxLines = 2)
                                }
                                Spacer(Modifier.height(4.dp))
                                val sched = if (med.scheduleType == "WEEKLY") "Weekly (${med.weeklyDaysCsv})" else "Daily"
                                val dur = if (med.durationDays > 0) "${med.durationDays}d" else "Ongoing"
                                val mode = if (med.alertMode == "FULL_SCREEN") "Full-Screen" else "Sticky"
                                Text("$sched • $prettyTimes • $dur • $mode", color = CareMint, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(
                                    checked = !med.isPaused,
                                    onCheckedChange = { isActive -> onTogglePause(med, !isActive) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CareEmerald)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (med.isPaused) "Paused" else "Active",
                                    color = if (med.isPaused) CareAmber else CareMint,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (med.trackStock) {
                                    TextButton(onClick = { onRefillStock(med, 10) }) {
                                        Text("${med.tabletsRemaining} left (+10)", color = CareCyan, fontSize = 12.sp)
                                    }
                                }
                                IconButton(onClick = {
                                    NotificationHelper.showMedicineNotification(context, med, med.timesCsv.substringBefore(","))
                                    Toast.makeText(context, "Test reminder triggered!", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Rounded.Notifications, contentDescription = "Test", tint = CareMint)
                                }
                                IconButton(onClick = { deleteTarget = med }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CareCoral)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { med ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Remove ${med.name}?") },
            text = { Text("All scheduled alarms for this medicine will be cancelled.") },
            confirmButton = {
                TextButton(onClick = { onDelete(med); deleteTarget = null }) { Text("Remove", color = CareCoral, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }

    deleteRxTarget?.let { rxName ->
        AlertDialog(
            onDismissRequest = { deleteRxTarget = null },
            title = { Text("Remove '$rxName'?") },
            text = { Text("This removes all medicines inside '$rxName' and cancels their alarms.") },
            confirmButton = {
                TextButton(onClick = { onDeletePrescription(rxName); deleteRxTarget = null }) { Text("Remove All", color = CareCoral, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deleteRxTarget = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMedicineSheet(
    strings: CareStrings,
    onDismiss: () -> Unit,
    onSaveAll: (List<MedicineEntity>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalCarePalette.current
    val recognizer = remember { OfflineMedicineRecognizer(context) }

    var prescriptionName by remember { mutableStateOf("") }
    val queuedMedicines = remember { mutableStateListOf<MedicineEntity>() }

    var name by remember { mutableStateOf("") }
    var salt by remember { mutableStateOf("") }
    var usage by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("General") }
    var formType by remember { mutableStateOf("TABLET") }
    var trackStock by remember { mutableStateOf(true) }
    var tabletsCountStr by remember { mutableStateOf("10") }
    var scheduleType by remember { mutableStateOf("DAILY") }
    // Custom interactive reminder times list (user picks every time with native clock picker!)
    val reminderTimes = remember { mutableStateListOf("08:00") }
    val selectedDays = remember { mutableStateListOf("SUN") }
    var durationPreset by remember { mutableIntStateOf(7) }
    var customDurationStr by remember { mutableStateOf("7") }
    var mealTiming by remember { mutableStateOf("After Meal") }
    var alertMode by remember { mutableStateOf("MINIMAL") }
    var snoozeMinutes by remember { mutableIntStateOf(10) }
    var showMoreOptions by remember { mutableStateOf(false) }

    var savedPhotoPath by remember { mutableStateOf<String?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var scanStatus by remember { mutableStateOf("") }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun buildCurrentMedicine(rxTitle: String): MedicineEntity {
        val totalTabs = if (trackStock) (tabletsCountStr.toIntOrNull() ?: 10).coerceAtLeast(1) else 0
        val durDays = if (durationPreset == 0) 0 else (customDurationStr.toIntOrNull() ?: durationPreset)
        val timesClean = reminderTimes.distinct().sorted().ifEmpty { listOf("08:00") }.joinToString(",")
        return MedicineEntity(
            prescriptionName = rxTitle,
            name = name.trim(),
            salt = salt.trim(),
            usage = usage.trim(),
            category = category,
            formType = formType,
            trackStock = trackStock,
            tabletsRemaining = totalTabs,
            totalTablets = totalTabs,
            scheduleType = scheduleType,
            timesCsv = timesClean,
            weeklyDaysCsv = selectedDays.joinToString(","),
            durationDays = durDays,
            mealTiming = mealTiming,
            alertMode = alertMode,
            snoozeMinutes = snoozeMinutes,
            photoPath = savedPhotoPath
        )
    }

    fun resetCurrentMedicineForm() {
        name = ""
        salt = ""
        usage = ""
        category = "General"
        formType = "TABLET"
        trackStock = true
        tabletsCountStr = "10"
        scheduleType = "DAILY"
        reminderTimes.clear()
        reminderTimes.add("08:00")
        savedPhotoPath = null
        scanStatus = ""
    }

    fun handleImageUri(uri: Uri, persistFromTempFile: File? = null) {
        scope.launch {
            isScanning = true
            scanStatus = "Scanning medicine offline..."
            runCatching {
                val photoDir = File(context.filesDir, "medicine_photos").apply { mkdirs() }
                val outFile = File(photoDir, "med_${System.currentTimeMillis()}.jpg")
                if (persistFromTempFile != null && persistFromTempFile.exists()) {
                    persistFromTempFile.copyTo(outFile, overwrite = true)
                } else {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output) }
                    }
                }
                savedPhotoPath = outFile.absolutePath

                val result = recognizer.recognizeFromUri(uri)
                name = result.detectedName
                salt = result.detectedSalt
                usage = result.detectedUsage
                category = result.detectedCategory
                formType = result.detectedForm
                trackStock = result.shouldTrackStock
                if (result.shouldTrackStock && result.suggestedTabletCount > 0) {
                    tabletsCountStr = result.suggestedTabletCount.toString()
                }
                val pct = (result.confidence * 100).toInt()
                scanStatus = "Detected ${result.detectedForm} ($pct% offline match)."
            }.onFailure {
                scanStatus = "Couldn't read text clearly—type the name below."
            }
            isScanning = false
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) handleImageUri(uri, pendingCameraFile)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            launchCamera(context) { uri, file ->
                pendingCameraUri = uri
                pendingCameraFile = file
                takePictureLauncher.launch(uri)
            }
        } else {
            Toast.makeText(context, "Camera permission is needed to scan strips", Toast.LENGTH_SHORT).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) handleImageUri(uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (palette.isDark) Color(0xFF0A0F0E) else Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Add Prescription", color = palette.primaryText, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)

            OutlinedTextField(
                value = prescriptionName,
                onValueChange = { prescriptionName = it },
                label = { Text("Prescription Name (optional, e.g. Fever Rx)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (queuedMedicines.isNotEmpty()) {
                ShadowGlassCard(accentTint = CareCyan, cornerRadius = 18.dp) {
                    Text("Medicines in This Prescription (${queuedMedicines.size})", color = CareMint, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    Spacer(Modifier.height(4.dp))
                    queuedMedicines.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${idx + 1}. ${item.name} • ${item.timesCsv.split(",").joinToString(", ") { formatTo12Hour(it) }}",
                                color = palette.primaryText,
                                fontSize = 12.5.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { queuedMedicines.removeAt(idx) }) {
                                Icon(Icons.Rounded.Close, null, tint = CareCoral, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Step 1: Scan or Type Medicine
            ShadowGlassCard(cornerRadius = 20.dp) {
                Text("1. Medicine #${queuedMedicines.size + 1}", color = CareMint, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WobblyPillButton(
                        text = strings.scanCamera,
                        icon = Icons.Rounded.Search,
                        containerColor = CareEmerald,
                        contentColor = Color.Black,
                        modifier = Modifier.weight(1.2f),
                        onClick = {
                            val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (hasCam) {
                                launchCamera(context) { uri, file ->
                                    pendingCameraUri = uri
                                    pendingCameraFile = file
                                    takePictureLauncher.launch(uri)
                                }
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                    )
                    WobblyPillButton(
                        text = strings.scanGallery,
                        containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                        contentColor = palette.primaryText,
                        modifier = Modifier.weight(0.85f),
                        onClick = { galleryLauncher.launch("image/*") }
                    )
                }

                if (isScanning) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = CareMint, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(scanStatus, color = CareMint, fontSize = 12.sp)
                    }
                } else if (scanStatus.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(scanStatus, color = CareMint, fontSize = 12.sp)
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Medicine Name (e.g. Dolo 650)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("TABLET", "CAPSULE", "SYRUP", "DROPS", "CREAM", "INHALER").forEach { form ->
                        FilterChip(
                            selected = formType == form,
                            onClick = {
                                formType = form
                                trackStock = (form == "TABLET" || form == "CAPSULE")
                            },
                            label = { Text(form.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                if (trackStock) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = tabletsCountStr,
                        onValueChange = { tabletsCountStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Tablets / Capsules Available") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }

            // Step 2: Custom Reminder Times (Native Clock Picker!)
            ShadowGlassCard(cornerRadius = 20.dp) {
                Text("2. Reminder Times (Tap to Pick Exact Time)", color = CareMint, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = scheduleType == "DAILY", onClick = { scheduleType = "DAILY" }, label = { Text("Daily") })
                    FilterChip(selected = scheduleType == "WEEKLY", onClick = { scheduleType = "WEEKLY" }, label = { Text("Weekly") })
                }

                if (scheduleType == "WEEKLY") {
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN").forEach { day ->
                            val picked = selectedDays.contains(day)
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    if (picked && selectedDays.size > 1) selectedDays.remove(day)
                                    else if (!picked) selectedDays.add(day)
                                },
                                label = { Text(day) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                // Editable Custom Time Chips
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    reminderTimes.forEachIndexed { idx, time24 ->
                        InputChip(
                            selected = true,
                            onClick = {
                                openNativeTimePicker(context, time24) { picked ->
                                    reminderTimes[idx] = picked
                                }
                            },
                            label = { Text(formatTo12Hour(time24), fontWeight = FontWeight.Bold) },
                            trailingIcon = if (reminderTimes.size > 1) {
                                {
                                    IconButton(
                                        onClick = { reminderTimes.removeAt(idx) },
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove time", modifier = Modifier.size(14.dp))
                                    }
                                }
                            } else null
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                WobblyPillButton(
                    text = "+ Pick & Add Another Time",
                    icon = Icons.Rounded.DateRange,
                    containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                    contentColor = palette.primaryText,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val base = reminderTimes.lastOrNull() ?: "08:00"
                        openNativeTimePicker(context, base) { picked ->
                            if (!reminderTimes.contains(picked)) reminderTimes.add(picked)
                        }
                    }
                )

                Spacer(Modifier.height(10.dp))
                Text("Alert Style", color = palette.secondaryText, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = alertMode == "MINIMAL", onClick = { alertMode = "MINIMAL" }, label = { Text("Sticky Notification") })
                    FilterChip(selected = alertMode == "FULL_SCREEN", onClick = { alertMode = "FULL_SCREEN" }, label = { Text("Full-Screen Call Alarm") })
                }
            }

            // Step 3: Collapsible Optional Details (Duration, Meal, Usage, Snooze) — keeps UI super clean!
            TextButton(onClick = { showMoreOptions = !showMoreOptions }) {
                Text(
                    text = if (showMoreOptions) "Hide Duration, Meal & Usage ▲" else "Duration (${if (durationPreset == 0) "Ongoing" else "${customDurationStr}d"}), Meal ($mealTiming) & Usage ▼",
                    color = CareCyan,
                    fontWeight = FontWeight.Bold
                )
            }

            AnimatedVisibility(visible = showMoreOptions) {
                ShadowGlassCard(cornerRadius = 20.dp) {
                    OutlinedTextField(
                        value = usage,
                        onValueChange = { usage = it },
                        label = { Text("Usage / Notes (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Course Duration", color = palette.secondaryText, fontSize = 12.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5 to "5d", 7 to "7d", 14 to "14d", 30 to "30d", 0 to "Ongoing").forEach { (days, label) ->
                            FilterChip(
                                selected = durationPreset == days,
                                onClick = {
                                    durationPreset = days
                                    customDurationStr = if (days > 0) days.toString() else "0"
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (durationPreset > 0) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = customDurationStr,
                            onValueChange = { customDurationStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Custom Duration (days)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Meal Timing", color = palette.secondaryText, fontSize = 12.sp)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Before Breakfast", "After Breakfast", "After Meal", "Before Meal", "Bedtime", "Any Time").forEach { tag ->
                            FilterChip(selected = mealTiming == tag, onClick = { mealTiming = tag }, label = { Text(tag) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Snooze:", color = palette.secondaryText, fontSize = 12.sp)
                        listOf(5, 10, 15).forEach { mins ->
                            FilterChip(selected = snoozeMinutes == mins, onClick = { snoozeMinutes = mins }, label = { Text("${mins}m") })
                        }
                    }
                }
            }

            // Multi-Medicine Queue & Save Actions
            WobblyPillButton(
                text = "+ Add Another Medicine to This Prescription",
                icon = Icons.Rounded.Add,
                containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                contentColor = palette.primaryText,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (name.isBlank()) {
                        Toast.makeText(context, "Enter or scan this medicine's name first", Toast.LENGTH_SHORT).show()
                        return@WobblyPillButton
                    }
                    val rxTitle = prescriptionName.trim().ifBlank { "My Prescription" }
                    if (prescriptionName.isBlank()) prescriptionName = rxTitle
                    queuedMedicines.add(buildCurrentMedicine(rxTitle))
                    resetCurrentMedicineForm()
                    Toast.makeText(context, "Added! Ready for next medicine.", Toast.LENGTH_SHORT).show()
                }
            )

            val totalToSave = queuedMedicines.size + if (name.isNotBlank()) 1 else 0
            WobblyPillButton(
                text = if (totalToSave > 1) "Save Prescription ($totalToSave Medicines)" else "Save Prescription",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val rxTitle = prescriptionName.trim().ifBlank {
                        name.trim().ifBlank { queuedMedicines.firstOrNull()?.name ?: "My Prescription" }
                    }
                    val allMeds = queuedMedicines.map { it.copy(prescriptionName = rxTitle) }.toMutableList()
                    if (name.isNotBlank()) allMeds.add(buildCurrentMedicine(rxTitle))
                    if (allMeds.isEmpty()) {
                        Toast.makeText(context, "Please enter or scan at least one medicine", Toast.LENGTH_SHORT).show()
                        return@WobblyPillButton
                    }
                    onSaveAll(allMeds)
                }
            )
            Spacer(Modifier.height(22.dp))
        }
    }
}

private fun launchCamera(context: Context, onReady: (Uri, File) -> Unit) {
    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
    val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    onReady(uri, file)
}
