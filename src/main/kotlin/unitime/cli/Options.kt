package unitime.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.int
import com.github.ajalt.clikt.parameters.types.long
import java.nio.file.Path
import java.nio.file.Paths

data class DecodeOptions(
    val apkPath: String,
    val outputRoot: Path = Paths.get("."),
    val name: String? = null,
    val force: Boolean = false,
    val yes: Boolean = false,
    val resume: Boolean = false,
    val keepRaw: Boolean = true,
    val noSource: Boolean = false,
    val noSmali: Boolean = false,
    val noNative: Boolean = false,
    val threads: Int = 1, // conservative default
    val maxSize: Long = 2L * 1024 * 1024 * 1024,
    val tempDir: String? = null,
    val config: String? = null,
    val verbose: Boolean = false,
    val quiet: Boolean = false,
    val jsonLog: Boolean = false,
)

class DecodeCommand : CliktCommand(name = "decode") {
    private val apk by argument().optional()
    private val output by option("-o", "--output").default(".")
    private val name by option("--name")
    private val force by option("--force").flag()
    private val yes by option("--yes").flag()
    private val resume by option("--resume").flag()
    private val keepRaw by option("--keep-raw").flag(default = true)
    private val noKeepRaw by option("--no-keep-raw").flag()
    private val noSource by option("--no-source").flag()
    private val noSmali by option("--no-smali").flag()
    private val noNative by option("--no-native").flag()
    private val threads by option("--threads").int().default(1)
    private val maxSize by option("--max-size").long().default(2L * 1024 * 1024 * 1024)
    private val tempDir by option("--temp-dir")
    private val config by option("--config")
    private val verbose by option("-v", "--verbose").flag()
    private val quiet by option("-q", "--quiet").flag()
    private val jsonLog by option("--json-log").flag()

    override fun run() {
        val a = apk ?: throw unitime.errors.UnitimeError.Usage("Missing APK path")
        val opts = DecodeOptions(
            apkPath = a,
            outputRoot = Paths.get(output),
            name = name,
            force = force,
            yes = yes,
            resume = resume,
            keepRaw = keepRaw && !noKeepRaw,
            noSource = noSource,
            noSmali = noSmali,
            noNative = noNative,
            threads = threads.coerceAtLeast(1),
            maxSize = maxSize,
            tempDir = tempDir,
            config = config,
            verbose = verbose,
            quiet = quiet,
            jsonLog = jsonLog,
        )
        unitime.pipeline.Pipeline.runDecode(opts)
    }
}

class InspectCommand : CliktCommand(name = "inspect") {
    private val apk by argument()
    private val jsonLog by option("--json-log").flag()
    override fun run() {
        unitime.pipeline.Pipeline.runInspect(apk, jsonLog)
    }
}

class InfoCommand : CliktCommand(name = "info") {
    private val apk by argument()
    override fun run() {
        unitime.pipeline.Pipeline.runInspect(apk)
    }
}

class VersionCommand : CliktCommand(name = "version") {
    private val jsonLog by option("--json-log").flag()
    override fun run() {
        unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "version", "UniTime ${unitime.Version.value}", null, null, null, null)
    }
}

class HelpCommand : CliktCommand(name = "help") {
    override fun run() { println("Usage: unitime [decode|inspect|info|version|help] [options] <apk>") }
}

class AnalyzeCommand : com.github.ajalt.clikt.core.CliktCommand(name = "analyze") {
    private val apk by argument()
    override fun run() {
        unitime.pipeline.Pipeline.runDecode(unitime.cli.DecodeOptions(apkPath = apk))
    }
}

class SearchCommand : com.github.ajalt.clikt.core.CliktCommand(name = "search") {
    private val projectDir by argument()
    private val keyword by argument()
    private val caseSensitive by option("--case-sensitive").flag()
    private val jsonLog by option("--json-log").flag()
    override fun run() {
        val root = java.io.File(projectDir)
        val needle = if (caseSensitive) keyword else keyword.lowercase()
        fun match(s: String): Boolean {
            val hay = if (caseSensitive) s else s.lowercase()
            return hay.contains(needle)
        }
        fun emit(msg: String) {
            unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "search", msg, null, null, null, null)
        }
        val classesFile = java.io.File(root, "analysis/class_index.json")
        if (classesFile.exists()) {
            classesFile.readText().lines().filter { match(it) }.take(50).forEach { emit("CLASS: $it") }
        }
        val methodsFile = java.io.File(root, "analysis/method_index.json")
        if (methodsFile.exists()) {
            methodsFile.readText().lines().filter { match(it) }.take(50).forEach { emit("METHOD: $it") }
        }
        val stringsFile = java.io.File(root, "analysis/strings.json")
        if (stringsFile.exists()) {
            stringsFile.readText().lines().filter { match(it) }.take(50).forEach { emit("STRING: $it") }
        }
        val filesFile = java.io.File(root, "analysis/file_index.json")
        if (filesFile.exists()) {
            filesFile.readText().lines().filter { match(it) }.take(50).forEach { emit("FILE: $it") }
        }
    }
}

class CompareCommand : com.github.ajalt.clikt.core.CliktCommand(name = "compare") {
    private val apkA by argument()
    private val apkB by argument()
    private val jsonLog by option("--json-log").flag()
    override fun run() {
        val work = java.io.File(System.getProperty("java.io.tmpdir"), "unitime-compare-${java.util.UUID.randomUUID()}")
        work.mkdirs()
        val res = unitime.analysis.ApkComparator.compare(java.nio.file.Paths.get(apkA), java.nio.file.Paths.get(apkB), work)
        val json = kotlinx.serialization.json.Json { prettyPrint = true; encodeDefaults = true }
        java.io.File("comparison.json").writeText(json.encodeToString(unitime.analysis.ComparisonResult.serializer(), res))
        val md = StringBuilder()
        md.appendLine("# APK Comparison")
        md.appendLine()
        md.appendLine("A: ${res.apkA}")
        md.appendLine("B: ${res.apkB}")
        md.appendLine()
        md.appendLine("## Manifest Changes")
        res.manifestChanges.forEach { md.appendLine("- $it") }
        md.appendLine()
        md.appendLine("## Permission Changes")
        md.appendLine("Added: ${res.permissionChanges["added"]}")
        md.appendLine("Removed: ${res.permissionChanges["removed"]}")
        md.appendLine()
        md.appendLine("## Class Changes")
        md.appendLine("Added: ${res.classChanges["added"]?.size}")
        md.appendLine("Removed: ${res.classChanges["removed"]?.size}")
        md.appendLine()
        md.appendLine("## Native Changes")
        md.appendLine("Added: ${res.nativeChanges["added"]}")
        md.appendLine("Removed: ${res.nativeChanges["removed"]}")
        md.appendLine()
        md.appendLine("## Resource Changes")
        md.appendLine("Added: ${res.resourceChanges["added"]?.size}")
        md.appendLine("Removed: ${res.resourceChanges["removed"]?.size}")
        java.io.File("comparison.md").writeText(md.toString())
        unitime.logging.JsonLogger.emit(jsonLog, false, "INFO", "compare", "Comparison written to comparison.json and comparison.md", null, null, null, null)
        work.deleteRecursively()
    }
}
