package unitime

import unitime.extraction.SafeZipExtractor
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipExtractionSecurityTest {
    @TempDir
    lateinit var tmp: Path

    private fun makeZip(name: String, entries: List<Pair<String, ByteArray>>): File {
        val f = tmp.resolve(name).toFile()
        ZipOutputStream(f.outputStream()).use { zos ->
            for ((n, data) in entries) {
                zos.putNextEntry(ZipEntry(n))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return f
    }

    @Test
    fun traversalEntryRejected() {
        val zip = makeZip("t.zip", listOf("../evil.txt" to "x".toByteArray()))
        val dest = tmp.resolve("out1")
        assertThrows(Exception::class.java) {
            SafeZipExtractor.extractAll(zip.toPath(), dest, true)
        }
    }

    @Test
    fun absoluteEntryRejected() {
        val zip = makeZip("t2.zip", listOf("/abs.txt" to "x".toByteArray()))
        val dest = tmp.resolve("out2")
        assertThrows(Exception::class.java) {
            SafeZipExtractor.extractAll(zip.toPath(), dest, true)
        }
    }

    @Test
    fun normalExtractionWorks() {
        val zip = makeZip("t3.zip", listOf("a/b.txt" to "hello".toByteArray()))
        val dest = tmp.resolve("out3")
        val extracted = SafeZipExtractor.extractAll(zip.toPath(), dest, true)
        assertTrue(extracted.contains("a/b.txt"))
        assertTrue(dest.resolve("a/b.txt").toFile().readText() == "hello")
    }

    @Test
    fun oversizedEntryRejected() {
        val big = ByteArray(SafeZipExtractor.MAX_ENTRY.toInt() + 1)
        val zip = makeZip("t4.zip", listOf("big.bin" to big))
        val dest = tmp.resolve("out4")
        assertThrows(Exception::class.java) {
            SafeZipExtractor.extractAll(zip.toPath(), dest, true)
        }
    }
}
