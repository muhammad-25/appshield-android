package com.appblocker.shield.data

/**
 * Enforces manual character-by-character typing for password fields by rejecting
 * multi-character insertions coming from clipboard paste, keyboard clipboard bars,
 * autofill, or hardware Ctrl+V shortcuts.
 */
object ManualTypingGuard {

    const val PASTE_BLOCKED_MESSAGE =
        "Copy-paste dinonaktifkan. Ketik password secara manual."

    fun isAllowedManualEdit(previous: String, next: String): Boolean {
        val minLen = minOf(previous.length, next.length)
        var prefixLen = 0
        while (prefixLen < minLen && previous[prefixLen] == next[prefixLen]) {
            prefixLen++
        }
        var suffixLen = 0
        while (suffixLen < (minLen - prefixLen) &&
            previous[previous.length - 1 - suffixLen] == next[next.length - 1 - suffixLen]
        ) {
            suffixLen++
        }
        val insertedCount = next.length - prefixLen - suffixLen
        return insertedCount <= 1
    }
}
