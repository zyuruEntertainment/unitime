package unitime

import java.util.Properties

object Version {
    val value: String by lazy {
        val p = Properties()
        val s = Version::class.java.getResourceAsStream("/version.properties")
        if (s != null) { s.use { p.load(it) } }
        p.getProperty("version", "0.1.0-dev")
    }
}
