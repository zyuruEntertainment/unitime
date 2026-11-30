package unitime

import unitime.extraction.SafeZipExtractor
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ZipSafetyTest {
    @Test
    fun safeNames() {
        assertTrue(SafeZipExtractor.isSafeEntryName("res/a.xml"))
        assertFalse(SafeZipExtractor.isSafeEntryName("../etc/passwd"))
        assertFalse(SafeZipExtractor.isSafeEntryName("/abs/path"))
        assertFalse(SafeZipExtractor.isSafeEntryName("a\\b"))
        assertFalse(SafeZipExtractor.isSafeEntryName("C:\\x"))
    }
}
