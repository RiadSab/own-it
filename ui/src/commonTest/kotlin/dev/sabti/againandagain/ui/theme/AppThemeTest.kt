package dev.sabti.againandagain.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AppThemeTest {
    @Test
    fun lightAndDarkThemesKeepTextReadableOnTheirSurfaces() = runComposeUiTest {
        val light = mutableListOf<Color>()
        val dark = mutableListOf<Color>()
        setContent {
            AppTheme(darkTheme = false) {
                MaterialTheme.colorScheme.run {
                    light +=
                        listOf(surface, onSurface, tertiaryContainer, onTertiaryContainer)
                }
            }
            AppTheme(darkTheme = true) {
                MaterialTheme.colorScheme.run {
                    dark +=
                        listOf(surface, onSurface, tertiaryContainer, onTertiaryContainer)
                }
            }
        }
        runOnIdle {
            assertTrue(light[0].luminance() > 0.8f, "The light surface is light")
            assertTrue(dark[0].luminance() < 0.05f, "The dark surface is dark")
            listOf(light, dark).forEach { (surface, onSurface, due, onDue) ->
                assertTrue(contrast(surface, onSurface) >= 7f, "Body text has AAA contrast")
                assertTrue(contrast(due, onDue) >= 4.5f, "Due labels have AA contrast")
            }
        }
    }

    // The WCAG contrast ratio between two colors, from 1 to 21.
    private fun contrast(first: Color, second: Color): Float {
        val (lighter, darker) = listOf(first.luminance(), second.luminance()).sortedDescending()
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
