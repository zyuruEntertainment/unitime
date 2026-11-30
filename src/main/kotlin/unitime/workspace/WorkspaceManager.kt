package unitime.workspace

import unitime.errors.UnitimeError
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.createDirectories
import kotlin.io.path.exists

object WorkspaceManager {
    fun sanitizeName(name: String): String {
        var s = name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
        s = s.trim().trim('.')
        if (s.isEmpty()) s = "app"
        if (s.length > 64) s = s.substring(0, 64)
        return s
    }

    fun resolveOutputName(override: String?, label: String?, packageName: String?, apkStem: String): String {
        val raw = override ?: label?.takeIf { it.isNotBlank() } ?: packageName?.substringAfterLast('.')?.takeIf { it.isNotBlank() } ?: apkStem
        return sanitizeName(raw)
    }

    fun ensureNoCollision(base: Path, name: String, force: Boolean, yes: Boolean): Path {
        var target = base.resolve(name)
        if (target.exists()) {
            if (!force) throw UnitimeError.General("Output directory already exists: $target (use --force to overwrite)")
            target.toFile().deleteRecursively()
        }
        return target
    }

    fun createSkeleton(root: Path) {
        val dirs = listOf(
            "original/extracted", "manifest", "source/java", "smali", "resources/res",
            "assets", "dex", "native/lib", "metadata", "analysis", "reports",
        )
        for (d in dirs) root.resolve(d).createDirectories()
        root.resolve(".unitime").createDirectories()
    }

    fun tempDir(configured: String?, prefix: String = "unitime-"): Path {
        val base = configured?.let { Paths.get(it) } ?: Paths.get(System.getProperty("java.io.tmpdir"))
        val d = base.resolve(prefix + java.util.UUID.randomUUID().toString())
        d.createDirectories()
        return d
    }
}
