package dev.sabti.againandagain.core.appearance

import kotlin.test.Test
import kotlin.test.assertEquals

class AppearanceTest {
    @Test
    fun lightIsTheDefault() {
        assertEquals(Appearance.LIGHT, Appearance.DEFAULT)
    }

    @Test
    fun storedNamesAreReadBack() {
        Appearance.entries.forEach { assertEquals(it, Appearance.fromStored(it.name)) }
    }

    @Test
    fun missingOrUnknownValuesFallBackToTheDefault() {
        assertEquals(Appearance.DEFAULT, Appearance.fromStored(null))
        assertEquals(Appearance.DEFAULT, Appearance.fromStored("sepia"))
        assertEquals(Appearance.DEFAULT, Appearance.fromStored("dark"))
    }
}
