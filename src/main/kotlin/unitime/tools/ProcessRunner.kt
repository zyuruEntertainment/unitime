package unitime.tools

import java.io.File
import java.util.concurrent.TimeUnit

data class ProcessResult(val exitCode: Int, val stdout: String, val stderr: String, val timedOut: Boolean)

object ProcessRunner {
    fun run(
        cmd: List<String>,
        workDir: File? = null,
        timeoutSeconds: Long = 600,
        env: Map<String, String> = emptyMap(),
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
        val t1 = Thread {
            p.inputStream.bufferedReader().forEachLine { line ->
                outSb.appendLine(line)
                onStdoutLine?.invoke(line)
            }
        }
        val t2 = Thread {
            p.errorStream.bufferedReader().forEachLine { line ->
                errSb.appendLine(line)
                onStderrLine?.invoke(line)
            }
        }
        t1.start(); t2.start()
        val finished = p.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        if (!finished) {
            p.destroyForcibly()
            t1.join(1000); t2.join(1000)
            return ProcessResult(-1, outSb.toString(), errSb.toString(), true)
        }
        t1.join(); t2.join()
        return ProcessResult(p.exitValue(), outSb.toString(), errSb.toString(), false)
    }
}
