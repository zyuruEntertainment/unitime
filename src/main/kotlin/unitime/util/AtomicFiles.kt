package unitime.util

import java.nio.file.Path
import java.nio.file.StandardCopyOption

object AtomicFiles {
    fun writeText(path: Path, content: String) {
        val tmp = path.resolveSibling(path.fileName.toString() + ".tmp")
        tmp.toFile().writeText(content)
        try {
            java.nio.file.Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            java.nio.file.Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            try { tmp.toFile().delete() } catch (_: Exception) {}
        }
    }
}
