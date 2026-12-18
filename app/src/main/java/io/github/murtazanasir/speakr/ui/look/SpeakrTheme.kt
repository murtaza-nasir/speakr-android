package io.github.murtazanasir.speakr.ui.look

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class SpeakrLook(
    val style: LookStyle = LookStyle.CLASSIC,
    val dark: Boolean = false,
    val colorScheme: SpeakrColorScheme = SpeakrColorScheme.BLUE,
    val palette: SpeakrPalette = SpeakrTokens.palette(dark, colorScheme),
) {
    val isClassic: Boolean get() = style == LookStyle.CLASSIC
    val cardRadius get() = if (isClassic) SpeakrTokens.ClassicCardRadius else SpeakrTokens.MaterialCardRadius
    val fieldRadius get() = if (isClassic) SpeakrTokens.ClassicFieldRadius else SpeakrTokens.MaterialFieldRadius
    val cardShape: RoundedCornerShape get() = RoundedCornerShape(cardRadius)
    val fieldShape: RoundedCornerShape get() = RoundedCornerShape(fieldRadius)
}

val LocalSpeakrLook = staticCompositionLocalOf { SpeakrLook() }

val speakrLook: SpeakrLook
    @Composable
    @ReadOnlyComposable
    get() = LocalSpeakrLook.current

private fun classicColorScheme(p: SpeakrPalette): ColorScheme =
    (if (p.dark) darkColorScheme() else lightColorScheme()).copy(
        primary = p.primary,
        onPrimary = p.onPrimary,
        primaryContainer = p.primaryContainer,
        onPrimaryContainer = p.onPrimaryContainer,
        secondary = p.accent,
        onSecondary = p.onPrimary,
        secondaryContainer = p.navActive,
        onSecondaryContainer = p.navActiveFg,
        tertiary = p.brandApricot,
        onTertiary = Color.White,
        tertiaryContainer = p.brandApricotBg,
        onTertiaryContainer = if (p.dark) Color(0xFFFFD8C4) else Color(0xFF6B2D10),
        background = p.bg,
        onBackground = p.text,
        surface = p.surface,
        onSurface = p.text,
        surfaceVariant = p.inputBg,
        onSurfaceVariant = p.text2,
        surfaceTint = Color.Transparent,
        inverseSurface = p.toastBg,
        inverseOnSurface = p.toastFg,
        error = p.danger,
        onError = if (p.dark) p.dangerContainer else Color.White,
        errorContainer = p.dangerContainer,
        onErrorContainer = p.onDangerContainer,
        outline = p.border,
        outlineVariant = p.divider,
        scrim = Color(0xFF202124),
        surfaceBright = p.surface,
        surfaceContainer = p.surfaceContainer,
        surfaceContainerHigh = p.surfaceHigh,
        surfaceContainerHighest = p.chipBg,
        surfaceContainerLow = p.surfaceDim,
        surfaceContainerLowest = p.surface,
        surfaceDim = p.surfaceDim,
    )

private val ClassicTypography = Typography(
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
    ),
)

val MonoTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum",
)

