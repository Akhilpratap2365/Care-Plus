package com.careplus.wellness.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.careplus.wellness.data.AppLanguage
import com.careplus.wellness.data.CarePlusDatabase
import com.careplus.wellness.data.MedicineEntity
import com.careplus.wellness.data.ThemeMode
import com.careplus.wellness.data.UserSettings
import com.careplus.wellness.health.HealthConnectSummary
import com.careplus.wellness.ui.components.ShadowGlassCard
import com.careplus.wellness.ui.components.WobblyPillButton
import com.careplus.wellness.ui.theme.CareCyan
import com.careplus.wellness.ui.theme.CareEmerald
import com.careplus.wellness.ui.theme.CareMint
import com.careplus.wellness.ui.theme.LocalCarePalette
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

@Composable
fun SettingsScreen(
    settings: UserSettings,
    hcSummary: HealthConnectSummary,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetGlassEffect: (Boolean) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetSeniorText: (Boolean) -> Unit,
    onConnectHealthConnect: () -> Unit,
    onRefreshHealthConnect: () -> Unit,
    onRescheduleAlarms: () -> Unit
) {
    val palette = LocalCarePalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gson = Gson()

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val meds = CarePlusDatabase.getInstance(context).dao().getAllMedicines()
                    val json = gson.toJson(meds)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Offline backup saved (${meds.size} prescriptions)", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use {
                        BufferedReader(InputStreamReader(it)).readText()
                    } ?: return@runCatching
                    val type = object : TypeToken<List<MedicineEntity>>() {}.type
                    val meds: List<MedicineEntity> = gson.fromJson(text, type) ?: emptyList()
                    val dao = CarePlusDatabase.getInstance(context).dao()
                    meds.forEach { dao.insertMedicine(it.copy(id = 0L)) }
                    onRescheduleAlarms()
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Restored ${meds.size} prescriptions!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Settings",
                color = palette.primaryText,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        // Theme & Shadow Glass UI
        item {
            ShadowGlassCard {
                Text("Appearance & Glass UI", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Text("Theme Mode (Dark Mode uses pitch-black AMOLED)", color = palette.secondaryText, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ThemeMode.SYSTEM to "System",
                        ThemeMode.DARK to "Dark Mode",
                        ThemeMode.LIGHT to "Light Mode"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Shadow Glass Effect", color = palette.primaryText, fontWeight = FontWeight.SemiBold)
                        Text("Translucent frosted cards & ambient glow (ON by default)", color = palette.secondaryText, fontSize = 12.sp)
                    }
                    Switch(
                        checked = settings.glassEffectEnabled,
                        onCheckedChange = onSetGlassEffect,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CareEmerald)
                    )
                }
            }
        }

        // Google Health Connect
        item {
            ShadowGlassCard(accentTint = CareCyan) {
                Text("Google Health Connect", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(4.dp))
                val statusText = when {
                    !hcSummary.available -> "Install or enable Health Connect on your device to sync."
                    hcSummary.connected -> "Connected ✓ • Syncing Water, Yoga, Vitals, Steps & Sleep"
                    else -> "Available • Tap below to grant read/write sync permissions."
                }
                Text(statusText, color = if (hcSummary.connected) CareMint else palette.secondaryText, fontSize = 12.5.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WobblyPillButton(
                        text = if (hcSummary.connected) "Sync Now" else "Connect Health Connect",
                        icon = Icons.Rounded.Favorite,
                        containerColor = CareCyan,
                        contentColor = Color.Black,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (hcSummary.connected) onRefreshHealthConnect() else onConnectHealthConnect()
                        }
                    )
                }
            }
        }

        // Accessibility & Language
        item {
            ShadowGlassCard {
                Text("Language & Accessibility", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.language == AppLanguage.EN,
                        onClick = { onSetLanguage(AppLanguage.EN) },
                        label = { Text("English") }
                    )
                    FilterChip(
                        selected = settings.language == AppLanguage.HI,
                        onClick = { onSetLanguage(AppLanguage.HI) },
                        label = { Text("हिन्दी (Hindi)") }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Senior-Friendly Large Text", color = palette.primaryText, fontWeight = FontWeight.SemiBold)
                        Text("Increases font size across Care+ for easy readability", color = palette.secondaryText, fontSize = 12.sp)
                    }
                    Switch(
                        checked = settings.seniorLargeText,
                        onCheckedChange = onSetSeniorText,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = CareEmerald)
                    )
                }
            }
        }

        // Reliable Background Alarm Permissions
        item {
            ShadowGlassCard {
                Text("Background Alarm Reliability", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Allow Exact Alarms and Full-Screen Alerts so medicine reminders ring reliably even when Care+ is closed.",
                    color = palette.secondaryText,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WobblyPillButton(
                        text = "Exact Alarms",
                        icon = Icons.Rounded.Security,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    })
                                }
                            } else {
                                Toast.makeText(context, "Exact alarms enabled by default on your Android version", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    WobblyPillButton(
                        text = "Full-Screen",
                        containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                        contentColor = palette.primaryText,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    })
                                }
                            } else {
                                Toast.makeText(context, "Full-screen alerts enabled by default", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }

        // Offline Local JSON Backup & Restore
        item {
            ShadowGlassCard {
                Text("Offline Backup & Restore", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WobblyPillButton(
                        text = "Export JSON",
                        icon = Icons.Rounded.Backup,
                        modifier = Modifier.weight(1f),
                        onClick = { exportBackupLauncher.launch("careplus_backup.json") }
                    )
                    WobblyPillButton(
                        text = "Restore JSON",
                        icon = Icons.Rounded.Restore,
                        containerColor = if (palette.isDark) Color(0x28FFFFFF) else Color(0xFFE0F2FE),
                        contentColor = palette.primaryText,
                        modifier = Modifier.weight(1f),
                        onClick = { importBackupLauncher.launch(arrayOf("application/json")) }
                    )
                }
            }
        }

        // Play Store Medical Disclaimer
        item {
            ShadowGlassCard {
                Text("About Care+ & Disclaimer", color = palette.primaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Care+ v1.0.0 is an offline-first personal medication reminder, yoga timer, and wellness tracker. Offline camera scan results and usage notes are for personal reference only and do not replace professional medical advice or your doctor's prescription.",
                    color = palette.secondaryText,
                    fontSize = 12.sp
                )
            }
        }
    }
}
