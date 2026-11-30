package unitime.workspace

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

class StateManager(private val stateFile: Path) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val completed = linkedSetOf<String>()
    private val failed = linkedSetOf<String>()
    private val skipped = linkedMapOf<String, String>()
    private val stages = linkedMapOf<String, MutableMap<String, String>>()

    var inputApk: String? = null
    var outputRoot: String? = null

    fun load() {
        if (stateFile.exists()) {
            try {
                val obj = json.parseToJsonElement(stateFile.readText()).let { it as? JsonObject } ?: return
                (obj["completed"] as? JsonArray)?.forEach { completed.add(it.toString().trim('"')) }
                (obj["failed"] as? JsonArray)?.forEach { failed.add(it.toString().trim('"')) }
                (obj["skipped"] as? JsonObject)?.forEach { (k, v) -> skipped[k] = v.toString().trim('"') }
                inputApk = (obj["inputApk"] as? JsonPrimitive)?.content
                outputRoot = (obj["outputRoot"] as? JsonPrimitive)?.content
                (obj["stages"] as? JsonObject)?.forEach { (k, v) ->
                    val m = mutableMapOf<String, String>()
                    (v as? JsonObject)?.forEach { (kk, vv) -> m[kk] = vv.toString().trim('"') }
                    stages[k] = m
                }
            } catch (_: Exception) {}
        }
    }

    fun isCompleted(stage: String) = completed.contains(stage)

    fun markStageStarted(stage: String) {
        val m = stages.getOrPut(stage) { mutableMapOf() }
        m["status"] = "running"
        m["startedAt"] = java.time.Instant.now().toString()
        persist()
    }

    fun markStageCompleted(stage: String) {
        val m = stages.getOrPut(stage) { mutableMapOf() }
        val started = m["startedAt"]
        m["status"] = "completed"
        m["completedAt"] = java.time.Instant.now().toString()
        if (started != null) {
            try {
                val dur = java.time.Duration.between(java.time.Instant.parse(started), java.time.Instant.now()).toMillis()
                m["durationMs"] = dur.toString()
            } catch (_: Exception) {}
        }
        completed.add(stage); failed.remove(stage); skipped.remove(stage)
        persist()
    }

    fun markStageFailed(stage: String, error: String? = null) {
        val m = stages.getOrPut(stage) { mutableMapOf() }
        m["status"] = "failed"
        m["completedAt"] = java.time.Instant.now().toString()
        error?.let { m["error"] = it }
        failed.add(stage)
        persist()
    }

    fun markStageSkipped(stage: String, reason: String, intentional: Boolean = false) {
        val m = stages.getOrPut(stage) { mutableMapOf() }
        m["status"] = "skipped"
        m["skipReason"] = reason
        m["skipClassification"] = if (intentional) "intentional" else "degraded"
        skipped[stage] = if (intentional) "intentional:$reason" else "degraded:$reason"
        persist()
    }

    fun markCompleted(stage: String) { markStageCompleted(stage) }
    fun markFailed(stage: String) { markStageFailed(stage) }
    fun markSkipped(stage: String, reason: String, intentional: Boolean = false) { markStageSkipped(stage, reason, intentional) }

    fun completedStages() = completed.toList()
    fun failedStages() = failed.toList()
    fun skippedStages() = skipped.keys.toList()
    fun skippedReasons() = skipped.toMap()
    fun stageInfo(stage: String): Map<String, String>? = stages[stage]?.toMap()

    private fun persist() {
        val obj = buildJsonObject {
            put("completed", JsonArray(completed.map { JsonPrimitive(it) }))
            put("failed", JsonArray(failed.map { JsonPrimitive(it) }))
            put("skipped", buildJsonObject { skipped.forEach { (k, v) -> put(k, v) } })
            put("stages", buildJsonObject {
                stages.forEach { (k, v) ->
                    put(k, buildJsonObject { v.forEach { (kk, vv) -> put(kk, vv) } })
                }
            })
            inputApk?.let { put("inputApk", it) }
            outputRoot?.let { put("outputRoot", it) }
        }
        stateFile.writeText(json.encodeToString(JsonObject.serializer(), obj))
    }
}
