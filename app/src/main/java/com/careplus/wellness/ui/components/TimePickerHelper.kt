package com.careplus.wellness.ui.components

import android.app.TimePickerDialog
import android.content.Context
import java.util.Locale

fun formatTo12Hour(time24: String): String {
    val parts = time24.trim().split(":")
    val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
    val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    val amPm = if (h < 12) "AM" else "PM"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return String.format(Locale.US, "%d:%02d %s", h12, m, amPm)
}

fun formatHourTo12(hour24: Int): String = formatTo12Hour(String.format(Locale.US, "%02d:00", hour24.coerceIn(0, 23)))

fun openNativeTimePicker(
    context: Context,
    initialTime24: String,
    onTimePicked: (String) -> Unit
) {
    val parts = initialTime24.trim().split(":")
    val initH = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
    val initM = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    TimePickerDialog(
        context,
        { _, hourOfDay, minute ->
            onTimePicked(String.format(Locale.US, "%02d:%02d", hourOfDay, minute))
        },
        initH,
        initM,
        false
    ).show()
}
