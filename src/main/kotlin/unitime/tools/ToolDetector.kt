package unitime.tools

import unitime.config.Config
import java.io.File

data class ToolInfo(val name: String, val path: String, val version: String?)

object ToolDetector {
    fun find(name: String, configPath: String?): String? {
        configPath?.let { if (File(it).canExecute() || File(it).isFile) return it }
        val pathEnv = System.getenv("PATH") ?: ""
        for (dir in pathEnv.split(File.pathSeparator)) {
            val f = File(dir, name)
            if (f.canExecute() || (f.isFile && name.endsWith(".jar"))) return f.absolutePath
        }
        // Android SDK common locations
        val sdkRoots = listOfNotNull(System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"), "/home/syamsul_kece/Unity/Hub/Editor/6000.5.4f1/Editor/Data/PlaybackEngines/AndroidPlayer/SDK")
        for (root in sdkRoots) {
            val bt = File(root, "build-tools")
            if (bt.isDirectory) {
                bt.listFiles()?.forEach { v ->
                    val f = File(v, name)
                    if (f.canExecute() || f.isFile) return f.absolutePath
                }
            }
            // cmdline-tools
            val ct = File(root, "cmdline-tools")
            if (ct.isDirectory) {
                ct.walkTopDown().filter { it.name == name && (it.canExecute() || it.isFile) }.firstOrNull()?.let { return it.absolutePath }
            }
        }
        // common names
        val alt = if (name == "apktool") "apktool.jar" else if (name == "jadx") "jadx" else name
        for (dir in pathEnv.split(File.pathSeparator)) {
            val f = File(dir, alt)
            if (f.canExecute() || f.isFile) return f.absolutePath
        }
        return null
    }

    fun version(executable: String, arg: String = "--version"): String? {
        return try {
            val pb = ProcessBuilder(executable, arg)
            pb.redirectErrorStream(true)
            val p = pb.start()
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor()
            out.trim().lines().firstOrNull()?.take(200)
        } catch (e: Exception) { null }
    }

    fun detect(config: Config): Pair<ToolInfo?, ToolInfo?> {
        val apktoolPath = find("apktool", config.apktoolPath)
        val jadxPath = find("jadx", config.jadxPath)
        val apktool = apktoolPath?.let { ToolInfo("apktool", it, version(it)) }
        val jadx = jadxPath?.let { ToolInfo("jadx", it, version(it)) }
        return apktool to jadx
    }
}
