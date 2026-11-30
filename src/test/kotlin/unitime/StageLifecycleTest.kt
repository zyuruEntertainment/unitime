package unitime

import unitime.workspace.StateManager
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class StageLifecycleTest {
    @TempDir
    lateinit var tmp: Path

    @Test
    fun stageLifecycle() {
        val sf = tmp.resolve("state.json")
        val sm = StateManager(sf)
        sm.markStageStarted("apktool")
        val info1 = sm.stageInfo("apktool")
        assertEquals("running", info1?.get("status"))
        assertNotNull(info1?.get("startedAt"))
        sm.markStageCompleted("apktool")
        val info2 = sm.stageInfo("apktool")
        assertEquals("completed", info2?.get("status"))
        assertNotNull(info2?.get("completedAt"))
        assertNotNull(info2?.get("durationMs"))
        assertTrue(sm.isCompleted("apktool"))
    }

    @Test
    fun stageSkippedClassification() {
        val sf = tmp.resolve("state2.json")
        val sm = StateManager(sf)
        sm.markStageSkipped("jadx", "not found", false)
        assertEquals("skipped", sm.stageInfo("jadx")?.get("status"))
        assertEquals("degraded", sm.stageInfo("jadx")?.get("skipClassification"))
        sm.markStageSkipped("native", "flag", true)
        assertEquals("intentional", sm.stageInfo("native")?.get("skipClassification"))
    }
}
