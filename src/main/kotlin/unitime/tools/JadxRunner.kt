package unitime.tools

import java.io.File

object JadxRunner {
    fun decompile(jadx: String, input: File, outDir: File, log: (String) -> Unit): ProcessResult {
        outDir.deleteRecursively()
        outDir.mkdirs()
        val cmd = listOf(jadx, "-d", outDir.absolutePath, input.absolutePath)
        log("Running: ${cmd.joinToString(" ")}")
        return ProcessRunner.run(cmd, timeoutSeconds = 3600)
    }
}
