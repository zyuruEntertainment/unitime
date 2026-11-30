package unitime.util

object YamlScalars {
    fun normalize(v: String?): String? {
        if (v == null) return null
        var s = v.trim()
        if (s.length >= 2 && ((s.startsWith("'") && s.endsWith("'")) || (s.startsWith("\"") && s.endsWith("\"")))) {
            s = s.substring(1, s.length - 1)
        }
        return s.trim()
    }
}
