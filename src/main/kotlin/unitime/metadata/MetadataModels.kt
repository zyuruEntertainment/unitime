package unitime.metadata

import kotlinx.serialization.Serializable

@Serializable
data class ApkMetadata(
    val originalFilename: String,
    val inputPath: String,
    val size: Long,
    val sha256: String,
    val entryCount: Int,
    val dexFiles: List<String>,
    val nativeAbis: List<String>,
    val hasManifest: Boolean,
    val hasResourcesArsc: Boolean,
    val createdAt: String,
    val unitimeVersion: String,
)

@Serializable
data class ManifestMetadata(
    val packageName: String? = null,
    val versionCode: String? = null,
    val versionName: String? = null,
    val minSdk: String? = null,
    val targetSdk: String? = null,
    val maxSdk: String? = null,
    val applicationLabel: String? = null,
    val applicationName: String? = null,
    val applicationIcon: String? = null,
    val theme: String? = null,
    val allowBackup: String? = null,
    val debuggable: String? = null,
    val activities: List<String> = emptyList(),
    val services: List<String> = emptyList(),
    val receivers: List<String> = emptyList(),
    val providers: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val features: List<String> = emptyList(),
    val libraries: List<String> = emptyList(),
    val launchActivity: String? = null,
)

@Serializable
data class Checksums(
    val apkSha256: String,
    val files: Map<String, String> = emptyMap(),
)

@Serializable
data class ToolVersions(
    val apktool: String? = null,
    val jadx: String? = null,
    val unitime: String,
)

@Serializable
data class NativeLibInfo(
    val abi: String,
    val filename: String,
    val size: Long,
    val sha256: String,
)

@Serializable
data class ReconstructionStatus(
    val status: String,
    val startedAt: String,
    val completedAt: String? = null,
    val completedStages: List<String> = emptyList(),
    val failedStages: List<String> = emptyList(),
    val skippedStages: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)

@Serializable
data class ProjectDescriptor(
    val unitimeVersion: String,
    val projectName: String,
    val sourceApk: Map<String, String>,
    val packageName: String? = null,
    val versionCode: String? = null,
    val versionName: String? = null,
    val minSdk: String? = null,
    val targetSdk: String? = null,
    val createdAt: String,
    val tools: Map<String, String?>,
    val status: String,
    val directories: Map<String, String>,
    val counts: Map<String, Int>,
)
