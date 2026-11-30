package unitime.analysis

import kotlinx.serialization.Serializable

@Serializable
data class SecurityFinding(
    val severity: String,
    val title: String,
    val description: String,
    val evidence: String? = null,
    val remediation: String? = null,
)

object SecurityAnalyzer {
    private val dangerousPerms = setOf(
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.CAMERA",
        "android.permission.RECORD_AUDIO",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.READ_CONTACTS",
        "android.permission.READ_SMS",
        "android.permission.SEND_SMS",
    )

    fun analyze(manifest: unitime.metadata.ManifestMetadata, rawManifestText: String?): List<SecurityFinding> {
        val list = mutableListOf<SecurityFinding>()
        if (manifest.debuggable == "true") {
            list.add(SecurityFinding("HIGH", "Debuggable application", "android:debuggable is true.", "AndroidManifest.xml", "Set debuggable false in release builds."))
        }
        if (manifest.allowBackup == "true") {
            list.add(SecurityFinding("MEDIUM", "Backup enabled", "allowBackup is true.", "AndroidManifest.xml", "Consider disabling backup for sensitive data."))
        }
        if (rawManifestText?.contains("android:usesCleartextTraffic=\"true\"") == true) {
            list.add(SecurityFinding("MEDIUM", "Cleartext traffic allowed", "usesCleartextTraffic is true.", "AndroidManifest.xml", "Enforce HTTPS."))
        }
        if (rawManifestText?.contains("networkSecurityConfig") == true) {
            list.add(SecurityFinding("INFO", "Network security config present", "Application declares a network security configuration.", "AndroidManifest.xml", "Review network_security_config.xml."))
        }
        val exportedCount = rawManifestText?.let { Regex("android:exported=\"true\"").findAll(it).count() } ?: 0
        if (exportedCount > 0) {
            list.add(SecurityFinding("MEDIUM", "Exported components", "$exportedCount components are explicitly exported.", "AndroidManifest.xml", "Ensure exported components are protected."))
        }
        if (rawManifestText?.contains("android:debuggable") == false) {
            // nothing
        }
        val exportedComponents = manifest.activities + manifest.services + manifest.receivers + manifest.providers
        // heuristic: exported components without permission attributes not detectable from parsed list; note
        if (exportedComponents.isNotEmpty()) {
            list.add(SecurityFinding("INFO", "Exported components present", "${exportedComponents.size} components declared.", "AndroidManifest.xml", "Review exported components and permissions."))
        }
        val dangerous = manifest.permissions.filter { it in dangerousPerms }
        if (dangerous.isNotEmpty()) {
            list.add(SecurityFinding("INFO", "Dangerous permissions", dangerous.joinToString(), "AndroidManifest.xml", "Ensure permissions are necessary."))
        }
        if (manifest.minSdk?.toIntOrNull()?.let { it < 21 } == true) {
            list.add(SecurityFinding("LOW", "Low minSdk", "minSdkVersion is ${manifest.minSdk}.", "AndroidManifest.xml", "Consider raising minSdk for security updates."))
        }
        return list
    }
}
