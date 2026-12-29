package com.careplus.wellness.health

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

class StepCounterManager(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val prefs = context.getSharedPreferences("careplus_steps", Context.MODE_PRIVATE)

    private val _todaySteps = MutableStateFlow(prefs.getInt("last_today_steps", 0))
    val todaySteps: StateFlow<Int> = _todaySteps

    fun start() {
        stepSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        val totalSinceBoot = event.values.firstOrNull()?.toInt() ?: return
        val today = LocalDate.now().toString()
        val savedDay = prefs.getString("step_day", "")
        var baseline = prefs.getInt("step_baseline", -1)

        if (savedDay != today || baseline < 0 || totalSinceBoot < baseline) {
            baseline = totalSinceBoot
            prefs.edit()
                .putString("step_day", today)
                .putInt("step_baseline", baseline)
                .apply()
        }
        val todayCount = (totalSinceBoot - baseline).coerceAtLeast(0)
        prefs.edit().putInt("last_today_steps", todayCount).apply()
        _todaySteps.value = todayCount
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
