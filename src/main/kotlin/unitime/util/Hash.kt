package unitime.util

import java.io.File
import java.security.MessageDigest

object Hash {
    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { ins ->
            val buf = ByteArray(8192)
            var n: Int
            while (true) { n = ins.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
    fun sha256(path: java.nio.file.Path) = sha256(path.toFile())
}
