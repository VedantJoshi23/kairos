package io.github.vedantjoshi23.kairos.core.designsystem

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Brand colours, identical in both themes and never taken from a skin (UX-BRIEF §1.2; FEAT-ARRIVAL-ALARM §8). */
object Brand {
    val Ink = Color(0xFF0E1A24)
    val Amber = Color(0xFFFFB547)
    val Teal = Color(0xFF14A3AD)
    val TealLight = Color(0xFF7DD3D8)
    val AlarmBg = Color(0xFF0A0F16)
    val AlarmOn = Color(0xFFFFFFFF)
    val AlarmMuted = Color(0xFFC9D1DC)
    val AlarmTonal = Color(0xFF212A35)
    val Coral = Color(0xFFFF8A75)
    val OnCoral = Color(0xFF1A0500)
}

private val Light = lightColorScheme(
    primary = Color(0xFF0B5C63), onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBEC), onPrimaryContainer = Color(0xFF00363B),
    secondary = Color(0xFF8A5300), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB0), onSecondaryContainer = Color(0xFF2C1700),
    tertiary = Color(0xFF4A5A8A),
    background = Color(0xFFFBFAF7), onBackground = Color(0xFF161B22),
    surface = Color(0xFFFBFAF7), onSurface = Color(0xFF161B22),
    surfaceContainerLow = Color(0xFFF6F5F1), surfaceContainer = Color(0xFFF2F1EC),
    surfaceContainerHigh = Color(0xFFECEBE5), surfaceContainerHighest = Color(0xFFE5E4DE),
    onSurfaceVariant = Color(0xFF4A5260), outline = Color(0xFF757D8A), outlineVariant = Color(0xFFC9CDD3),
    error = Color(0xFFB3261E), onError = Color.White,
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
    scrim = Color.Black,
)
private val Dark = darkColorScheme(
    primary = Color(0xFF7DD3D8), onPrimary = Color(0xFF00363B),
    primaryContainer = Color(0xFF0B4F55), onPrimaryContainer = Color(0xFFCDEBEC),
    secondary = Color(0xFFFFB547), onSecondary = Color(0xFF452B00),
    secondaryContainer = Color(0xFF5C3A00), onSecondaryContainer = Color(0xFFFFDDB0),
    tertiary = Color(0xFFB7C4F5),
    background = Color(0xFF10151C), onBackground = Color(0xFFE6E9EE),
    surface = Color(0xFF10151C), onSurface = Color(0xFFE6E9EE),
    surfaceContainerLow = Color(0xFF141A22), surfaceContainer = Color(0xFF182029),
    surfaceContainerHigh = Color(0xFF212A35), surfaceContainerHighest = Color(0xFF2A3440),
    onSurfaceVariant = Color(0xFFB4BCC8), outline = Color(0xFF8B94A1), outlineVariant = Color(0xFF343D49),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color.Black,
)

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Bundled OFL fonts, never downloaded (Law 9: offline). */
val Inter = FontFamily(variable(R.font.inter, 400), variable(R.font.inter, 500), variable(R.font.inter, 600))
val SpaceGrotesk = FontFamily(variable(R.font.space_grotesk, 500), variable(R.font.space_grotesk, 600))

private fun style(family: FontFamily, weight: Int, size: Int, line: Int, tracking: Double) =
    TextStyle(fontFamily = family, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp, letterSpacing = tracking.sp)

private val KairosTypography = Typography(
    displayLarge = style(SpaceGrotesk, 500, 64, 72, -0.5),
    displayMedium = style(SpaceGrotesk, 500, 48, 56, 0.0),
    displaySmall = style(SpaceGrotesk, 500, 40, 48, 0.0),
    headlineLarge = style(SpaceGrotesk, 600, 32, 40, 0.0),
    headlineMedium = style(SpaceGrotesk, 600, 28, 36, 0.0),
    headlineSmall = style(SpaceGrotesk, 600, 24, 32, 0.0),
    titleLarge = style(Inter, 600, 22, 28, 0.0),
    titleMedium = style(Inter, 600, 16, 24, 0.1),
    titleSmall = style(Inter, 500, 14, 20, 0.1),
    bodyLarge = style(Inter, 400, 16, 24, 0.15),
    bodyMedium = style(Inter, 400, 14, 20, 0.15),
    bodySmall = style(Inter, 400, 12, 16, 0.2),
    labelLarge = style(Inter, 600, 14, 20, 0.1),
    labelMedium = style(Inter, 500, 12, 16, 0.3),
    labelSmall = style(Inter, 500, 11, 16, 0.3),
)

/** Tabular figures, so distances and times do not jitter as they update. */
val TextStyle.tabular: TextStyle get() = copy(fontFeatureSettings = "tnum")

private val KairosShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** True when the in-app toggle is on or system animations are off (STD-ACCESSIBILITY rule 4). */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Duration in ms, or 0 under reduced motion. */
@Composable
fun motionMs(ms: Int): Int = if (LocalReducedMotion.current) 0 else ms

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** UI chrome uses these tokens, never skin colours (STD-ACCESSIBILITY rule 5). */
@Composable
fun KairosTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    reduceMotion: Boolean = false,
    dark: Boolean = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    },
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemOff = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    CompositionLocalProvider(LocalReducedMotion provides (reduceMotion || systemOff)) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            typography = KairosTypography,
            shapes = KairosShapes,
            content = content,
        )
    }
}

/** True when the system animation scale is 0 (the Settings switch shows on and disabled). */
fun systemAnimationsOff(context: android.content.Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/**
 * Floating map chrome (UX-BRIEF §1.3, elevation level 2): opaque, a 1 dp outlineVariant
 * edge and a shadow, so it stays legible over any skin.
 */
@Composable
fun ChromeSurface(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    border: Color = MaterialTheme.colorScheme.outlineVariant,
    borderWidth: Dp = 1.dp,
    color: Color = MaterialTheme.colorScheme.surface,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = color,
            shadowElevation = 3.dp,
            border = BorderStroke(borderWidth, border),
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            shadowElevation = 3.dp,
            border = BorderStroke(borderWidth, border),
            content = content,
        )
    }
}
