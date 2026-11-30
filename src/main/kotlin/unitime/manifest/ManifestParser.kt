package unitime.manifest

import unitime.metadata.ManifestMetadata
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

object ManifestParser {
    fun parse(file: java.io.File): ManifestMetadata {
        if (!file.exists()) return ManifestMetadata()
        val dbf = DocumentBuilderFactory.newInstance()
        dbf.isNamespaceAware = true
        dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        dbf.setFeature("http://xml.org/sax/features/external-general-entities", false)
        dbf.setFeature("http://xml.org/sax/features/external-parameter-entities", false)
        val doc = dbf.newDocumentBuilder().parse(file)
        val root = doc.documentElement
        val pkg = root.getAttribute("package")
        val verCode = root.getAttribute("android:versionCode").ifBlank { root.getAttribute("versionCode") }
        val verName = root.getAttribute("android:versionName").ifBlank { root.getAttribute("versionName") }

        val usesSdk = root.getElementsByTagName("uses-sdk").item(0) as? Element
        val minSdk = usesSdk?.getAttribute("android:minSdkVersion")?.ifBlank { usesSdk.getAttribute("minSdkVersion") }
        val targetSdk = usesSdk?.getAttribute("android:targetSdkVersion")?.ifBlank { usesSdk.getAttribute("targetSdkVersion") }
        val maxSdk = usesSdk?.getAttribute("android:maxSdkVersion")?.ifBlank { usesSdk.getAttribute("maxSdkVersion") }

        val app = root.getElementsByTagName("application").item(0) as? Element
        val label = app?.getAttribute("android:label")
        val name = app?.getAttribute("android:name")
        val icon = app?.getAttribute("android:icon")
        val theme = app?.getAttribute("android:theme")
        val allowBackup = app?.getAttribute("android:allowBackup")
        val debuggable = app?.getAttribute("android:debuggable")

        fun collect(tag: String, attr: String = "android:name"): List<String> {
            val list = mutableListOf<String>()
            val nodes = root.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val e = nodes.item(i) as? Element ?: continue
                val v = e.getAttribute(attr).ifBlank { e.getAttribute("name") }
                if (v.isNotBlank()) list.add(v)
            }
            return list
        }

        val activities = collect("activity")
        val services = collect("service")
        val receivers = collect("receiver")
        val providers = collect("provider")
        val permissions = collect("uses-permission", "android:name").ifEmpty { collect("uses-permission") }
        // permissions also may be declared as <permission>
        val features = collect("uses-feature", "android:name")
        val libs = collect("uses-library", "android:name")

        // detect launch activity
        var launch: String? = null
        val acts = root.getElementsByTagName("activity")
        for (i in 0 until acts.length) {
            val e = acts.item(i) as? Element ?: continue
            val name = e.getAttribute("android:name").ifBlank { e.getAttribute("name") }
            val filters = e.getElementsByTagName("intent-filter")
            for (j in 0 until filters.length) {
                val f = filters.item(j) as? Element ?: continue
                val actions = f.getElementsByTagName("action")
                val cats = f.getElementsByTagName("category")
                var hasMain = false; var hasLauncher = false
                for (a in 0 until actions.length) {
                    val an = (actions.item(a) as? Element)?.getAttribute("android:name") ?: ""
                    if (an == "android.intent.action.MAIN") hasMain = true
                }
                for (c in 0 until cats.length) {
                    val cn = (cats.item(c) as? Element)?.getAttribute("android:name") ?: ""
                    if (cn == "android.intent.category.LAUNCHER") hasLauncher = true
                }
                if (hasMain && hasLauncher) launch = name
            }
        }

        return ManifestMetadata(
            packageName = pkg.ifBlank { null },
            versionCode = verCode.ifBlank { null },
            versionName = verName.ifBlank { null },
            minSdk = minSdk?.ifBlank { null },
            targetSdk = targetSdk?.ifBlank { null },
            maxSdk = maxSdk?.ifBlank { null },
            applicationLabel = label?.ifBlank { null },
            applicationName = name?.ifBlank { null },
            applicationIcon = icon?.ifBlank { null },
            theme = theme?.ifBlank { null },
            allowBackup = allowBackup?.ifBlank { null },
            debuggable = debuggable?.ifBlank { null },
            activities = activities,
            services = services,
            receivers = receivers,
            providers = providers,
            permissions = permissions,
            features = features,
            libraries = libs,
        )
    }
}
