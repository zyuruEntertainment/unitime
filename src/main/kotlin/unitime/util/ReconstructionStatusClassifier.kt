package unitime.util

object ReconstructionStatusClassifier {
    fun classify(
        manifestExists: Boolean,
        failedStages: List<String>,
        skippedStages: List<String>,
        intentionalSkippedStages: List<String>,
        warnings: List<String>,
    ): String {
        if (!manifestExists) return "failed"
        val degradedSkipped = skippedStages.filter { it !in intentionalSkippedStages }
        return if (failedStages.isNotEmpty() || degradedSkipped.isNotEmpty() || warnings.isNotEmpty()) "partial" else "complete"
    }
}
