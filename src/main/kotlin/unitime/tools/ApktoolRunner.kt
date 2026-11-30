package unitime.tools

import java.io.File

object ApktoolRunner {
    fun decode(apktool: String, apkFile: File, outDir: File, log: (String) -> Unit, onStdoutLine: ((String)->Unit)? = null, onStderrLine: ((String)->Unit)? = null): ProcessResult {
        outDir.deleteRecursively()
        outDir.mkdirs()
        val cmd = listOf(apktool, "d", "-f", "-o", outDir.absolutePath, apkFile.absolutePath)
        log("Running: ${cmd.joinToString(" ")}")
        return ProcessRunner.run(cmd, timeoutSeconds = 1800, onStdoutLine = onStdoutLine, onStderrLine = onStderrLine)
    }
}
