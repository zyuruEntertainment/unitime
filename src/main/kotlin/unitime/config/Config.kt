package unitime.config

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

data class Config(
    val apktoolPath: String? = null,
    val jadxPath: String? = null,
    val tempDir: String? = null,
    val threads: Int? = null,
)

object ConfigLoader {
    fun load(path: String?): Config {
        val candidates = mutableListOf<Path>()
        path?.let { candidates.add(Paths.get(it)) }
        candidates.add(Paths.get(".unitimerc"))
        System.getProperty("user.home")?.let { candidates.add(Paths.get(it, ".config", "unitime", "config.toml")) }
        for (c in candidates) {
            if (Files.isRegularFile(c)) {
                return parse(c)
            }
        }
        return Config()
    }

    private fun parse(p: Path): Config {
        val map = mutableMapOf<String, String>()
        Files.readAllLines(p).forEach { line ->
            val t = line.trim()
            if (t.isEmpty() || t.startsWith("#")) return@forEach
            val idx = t.indexOf('=')
            if (idx > 0) {
                val k = t.substring(0, idx).trim().removePrefix("UNITIME_").lowercase()
                val v = t.substring(idx + 1).trim().trim('"')
                map[k] = v
            }
        }
        return Config(
            apktoolPath = map["apktool_path"] ?: map["apktool"],
            jadxPath = map["jadx_path"] ?: map["jadx"],
            tempDir = map["temp_dir"],
            threads = map["threads"]?.toIntOrNull(),
        )
    }
}
