package io.singbox.compose.update

object VersionComparator {
    fun isNewer(candidate: String, current: String): Boolean {
        val candidateParts = candidate.versionParts()
        val currentParts = current.versionParts()
        val length = maxOf(candidateParts.size, currentParts.size)
        for (index in 0 until length) {
            val candidatePart = candidateParts.getOrElse(index) { 0 }
            val currentPart = currentParts.getOrElse(index) { 0 }
            if (candidatePart != currentPart) return candidatePart > currentPart
        }
        return false
    }

    private fun String.versionParts(): List<Int> =
        removePrefix("v")
            .substringBefore('-')
            .split('.')
            .mapNotNull { it.toIntOrNull() }
}
