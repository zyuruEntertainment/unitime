package unitime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.Properties

class VersionConsistencyTest {
    @Test
    fun versionPropertiesLoaded() {
        val p = Properties()
        Version::class.java.getResourceAsStream("/version.properties")!!.use { p.load(it) }
        assertEquals(p.getProperty("version"), Version.value)
    }
}
