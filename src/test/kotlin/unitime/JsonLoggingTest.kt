package unitime

import unitime.logging.LogEvent
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class JsonLoggingTest {
    @Test
    fun serializeAndParse() {
        val ev = LogEvent(timestamp = "2026-01-01T00:00:00Z", level = "INFO", event = "stage", message = "hello \"quoted\"")
        val json = Json.encodeToString(LogEvent.serializer(), ev)
        val parsed = Json.decodeFromString(LogEvent.serializer(), json)
        assertEquals("INFO", parsed.level)
        assertEquals("stage", parsed.event)
        assertEquals("hello \"quoted\"", parsed.message)
    }

    @Test
    fun unicodeAndNewline() {
        val ev = LogEvent(timestamp = "t", level = "WARN", event = "e", message = "line1\nline2 ❤️")
        val json = Json.encodeToString(LogEvent.serializer(), ev)
        val parsed = Json.decodeFromString(LogEvent.serializer(), json)
        assertEquals("line1\nline2 ❤️", parsed.message)
    }
}