private fun materialTonalColorScheme(p: SpeakrPalette): ColorScheme {
    // Rich Material You tonal surfaces tinted with the chosen Speakr seed color
    val seed = p.primary
    return if (p.dark) {
        val bg = lerp(Color(0xFF101317), seed, 0.06f)
        val surfLow = lerp(Color(0xFF171B21), seed, 0.08f)
        val surf = lerp(Color(0xFF1D2229), seed, 0.10f)
        val surfHigh = lerp(Color(0xFF252B34), seed, 0.13f)
        val surfHighest = lerp(Color(0xFF2F3642), seed, 0.16f)
        val primaryTone = lerp(Color.White, seed, 0.52f)
        val onPrimaryTone = lerp(Color.Black, seed, 0.35f)
        val primaryCont = lerp(Color(0xFF1A1E24), seed, 0.38f)
        val onPrimaryCont = lerp(Color.White, seed, 0.22f)
        darkColorScheme(
            primary = primaryTone,
            onPrimary = onPrimaryTone,
            primaryContainer = primaryCont,
            onPrimaryContainer = onPrimaryCont,
            secondary = lerp(primaryTone, Color(0xFFC8D6E5), 0.35f),
            onSecondary = onPrimaryTone,
            secondaryContainer = lerp(surfHigh, seed, 0.22f),
            onSecondaryContainer = onPrimaryCont,
            tertiary = Color(0xFFFFB595),
            onTertiary = Color(0xFF4F2009),
            tertiaryContainer = Color(0xFF6B3116),
            onTertiaryContainer = Color(0xFFFFDBCC),
            background = bg,
            onBackground = Color(0xFFE6E9EF),
            surface = bg,
            onSurface = Color(0xFFE6E9EF),
            surfaceVariant = surfHigh,
            onSurfaceVariant = Color(0xFFBDC4D0),
            surfaceTint = primaryTone,
            outline = lerp(Color(0xFF667080), seed, 0.14f),
            outlineVariant = lerp(Color(0xFF343B46), seed, 0.14f),
            error = p.danger,
            onError = p.dangerContainer,
            errorContainer = p.dangerContainer,
            onErrorContainer = p.onDangerContainer,
            surfaceContainerLowest = Color(0xFF0B0E11),
            surfaceContainerLow = surfLow,
            surfaceContainer = surf,
            surfaceContainerHigh = surfHigh,
            surfaceContainerHighest = surfHighest,
            surfaceDim = bg,
            surfaceBright = surfHighest,
        )
    } else {
        val bg = lerp(Color(0xFFFBFBFF), seed, 0.035f)
        val surfLow = lerp(Color(0xFFF4F6FB), seed, 0.055f)
        val surf = lerp(Color(0xFFECEFF7), seed, 0.08f)
        val surfHigh = lerp(Color(0xFFE4E9F4), seed, 0.11f)
        val surfHighest = lerp(Color(0xFFDCE2F0), seed, 0.14f)
        val primaryCont = lerp(Color.White, seed, 0.22f)
        val onPrimaryCont = lerp(Color.Black, seed, 0.55f)
        lightColorScheme(
            primary = seed,
            onPrimary = Color.White,
            primaryContainer = primaryCont,
            onPrimaryContainer = onPrimaryCont,
            secondary = lerp(seed, Color(0xFF546273), 0.40f),
            onSecondary = Color.White,
            secondaryContainer = lerp(Color.White, seed, 0.16f),
            onSecondaryContainer = onPrimaryCont,
            tertiary = Color(0xFFB54E24),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFDBCC),
            onTertiaryContainer = Color(0xFF421604),
            background = bg,
            onBackground = Color(0xFF181C22),
            surface = bg,
            onSurface = Color(0xFF181C22),
            surfaceVariant = surfHigh,
            onSurfaceVariant = Color(0xFF464D59),
            surfaceTint = seed,
            outline = lerp(Color(0xFF7B8494), seed, 0.16f),
            outlineVariant = lerp(Color(0xFFC9D0DC), seed, 0.14f),
            error = p.danger,
            onError = Color.White,
            errorContainer = p.dangerContainer,
            onErrorContainer = p.onDangerContainer,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = surfLow,
            surfaceContainer = surf,
            surfaceContainerHigh = surfHigh,
            surfaceContainerHighest = surfHighest,
            surfaceDim = surf,
            surfaceBright = bg,
        )
    }
}

private val ClassicShapes = Shapes(
    extraSmall = RoundedCornerShape(SpeakrTokens.RadiusXs),
    small = RoundedCornerShape(SpeakrTokens.RadiusSm),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

private val MaterialYouShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val MaterialExpressiveTypography = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.2).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Normal),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.15.sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.25.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.2.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.4.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
)

@Composable
fun SpeakrTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    colorScheme: SpeakrColorScheme = SpeakrColorScheme.BLUE,
    lookStyle: LookStyle = LookStyle.CLASSIC,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = SpeakrTokens.palette(dark, colorScheme)
    val look = SpeakrLook(
        style = lookStyle,
        dark = dark,
        colorScheme = colorScheme,
        palette = palette,
    )

    val m3Scheme = when {
        lookStyle == LookStyle.MATERIAL && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        lookStyle == LookStyle.MATERIAL -> materialTonalColorScheme(palette)
        else -> classicColorScheme(palette)
    }

    CompositionLocalProvider(LocalSpeakrLook provides look) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = if (lookStyle == LookStyle.CLASSIC) ClassicTypography else MaterialExpressiveTypography,
            shapes = if (lookStyle == LookStyle.CLASSIC) ClassicShapes else MaterialYouShapes,
            content = content,
        )
    }
}
