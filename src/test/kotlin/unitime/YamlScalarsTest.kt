package unitime

import unitime.util.YamlScalars
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class YamlScalarsTest {
    @Test
    fun normalizeQuoted() {
        assertEquals("53", YamlScalars.normalize("'53'"))
        assertEquals("53", YamlScalars.normalize("\"53\""))
        assertEquals("53", YamlScalars.normalize("  '53'  "))
    }
    @Test
    fun normalizeUnquoted() {
        assertEquals("3.2.0", YamlScalars.normalize("3.2.0"))
        assertNull(YamlScalars.normalize(null))
        assertEquals("", YamlScalars.normalize("   "))
    }
}
