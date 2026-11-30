package unitime.analysis

import kotlinx.serialization.Serializable

@Serializable
data class FileIndexEntry(
    val path: String,
    val size: Long,
    val sha256: String,
    val type: String,
    val origin: String? = null,
)

@Serializable
data class ClassIndexEntry(
    val fqn: String,
    val packageName: String?,
    val sourcePath: String?,
    val smaliPath: String?,
    val dex: String?,
    val modifiers: String?,
    val methodCount: Int?,
    val fieldCount: Int?,
    val innerClasses: List<String> = emptyList(),
)

@Serializable
data class MethodIndexEntry(
    val className: String,
    val name: String,
    val signature: String?,
    val returnType: String?,
    val parameters: List<String> = emptyList(),
    val access: String? = null,
)

@Serializable
data class FieldIndexEntry(
    val className: String,
    val name: String,
    val type: String?,
    val access: String? = null,
)

@Serializable
data class ResourceIndexEntry(
    val type: String,
    val name: String,
    val qualifiers: String?,
    val path: String,
    val id: String?,
)

@Serializable
data class DexMappingEntry(
    val dex: String,
    val smaliDir: String,
    val sourceCount: Int,
)

// package hierarchy serializer helper
typealias PackageHierarchy = Map<String, Any?>
