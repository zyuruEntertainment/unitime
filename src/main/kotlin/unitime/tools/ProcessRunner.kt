package unitime.tools

import java.io.File
import java.util.concurrent.TimeUnit

data class ProcessResult(val exitCode: Int, val stdout: String, val stderr: String, val timedOut: Boolean, val callbackError: String? = null)

object ProcessRunner {
    private const val DEFAULT_MAX_OUTPUT = 10 * 1024 * 1024 // 10 MB

    fun run(
        cmd: List<String>,
        workDir: File? = null,
        timeoutSeconds: Long = 600,
        env: Map<String, String> = emptyMap(),
        maxOutputBytes: Int = DEFAULT_MAX_OUTPUT,
        onStdoutLine: ((String) -> Unit)? = null,
        onStderrLine: ((String) -> Unit)? = null,
    ): ProcessResult {
        val pb = ProcessBuilder(cmd)
        workDir?.let { pb.directory(it) }
        pb.environment().putAll(env)
        pb.redirectErrorStream(false)
        val p = pb.start()
        val outSb = StringBuilder()
        val errSb = StringBuilder()
        var callbackError: String? = null
        val t1 = Thread {
            try {
                p.inputStream.bufferedReader().forEachLine { line ->
                    if (outSb.length < maxOutputBytes) {
                        outSb.appendLine(line)
                    } else if (outSb.length == maxOutputBytes) {
                        outSb.appendLine("[output truncated]")
                    }
                    try { onStdoutLine?.invoke(line) } catch (e: Exception) {
                        if (callbackError == null) callbackError = "stdout callback: ${e.message}"
                    }
                }
            } catch (e: Exception) {
                if (callbackError == null) callbackError = "stdout reader: ${e.message}"
            }
        }
        val t2 = Thread {
            try {
                p.errorStream.bufferedReader().forEachLine { line ->
                    if (errSb.length < maxOutputBytes) {
                        errSb.appendLine(line)
                    } else if (errSb.length == maxOutputBytes) {
                        errSb.appendLine("[output truncated]")
                    }
                    try { onStderrLine?.invoke(line) } catch (e: Exception) {
                        if (callbackError == null) callbackError = "stderr callback: ${e.message}"
                    }
                }
            } catch (e: Exception) {
                if (callbackError == null) callbackError = "stderr reader: ${e.message}"
            }
        }
        t1.isDaemon = true; t2.isDaemon = true
        t1.start(); t2.start()
        val finished = p.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            // kill process tree
            try { p.toHandle().descendants().forEach { it.destroyForcibly() } } catch (_: Exception) {}
            p.destroyForcibly()
            t1.join(2000); t2.join(2000)
            return ProcessResult(-1, outSb.toString(), errSb.toString(), true, callbackError)
        }
        t1.join(); t2.join()
        return ProcessResult(p.exitValue(), outSb.toString(), errSb.toString(), false, callbackError)
    }
}
