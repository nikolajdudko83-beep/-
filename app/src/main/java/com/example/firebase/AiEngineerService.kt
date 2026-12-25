package com.example.firebase

import android.util.Log
import com.example.data.ConnectionType
import com.example.data.MaterialSpec
import com.example.data.MaterialsCatalog
import com.example.data.MechConnection
import com.example.data.MechPart
import com.example.data.MechProjectModel
import com.example.data.PartShape
import com.example.data.ProjectCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiEngineerService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiEngineerBlueprint(
    val project: MechProjectModel,
    val analysisRu: String,
    val materialsRationaleRu: String,
    val inspectionIssuesRu: List<String>,
    val autoFixesRu: List<String>,
)

class AiEngineerService {

    private val partShapesList = PartShape.entries.map { it.name }
    private val connTypesList = ConnectionType.entries.map { it.name }
    private val categoriesList = ProjectCategory.entries.map { it.name }

    private val blueprintSchema = Schema.obj(
        properties = mapOf(
            "projectName" to Schema.string(description = "Короткое инженерное название конструкции на русском"),
            "category" to Schema.enumeration(values = categoriesList, description = "Категория проекта"),
            "description" to Schema.string(description = "Краткое техническое описание на русском"),
            "analysis" to Schema.string(description = "Анализ задачи и архитектурная концепция на русском"),
            "materialsRationale" to Schema.string(description = "Обоснование выбора материалов на русском"),
            "inspectionIssues" to Schema.array(
                items = Schema.string(),
                description = "2-3 потенциальные инженерные неисправности, выявленные при проверке"
            ),
            "autoFixes" to Schema.array(
                items = Schema.string(),
                description = "2-3 автоматических исправления, внесённых в конструкцию"
            ),
            "parts" to Schema.array(
                description = "От 6 до 16 деталей в 3D-пространстве (координаты X,Z от -3.0 до 3.0, Y от 0.25 до 3.2)",
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(),
                        "name" to Schema.string(),
                        "shape" to Schema.enumeration(values = partShapesList),
                        "materialId" to Schema.string(description = "ID из списка доступных материалов"),
                        "px" to Schema.double(),
                        "py" to Schema.double(),
                        "pz" to Schema.double(),
                        "rx" to Schema.double(),
                        "ry" to Schema.double(),
                        "rz" to Schema.double(),
                        "sx" to Schema.double(),
                        "sy" to Schema.double(),
                        "sz" to Schema.double(),
                        "targetRpm" to Schema.double(),
                        "powerMw" to Schema.double(),
                        "pressureBar" to Schema.double(),
                    )
                )
            ),
            "connections" to Schema.array(
                description = "Связи между существующими id деталей",
                items = Schema.obj(
                    properties = mapOf(
                        "fromId" to Schema.string(),
                        "toId" to Schema.string(),
                        "type" to Schema.enumeration(values = connTypesList),
                    )
                )
            ),
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = blueprintSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = content {
                text(
                    "Ты — главный ИИ-инженер CAD-системы MECHLAB. Твоя задача — проектировать " +
                        "реалистичные, геометрически связные 3D-конструкции (двигатели, роботы, заводы, " +
                        "абстрактные безопасные электростанции, космические станции, турбины, насосы). " +
                        "Используй только безопасные игровые инженерные абстракции (без инструкций по созданию реального оружия или опасных веществ). " +
                        "Размещай детали логично в координатах X,Z ∈ [-2.8, 2.8], Y ∈ [0.25, 3.0], не накладывай их полностью друг на друга. " +
                        "Размеры sx, sy, sz ∈ [0.25, 3.6]. Всегда создавай полезные связи (WELD, SHAFT, WIRE, PIPE, HINGE, SENSOR_LINK) между деталями. " +
                        "Все тексты пиши на русском языке."
                )
            }
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateBlueprint(
        userPrompt: String,
        availableMaterials: List<MaterialSpec>,
        onPartialChars: (Int) -> Unit = {},
    ): AiEngineerBlueprint {
        val materialListText = availableMaterials.joinToString(", ") { "${it.id} (${it.name})" }
        val prompt = """
            Запрос пользователя: $userPrompt
            Доступные ID материалов: $materialListText
            Создай продуманную, детализированную 3D-конструкцию из 8-14 деталей, правильно расположенных и соединённых между собой.
            Проведи виртуальную проверку (inspectionIssues) и предложи авто-исправления (autoFixes).
        """.trimIndent()

        val rawJson = runWithFallback { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val txt = chunk.text.orEmpty()
                if (txt.isNotEmpty()) {
                    sb.append(txt)
                    onPartialChars(sb.length)
                }
            }
            sb.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("ИИ-инженер вернул пустой ответ. Попробуйте переформулировать запрос.")
        }

