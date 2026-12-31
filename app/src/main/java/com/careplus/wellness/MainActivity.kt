package com.careplus.wellness

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import com.careplus.wellness.alarm.AlarmScheduler
import com.careplus.wellness.alarm.NotificationHelper
import com.careplus.wellness.data.CustomLearnedMedicineEntity
import com.careplus.wellness.data.DoseLogEntity
import com.careplus.wellness.data.UserSettings
import com.careplus.wellness.data.VitalLogEntity
import com.careplus.wellness.data.WaterLogEntity
import com.careplus.wellness.data.YogaSessionEntity
import com.careplus.wellness.health.HealthConnectManager
import com.careplus.wellness.health.HealthConnectSummary
import com.careplus.wellness.health.StepCounterManager
import com.careplus.wellness.ui.components.CarePlusAmbientBackground
import com.careplus.wellness.ui.components.CareSprings
import com.careplus.wellness.ui.components.FloatingGlassBottomBar
import com.careplus.wellness.ui.components.NavTabItem
import com.careplus.wellness.ui.screens.AddMedicineSheet
import com.careplus.wellness.ui.screens.HomeScreen
import com.careplus.wellness.ui.screens.MedicinesScreen
import com.careplus.wellness.ui.screens.SettingsScreen
import com.careplus.wellness.ui.screens.SplashScreen
import com.careplus.wellness.ui.screens.WellnessScreen
import com.careplus.wellness.ui.screens.YogaScreen
import com.careplus.wellness.ui.theme.CareEmerald
import com.careplus.wellness.ui.theme.CarePlusTheme
import com.careplus.wellness.ui.theme.stringsFor
import com.careplus.wellness.widget.UpNextWidgetProvider
import com.careplus.wellness.widget.WaterWidgetProvider
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = application as CarePlusApp
            val settings by app.preferences.settingsFlow.collectAsState(initial = UserSettings())
            CarePlusTheme(
                themeMode = settings.themeMode,
                glassEnabled = settings.glassEffectEnabled,
                seniorLargeText = settings.seniorLargeText
            ) {
                CarePlusRoot(app = app, settings = settings)
            }
        }
    }
}

