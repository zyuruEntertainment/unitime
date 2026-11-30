package unitime.analysis

import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class AiContext(
    val projectName: String,
    val packageName: String?,
    val versionName: String?,
    val versionCode: String?,
    val classCount: Int,
    val methodCount: Int,
    val classes: List<String>,
    val dependencies: List<String>,
    val securityFindings: List<String>,
)

object AiContextExporter {
    fun build(
        projectName: String,
        packageName: String?,
        versionName: String?,
        versionCode: String?,
        classes: List<String>,
        dependencies: List<String>,
        security: List<String>,
        maxClasses: Int = 500,
    ): AiContext {
        return AiContext(
            projectName = projectName,
            packageName = packageName,
            versionName = versionName,
            versionCode = versionCode,
            classCount = classes.size,
            methodCount = 0,
            classes = classes.take(maxClasses),
            dependencies = dependencies.take(100),
            securityFindings = security.take(100),
        )
    }
}
