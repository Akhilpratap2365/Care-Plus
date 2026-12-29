package com.careplus.wellness.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.BloodGlucose
import androidx.health.connect.client.units.Mass
import androidx.health.connect.client.units.Percentage
import androidx.health.connect.client.units.Pressure
import androidx.health.connect.client.units.Volume
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class HealthConnectSummary(
    val available: Boolean,
    val connected: Boolean,
    val todaySteps: Long = 0L,
    val lastSleepMinutes: Long = 0L
)

class HealthConnectManager(private val context: Context) {
    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getWritePermission(StepsRecord::class),
        HealthPermission.getReadPermission(HydrationRecord::class),
        HealthPermission.getWritePermission(HydrationRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(BloodPressureRecord::class),
        HealthPermission.getWritePermission(BloodPressureRecord::class),
        HealthPermission.getReadPermission(BloodGlucoseRecord::class),
        HealthPermission.getWritePermission(BloodGlucoseRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getWritePermission(WeightRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getWritePermission(OxygenSaturationRecord::class)
    )

    fun isAvailable(): Boolean {
        return runCatching {
            HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
        }.getOrDefault(false)
    }

    private fun clientOrNull(): HealthConnectClient? {
        return if (isAvailable()) {
            runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
        } else null
    }

    suspend fun hasAllPermissions(): Boolean {
        val client = clientOrNull() ?: return false
        return runCatching {
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(permissions)
        }.getOrDefault(false)
    }

    suspend fun getSummary(): HealthConnectSummary {
        if (!isAvailable()) return HealthConnectSummary(available = false, connected = false)
        val client = clientOrNull() ?: return HealthConnectSummary(available = false, connected = false)
        val granted = runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        if (granted.isEmpty()) return HealthConnectSummary(available = true, connected = false)

        val zone = ZoneId.systemDefault()
        val startOfDay = LocalDate.now().atStartOfDay(zone).toInstant()
        val now = Instant.now()

        val steps = runCatching {
            val resp = client.readRecords(
                ReadRecordsRequest(
                    StepsRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now)
                )
            )
            resp.records.sumOf { it.count }
        }.getOrDefault(0L)

        val sleepMin = runCatching {
            val yesterday = now.minusSeconds(36 * 3600)
            val resp = client.readRecords(
                ReadRecordsRequest(
                    SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(yesterday, now)
                )
            )
            val last = resp.records.maxByOrNull { it.endTime }
            if (last != null) ((last.endTime.epochSecond - last.startTime.epochSecond) / 60L).coerceAtLeast(0L) else 0L
        }.getOrDefault(0L)

        return HealthConnectSummary(
            available = true,
            connected = true,
            todaySteps = steps,
            lastSleepMinutes = sleepMin
        )
    }

    suspend fun writeHydration(amountMl: Int) {
        val client = clientOrNull() ?: return
        runCatching {
            val now = Instant.now()
            val offset = ZoneId.systemDefault().rules.getOffset(now)
            val record = HydrationRecord(
                startTime = now.minusSeconds(30),
                startZoneOffset = offset,
                endTime = now,
                endZoneOffset = offset,
                volume = Volume.milliliters(amountMl.toDouble()),
                metadata = Metadata.manualEntry()
            )
            client.insertRecords(listOf(record))
        }
    }

    suspend fun writeYogaSession(title: String, durationSeconds: Int) {
        val client = clientOrNull() ?: return
        runCatching {
            val end = Instant.now()
            val start = end.minusSeconds(durationSeconds.toLong().coerceAtLeast(10L))
            val offset = ZoneId.systemDefault().rules.getOffset(end)
            val record = ExerciseSessionRecord(
                startTime = start,
                startZoneOffset = offset,
                endTime = end,
                endZoneOffset = offset,
                metadata = Metadata.manualEntry(),
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_YOGA,
                title = title
            )
            client.insertRecords(listOf(record))
        }
    }

    suspend fun writeVital(type: String, primary: Double, secondary: Double?) {
        val client = clientOrNull() ?: return
        runCatching {
            val now = Instant.now()
            val offset: ZoneOffset = ZoneId.systemDefault().rules.getOffset(now)
            val record = when (type) {
                "BP" -> BloodPressureRecord(
                    time = now,
                    zoneOffset = offset,
                    metadata = Metadata.manualEntry(),
                    systolic = Pressure.millimetersOfMercury(primary),
                    diastolic = Pressure.millimetersOfMercury(secondary ?: 80.0)
                )
                "SUGAR" -> BloodGlucoseRecord(
                    time = now,
                    zoneOffset = offset,
                    metadata = Metadata.manualEntry(),
                    level = BloodGlucose.milligramsPerDeciliter(primary)
                )
                "WEIGHT" -> WeightRecord(
                    time = now,
                    zoneOffset = offset,
                    metadata = Metadata.manualEntry(),
                    weight = Mass.kilograms(primary)
                )
                "SPO2" -> OxygenSaturationRecord(
                    time = now,
                    zoneOffset = offset,
                    metadata = Metadata.manualEntry(),
                    percentage = Percentage(primary.coerceIn(50.0, 100.0))
                )
                else -> null
            }
            if (record != null) client.insertRecords(listOf(record))
        }
    }
}
