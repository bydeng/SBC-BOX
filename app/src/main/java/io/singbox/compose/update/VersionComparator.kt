package io.singbox.compose.update

object VersionComparator {
    fun isNewer(candidate: String, current: String): Boolean =
        compare(candidate, current) > 0

    fun compare(candidate: String, current: String): Int {
        val candidateParts = candidate.versionParts()
        val currentParts = current.versionParts()
        val length = maxOf(candidateParts.size, currentParts.size)
        for (index in 0 until length) {
            val candidatePart = candidateParts.getOrElse(index) { 0 }
            val currentPart = currentParts.getOrElse(index) { 0 }
            if (candidatePart != currentPart) return candidatePart.compareTo(currentPart)
        }
        return 0
    }

    private fun String.versionParts(): List<Int> =
        removePrefix("v")
            .substringBefore('-')
            .split('.')
            .mapNotNull { it.toIntOrNull() }
}