        val json = JSONObject(rawJson)
        val projectName = json.optString("projectName", "AI-Конструкция").take(100)
        val catRaw = json.optString("category", "AI_GENERATED")
        val cat = enumValues<ProjectCategory>().firstOrNull { it.name == catRaw } ?: ProjectCategory.AI_GENERATED
        val desc = json.optString("description", "").take(500)
        val analysis = json.optString("analysis", "Архитектура сформирована.")
        val matRationale = json.optString("materialsRationale", "Подобраны оптимальные сплавы.")

        val issuesArr = json.optJSONArray("inspectionIssues")
        val issues = buildList {
            if (issuesArr != null) {
                for (i in 0 until issuesArr.length()) add(issuesArr.optString(i))
            }
        }
        val fixesArr = json.optJSONArray("autoFixes")
        val fixes = buildList {
            if (fixesArr != null) {
                for (i in 0 until fixesArr.length()) add(fixesArr.optString(i))
            }
        }

        val partsArr = json.optJSONArray("parts")
            ?: throw IllegalStateException("Ответ ИИ не содержит списка деталей.")
        val validMatIds = MaterialsCatalog.all(availableMaterials).map { it.id }.toSet()

        val parts = mutableListOf<MechPart>()
        for (i in 0 until partsArr.length().coerceAtMost(48)) {
            val po = partsArr.optJSONObject(i) ?: continue
            val shapeRaw = po.optString("shape", "BOX")
            val shape = enumValues<PartShape>().firstOrNull { it.name == shapeRaw } ?: PartShape.BOX
            val rawMat = po.optString("materialId", "titanium_ti64")
            val matId = if (rawMat in validMatIds) rawMat else "titanium_ti64"
            val pid = po.optString("id", "ai_p_$i").ifBlank { "ai_p_$i" }
            parts += MechPart(
                id = pid,
                name = po.optString("name", shape.labelRu).take(64),
                shape = shape,
                materialId = matId,
                px = po.optDouble("px", 0.0).toFloat().coerceIn(-4f, 4f),
                py = po.optDouble("py", 0.8).toFloat().coerceIn(0.2f, 4.2f),
                pz = po.optDouble("pz", 0.0).toFloat().coerceIn(-4f, 4f),
                rx = po.optDouble("rx", 0.0).toFloat(),
                ry = po.optDouble("ry", 0.0).toFloat(),
                rz = po.optDouble("rz", 0.0).toFloat(),
                sx = po.optDouble("sx", 0.9).toFloat().coerceIn(0.22f, 4.5f),
                sy = po.optDouble("sy", 0.9).toFloat().coerceIn(0.22f, 4.5f),
                sz = po.optDouble("sz", 0.9).toFloat().coerceIn(0.22f, 4.5f),
                targetRpm = po.optDouble("targetRpm", 0.0).toFloat(),
                powerMw = po.optDouble("powerMw", 0.0).toFloat(),
                pressureBar = po.optDouble("pressureBar", 1.0).toFloat().coerceAtLeast(1f),
                spawnProgress = 0.05f,
            )
        }

        val partIds = parts.map { it.id }.toSet()
        val connsArr = json.optJSONArray("connections")
        val conns = mutableListOf<MechConnection>()
        if (connsArr != null) {
            for (i in 0 until connsArr.length().coerceAtMost(96)) {
                val co = connsArr.optJSONObject(i) ?: continue
                val f = co.optString("fromId")
                val t = co.optString("toId")
                if (f !in partIds || t !in partIds || f == t) continue
                val ctRaw = co.optString("type", "WELD")
                val ct = enumValues<ConnectionType>().firstOrNull { it.name == ctRaw } ?: ConnectionType.WELD
                conns += MechConnection("ai_c_$i", f, t, ct)
            }
        }

        return AiEngineerBlueprint(
            project = MechProjectModel(
                id = "ai_${System.currentTimeMillis()}",
                name = projectName,
                category = cat,
                description = desc,
                parts = parts,
                connections = conns,
                isBuiltIn = false,
            ),
            analysisRu = analysis,
            materialsRationaleRu = matRationale,
            inspectionIssuesRu = issues,
            autoFixesRu = fixes,
        )
    }
}
