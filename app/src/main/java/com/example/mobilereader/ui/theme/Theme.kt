package com.example.mobilereader.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.example.mobilereader.data.AppTheme

object FixedWhiteColors {
    val primary = Color(0xFF526B5D)
    val secondary = Color(0xFF7D9184)
    val tertiary = Color(0xFFA47B69)
    val background = Color(0xFFFAF7F0)
    val text = Color(0xFF292923)
    val idiomHighlight = Color(0xFFE4EBDD)
}

object FixedOledColors {
    val primary = Color(0xFFA8CDB5)
    val secondary = Color(0xFFB3CBBC)
    val tertiary = Color(0xFFEBBCA8)
    val background = Color(0xFF000000)
    val text = Color(0xFFE3E3DD)
    val idiomHighlight = Color(0xFFF0C65A)
}

private val oledSurfaceContainer = Color(0xFF161817)
private val oledSurfaceContainerHigh = Color(0xFF1B211D)
private val oledSurfaceContainerHighest = Color(0xFF2A312D)
private val oledSecondaryContainer = Color(0xFF34483E)

private val lightOnSoftAccent = lerp(FixedWhiteColors.text, Color.Black, 0.40f)
private val lightSecondaryText = lerp(FixedWhiteColors.text, FixedWhiteColors.primary, 0.40f)
private val lightPrimaryContainer = lerp(
    FixedWhiteColors.background,
    FixedWhiteColors.primary,
    0.17f,
)
private val lightSecondaryContainer = lerp(
    FixedWhiteColors.background,
    FixedWhiteColors.secondary,
    0.26f,
)
private val lightTertiaryContainer = lerp(
    FixedWhiteColors.background,
    FixedWhiteColors.tertiary,
    0.23f,
)
private val lightSurfaceContainerLow = lerp(
    FixedWhiteColors.background,
    FixedWhiteColors.secondary,
    0.05f,
)
private val lightSurfaceContainer = lerp(
    FixedWhiteColors.background,
    FixedWhiteColors.secondary,
    0.10f,
)
private val lightSurfaceContainerHigh = lerp(
    FixedWhiteColors.background,
    FixedWhiteColors.secondary,
    0.17f,
)
private val lightSurfaceContainerHighest = lerp(
    FixedWhiteColors.background,
    FixedWhiteColors.secondary,
    0.27f,
)


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MobileReaderTheme(
    theme: AppTheme,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = appColorSchemeFor(theme, dynamicColor)
    val extras = mobileReaderColorsFor(theme, colorScheme, dynamicColor)

    CompositionLocalProvider(LocalMobileReaderColors provides extras) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            content = content,
        )
    }
}


@Composable
fun appColorSchemeFor(theme: AppTheme, dynamicColor: Boolean): ColorScheme {
    if (!dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return colorSchemeFor(theme)
    }
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(theme, dynamicColor, context, configuration) {
        val dynamicScheme = if (theme.isDark()) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
        resolveAppColorScheme(theme, dynamicScheme)
    }
}

internal fun resolveAppColorScheme(
    theme: AppTheme,
    dynamicScheme: ColorScheme?,
): ColorScheme = dynamicScheme ?: colorSchemeFor(theme)


fun AppTheme.isDark(): Boolean = this == AppTheme.OLED


fun colorSchemeFor(theme: AppTheme): ColorScheme = when (theme) {
    AppTheme.WHITE -> LightColorScheme
    AppTheme.OLED -> MidnightColorScheme
}


val AppTheme.swatch: Pair<Color, Color>
    get() = when (this) {
        AppTheme.WHITE -> FixedWhiteColors.background to FixedWhiteColors.primary
        AppTheme.OLED -> FixedOledColors.background to FixedOledColors.primary
    }


@Immutable
data class MobileReaderExtraColors(

    val headerTop: Color,
    val headerBottom: Color,

    val glass: Color,

    val chip: Color,

    val pill: Color,

    val pill60: Color,

    val lift: Color,

    val nav: Color,

    val folder: Color,

    val ink: Color,

    val ink2: Color,
)

private val LightExtraColors = MobileReaderExtraColors(
    headerTop = lightPrimaryContainer,
    headerBottom = lightSurfaceContainerLow,
    glass = FixedWhiteColors.background.copy(alpha = 0.55f),
    chip = lightSurfaceContainerHigh,
    pill = FixedWhiteColors.background.copy(alpha = 0.94f),
    pill60 = FixedWhiteColors.background.copy(alpha = 0.62f),
    lift = FixedWhiteColors.background.copy(alpha = 0.82f),
    nav = lightSurfaceContainerHigh,
    folder = FixedWhiteColors.primary.copy(alpha = 0.13f),
    ink = FixedWhiteColors.text,
    ink2 = lightSecondaryText,
)

private val MidnightExtraColors = MobileReaderExtraColors(
    headerTop = Color(0xFF131A14),
    headerBottom = FixedOledColors.background,
    glass = Color.White.copy(alpha = 0.08f),
    chip = oledSurfaceContainerHigh,
    pill = oledSurfaceContainerHigh.copy(alpha = 0.94f),
    pill60 = oledSurfaceContainerHigh.copy(alpha = 0.60f),
    lift = Color(0xFF1E241E).copy(alpha = 0.84f),
    nav = oledSurfaceContainerHigh,
    folder = FixedOledColors.primary.copy(alpha = 0.14f),
    ink = FixedOledColors.text,
    ink2 = Color(0xFFB9C2B8),
)

val LocalMobileReaderColors = staticCompositionLocalOf { LightExtraColors }

