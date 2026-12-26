package com.appblocker.shield

import com.appblocker.shield.data.ManualTypingGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualTypingGuardTest {

    @Test
    fun allowsSingleCharacterManualTypingAndReplacements() {
        assertTrue(ManualTypingGuard.isAllowedManualEdit("", "S"))
        assertTrue(ManualTypingGuard.isAllowedManualEdit("Shiel", "Shield"))
        assertTrue(ManualTypingGuard.isAllowedManualEdit("Shild", "Shield"))
        assertTrue(ManualTypingGuard.isAllowedManualEdit("Shiald", "Shield"))
    }

    @Test
    fun allowsSingleAndMultiCharacterDeletions() {
        assertTrue(ManualTypingGuard.isAllowedManualEdit("Shield", "Shiel"))
        assertTrue(ManualTypingGuard.isAllowedManualEdit("Shield2026", "Shield"))
        assertTrue(ManualTypingGuard.isAllowedManualEdit("Shield2026", ""))
        assertTrue(ManualTypingGuard.isAllowedManualEdit("", ""))
    }

    @Test
    fun blocksMultiCharacterPasteAndAutofill() {
        assertFalse(ManualTypingGuard.isAllowedManualEdit("", "Shield2026"))
        assertFalse(ManualTypingGuard.isAllowedManualEdit("", "ab"))
        assertFalse(ManualTypingGuard.isAllowedManualEdit("Sh", "Shield2026"))
        assertFalse(ManualTypingGuard.isAllowedManualEdit("Sh26", "Shield2026"))
        assertFalse(ManualTypingGuard.isAllowedManualEdit("abc", "Shield2026"))
    }
}
