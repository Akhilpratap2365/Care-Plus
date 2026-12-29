package com.careplus.wellness.ml

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.careplus.wellness.data.CarePlusDatabase
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.exp
import kotlin.math.sqrt

data class CatalogMedicine(
    val name: String = "",
    val aliases: List<String> = emptyList(),
    val salt: String = "",
    val category: String = "General",
    val usage: String = "",
    val form: String = "TABLET",
    val stripCount: Int = 10
)

data class ClassifierModel(
    val version: Int = 1,
    val valAccuracy: Double = 0.0,
    val categories: List<String> = emptyList(),
    val categoryDefaultUsage: Map<String, String> = emptyMap(),
    val bias: List<Double> = emptyList(),
    val weights: Map<String, Map<String, Double>> = emptyMap()
)

data class MedicineRecognitionResult(
    val rawOcrText: String,
    val detectedName: String,
    val detectedSalt: String,
    val detectedUsage: String,
    val detectedCategory: String,
    val detectedForm: String, // TABLET, CAPSULE, SYRUP, DROPS, CREAM, INHALER
    val shouldTrackStock: Boolean,
    val suggestedTabletCount: Int,
    val confidence: Float
)

class OfflineMedicineRecognizer(private val context: Context) {
    private val gson = Gson()
    private var catalogCache: List<CatalogMedicine>? = null
    private var modelCache: ClassifierModel? = null

    private fun loadCatalog(): List<CatalogMedicine> {
        catalogCache?.let { return it }
        return runCatching {
            context.assets.open("medicine_catalog.json").use { stream ->
                val type = object : TypeToken<List<CatalogMedicine>>() {}.type
                gson.fromJson<List<CatalogMedicine>>(InputStreamReader(stream), type) ?: emptyList()
            }
        }.getOrDefault(emptyList()).also { catalogCache = it }
    }

    private fun loadModel(): ClassifierModel {
        modelCache?.let { return it }
        return runCatching {
            context.assets.open("medicine_classifier_model.json").use { stream ->
                gson.fromJson(InputStreamReader(stream), ClassifierModel::class.java) ?: ClassifierModel()
            }
        }.getOrDefault(ClassifierModel()).also { modelCache = it }
    }

    suspend fun recognizeFromUri(uri: Uri): MedicineRecognitionResult = withContext(Dispatchers.IO) {
        val image = InputImage.fromFilePath(context, uri)
        val rawText = runOfflineOcr(image)
        analyzeExtractedText(rawText)
    }

    suspend fun recognizeFromBitmap(bitmap: Bitmap): MedicineRecognitionResult = withContext(Dispatchers.IO) {
        val image = InputImage.fromBitmap(bitmap, 0)
        val rawText = runOfflineOcr(image)
        analyzeExtractedText(rawText)
    }

