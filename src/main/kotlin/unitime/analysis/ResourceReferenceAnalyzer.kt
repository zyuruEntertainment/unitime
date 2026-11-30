package unitime.analysis

import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class ResourceRelationship(
    val resource: String,
    val referencedBy: String,
    val referenceType: String,
)

object ResourceReferenceAnalyzer {
    private val refPattern = Regex("@(?:\\+)?(?:id|string|drawable|mipmap|layout|color|style|dimen)/[A-Za-z0-9_]+")

    fun analyze(root: java.nio.file.Path): List<ResourceRelationship> {
        val list = mutableListOf<ResourceRelationship>()
        val seen = mutableSetOf<String>()
        root.toFile().walkTopDown().filter { it.isFile && (it.name.endsWith(".xml") || it.name.endsWith(".java")) }.forEach { f ->
            val rel = f.relativeTo(root.toFile()).path
            val text = try { f.readText() } catch (_: Exception) { return@forEach }
            for (m in refPattern.findAll(text)) {
                val key = "${m.value}|$rel"
                if (seen.add(key)) {
                    list.add(ResourceRelationship(m.value, rel, "reference"))
                }
            }
        }
        return list
    }
}
