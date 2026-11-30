package unitime

import unitime.tools.ProcessRunner
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.util.concurrent.TimeUnit

class ProcessRunnerTest {
    @Test
    fun success() {
        val r = ProcessRunner.run(listOf("echo", "hello"))
        assertEquals(0, r.exitCode)
        assertTrue(r.stdout.contains("hello"))
        assertFalse(r.timedOut)
    }

    @Test
    fun nonZeroExit() {
        val r = ProcessRunner.run(listOf("bash", "-c", "exit 42"))
        assertEquals(42, r.exitCode)
    }

    @Test
    @Timeout(10)
    fun timeout() {
        val r = ProcessRunner.run(listOf("sleep", "10"), timeoutSeconds = 1)
        assertTrue(r.timedOut)
    }

    @Test
    fun largeOutputTruncated() {
        val r = ProcessRunner.run(listOf("bash", "-c", "yes x | head -n 1000000"), maxOutputBytes = 1024)
        assertTrue(r.stdout.contains("[output truncated]") || r.stdout.length <= 1100)
    }

    @Test
    fun callbackExceptionRecorded() {
        val r = ProcessRunner.run(listOf("echo", "hi"), onStdoutLine = { throw RuntimeException("boom") })
        assertNotNull(r.callbackError)
        assertTrue(r.callbackError!!.contains("boom"))
    }

    @Test
    fun simultaneousStreams() {
        val r = ProcessRunner.run(listOf("bash", "-c", "echo OUT; echo ERR >&2"))
        assertTrue(r.stdout.contains("OUT"))
        assertTrue(r.stderr.contains("ERR"))
    }
}

    @Test
    @org.junit.jupiter.api.Timeout(10)
    fun processTreeTerminated() {
        // spawn a parent that spawns a child sleeper
        val r = ProcessRunner.run(listOf("bash", "-c", "sleep 30 & wait"), timeoutSeconds = 1)
        assertTrue(r.timedOut)
    }