private fun fixedMobileReaderColors(theme: AppTheme): MobileReaderExtraColors = when (theme) {
    AppTheme.WHITE -> LightExtraColors
    AppTheme.OLED -> MidnightExtraColors
}


internal fun mobileReaderColorsFor(
    theme: AppTheme,
    scheme: ColorScheme,
    dynamicColor: Boolean,
): MobileReaderExtraColors = if (
    dynamicColor &&
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
) {
    dynamicMobileReaderColors(scheme, dark = theme.isDark())
} else {
    fixedMobileReaderColors(theme)
}


internal fun dynamicMobileReaderColors(scheme: ColorScheme, dark: Boolean): MobileReaderExtraColors {
    val raisedSurface = if (dark) scheme.surfaceContainerHighest else scheme.surfaceContainerLowest
    return MobileReaderExtraColors(
        headerTop = scheme.primaryContainer,
        headerBottom = scheme.surfaceContainerLow,
        glass = if (dark) {
            scheme.onPrimaryContainer.copy(alpha = 0.10f)
        } else {
            scheme.surfaceContainerLowest.copy(alpha = 0.62f)
        },
        chip = scheme.surfaceContainerHigh,
        pill = raisedSurface.copy(alpha = 0.94f),
        pill60 = raisedSurface.copy(alpha = 0.62f),
        lift = scheme.surfaceContainerHigh.copy(alpha = 0.84f),
        nav = scheme.surfaceContainerHigh,
        folder = scheme.primary.copy(alpha = if (dark) 0.20f else 0.14f),
        ink = scheme.onPrimaryContainer,
        ink2 = scheme.onPrimaryContainer.copy(alpha = 0.76f),
    )
}


private val LightColorScheme: ColorScheme = lightColorScheme(
    primary = FixedWhiteColors.primary,
    onPrimary = Color.White,
    primaryContainer = lightPrimaryContainer,
    onPrimaryContainer = FixedWhiteColors.text,
    inversePrimary = lerp(FixedWhiteColors.background, FixedWhiteColors.primary, 0.40f),
    secondary = FixedWhiteColors.secondary,
    onSecondary = lightOnSoftAccent,
    secondaryContainer = lightSecondaryContainer,
    onSecondaryContainer = FixedWhiteColors.text,
    tertiary = FixedWhiteColors.tertiary,
    onTertiary = lightOnSoftAccent,
    tertiaryContainer = lightTertiaryContainer,
    onTertiaryContainer = FixedWhiteColors.text,
    background = FixedWhiteColors.background,
    onBackground = FixedWhiteColors.text,
    surface = FixedWhiteColors.background,
    onSurface = FixedWhiteColors.text,
    surfaceVariant = lerp(FixedWhiteColors.background, FixedWhiteColors.secondary, 0.16f),
    onSurfaceVariant = lightSecondaryText,
    surfaceTint = FixedWhiteColors.primary,
    inverseSurface = lerp(FixedWhiteColors.text, FixedWhiteColors.primary, 0.22f),
    inverseOnSurface = FixedWhiteColors.background,
    error = Color(0xFF8C4030),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD3),
    onErrorContainer = Color(0xFF3A0A02),
    outline = lerp(FixedWhiteColors.secondary, FixedWhiteColors.text, 0.35f),
    outlineVariant = lerp(FixedWhiteColors.background, FixedWhiteColors.secondary, 0.48f),
    scrim = Color(0xFF000000),
    surfaceBright = FixedWhiteColors.background,
    surfaceDim = lerp(FixedWhiteColors.background, FixedWhiteColors.secondary, 0.30f),
    surfaceContainerLowest = FixedWhiteColors.background,
    surfaceContainerLow = lightSurfaceContainerLow,
    surfaceContainer = lightSurfaceContainer,
    surfaceContainerHigh = lightSurfaceContainerHigh,
    surfaceContainerHighest = lightSurfaceContainerHighest,
)



private val MidnightColorScheme: ColorScheme = darkColorScheme(
    primary = FixedOledColors.primary,
    onPrimary = Color(0xFF06140B),
    primaryContainer = FixedOledColors.primary,
    onPrimaryContainer = Color(0xFF06140B),
    inversePrimary = Color(0xFF3E634D),
    secondary = FixedOledColors.secondary,
    onSecondary = Color(0xFF14301F),
    secondaryContainer = oledSecondaryContainer,
    onSecondaryContainer = Color(0xFFD6E8DC),
    tertiary = FixedOledColors.tertiary,
    onTertiary = Color(0xFF47271A),
    tertiaryContainer = Color(0xFF5D3A2B),
    onTertiaryContainer = Color(0xFFFFDBCC),
    background = FixedOledColors.background,
    onBackground = FixedOledColors.text,
    surface = FixedOledColors.background,
    onSurface = FixedOledColors.text,
    surfaceVariant = Color(0xFF2A332B),
    onSurfaceVariant = Color(0xFF8D998C),
    surfaceTint = FixedOledColors.primary,
    inverseSurface = FixedOledColors.text,
    inverseOnSurface = Color(0xFF1A1F1A),
    error = Color(0xFFFF9E93),
    onError = Color(0xFF5A1408),
    errorContainer = Color(0xFF7A2A1C),
    onErrorContainer = Color(0xFFFFDAD3),
    outline = Color(0xFF56655A),
    outlineVariant = Color(0xFF354036),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF262B26),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF121612),
    surfaceContainerLow = Color(0xFF0A0C0A),
    surfaceContainer = oledSurfaceContainer,
    surfaceContainerHigh = oledSurfaceContainerHigh,
    surfaceContainerHighest = oledSurfaceContainerHighest,
)
