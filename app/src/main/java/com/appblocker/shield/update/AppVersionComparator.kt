package com.appblocker.shield.update

object AppVersionComparator {

    fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').map { part ->
            part.trim().toIntOrNull() ?: 0
        }
    }

    fun isNewerVersion(currentVersion: String, candidateVersion: String): Boolean {
        val currentParts = parseVersionParts(currentVersion)
        val candidateParts = parseVersionParts(candidateVersion)
        if (candidateParts.isEmpty()) return false
        val maxLen = maxOf(currentParts.size, candidateParts.size)
        for (i in 0 until maxLen) {
            val current = currentParts.getOrElse(i) { 0 }
            val candidate = candidateParts.getOrElse(i) { 0 }
            if (candidate != current) {
                return candidate > current
            }
        }
        return false
    }
}
