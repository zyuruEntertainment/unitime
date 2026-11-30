package unitime.logging

import kotlinx.serialization.Serializable

@Serializable
data class LogEvent(
    val timestamp: String,
    val level: String,
    val event: String,
    val message: String,
    val exceptionType: String? = null,
    val exceptionMessage: String? = null,
    val tool: String? = null,
    val stream: String? = null,
)
