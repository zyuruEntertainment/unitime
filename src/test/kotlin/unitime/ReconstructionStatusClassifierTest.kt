package unitime

import unitime.util.ReconstructionStatusClassifier
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ReconstructionStatusClassifierTest {
    @Test
    fun completeWhenNoIssues() {
        assertEquals("complete", ReconstructionStatusClassifier.classify(true, emptyList(), emptyList(), emptyList(), emptyList()))
    }
    @Test
    fun partialWhenFailed() {
        assertEquals("partial", ReconstructionStatusClassifier.classify(true, listOf("jadx"), emptyList(), emptyList(), emptyList()))
    }
    @Test
    fun partialWhenDegradedSkip() {
        assertEquals("partial", ReconstructionStatusClassifier.classify(true, emptyList(), listOf("jadx"), emptyList(), emptyList()))
    }
    @Test
    fun completeWhenIntentionalSkip() {
        assertEquals("complete", ReconstructionStatusClassifier.classify(true, emptyList(), listOf("jadx"), listOf("jadx"), emptyList()))
    }
    @Test
    fun partialWhenWarning() {
        assertEquals("partial", ReconstructionStatusClassifier.classify(true, emptyList(), emptyList(), emptyList(), listOf("warn")))
    }
    @Test
    fun failedWhenNoManifest() {
        assertEquals("failed", ReconstructionStatusClassifier.classify(false, emptyList(), emptyList(), emptyList(), emptyList()))
    }
}
