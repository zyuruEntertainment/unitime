package unitime.logging

import kotlinx.serialization.json.Json

object JsonLogger {
    private val json = Json { encodeDefaults = false }

    fun emit(
        jsonLog: Boolean,
        quiet: Boolean,
        level: String,
        event: String,
        message: String,
        exceptionType: String? = null,
        exceptionMessage: String? = null,
        tool: String? = null,
        stream: String? = null,
        out: (String) -> Unit = ::println,
        err: (String) -> Unit = ::println,
    ) {
        if (jsonLog) {
            val ev = LogEvent(
                timestamp = java.time.Instant.now().toString(),
                level = level,
                event = event,
                message = message,
                exceptionType = exceptionType,
                exceptionMessage = exceptionMessage,
                tool = tool,
                stream = stream,
            )
            out(json.encodeToString(LogEvent.serializer(), ev))
        } else if (!quiet) {
            if (level == "ERROR") err(message) else out(message)
        }
    }
}