    private suspend fun runOfflineOcr(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    recognizer.close()
                    if (cont.isActive) cont.resume(visionText.text ?: "")
                }
                .addOnFailureListener { e ->
                    recognizer.close()
                    if (cont.isActive) cont.resumeWithException(e)
                }
        }

    suspend fun analyzeExtractedText(rawText: String): MedicineRecognitionResult = withContext(Dispatchers.IO) {
        val normalized = normalizeText(rawText)
        val detectedForm = detectDosageForm(normalized)
        val parsedCount = extractStripCount(normalized)

        // Stage 1: Check user's locally learned medicines first
        val learned = CarePlusDatabase.getInstance(context).dao().getAllCustomLearned()
        for (item in learned) {
            val key = normalizeText(item.name)
            if (key.length >= 3 && normalized.contains(key)) {
                val form = if (detectedForm != "UNKNOWN") detectedForm else item.formType
                val trackStock = form == "TABLET" || form == "CAPSULE"
                return@withContext MedicineRecognitionResult(
                    rawOcrText = rawText,
                    detectedName = item.name,
                    detectedSalt = item.salt,
                    detectedUsage = item.usage,
                    detectedCategory = item.category,
                    detectedForm = form,
                    shouldTrackStock = trackStock,
                    suggestedTabletCount = if (trackStock) (parsedCount ?: item.stripCount.coerceAtLeast(1)) else 0,
                    confidence = 0.96f
                )
            }
        }

        // Stage 2: Exact & fuzzy match against bundled offline Indian + Global catalog
        val catalog = loadCatalog()
        var bestCatalog: CatalogMedicine? = null
        var bestScore = 0.0

        val tokens = normalized.split(" ").filter { it.length >= 3 }.toSet()
        for (entry in catalog) {
            var score = 0.0
            val nameNorm = normalizeText(entry.name)
            val saltNorm = normalizeText(entry.salt)

            if (nameNorm.length >= 3 && normalized.contains(nameNorm)) score += 4.5
            for (alias in entry.aliases) {
                val aNorm = normalizeText(alias)
                if (aNorm.length >= 3 && normalized.contains(aNorm)) {
                    score += 4.0
                    break
                }
                // Fuzzy match against individual OCR tokens for glare/typo resilience
                for (tok in tokens) {
                    if (aNorm.length >= 4 && tok.length >= 4 && levenshtein(aNorm, tok) <= 1) {
                        score += 2.8
                        break
                    }
                }
            }
            val saltWords = saltNorm.split(" ").filter { it.length >= 5 }
            for (sw in saltWords) {
                if (normalized.contains(sw)) {
                    score += 3.0
                } else if (tokens.any { levenshtein(sw, it) <= 1 }) {
                    score += 2.2
                }
            }
            if (score > bestScore) {
                bestScore = score
                bestCatalog = entry
            }
        }

        if (bestCatalog != null && bestScore >= 2.2) {
            val finalForm = if (detectedForm != "UNKNOWN") detectedForm else bestCatalog.form
            val trackStock = finalForm == "TABLET" || finalForm == "CAPSULE"
            val count = if (trackStock) (parsedCount ?: bestCatalog.stripCount.coerceAtLeast(10)) else 0
            return@withContext MedicineRecognitionResult(
                rawOcrText = rawText,
                detectedName = bestCatalog.name,
                detectedSalt = bestCatalog.salt,
                detectedUsage = bestCatalog.usage,
                detectedCategory = bestCatalog.category,
                detectedForm = finalForm,
                shouldTrackStock = trackStock,
                suggestedTabletCount = count,
                confidence = (bestScore / 5.0).coerceIn(0.65, 0.98).toFloat()
            )
        }

        // Stage 3: Trained Offline Softmax Neural Classifier (handles unseen/local brands)
        val model = loadModel()
        val (predCat, prob) = classifyWithNeuralModel(normalized, model)
        val guessedName = extractBestTitleLine(rawText)
        val finalForm = if (detectedForm != "UNKNOWN") detectedForm else "TABLET"
        val trackStock = finalForm == "TABLET" || finalForm == "CAPSULE"

        MedicineRecognitionResult(
            rawOcrText = rawText,
            detectedName = guessedName,
            detectedSalt = "",
            detectedUsage = model.categoryDefaultUsage[predCat]
                ?: "Personal medicine schedule (confirm usage with your prescription)",
            detectedCategory = predCat,
            detectedForm = finalForm,
            shouldTrackStock = trackStock,
            suggestedTabletCount = if (trackStock) (parsedCount ?: 10) else 0,
            confidence = prob.toFloat().coerceIn(0.35f, 0.92f)
        )
    }

    private fun classifyWithNeuralModel(normalized: String, model: ClassifierModel): Pair<String, Double> {
        if (model.categories.isEmpty() || model.bias.isEmpty()) {
            return "General" to 0.5
        }
        val feats = HashMap<String, Double>()
        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        for (t in tokens) {
            if (t.length >= 2) {
                val key = "w:$t"
                feats[key] = (feats[key] ?: 0.0) + 1.0
            }
            val padded = "^$t$"
            for (n in intArrayOf(3, 4)) {
                if (padded.length >= n) {
                    for (i in 0..(padded.length - n)) {
                        val key = "c:${padded.substring(i, i + n)}"
                        feats[key] = (feats[key] ?: 0.0) + 0.6
                    }
                }
            }
        }
        val norm = sqrt(feats.values.sumOf { it * it })
        if (norm > 0.0) {
            for ((k, v) in feats) feats[k] = v / norm
        }

        val numClasses = model.categories.size
        val logits = DoubleArray(numClasses) { idx -> model.bias.getOrElse(idx) { 0.0 } }
        for ((feat, value) in feats) {
            val row = model.weights[feat] ?: continue
            for ((classIdxStr, weight) in row) {
                val ci = classIdxStr.toIntOrNull() ?: continue
                if (ci in 0 until numClasses) {
                    logits[ci] += value * weight
                }
            }
        }

        val maxLogit = logits.maxOrNull() ?: 0.0
        val exps = DoubleArray(numClasses) { exp(logits[it] - maxLogit) }
        val sumExp = exps.sum().coerceAtLeast(1e-9)
        var bestIdx = 0
        var bestProb = 0.0
        for (i in 0 until numClasses) {
            val p = exps[i] / sumExp
            if (p > bestProb) {
                bestProb = p
                bestIdx = i
            }
        }
        return model.categories[bestIdx] to bestProb
    }

    private fun detectDosageForm(normalized: String): String {
        return when {
            Regex("\\b(syrup|suspension|oral liquid|elixir|solution|tonic|ml|100ml|60ml|200ml|shake well)\\b").containsMatchIn(normalized) -> "SYRUP"
            Regex("\\b(eye drop|ear drop|nasal drop|nasal spray|drops|ophthalmic|sterile solution)\\b").containsMatchIn(normalized) -> "DROPS"
            Regex("\\b(ointment|cream|gel|lotion|balm|external use|topical)\\b").containsMatchIn(normalized) -> "CREAM"
            Regex("\\b(inhaler|mdi|rotacaps|respules|nebuliser|inhalation|puff)\\b").containsMatchIn(normalized) -> "INHALER"
            Regex("\\b(capsule|capsules|cap|caps|softgel)\\b").containsMatchIn(normalized) -> "CAPSULE"
            Regex("\\b(tablet|tablets|tab|tabs|film coated|chewable|dispersible|ip)\\b").containsMatchIn(normalized) -> "TABLET"
            else -> "UNKNOWN"
        }
    }

    private fun extractStripCount(normalized: String): Int? {
        val patterns = listOf(
            Regex("\\b(\\d{1,3})\\s*(?:tablets|tablet|tabs|tab|capsules|capsule|caps|cap|softgels)\\b"),
            Regex("\\b1\\s*[x×]\\s*(\\d{1,2})\\b"),
            Regex("\\b(\\d{1,2})\\s*[x×]\\s*1\\b")
        )
        for (p in patterns) {
            val m = p.find(normalized)
            val count = m?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (count != null && count in 1..120) return count
        }
        return null
    }

    private fun extractBestTitleLine(rawText: String): String {
        val ignore = setOf("rx", "ip", "bp", "usp", "mrp", "mfg", "exp", "batch", "store", "keep", "dosage", "schedule", "warning")
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.length in 3..34 }
            .filterNot { line ->
                val low = line.lowercase()
                ignore.any { low.startsWith(it) } || low.all { !it.isLetter() }
            }
        return lines.firstOrNull() ?: "Scanned Medicine"
    }

    private fun normalizeText(text: String): String {
        return text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            System.arraycopy(curr, 0, prev, 0, b.length + 1)
        }
        return prev[b.length]
    }
}
