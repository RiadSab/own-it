package dev.sabti.againandagain.core

import kotlin.test.Test
import kotlin.test.assertTrue

class AppInfoTest {
    @Test
    fun technicalNameUsesOnlyCharactersAllowedInPathsAndUrls() {
        val allowed = AppInfo.TECHNICAL_NAME.all { it in 'a'..'z' || it in '0'..'9' || it == '-' }

        assertTrue(allowed, "Unexpected character in ${AppInfo.TECHNICAL_NAME}")
    }

    @Test
    fun versionHasThreeNumericParts() {
        val parts = AppInfo.VERSION.split('.')

        assertTrue(parts.size == 3 && parts.all { part -> part.toIntOrNull() != null })
    }
}
