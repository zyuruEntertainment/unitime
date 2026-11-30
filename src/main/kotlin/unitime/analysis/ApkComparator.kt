package unitime.analysis

import kotlinx.serialization.Serializable
import org.jf.dexlib2.DexFileFactory
import org.jf.dexlib2.Opcodes
import java.io.File
import java.nio.file.Path

@Serializable
data class ComparisonResult(
    val apkA: String,
    val apkB: String,
    val manifestChanges: List<String> = emptyList(),
    val permissionChanges: Map<String, List<String>> = emptyMap(),
    val classChanges: Map<String, List<String>> = emptyMap(),
    val methodChanges: Map<String, List<String>> = emptyMap(),
    val fieldChanges: Map<String, List<String>> = emptyMap(),
    val nativeChanges: Map<String, List<String>> = emptyMap(),
    val resourceChanges: Map<String, List<String>> = emptyMap(),
)

object ApkComparator {
    fun compare(apkA: Path, apkB: Path, workDir: File): ComparisonResult {
        val dirA = File(workDir, "A"); dirA.mkdirs()
        val dirB = File(workDir, "B"); dirB.mkdirs()
        // extract both
        unitime.extraction.SafeZipExtractor.extractAll(apkA, dirA.toPath().resolve("extracted"), true)
        unitime.extraction.SafeZipExtractor.extractAll(apkB, dirB.toPath().resolve("extracted"), true)
        // apktool decode
        val apktool = unitime.tools.ToolDetector.find("apktool", null) ?: throw IllegalStateException("apktool missing")
        unitime.tools.ApktoolRunner.decode(apktool, apkA.toFile(), File(dirA, "decoded"), {})
        unitime.tools.ApktoolRunner.decode(apktool, apkB.toFile(), File(dirB, "decoded"), {})

        val manA = unitime.manifest.ManifestParser.parse(File(dirA, "decoded/AndroidManifest.xml"))
        val manB = unitime.manifest.ManifestParser.parse(File(dirB, "decoded/AndroidManifest.xml"))

        val manifestChanges = mutableListOf<String>()
        if (manA.packageName != manB.packageName) manifestChanges.add("package: ${manA.packageName} -> ${manB.packageName}")
        if (manA.versionName != manB.versionName) manifestChanges.add("versionName: ${manA.versionName} -> ${manB.versionName}")
        if (manA.versionCode != manB.versionCode) manifestChanges.add("versionCode: ${manA.versionCode} -> ${manB.versionCode}")
        if (manA.minSdk != manB.minSdk) manifestChanges.add("minSdk: ${manA.minSdk} -> ${manB.minSdk}")
        if (manA.targetSdk != manB.targetSdk) manifestChanges.add("targetSdk: ${manA.targetSdk} -> ${manB.targetSdk}")

        val permsA = manA.permissions.toSet()
        val permsB = manB.permissions.toSet()
        val permChanges = mapOf(
            "added" to (permsB - permsA).toList(),
            "removed" to (permsA - permsB).toList(),
        )

        val actsA = manA.activities.toSet()
        val actsB = manB.activities.toSet()
        // include in manifestChanges? add separately via classChanges? We'll add activities as manifestChanges
        if (actsA != actsB) {
            manifestChanges.add("activities added: ${(actsB - actsA).size}, removed: ${(actsA - actsB).size}")
        }

        // DEX classes
        val classesA = collectDexClasses(File(dirA, "extracted"))
        val classesB = collectDexClasses(File(dirB, "extracted"))
        val methodsA = collectDexMethods(File(dirA, "extracted"))
        val methodsB = collectDexMethods(File(dirB, "extracted"))
        val fieldsA = collectDexFields(File(dirA, "extracted"))
        val fieldsB = collectDexFields(File(dirB, "extracted"))
        val classChanges = mapOf(
            "added" to (classesB - classesA).toList().take(500),
            "removed" to (classesA - classesB).toList().take(500),
        )

        // native libs
        val nativeA = collectFiles(File(dirA, "extracted/lib"), ".so")
        val nativeB = collectFiles(File(dirB, "extracted/lib"), ".so")
        val nativeChanges = mapOf(
            "added" to (nativeB - nativeA).toList(),
            "removed" to (nativeA - nativeB).toList(),
        )

        // resources
        val resA = collectFiles(File(dirA, "extracted/res"), "")
        val resB = collectFiles(File(dirB, "extracted/res"), "")
        val resourceChanges = mapOf(
            "added" to (resB - resA).toList().take(500),
            "removed" to (resA - resB).toList().take(500),
        )

        return ComparisonResult(
            apkA = apkA.fileName.toString(),
            apkB = apkB.fileName.toString(),
            manifestChanges = manifestChanges,
            permissionChanges = permChanges,
            classChanges = classChanges,
            methodChanges = mapOf("added" to (methodsB - methodsA).toList().take(500), "removed" to (methodsA - methodsB).toList().take(500)),
            fieldChanges = mapOf("added" to (fieldsB - fieldsA).toList().take(500), "removed" to (fieldsA - fieldsB).toList().take(500)),
            nativeChanges = nativeChanges,
            resourceChanges = resourceChanges,
        )
    }

    private fun collectDexClasses(extractedDir: File): Set<String> {
        val set = mutableSetOf<String>()
        extractedDir.walkTopDown().filter { it.isFile && it.name.matches(Regex("classes\\d*\\.dex")) }.forEach { dex ->
            try {
                val df = DexFileFactory.loadDexFile(dex, Opcodes.getDefault())
                for (c in df.classes) set.add(c.type)
            } catch (_: Exception) {}
        }
        return set
    }

    private fun collectDexMethods(extractedDir: File): Set<String> {
        val set = mutableSetOf<String>()
        extractedDir.walkTopDown().filter { it.isFile && it.name.matches(Regex("classes\\d*\\.dex")) }.forEach { dex ->
            try {
                val df = DexFileFactory.loadDexFile(dex, Opcodes.getDefault())
                for (c in df.classes) for (m in c.methods) set.add("${c.type}->${m.name}${m.parameterTypes}${m.returnType}")
            } catch (_: Exception) {}
        }
        return set
    }

    private fun collectDexFields(extractedDir: File): Set<String> {
        val set = mutableSetOf<String>()
        extractedDir.walkTopDown().filter { it.isFile && it.name.matches(Regex("classes\\d*\\.dex")) }.forEach { dex ->
            try {
                val df = DexFileFactory.loadDexFile(dex, Opcodes.getDefault())
                for (c in df.classes) for (f in c.fields) set.add("${c.type}->${f.name}:${f.type}")
            } catch (_: Exception) {}
        }
        return set
    }

    private fun collectFiles(root: File, suffix: String): Set<String> {
        if (!root.exists()) return emptySet()
        return root.walkTopDown().filter { it.isFile && (suffix.isEmpty() || it.name.endsWith(suffix)) }
            .map { it.relativeTo(root).path }.toSet()
    }
}
