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
            } catch (_: Exception) {}
        }
    }

    fun isCompleted(stage: String) = completed.contains(stage)
    fun markCompleted(stage: String) { completed.add(stage); failed.remove(stage); skipped.remove(stage); persist() }
    fun markFailed(stage: String) { failed.add(stage); persist() }
    fun markSkipped(stage: String, reason: String, intentional: Boolean = false) {
        skipped[stage] = if (intentional) "intentional:$reason" else "degraded:$reason"
        persist()
    }
    fun completedStages() = completed.toList()
    fun failedStages() = failed.toList()
    fun skippedStages() = skipped.keys.toList()
    fun skippedReasons() = skipped.toMap()

    private fun persist() {
        val obj = buildJsonObject {
            put("completed", JsonArray(completed.map { JsonPrimitive(it) }))
            put("failed", JsonArray(failed.map { JsonPrimitive(it) }))
            put("skipped", buildJsonObject { skipped.forEach { (k, v) -> put(k, v) } })
            inputApk?.let { put("inputApk", it) }
            outputRoot?.let { put("outputRoot", it) }
        }
        stateFile.writeText(json.encodeToString(JsonObject.serializer(), obj))
    }
}
