package unitime.workspace

import java.nio.file.Path

object StageValidator {
    private val stageArtifacts: Map<String, List<String>> = mapOf(
        "extraction" to listOf("original/extracted/AndroidManifest.xml"),
        "apktool" to listOf("manifest/AndroidManifest.xml"),
        "manifest" to listOf("manifest/AndroidManifest.xml", "metadata/manifest.json"),
        "resources" to listOf("resources/res"),
        "assets" to listOf("assets"),
        "native" to listOf("native/lib"),
        "dex" to listOf("dex"),
        "smali" to listOf("smali"),
        "jadx" to listOf("source/java"),
        "metadata" to listOf("metadata/apk.json", "metadata/checksums.json"),
        "analysis" to listOf("analysis/file_index.json", "project.json"),
        "report" to listOf("reports/reconstruction_report.md"),
    )

    fun requiredArtifacts(stage: String, root: Path): List<Path> =
        stageArtifacts[stage]?.map { root.resolve(it) } ?: emptyList()

    fun validate(stage: String, root: Path, skipped: Boolean = false): Boolean {
        if (skipped) return true
        val arts = requiredArtifacts(stage, root)
        if (arts.isEmpty()) return true
        return arts.all { p ->
            val f = p.toFile()
            f.exists() && (f.isDirectory || f.length() > 0)
        }
    }
}
