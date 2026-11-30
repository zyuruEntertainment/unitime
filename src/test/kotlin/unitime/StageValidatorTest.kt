package unitime

import unitime.workspace.StageValidator
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class StageValidatorTest {
    @TempDir
    lateinit var tmp: Path

    @Test
    fun validStageWithArtifacts() {
        val root = tmp.resolve("proj")
        java.nio.file.Files.createDirectories(root.resolve("manifest"))
        java.nio.file.Files.createDirectories(root.resolve("metadata"))
        root.resolve("manifest/AndroidManifest.xml").toFile().writeText("<manifest/>")
        root.resolve("metadata/manifest.json").toFile().writeText("{}")
        assertTrue(StageValidator.validate("manifest", root, false))
    }

    @Test
    fun missingArtifactInvalidates() {
        val root = tmp.resolve("proj2")
        java.nio.file.Files.createDirectories(root)
        assertFalse(StageValidator.validate("manifest", root, false))
    }

    @Test
    fun skippedStageAlwaysValid() {
        val root = tmp.resolve("proj3")
        java.nio.file.Files.createDirectories(root)
        assertTrue(StageValidator.validate("manifest", root, true))
    }

    @Test
    fun requiredArtifactsList() {
        val root = tmp.resolve("proj4")
        java.nio.file.Files.createDirectories(root)
        val arts = StageValidator.requiredArtifacts("dex", root)
        assertTrue(arts.any { it.toString().endsWith("dex") })
    }
}
