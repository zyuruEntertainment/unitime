package unitime.pipeline

import kotlinx.serialization.Serializable

@Serializable
data class StageResult(
    val name: String,
    val status: String, // completed/failed/skipped
    val startedAt: String,
    val completedAt: String? = null,
    val error: String? = null,
    val artifacts: List<String> = emptyList(),
)
