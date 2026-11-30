package unitime

import unitime.logging.JsonLogger
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream
import java.io.PrintStream

class JsonLoggerOutputTest {
    @Test
    fun emitsValidJsonl() {
        val baos = ByteArrayOutputStream()
        val old = System.out
        System.setOut(PrintStream(baos))
        try {
            JsonLogger.emit(true, false, "INFO", "stage", "hello \"q\" \n line2 ❤️", null, null, "tool", "stdout")
        } finally {
            System.setOut(old)
        }
        val line = baos.toString().trim()
        val obj = Json.parseToJsonElement(line).jsonObject
        assertEquals("INFO", obj["level"]?.toString()?.trim('"'))
        assertEquals("stage", obj["event"]?.toString()?.trim('"'))
        // message contains newline escaped
        assertTrue(line.contains("\\n"))
        assertTrue(line.contains("❤️"))
    }

    @Test
    fun normalModePrintsMessage() {
        val baos = ByteArrayOutputStream()
        val old = System.out
        System.setOut(PrintStream(baos))
        try {
            JsonLogger.emit(false, false, "INFO", "stage", "hello", null, null, null, null)
        } finally {
            System.setOut(old)
        }
        assertEquals("hello\n", baos.toString())
    }
}
