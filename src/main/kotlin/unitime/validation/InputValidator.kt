package unitime.validation

import unitime.errors.UnitimeError
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.io.path.isRegularFile

object InputValidator {
    fun resolveAndValidate(raw: String, maxSize: Long): Path {
        val p = try { Paths.get(raw).toAbsolutePath().normalize() } catch (e: Exception) { throw UnitimeError.InvalidApk("Invalid path: $raw") }
        if (!Files.exists(p)) throw UnitimeError.InvalidApk("File does not exist: $p")
        if (!p.isRegularFile()) throw UnitimeError.InvalidApk("Not a regular file: $p")
        if (!p.let { java.nio.file.Files.isReadable(it) }) throw UnitimeError.InvalidApk("File is not readable: $p")
        val size = Files.size(p)
        if (size <= 0) throw UnitimeError.InvalidApk("File is empty: $p")
        if (size > maxSize) throw UnitimeError.InvalidApk("File exceeds max size ($maxSize bytes): $size")
        // magic bytes
        Files.newInputStream(p).use { ins ->
            val buf = ByteArray(4)
            val n = ins.read(buf)
            if (n < 4 || !(buf[0] == 0x50.toByte() && buf[1] == 0x4B.toByte())) {
                throw UnitimeError.InvalidApk("Not a valid ZIP/APK (bad magic): $p")
            }
        }
        return p
    }
}
