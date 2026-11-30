package unitime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import kotlinx.serialization.json.Json
import java.io.File

class CliJsonlTest {
    private val jar = File("/home/syamsul_kece/Documents/Projects/unitime/build/libs/unitime.jar")

    @Test
    fun versionJsonl() {
        if (!jar.exists()) return
        val pb = ProcessBuilder("java", "-jar", jar.absolutePath, "version", "--json-log")
        pb.redirectErrorStream(false)
        val p = pb.start()
        val out = p.inputStream.bufferedReader().readText()
        val err = p.errorStream.bufferedReader().readText()
        p.waitFor()
        assertEquals(0, p.exitValue())
        val lines = out.trim().lines()
        assertTrue(lines.isNotEmpty())
        for (l in lines) {
            val obj = Json.parseToJsonElement(l)
            assertNotNull(obj)
        }
    }

    @Test
    fun helpExitCode() {
        if (!jar.exists()) return
        val pb = ProcessBuilder("java", "-jar", jar.absolutePath, "--help")
        val p = pb.start()
        p.waitFor()
        assertEquals(0, p.exitValue())
    }
}
