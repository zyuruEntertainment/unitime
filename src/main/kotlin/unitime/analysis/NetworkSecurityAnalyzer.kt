package unitime.analysis

import kotlinx.serialization.Serializable
import javax.xml.parsers.DocumentBuilderFactory
import java.io.File

@Serializable
data class NetworkSecurityConfig(
    val cleartextTrafficPermitted: Boolean? = null,
    val domains: List<String> = emptyList(),
    val trustAnchors: List<String> = emptyList(),
    val pins: List<String> = emptyList(),
    val debugOverrides: Boolean = false,
    val evidence: String? = null,
)

object NetworkSecurityAnalyzer {
    fun analyze(root: java.nio.file.Path): NetworkSecurityConfig {
        val cfgFile = root.resolve("resources/res/xml/network_security_config.xml").toFile()
        if (!cfgFile.exists()) {
            // search
            val found = root.toFile().walkTopDown().firstOrNull { it.name == "network_security_config.xml" }
            if (found == null) return NetworkSecurityConfig(evidence = "No network_security_config.xml found")
            return parse(found)
        }
        return parse(cfgFile)
    }

    private fun parse(f: File): NetworkSecurityConfig {
        val dbf = DocumentBuilderFactory.newInstance()
        dbf.isNamespaceAware = true
        val doc = dbf.newDocumentBuilder().parse(f)
        val root = doc.documentElement
        val cleartext = root.getAttribute("cleartextTrafficPermitted").let { if (it == "") null else it == "true" }
        val domains = mutableListOf<String>()
        val nodes = root.getElementsByTagName("domain")
        for (i in 0 until nodes.length) {
            val t = nodes.item(i).textContent.trim()
            if (t.isNotEmpty()) domains.add(t)
        }
        val anchors = mutableListOf<String>()
        val anodes = root.getElementsByTagName("certificates")
        for (i in 0 until anodes.length) {
            val src = (anodes.item(i) as? org.w3c.dom.Element)?.getAttribute("src")
            if (!src.isNullOrBlank()) anchors.add(src)
        }
        val pins = mutableListOf<String>()
        val pnodes = root.getElementsByTagName("pin")
        for (i in 0 until pnodes.length) {
            val digest = (pnodes.item(i) as? org.w3c.dom.Element)?.getAttribute("digest")
            val v = pnodes.item(i).textContent.trim()
            if (v.isNotEmpty()) pins.add(if (digest.isNullOrBlank()) v else "$digest:$v")
        }
        val debug = root.getElementsByTagName("debug-overrides").length > 0
        return NetworkSecurityConfig(
            cleartextTrafficPermitted = cleartext,
            domains = domains.distinct(),
            trustAnchors = anchors.distinct(),
            pins = pins.distinct(),
            debugOverrides = debug,
            evidence = f.path,
        )
    }
}
