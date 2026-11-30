package unitime

import unitime.workspace.WorkspaceManager
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SanitizerTest {
    @Test
    fun sanitizeBasic() {
        assertEquals("app", WorkspaceManager.sanitizeName(""))
        assertEquals("a_b", WorkspaceManager.sanitizeName("a/b"))
        assertEquals("app", WorkspaceManager.sanitizeName("..."))
    }
    @Test
    fun resolveNamePrecedence() {
        assertEquals("override", WorkspaceManager.resolveOutputName("override", "label", "com.x.y", "file"))
        assertEquals("label", WorkspaceManager.resolveOutputName(null, "label", "com.x.y", "file"))
        assertEquals("y", WorkspaceManager.resolveOutputName(null, null, "com.x.y", "file"))
        assertEquals("file", WorkspaceManager.resolveOutputName(null, null, null, "file"))
    }
}
