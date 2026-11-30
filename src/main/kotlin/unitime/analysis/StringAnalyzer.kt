package unitime.analysis

import kotlinx.serialization.Serializable
import java.io.File
import java.util.regex.Pattern

@Serializable
data class StringFinding(
    val value: String,
    val category: String,
    val source: String,
)

object StringAnalyzer {
    private val urlP = Pattern.compile("https?://[^\\s\"'<>]+")
    private val emailP = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val ipP = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b")
    private val pathP = Pattern.compile("(?:/|\\\\)[A-Za-z0-9_./-]{3,}")

    fun analyze(root: java.nio.file.Path): List<StringFinding> {
        val list = mutableListOf<StringFinding>()
        val seen = mutableSetOf<String>()
        fun add(value: String, category: String, source: String) {
            if (list.size >= 5000) return
            val key = "$category:$value"
            if (seen.add(key)) list.add(StringFinding(value.take(500), category, source))
        }
        // resources strings
        val resStrings = root.resolve("resources/res/values/strings.xml").toFile()
        if (resStrings.exists()) {
            val text = resStrings.readText()
            // extract <string name="...">value</string>
            val re = Regex("<string[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            for (m in re.findAll(text)) {
                val v = m.groupValues[1].trim()
                if (v.isNotEmpty()) categorize(v, "resources/strings.xml", ::add)
            }
        }
        // manifest
        val manifest = root.resolve("manifest/AndroidManifest.xml").toFile()
        if (manifest.exists()) {
            categorizeAll(manifest.readText(), "manifest/AndroidManifest.xml", ::add)
        }
        // source files (sample, limit to avoid huge)
        val srcRoot = root.resolve("source/java").toFile()
        if (srcRoot.exists()) {
            srcRoot.walkTopDown().filter { it.isFile && (it.name.endsWith(".java") || it.name.endsWith(".kt")) }.take(200).forEach { f ->
                categorizeAll(f.readText().take(200_000), "source/java/${f.relativeTo(srcRoot).path}", ::add)
            }
        }
        return list
    }

    private fun categorize(value: String, source: String, add: (String, String, String) -> Unit) {
        // check patterns
        var matched = false
        val um = urlP.matcher(value)
        while (um.find()) { add(um.group(), "url", source); matched = true }
        val em = emailP.matcher(value)
        while (em.find()) { add(em.group(), "email", source); matched = true }
        val im = ipP.matcher(value)
        while (im.find()) { add(im.group(), "ip", source); matched = true }
        if (!matched && value.length in 3..200) {
            // generic string
            add(value, "string", source)
        }
    }

    private fun categorizeAll(text: String, source: String, add: (String, String, String) -> Unit) {
        // urls
        val um = urlP.matcher(text)
        while (um.find()) add(um.group(), "url", source)
        val em = emailP.matcher(text)
        while (em.find()) add(em.group(), "email", source)
        val im = ipP.matcher(text)
        while (im.find()) add(im.group(), "ip", source)
    }
}

private fun generateSequence(next: () -> String?): Sequence<String> = sequence { var v = next(); while (v != null) { yield(v); v = next() } }
