package dev.sabti.againandagain.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sabti.againandagain.core.appearance.Appearance
import dev.sabti.againandagain.ui.resources.Res
import dev.sabti.againandagain.ui.resources.bricolage
import dev.sabti.againandagain.ui.resources.caudex_bold
import dev.sabti.againandagain.ui.resources.caudex_regular
import dev.sabti.againandagain.ui.resources.caveat
import dev.sabti.againandagain.ui.resources.recursive_casual
import org.jetbrains.compose.resources.Font

/**
 * The look of own it on every platform, taken from the sabti.dev design (D-077): light paper, coffee-brown actions,
 * a cream caramel for what is due, Caudex titles and Bricolage Grotesque text, with flat surfaces and thin rules.
 * Its dark mode is the site's dark brown one. Light is the default; the settings can pick dark or the system's
 * setting (D-089).
 */
@Composable
fun AppTheme(darkTheme: Boolean = Appearance.DEFAULT.isDark(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = appTypography(),
        shapes = AppShapes,
        content = content,
    )
}

/** Handwritten notes, as in the site's margins. */
@Composable
fun noteFontFamily(): FontFamily = FontFamily(Font(Res.font.caveat, FontWeight.Medium))

/** The casual monospace of the site's tagline, used for short status labels. */
@Composable
fun casualFontFamily(): FontFamily = FontFamily(Font(Res.font.recursive_casual))

@Composable
private fun appTypography(): Typography {
    val title = FontFamily(Font(Res.font.caudex_regular), Font(Res.font.caudex_bold, FontWeight.Bold))
    val body = FontFamily(
        Font(Res.font.bricolage, FontWeight.Normal),
        Font(Res.font.bricolage, FontWeight.Medium),
        Font(Res.font.bricolage, FontWeight.SemiBold),
    )
    val base = Typography()
    fun TextStyle.titles() = copy(fontFamily = title, fontWeight = FontWeight.Bold)
    fun TextStyle.text(weight: FontWeight = FontWeight.Normal) = copy(fontFamily = body, fontWeight = weight)
    return base.copy(
        displayLarge = base.displayLarge.titles(),
        displayMedium = base.displayMedium.titles(),
        displaySmall = base.displaySmall.titles(),
        headlineLarge = base.headlineLarge.titles(),
        headlineMedium = base.headlineMedium.titles(),
        headlineSmall = base.headlineSmall.titles(),
        titleLarge = base.titleLarge.titles(),
        titleMedium = base.titleMedium.titles().copy(fontSize = 17.sp),
        titleSmall = base.titleSmall.text(FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.text().copy(fontSize = 17.sp, lineHeight = 27.sp),
        bodyMedium = base.bodyMedium.text(),
        bodySmall = base.bodySmall.text(),
        labelLarge = base.labelLarge.text(FontWeight.SemiBold),
        labelMedium = base.labelMedium.text(FontWeight.Medium),
        labelSmall = base.labelSmall.text(FontWeight.Medium),
    )
}

// The site's light palette: page #e1e1db, text #262625, muted #5f606b, links #6f3b1c, rules #cfcec5, band #d3d2c8.

/** Whether this appearance shows the dark colors now, reading the system's setting for [Appearance.SYSTEM]. */
@Composable
fun Appearance.isDark(): Boolean = when (this) {
    Appearance.LIGHT -> false
    Appearance.DARK -> true
    Appearance.SYSTEM -> isSystemInDarkTheme()
}

private val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF6F3B1C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE8D5C4),
    onPrimaryContainer = Color(0xFF2A1609),
    secondary = Color(0xFF5F606B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEBE3D6),
    onSecondaryContainer = Color(0xFF3B2E2A),
    tertiary = Color(0xFF8A4B14),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF1DDC2),
    onTertiaryContainer = Color(0xFF3B2E2A),
    error = Color(0xFFA4281C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF6D8D2),
    onErrorContainer = Color(0xFF3F0702),
    background = Color(0xFFE1E1DB),
    onBackground = Color(0xFF262625),
    surface = Color(0xFFE1E1DB),
    onSurface = Color(0xFF262625),
    surfaceVariant = Color(0xFFD3D2C8),
    onSurfaceVariant = Color(0xFF5F606B),
    outline = Color(0xFF8C8B82),
    outlineVariant = Color(0xFFC4C3B8),
    surfaceContainerLowest = Color(0xFFF2F1EC),
    surfaceContainerLow = Color(0xFFE8E8E2),
    surfaceContainer = Color(0xFFDBDAD3),
    surfaceContainerHigh = Color(0xFFD3D2C8),
    surfaceContainerHighest = Color(0xFFCAC9BF),
)

// The site's dark palette: page #3b2e2a, text #e1e1db, muted #b3a497, links #e69f67, rules #574743, band #2a201d.
private val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFFE69F67),
    onPrimary = Color(0xFF3B1D08),
    primaryContainer = Color(0xFF5A3A2A),
    onPrimaryContainer = Color(0xFFF6DCC4),
    secondary = Color(0xFFB3A497),
    onSecondary = Color(0xFF2A201D),
    secondaryContainer = Color(0xFF4A3A35),
    onSecondaryContainer = Color(0xFFEDE0D6),
    tertiary = Color(0xFFE6B98A),
    onTertiary = Color(0xFF3B2410),
    tertiaryContainer = Color(0xFF5C4030),
    onTertiaryContainer = Color(0xFFF6E3CC),
    error = Color(0xFFFFB4A9),
    onError = Color(0xFF5F1409),
    errorContainer = Color(0xFF7E2A1F),
    onErrorContainer = Color(0xFFFFDAD4),
    background = Color(0xFF3B2E2A),
    onBackground = Color(0xFFE1E1DB),
    surface = Color(0xFF3B2E2A),
    onSurface = Color(0xFFE1E1DB),
    surfaceVariant = Color(0xFF4A3B36),
    onSurfaceVariant = Color(0xFFB3A497),
    outline = Color(0xFF8C7B72),
    outlineVariant = Color(0xFF574743),
    surfaceContainerLowest = Color(0xFF2A201D),
    surfaceContainerLow = Color(0xFF332824),
    surfaceContainer = Color(0xFF42342F),
    surfaceContainerHigh = Color(0xFF4A3B36),
    surfaceContainerHighest = Color(0xFF544540),
)

// The site is flat, with square-ish corners and thin rules instead of shadows.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(6.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(12.dp),
)