@Composable
private fun CarePlusRoot(app: CarePlusApp, settings: UserSettings) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = app.database.dao()
    val todayStr = remember { LocalDate.now().toString() }

    var showSplash by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddMedSheet by remember { mutableStateOf(false) }

    val medicines by dao.observeMedicines().collectAsState(initial = emptyList())
    val todayDoseLogs by dao.observeDoseLogsForDate(todayStr).collectAsState(initial = emptyList())
    val todayWaterLogs by dao.observeWaterForDate(todayStr).collectAsState(initial = emptyList())
    val yogaSessions by dao.observeYogaSessions().collectAsState(initial = emptyList())
    val vitals by dao.observeVitalLogs().collectAsState(initial = emptyList())

    val todayWaterMl = remember(todayWaterLogs) { todayWaterLogs.sumOf { it.amountMl } }
    val todayYogaMin = remember(yogaSessions) {
        yogaSessions.filter { it.dateStr == todayStr }.sumOf { it.durationSeconds } / 60
    }

    // Hardware Step Counter
    val stepManager = remember { StepCounterManager(context) }
    val todaySteps by stepManager.todaySteps.collectAsState()
    DisposableEffect(Unit) {
        stepManager.start()
        onDispose { stepManager.stop() }
    }

    // Google Health Connect
    val hcManager = remember { HealthConnectManager(context) }
    var hcSummary by remember { mutableStateOf(HealthConnectSummary(available = false, connected = false)) }

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { _ ->
        scope.launch {
            hcSummary = hcManager.getSummary()
            app.preferences.setHealthConnectEnabled(hcSummary.connected)
        }
    }

    // Runtime notification + activity recognition permissions
    val runtimePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        hcSummary = hcManager.getSummary()
        val toRequest = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            toRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        ) {
            toRequest.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
        if (toRequest.isNotEmpty()) runtimePermLauncher.launch(toRequest.toTypedArray())
    }

    if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
        return
    }

    val strings = stringsFor(settings.language)
    val tabs = listOf(
        NavTabItem(strings.home, Icons.Rounded.Home),
        NavTabItem(strings.medicines, Icons.Rounded.Notifications),
        NavTabItem(strings.yoga, Icons.Rounded.Star),
        NavTabItem(strings.wellness, Icons.Rounded.Favorite),
        NavTabItem(strings.settings, Icons.Rounded.Settings)
    )

    CarePlusAmbientBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            // Smooth Fluid Wobbly Tab Transitions
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.96f, animationSpec = CareSprings.WobblyFloat))
                        .togetherWith(fadeOut() + scaleOut(targetScale = 0.98f))
                },
                label = "main_tab_transition"
            ) { tab ->
                when (tab) {
                    0 -> HomeScreen(
                        strings = strings,
                        settings = settings,
                        medicines = medicines,
                        todayDoseLogs = todayDoseLogs,
                        todayWaterMl = todayWaterMl,
                        todaySteps = maxOf(todaySteps, hcSummary.todaySteps.toInt()),
                        todayYogaMinutes = todayYogaMin,
                        onOpenAddMedicine = { showAddMedSheet = true },
                        onTapTakeDose = { med, timeStr ->
                            scope.launch {
                                dao.insertDoseLog(
                                    DoseLogEntity(
                                        medicineId = med.id,
                                        medicineName = med.name,
                                        scheduledDate = todayStr,
                                        scheduledTime = timeStr,
                                        status = "TAKEN"
                                    )
                                )
                                if (med.trackStock) dao.decrementStock(med.id, med.dosePerIntake)
                                NotificationHelper.cancelNotification(
                                    context,
                                    NotificationHelper.buildNotificationId(med.id, timeStr)
                                )
                                UpNextWidgetProvider.updateAll(context)
                            }
                        },
                        onUndoDose = { log, med ->
                            scope.launch {
                                dao.deleteDoseLogById(log.id)
                                if (med.trackStock && log.status == "TAKEN") {
                                    dao.incrementStock(med.id, med.dosePerIntake)
                                }
                                UpNextWidgetProvider.updateAll(context)
                            }
                        },
                        onTogglePauseMedicine = { med, paused ->
                            scope.launch {
                                dao.setMedicinePaused(med.id, paused)
                                val updated = med.copy(isPaused = paused)
                                if (paused) AlarmScheduler.cancelMedicineAlarms(context, updated)
                                else AlarmScheduler.scheduleMedicineAlarms(context, updated)
                                UpNextWidgetProvider.updateAll(context)
                            }
                        },
                        onDeleteMedicine = { med ->
                            scope.launch {
                                AlarmScheduler.cancelMedicineAlarms(context, med)
                                dao.deleteMedicine(med)
                                UpNextWidgetProvider.updateAll(context)
                            }
                        },
                        onTogglePausePrescription = { rxName, paused ->
                            scope.launch {
                                dao.setPrescriptionPaused(rxName, paused)
                                AlarmScheduler.rescheduleAll(context)
                                UpNextWidgetProvider.updateAll(context)
                            }
                        },
                        onDeletePrescription = { rxName ->
                            scope.launch {
                                medicines.filter { it.prescriptionName == rxName }.forEach {
                                    AlarmScheduler.cancelMedicineAlarms(context, it)
                                }
                                dao.deletePrescriptionByName(rxName)
                                UpNextWidgetProvider.updateAll(context)
                            }
                        },
                        onQuickAddWater = { ml ->
                            scope.launch {
                                dao.insertWaterLog(WaterLogEntity(dateStr = todayStr, amountMl = ml))
                                hcManager.writeHydration(ml)
                                WaterWidgetProvider.updateAll(context)
                            }
                        },
                        onGoToYoga = { selectedTab = 2 }
                    )

                    1 -> MedicinesScreen(
                        strings = strings,
                        medicines = medicines,
                        onOpenAdd = { showAddMedSheet = true },
                        onTogglePause = { med, paused ->
                            scope.launch {
                                dao.setMedicinePaused(med.id, paused)
                                val updated = med.copy(isPaused = paused)
                                if (paused) AlarmScheduler.cancelMedicineAlarms(context, updated)
                                else AlarmScheduler.scheduleMedicineAlarms(context, updated)
                                UpNextWidgetProvider.updateAll(context)
                            }
                        },
                        onDelete = { med ->
                            scope.launch {
                                AlarmScheduler.cancelMedicineAlarms(context, med)
                                dao.deleteMedicine(med)
                                UpNextWidgetProvider.updateAll(context)
                            }
                        },
                        onTogglePausePrescription = { rxName, paused ->
                            scope.launch {
                                dao.setPrescriptionPaused(rxName, paused)
                                AlarmScheduler.rescheduleAll(context)
                                UpNextWidgetProvider.updateAll(context)
                            }
                        },
                        onDeletePrescription = { rxName ->
                            scope.launch {
                                medicines.filter { it.prescriptionName == rxName }.forEach {
                                    AlarmScheduler.cancelMedicineAlarms(context, it)
                                }
                                dao.deletePrescriptionByName(rxName)
                                UpNextWidgetProvider.updateAll(context)
                            }
                        },
                        onRefillStock = { med, addCount ->
                            scope.launch {
                                dao.incrementStock(med.id, addCount)
                            }
                        }
                    )

                    2 -> YogaScreen(
                        settings = settings,
                        recentSessions = yogaSessions,
                        onCompleteSession = { yogaName, sec ->
                            scope.launch {
                                dao.insertYogaSession(
                                    YogaSessionEntity(
                                        yogaName = yogaName,
                                        durationSeconds = sec,
                                        dateStr = todayStr
                                    )
                                )
                                hcManager.writeYogaSession(yogaName, sec)
                                Toast.makeText(context, "$yogaName logged!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onUpdateYogaReminder = { enabled, time ->
                            scope.launch {
                                app.preferences.setYogaReminder(enabled, time)
                                if (enabled) AlarmScheduler.scheduleYogaReminder(context, time)
                                else AlarmScheduler.cancelYogaReminder(context)
                            }
                        }
                    )

                    3 -> WellnessScreen(
                        settings = settings,
                        todayWaterMl = todayWaterMl,
                        todaySteps = todaySteps,
                        hcSummary = hcSummary,
                        vitals = vitals,
                        onAddWater = { ml ->
                            scope.launch {
                                dao.insertWaterLog(WaterLogEntity(dateStr = todayStr, amountMl = ml))
                                hcManager.writeHydration(ml)
                                WaterWidgetProvider.updateAll(context)
                            }
                        },
                        onUpdateWaterSettings = { goal, interval, enabled ->
                            scope.launch {
                                app.preferences.setWaterGoal(goal)
                                app.preferences.setWaterInterval(interval)
                                app.preferences.setWaterReminders(enabled)
                                if (enabled) {
                                    AlarmScheduler.scheduleNextWaterReminder(
                                        context, interval, settings.sleepStartHour, settings.sleepEndHour
                                    )
                                } else {
                                    AlarmScheduler.cancelWaterReminder(context)
                                }
                                WaterWidgetProvider.updateAll(context)
                            }
                        },
                        onUpdateSleepHours = { startH, endH ->
                            scope.launch {
                                app.preferences.setSleepHours(startH, endH)
                                AlarmScheduler.rescheduleAll(context)
                            }
                        },
                        onAddVital = { type, p, s, unit, note ->
                            scope.launch {
                                dao.insertVitalLog(
                                    VitalLogEntity(
                                        type = type,
                                        primaryValue = p,
                                        secondaryValue = s,
                                        unit = unit,
                                        note = note,
                                        dateStr = todayStr
                                    )
                                )
                                hcManager.writeVital(type, p, s)
                            }
                        }
                    )

                    4 -> SettingsScreen(
                        settings = settings,
                        hcSummary = hcSummary,
                        onSetThemeMode = { scope.launch { app.preferences.setThemeMode(it) } },
                        onSetGlassEffect = { scope.launch { app.preferences.setGlassEffect(it) } },
                        onSetLanguage = { scope.launch { app.preferences.setLanguage(it) } },
                        onSetSeniorText = { scope.launch { app.preferences.setSeniorLargeText(it) } },
                        onConnectHealthConnect = {
                            if (hcManager.isAvailable()) {
                                hcPermissionLauncher.launch(hcManager.permissions)
                            } else {
                                Toast.makeText(context, "Health Connect is not available on this device", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onRefreshHealthConnect = {
                            scope.launch {
                                hcSummary = hcManager.getSummary()
                                Toast.makeText(context, "Synced with Google Health Connect", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onRescheduleAlarms = {
                            scope.launch { AlarmScheduler.rescheduleAll(context) }
                        }
                    )
                }
            }

            // Floating Liquid-Glass Navigation Bar
            FloatingGlassBottomBar(
                items = tabs,
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    if (showAddMedSheet) {
        AddMedicineSheet(
            strings = strings,
            onDismiss = { showAddMedSheet = false },
            onSaveAll = { meds ->
                scope.launch {
                    for (med in meds) {
                        val newId = dao.insertMedicine(med)
                        val saved = med.copy(id = newId)
                        dao.insertCustomLearned(
                            CustomLearnedMedicineEntity(
                                name = saved.name,
                                salt = saved.salt,
                                usage = saved.usage,
                                category = saved.category,
                                formType = saved.formType,
                                stripCount = saved.totalTablets
                            )
                        )
                        AlarmScheduler.scheduleMedicineAlarms(context, saved)
                    }
                    UpNextWidgetProvider.updateAll(context)
                    showAddMedSheet = false
                    Toast.makeText(
                        context,
                        "Saved ${meds.size} medicine${if (meds.size == 1) "" else "s"} & activated alarms!",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    // First-Launch Play Store Health Disclaimer
    if (!settings.disclaimerAccepted) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Welcome to Care+") },
            text = {
                Text("Care+ helps you track medicines, water, yoga, and vitals 100% offline with optional Google Health Connect sync. Auto-detected medicine names and usages are for personal reference only—always follow your doctor's prescription.")
            },
            confirmButton = {
                TextButton(onClick = { scope.launch { app.preferences.acceptDisclaimer() } }) {
                    Text("Accept & Continue", color = CareEmerald, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
