package com.careplus.wellness.health

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.careplus.wellness.data.CarePlusDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object DoctorPdfExporter {
    suspend fun exportAndShare(context: Context): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val db = CarePlusDatabase.getInstance(context)
            val medicines = db.dao().getAllMedicines()
            val logs = db.dao().getAllDoseLogs().take(30)
            val vitals = db.dao().getAllVitalLogs().take(20)

            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.rgb(13, 148, 136)
                textSize = 20f
                isFakeBoldText = true
            }
            val headerPaint = Paint().apply {
                color = Color.rgb(17, 24, 39)
                textSize = 14f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(55, 65, 81)
                textSize = 11f
            }
            val mutedPaint = Paint().apply {
                color = Color.rgb(107, 114, 128)
                textSize = 9.5f
            }

            var y = 48f
            canvas.drawText("Care+ Doctor Visit Health Summary", 40f, y, titlePaint)
            y += 18f
            canvas.drawText(
                "Generated on ${LocalDate.now().format(DateTimeFormatter.ISO_DATE)} • Personal wellness & adherence log",
                40f, y, mutedPaint
            )

            y += 30f
            canvas.drawText("Active & Paused Prescriptions (${medicines.size})", 40f, y, headerPaint)
            y += 18f
            if (medicines.isEmpty()) {
                canvas.drawText("No prescriptions recorded yet.", 40f, y, bodyPaint)
                y += 16f
            } else {
                for (med in medicines.take(12)) {
                    val status = if (med.isPaused) "[PAUSED]" else "[ACTIVE]"
                    val sched = if (med.scheduleType == "WEEKLY") "Weekly (${med.weeklyDaysCsv})" else "Daily"
                    val stock = if (med.trackStock) " | Stock: ${med.tabletsRemaining}" else " | ${med.formType}"
                    canvas.drawText("• ${med.name} $status — $sched @ ${med.timesCsv}$stock", 44f, y, bodyPaint)
                    y += 15f
                    if (med.usage.isNotBlank()) {
                        canvas.drawText("   Usage: ${med.usage.take(78)}", 44f, y, mutedPaint)
                        y += 13f
                    }
                    if (y > 760f) break
                }
            }

            y += 18f
            if (y < 720f) {
                val takenCount = logs.count { it.status == "TAKEN" }
                val adherencePct = if (logs.isEmpty()) 100 else (takenCount * 100 / logs.size)
                canvas.drawText("Recent Medication Adherence: $adherencePct% ($takenCount / ${logs.size} logged doses)", 40f, y, headerPaint)
                y += 24f
            }

            if (y < 720f) {
                canvas.drawText("Recent Vitals Log", 40f, y, headerPaint)
                y += 18f
                if (vitals.isEmpty()) {
                    canvas.drawText("No vitals logged yet.", 40f, y, bodyPaint)
                } else {
                    for (v in vitals.take(12)) {
                        val valStr = if (v.secondaryValue != null) {
                            "${v.primaryValue.toInt()}/${v.secondaryValue.toInt()} ${v.unit}"
                        } else {
                            "${v.primaryValue} ${v.unit}"
                        }
                        canvas.drawText("• ${v.dateStr} — ${v.type}: $valStr ${v.note}", 44f, y, bodyPaint)
                        y += 15f
                        if (y > 790f) break
                    }
                }
            }

            canvas.drawText(
                "Note: Care+ is a personal health tracker and not a medical diagnosis tool.",
                40f, 820f, mutedPaint
            )
            doc.finishPage(page)

            val outDir = File(context.cacheDir, "reports").apply { mkdirs() }
            val pdfFile = File(outDir, "CarePlus_Health_Report_${LocalDate.now()}.pdf")
            FileOutputStream(pdfFile).use { doc.writeTo(it) }
            doc.close()

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Care+ Health Summary Report")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Care+ Report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }
}
