package unitime.extraction

import java.util.zip.ZipFile

data class ZipSummary(
    val entryCount: Int,
    val hasManifest: Boolean,
    val dexFiles: List<String>,
    val nativeAbis: List<String>,
    val hasResourcesArsc: Boolean,
)

object ZipInspector {
    fun inspect(apkPath: java.nio.file.Path): ZipSummary {
        val zf = ZipFile(apkPath.toFile())
        val entries = zf.entries().asSequence().toList()
        val dex = entries.map { it.name }.filter { it.matches(Regex("classes\\d*\\.dex")) }.sorted()
        val abis = entries.map { it.name }.filter { it.startsWith("lib/") && it.count { c -> c == '/' } >= 2 }
            .map { it.split("/")[1] }.distinct().sorted()
        val hasManifest = entries.any { it.name == "AndroidManifest.xml" }
        val hasArsc = entries.any { it.name == "resources.arsc" }
        zf.close()
        return ZipSummary(entries.size, hasManifest, dex, abis, hasArsc)
    }
}
