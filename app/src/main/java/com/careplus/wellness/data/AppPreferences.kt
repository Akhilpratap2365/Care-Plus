package com.careplus.wellness.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "careplus_settings")

enum class ThemeMode { SYSTEM, DARK, LIGHT }
enum class AppLanguage { EN, HI }

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val glassEffectEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.EN,
    val seniorLargeText: Boolean = false,
    val waterGoalMl: Int = 2500,
    val waterIntervalMinutes: Int = 90,
    val waterRemindersEnabled: Boolean = true,
    val sleepStartHour: Int = 22,
    val sleepEndHour: Int = 7,
    val stepGoal: Int = 8000,
    val yogaReminderEnabled: Boolean = true,
    val yogaReminderTime: String = "07:00",
    val disclaimerAccepted: Boolean = false,
    val healthConnectEnabled: Boolean = false
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GLASS_EFFECT = booleanPreferencesKey("glass_effect")
        val LANGUAGE = stringPreferencesKey("language")
        val SENIOR_TEXT = booleanPreferencesKey("senior_text")
        val WATER_GOAL = intPreferencesKey("water_goal_ml")
        val WATER_INTERVAL = intPreferencesKey("water_interval_min")
        val WATER_REMINDERS = booleanPreferencesKey("water_reminders")
        val SLEEP_START = intPreferencesKey("sleep_start_hour")
        val SLEEP_END = intPreferencesKey("sleep_end_hour")
        val STEP_GOAL = intPreferencesKey("step_goal")
        val YOGA_REMINDER = booleanPreferencesKey("yoga_reminder")
        val YOGA_TIME = stringPreferencesKey("yoga_time")
        val DISCLAIMER = booleanPreferencesKey("disclaimer_accepted")
        val HEALTH_CONNECT = booleanPreferencesKey("health_connect_enabled")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            glassEffectEnabled = prefs[Keys.GLASS_EFFECT] ?: true,
            language = runCatching {
                AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: AppLanguage.EN.name)
            }.getOrDefault(AppLanguage.EN),
            seniorLargeText = prefs[Keys.SENIOR_TEXT] ?: false,
            waterGoalMl = prefs[Keys.WATER_GOAL] ?: 2500,
            waterIntervalMinutes = prefs[Keys.WATER_INTERVAL] ?: 90,
            waterRemindersEnabled = prefs[Keys.WATER_REMINDERS] ?: true,
            sleepStartHour = prefs[Keys.SLEEP_START] ?: 22,
            sleepEndHour = prefs[Keys.SLEEP_END] ?: 7,
            stepGoal = prefs[Keys.STEP_GOAL] ?: 8000,
            yogaReminderEnabled = prefs[Keys.YOGA_REMINDER] ?: true,
            yogaReminderTime = prefs[Keys.YOGA_TIME] ?: "07:00",
            disclaimerAccepted = prefs[Keys.DISCLAIMER] ?: false,
            healthConnectEnabled = prefs[Keys.HEALTH_CONNECT] ?: false
        )
    }

    suspend fun getSnapshot(): UserSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setGlassEffect(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GLASS_EFFECT] = enabled }
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang.name }
    }

    suspend fun setSeniorLargeText(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SENIOR_TEXT] = enabled }
    }

    suspend fun setWaterGoal(ml: Int) {
        context.dataStore.edit { it[Keys.WATER_GOAL] = ml.coerceIn(1000, 6000) }
    }

    suspend fun setWaterInterval(minutes: Int) {
        context.dataStore.edit { it[Keys.WATER_INTERVAL] = minutes.coerceIn(30, 240) }
    }

    suspend fun setWaterReminders(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WATER_REMINDERS] = enabled }
    }

    suspend fun setSleepHours(startHour: Int, endHour: Int) {
        context.dataStore.edit {
            it[Keys.SLEEP_START] = startHour.coerceIn(0, 23)
            it[Keys.SLEEP_END] = endHour.coerceIn(0, 23)
        }
    }

    suspend fun setStepGoal(goal: Int) {
        context.dataStore.edit { it[Keys.STEP_GOAL] = goal.coerceIn(1000, 30000) }
    }

    suspend fun setYogaReminder(enabled: Boolean, time: String) {
        context.dataStore.edit {
            it[Keys.YOGA_REMINDER] = enabled
            it[Keys.YOGA_TIME] = time
        }
    }

    suspend fun acceptDisclaimer() {
        context.dataStore.edit { it[Keys.DISCLAIMER] = true }
    }

    suspend fun setHealthConnectEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HEALTH_CONNECT] = enabled }
    }
}
