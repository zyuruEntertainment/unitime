package unitime.workspace

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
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

    fun load() {
        if (stateFile.exists()) {
            try {
                val obj = json.parseToJsonElement(stateFile.readText()).let { it as? JsonObject } ?: return
                (obj["completed"] as? kotlinx.serialization.json.JsonArray)?.forEach { completed.add(it.toString().trim('"')) }
                (obj["failed"] as? kotlinx.serialization.json.JsonArray)?.forEach { failed.add(it.toString().trim('"')) }
            } catch (_: Exception) {}
        }
    }

    fun isCompleted(stage: String) = completed.contains(stage)
    fun markCompleted(stage: String) { completed.add(stage); failed.remove(stage); persist() }
    fun markFailed(stage: String) { failed.add(stage); persist() }
    fun completedStages() = completed.toList()
    fun failedStages() = failed.toList()

    private fun persist() {
        val obj = buildJsonObject {
            put("completed", kotlinx.serialization.json.JsonArray(completed.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            put("failed", kotlinx.serialization.json.JsonArray(failed.map { kotlinx.serialization.json.JsonPrimitive(it) }))
        }
        stateFile.writeText(json.encodeToString(JsonObject.serializer(), obj))
    }
}
