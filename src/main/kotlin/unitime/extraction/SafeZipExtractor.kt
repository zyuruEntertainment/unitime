package unitime.extraction

import unitime.errors.UnitimeError
import java.io.File
import java.nio.file.Path
import java.nio.file.Paths
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import kotlin.io.path.createDirectories

object SafeZipExtractor {
    const val MAX_ENTRY = 256L * 1024 * 1024
    const val MAX_TOTAL = 4L * 1024 * 1024 * 1024
    const val MAX_RATIO = 100

    fun isSafeEntryName(name: String): Boolean {
        if (name.isEmpty()) return false
        if (name.startsWith("/")) return false
        if (name.contains("\u0000")) return false
        if (name.contains("\\")) return false
        // drive letter
        if (name.length >= 2 && name[1] == ':') return false
        val parts = name.split("/")
        for (part in parts) {
            if (part == ".." || part == ".") return false
        }
        return true
    }

    fun extractAll(apkPath: Path, dest: Path, keepRaw: Boolean): List<String> {
        dest.createDirectories()
        val zf = ZipFile(apkPath.toFile())
        val entries = zf.entries().asSequence().toList()
        var total = 0L
        val extracted = mutableListOf<String>()
        for (e in entries) {
            if (e.isDirectory) {
                if (isSafeEntryName(e.name)) {
                    dest.resolve(e.name).createDirectories()
                }
                continue
            }
            if (!isSafeEntryName(e.name)) {
                zf.close()
                throw UnitimeError.InvalidApk("Unsafe ZIP entry path: ${e.name}")
            }
            if (e.size > MAX_ENTRY) {
                zf.close()
                throw UnitimeError.InvalidApk("ZIP entry too large: ${e.name}")
            }
            // symlink check
            if (isSymlink(e)) {
                // skip creating symlink; record not extracted
                continue
            }
            val target = dest.resolve(e.name)
            target.parent?.createDirectories()
            val ins = zf.getInputStream(e)
            val out = java.io.FileOutputStream(target.toFile())
            val buf = ByteArray(8192)
            var readTotal = 0L
            var n: Int
            while (true) {
                n = ins.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                readTotal += n
                total += n
                if (readTotal > MAX_ENTRY) { out.close(); ins.close(); zf.close(); throw UnitimeError.InvalidApk("Entry exceeded size during extraction: ${e.name}") }
                if (total > MAX_TOTAL) { out.close(); ins.close(); zf.close(); throw UnitimeError.InvalidApk("Total extraction exceeded limit") }
            }
            out.close(); ins.close()
            // compression ratio check
            if (e.compressedSize > 0) {
                val ratio = readTotal.toDouble() / e.compressedSize.toDouble()
                if (ratio > MAX_RATIO) {
                    zf.close()
                    throw UnitimeError.InvalidApk("Suspicious compression ratio for ${e.name}")
                }
            }
            extracted.add(e.name)
        }
        zf.close()
        return extracted
    }

    private fun isSymlink(e: ZipEntry): Boolean {
        // Java ZipEntry does not expose Unix mode; never create symlinks (safer).
        return false
    }
}
