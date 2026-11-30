package unitime.analysis

import kotlinx.serialization.Serializable

@Serializable
data class DependencyEntry(
    val namespace: String,
    val type: String, // confirmed/heuristic
    val classCount: Int,
)

object DependencyAnalyzer {
    private val known = mapOf(
        "androidx." to "AndroidX",
        "android.support." to "Android Support Library",
        "com.google.android." to "Google Play Services / Google",
        "com.google.firebase." to "Firebase",
        "okhttp3." to "OkHttp",
        "retrofit2." to "Retrofit",
        "com.squareup." to "Square",
        "org.jetbrains.kotlin." to "Kotlin",
        "kotlinx." to "KotlinX",
        "org.apache." to "Apache",
        "com.fasterxml.jackson." to "Jackson",
        "io.reactivex." to "RxJava",
    )

    fun analyze(classes: List<String>): List<DependencyEntry> {
        val counts = mutableMapOf<String, Int>()
        for (c in classes) {
            val ns = c.substringBeforeLast('.', "").substringBefore('$')
            // top 2-3 segments
            val parts = ns.split('.')
            val prefix = if (parts.size >= 2) parts.take(2).joinToString(".") + "." else ns + "."
            counts[prefix] = (counts[prefix] ?: 0) + 1
        }
        val result = mutableListOf<DependencyEntry>()
        for ((ns, cnt) in counts) {
            val type = if (known.keys.any { ns.startsWith(it) }) "confirmed" else "heuristic"
            result.add(DependencyEntry(ns, type, cnt))
        }
        return result.sortedByDescending { it.classCount }
    }
}
