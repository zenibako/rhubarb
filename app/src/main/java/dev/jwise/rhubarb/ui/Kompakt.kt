package dev.jwise.rhubarb.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jwise.rhubarb.R

// The Kompakt (E Ink) look, following the kompakt-eink-ui skill in zenibako/MMD: black on white,
// hierarchy by weight (Lato Black titles, Medium content), no colour, no motion, no ripples.

val Ink = Color.Black
val Paper = Color.White

object Kompakt {
    val BarHeight = 64.dp
    val BarRule = 3.dp
    val TextInset = 16.dp
    val Touch = 48.dp
}

/** Every colour role is black or white, so stock M3 components draw as outlines and fills. */
val EInkScheme: ColorScheme = lightColorScheme(
    primary = Ink, onPrimary = Paper,
    primaryContainer = Paper, onPrimaryContainer = Ink,
    secondary = Ink, onSecondary = Paper,
    secondaryContainer = Paper, onSecondaryContainer = Ink,
    tertiary = Ink, onTertiary = Paper,
    tertiaryContainer = Paper, onTertiaryContainer = Ink,
    error = Ink, onError = Paper,
    errorContainer = Paper, onErrorContainer = Ink,
    background = Paper, onBackground = Ink,
    surface = Paper, onSurface = Ink,
    surfaceVariant = Paper, onSurfaceVariant = Ink,
    surfaceTint = Paper,
    inverseSurface = Ink, inverseOnSurface = Paper, inversePrimary = Paper,
    outline = Ink, outlineVariant = Ink,
    scrim = Color.Transparent,
    surfaceBright = Paper, surfaceDim = Paper,
    surfaceContainerLowest = Paper, surfaceContainerLow = Paper,
    surfaceContainer = Paper, surfaceContainerHigh = Paper,
    surfaceContainerHighest = Paper,
)

// Lato Medium (500) is SemiBold here: MMD ships no Medium, and Regular reads too light on the panel.
private val Lato = FontFamily(
    Font(R.font.lato_regular, FontWeight.Normal),
    Font(R.font.lato_semi_bold, FontWeight.Medium),
    Font(R.font.lato_bold, FontWeight.Bold),
    Font(R.font.lato_black, FontWeight.Black),
)

private fun style(size: Int, line: Int, weight: FontWeight) =
    TextStyle(fontFamily = Lato, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

/** The stock Kompakt type scale, mapped onto every M3 role so existing screens pick it up. */
val KompaktTypography = Typography(
    displayLarge = style(36, 40, FontWeight.Black),
    displayMedium = style(36, 40, FontWeight.Black),
    displaySmall = style(36, 40, FontWeight.Black),
    headlineLarge = style(36, 40, FontWeight.Black),
    headlineMedium = style(28, 32, FontWeight.Black),
    headlineSmall = style(25, 28, FontWeight.Black),
    titleLarge = style(25, 28, FontWeight.Black),
    titleMedium = style(23, 25, FontWeight.Black),
    titleSmall = style(21, 25, FontWeight.Black),
    bodyLarge = style(21, 25, FontWeight.Medium),
    bodyMedium = style(18, 22, FontWeight.Medium),
    bodySmall = style(15, 18, FontWeight.Medium),
    labelLarge = style(21, 23, FontWeight.Black),
    labelMedium = style(18, 22, FontWeight.Black),
    labelSmall = style(15, 15, FontWeight.Medium),
)

/** No motion: every M3 animation finishes in one frame, so the panel redraws once per change. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object NoMotion : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
}
