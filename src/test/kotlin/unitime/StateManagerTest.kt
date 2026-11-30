package unitime

import unitime.workspace.StateManager
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class StateManagerTest {
    @TempDir
    lateinit var tmp: Path

    @Test
    fun persistAndLoad() {
        val sf = tmp.resolve("state.json")
        val sm = StateManager(sf)
        sm.inputApk = "/tmp/a.apk"
        sm.outputRoot = "/tmp/out"
        sm.markCompleted("apktool")
        sm.markFailed("jadx")
        sm.markSkipped("native", "flag", true)
        assertTrue(sf.toFile().exists())
        val sm2 = StateManager(sf)
        sm2.load()
        assertTrue(sm2.isCompleted("apktool"))
        assertTrue(sm2.failedStages().contains("jadx"))
        assertTrue(sm2.skippedStages().contains("native"))
        assertEquals("/tmp/a.apk", sm2.inputApk)
        assertEquals("/tmp/out", sm2.outputRoot)
    }

    @Test
    fun backwardCompatMissingFields() {
        val sf = tmp.resolve("old.json")
        sf.toFile().writeText("""{"completed":["apktool"],"failed":[]}""")
        val sm = StateManager(sf)
        sm.load()
        assertTrue(sm.isCompleted("apktool"))
        assertTrue(sm.skippedStages().isEmpty())
    }
}

