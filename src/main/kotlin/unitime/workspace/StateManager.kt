package unitime.workspace

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

@Serializable
data class StageState(
    val name: String,
    val status: String = "pending",
    val startedAt: String? = null,
    val completedAt: String? = null,
    val durationMs: Long? = null,
    val skipReason: String? = null,
    val skipClassification: String? = null,
    val error: String? = null,
)

@Serializable
data class StateData(
    val completed: List<String> = emptyList(),
    val failed: List<String> = emptyList(),
    val skipped: Map<String, String> = emptyMap(),
    val stages: Map<String, StageState> = emptyMap(),
    val inputApk: String? = null,
    val outputRoot: String? = null,
    val inputApkSha256: String? = null,
)

class StateManager(private val stateFile: Path) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private var data = StateData()

    var inputApk: String? get() = data.inputApk; set(v) { data = data.copy(inputApk = v) }
    var outputRoot: String? get() = data.outputRoot; set(v) { data = data.copy(outputRoot = v) }
    var inputApkSha256: String? get() = data.inputApkSha256; set(v) { data = data.copy(inputApkSha256 = v) }

    fun load() {
        if (stateFile.exists()) {
            try {
                data = json.decodeFromString(StateData.serializer(), stateFile.readText())
            } catch (_: Exception) {
                // keep empty state on corruption
                data = StateData()
            }
        }
    }

    private fun stage(name: String): StageState = data.stages[name] ?: StageState(name)

    fun isCompleted(stage: String) = data.completed.contains(stage)

    fun markStageStarted(stage: String) {
        val now = java.time.Instant.now().toString()
        val updated = stage(stage).copy(status = "running", startedAt = now, completedAt = null, durationMs = null, error = null)
        data = data.copy(stages = data.stages + (stage to updated))
        persistAtomic()
    }

    fun markStageCompleted(stage: String) {
        val now = java.time.Instant.now().toString()
        val st = stage(stage)
        val dur = st.startedAt?.let { try { java.time.Duration.between(java.time.Instant.parse(it), java.time.Instant.now()).toMillis() } catch (_: Exception) { null } }
        val updated = st.copy(status = "completed", completedAt = now, durationMs = dur, error = null, skipReason = null, skipClassification = null)
        val completed = (data.completed + stage).distinct()
        data = data.copy(completed = completed, failed = data.failed - stage, skipped = data.skipped - stage, stages = data.stages + (stage to updated))
        persistAtomic()
    }

    fun resetStage(stage: String) {
        data = data.copy(
            completed = data.completed - stage,
            failed = data.failed - stage,
            skipped = data.skipped - stage,
            stages = data.stages - stage,
        )
        persistAtomic()
    }

    fun markStageFailed(stage: String, error: String? = null) {
        val now = java.time.Instant.now().toString()
        val updated = stage(stage).copy(status = "failed", completedAt = now, error = error)
        val failed = (data.failed + stage).distinct()
        data = data.copy(failed = failed, stages = data.stages + (stage to updated))
        persistAtomic()
    }

    fun markStageSkipped(stage: String, reason: String, intentional: Boolean = false) {
        val updated = stage(stage).copy(status = "skipped", skipReason = reason, skipClassification = if (intentional) "intentional" else "degraded")
        val skipped = data.skipped + (stage to if (intentional) "intentional:$reason" else "degraded:$reason")
        data = data.copy(skipped = skipped, stages = data.stages + (stage to updated))
        persistAtomic()
    }

    // compatibility
    fun markCompleted(stage: String) = markStageCompleted(stage)
    fun markFailed(stage: String) = markStageFailed(stage)
    fun markSkipped(stage: String, reason: String, intentional: Boolean = false) = markStageSkipped(stage, reason, intentional)

    fun completedStages() = data.completed
    fun failedStages() = data.failed
    fun skippedStages() = data.skipped.keys.toList()
    fun skippedReasons() = data.skipped.toMap()
    fun stageInfo(stage: String): Map<String, String>? = data.stages[stage]?.let { st ->
        buildMap {
            put("status", st.status)
            st.startedAt?.let { put("startedAt", it) }
            st.completedAt?.let { put("completedAt", it) }
            st.durationMs?.let { put("durationMs", it.toString()) }
            st.skipReason?.let { put("skipReason", it) }
            st.skipClassification?.let { put("skipClassification", it) }
            st.error?.let { put("error", it) }
        }
    }

    fun persist() = persistAtomic()

    private fun persistAtomic() {
        val tmp = stateFile.resolveSibling(stateFile.fileName.toString() + ".tmp")
        try {
            tmp.writeText(json.encodeToString(StateData.serializer(), data))
            // atomic move
            try {
                java.nio.file.Files.move(tmp, stateFile, java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                java.nio.file.Files.move(tmp, stateFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            try { tmp.toFile().delete() } catch (_: Exception) {}
            throw e
        }
    }
}
