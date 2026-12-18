package io.github.murtazanasir.speakr.ui.look

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * Speakr's six web color schemes (static/css/styles.css) combined with the Classic theme's
 * Classic neutrals (static/css/themes/classic.css).
 */
enum class SpeakrColorScheme(
    val id: String,
    val label: String,
    val primary: Color,
    val primaryHover: Color,
    val textAccentLight: Color,
    val textAccentDark: Color,
) {
    BLUE(
        id = "blue",
        label = "Blue",
        primary = Color(0xFF2563EB),
        primaryHover = Color(0xFF1D4ED8),
        textAccentLight = Color(0xFF1D4ED8),
        textAccentDark = Color(0xFF93C5FD),
    ),
    TEAL(
        id = "teal",
        label = "Teal",
        primary = Color(0xFF0F766E),
        primaryHover = Color(0xFF115E59),
        textAccentLight = Color(0xFF0E7068),
        textAccentDark = Color(0xFFA5D4D0),
    ),
    GREEN(
        id = "green",
        label = "Emerald",
        primary = Color(0xFF047857),
        primaryHover = Color(0xFF065F46),
        textAccentLight = Color(0xFF037252),
        textAccentDark = Color(0xFF7DD3AE),
    ),
    PURPLE(
        id = "purple",
        label = "Purple",
        primary = Color(0xFF7C3AED),
        primaryHover = Color(0xFF6D28D9),
        textAccentLight = Color(0xFF6D28D9),
        textAccentDark = Color(0xFFB8A5D4),
    ),
    ROSE(
        id = "rose",
        label = "Rose",
        primary = Color(0xFFE11D48),
        primaryHover = Color(0xFFBE185D),
        textAccentLight = Color(0xFFB41658),
        textAccentDark = Color(0xFFD4A5B4),
    ),
    AMBER(
        id = "amber",
        label = "Amber",
        primary = Color(0xFFB45309),
        primaryHover = Color(0xFF92400E),
        textAccentLight = Color(0xFF994607),
        textAccentDark = Color(0xFFD4C5A5),
    );

    companion object {
        fun fromId(id: String?): SpeakrColorScheme =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BLUE
    }
}

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SYSTEM
    }
}

enum class LookStyle(val id: String, val label: String) {
    CLASSIC("classic", "Classic"),
    MATERIAL("material", "Material");

    companion object {
        fun fromId(id: String?): LookStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CLASSIC
    }
}

@Immutable
data class SpeakrPalette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceDim: Color,
    val surfaceContainer: Color,
    val surfaceHigh: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val border: Color,
    val divider: Color,
    val chipBg: Color,
    val chipFg: Color,
    val inputBg: Color,
    val inputBgFocus: Color,
    val primary: Color,
    val onPrimary: Color,
    val accent: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val rowSelected: Color,
    val navActive: Color,
    val navActiveFg: Color,
    val star: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val processing: Color,
    val processingContainer: Color,
    val onProcessingContainer: Color,
    val incognitoContainer: Color,
    val onIncognitoContainer: Color,
    val toastBg: Color,
    val toastFg: Color,
    val brandApricot: Color,
    val brandApricotBg: Color,
)

object SpeakrTokens {
    // Spacing scale (strict 4 dp rhythm)
    val SpaceXs = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 12.dp
    val SpaceLg = 16.dp
    val SpaceXl = 24.dp

    // Canonical heights & icon sizes
    val TopBarHeight = 64.dp
    val HeaderActionHeight = 36.dp
    val ButtonHeight = 40.dp
    val IconBtnSize = 40.dp
    val IconSm = 16.dp
    val IconMd = 18.dp
    val IconLg = 22.dp

    // Corner radii
    val RadiusXs = 4.dp
    val RadiusSm = 8.dp
    val RadiusMd = 12.dp
    val RadiusLg = 16.dp
    val RadiusXl = 24.dp
    val RadiusPill = 999.dp

    val ClassicCardRadius = 12.dp
    val MaterialCardRadius = 20.dp
    val ClassicFieldRadius = 10.dp
    val MaterialFieldRadius = 14.dp

    val BrandApricot = Color(0xFFE07A48)
    val BrandApricotBg = Color(0xFFFBEFE6)

    fun palette(dark: Boolean, scheme: SpeakrColorScheme): SpeakrPalette {
        val surface = if (dark) Color(0xFF282828) else Color(0xFFFFFFFF)
        val primary = scheme.primary
        val accent = if (dark) scheme.textAccentDark else scheme.textAccentLight
        // Matches classic.css color-mix(in srgb, var(--bg-button) 18%/24%, var(--surface))
        val primaryContainer = lerp(surface, primary, if (dark) 0.24f else 0.16f)
        val onPrimaryContainer = if (dark) {
            lerp(Color.White, accent, 0.68f)
        } else {
            lerp(Color.Black, accent, 0.72f)
        }
        val rowSelected = lerp(surface, primary, if (dark) 0.30f else 0.22f)

        return if (!dark) {
            SpeakrPalette(
                dark = false,
                bg = Color(0xFFF4F8F9),
                surface = surface,
                surfaceDim = Color(0xFFEFF5F7),
                surfaceContainer = Color(0xFFE4EFF2),
                surfaceHigh = Color(0xFFE2EBEE),
                text = Color(0xFF1F1F1F),
                text2 = Color(0xFF42494B),
                text3 = Color(0xFF5B6569),
                border = Color(0xFFD5DEE1),
                divider = Color(0xFFDDE5E8),
                chipBg = Color(0xFFE2EBEE),
                chipFg = Color(0xFF42494B),
                inputBg = Color(0xFFE4EFF2),
                inputBgFocus = Color(0xFFFFFFFF),
                primary = primary,
                onPrimary = Color.White,
                accent = accent,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                rowSelected = rowSelected,
                navActive = primaryContainer,
                navActiveFg = onPrimaryContainer,
                star = Color(0xFFE3A21A),
                danger = Color(0xFFB3261E),
                dangerContainer = Color(0xFFF9DEDC),
                onDangerContainer = Color(0xFF8C1D18),
                warning = Color(0xFFB06000),
                warningContainer = Color(0xFFFEF7E0),
                onWarningContainer = Color(0xFF7A5C00),
                success = Color(0xFF146C2E),
                successContainer = Color(0xFFC4EED0),
                onSuccessContainer = Color(0xFF0D652D),
                info = Color(0xFF2563EB),
                infoContainer = Color(0xFFE1F1F5),
                onInfoContainer = Color(0xFF0B4A5F),
                processing = Color(0xFF7E22CE),
                processingContainer = Color(0xFFF3E8FF),
                onProcessingContainer = Color(0xFF6B21A8),
                incognitoContainer = Color(0xFFEDE9FE),
                onIncognitoContainer = Color(0xFF5B21B6),
                toastBg = Color(0xFF202124),
                toastFg = Color(0xFFF2F2F2),
                brandApricot = BrandApricot,
                brandApricotBg = BrandApricotBg,
            )
        } else {
            SpeakrPalette(
                dark = true,
                bg = Color(0xFF1B1B1B),
                surface = surface,
                surfaceDim = Color(0xFF1F1F1F),
                surfaceContainer = Color(0xFF2D2E30),
                surfaceHigh = Color(0xFF35363A),
                text = Color(0xFFE3E3E3),
                text2 = Color(0xFFC4C7C5),
                text3 = Color(0xFF9AA0A6),
                border = Color(0xFF444746),
                divider = Color(0xFF3A3B3D),
                chipBg = Color(0xFF3C4043),
                chipFg = Color(0xFFE3E3E3),
                inputBg = Color(0xFF35363A),
                inputBgFocus = Color(0xFF3C4043),
                primary = primary,
                onPrimary = Color.White,
                accent = accent,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                rowSelected = rowSelected,
                navActive = primaryContainer,
                navActiveFg = onPrimaryContainer,
                star = Color(0xFFF2C45A),
                danger = Color(0xFFF2B8B5),
                dangerContainer = Color(0xFF601410),
                onDangerContainer = Color(0xFFF9DEDC),
                warning = Color(0xFFFDD663),
                warningContainer = Color(0xFF4D3B00),
                onWarningContainer = Color(0xFFFDE7B2),
                success = Color(0xFF6DD58C),
                successContainer = Color(0xFF0F5223),
                onSuccessContainer = Color(0xFFC4EED0),
                info = Color(0xFF8AB4F8),
                infoContainer = Color(0xFF0D3440),
                onInfoContainer = Color(0xFFC4EBF6),
                processing = Color(0xFFD8B4FE),
                processingContainer = Color(0xFF3B1D5C),
                onProcessingContainer = Color(0xFFF3E8FF),
                incognitoContainer = Color(0xFF312E59),
                onIncognitoContainer = Color(0xFFDDD6FE),
                toastBg = Color(0xFFE3E3E3),
                toastFg = Color(0xFF1F1F1F),
                brandApricot = BrandApricot,
                brandApricotBg = Color(0xFF38271E),
            )
        }
    }
}

/** Speakr's 16 speaker colors (static/css/styles.css speaker-color-1..16). */
@Immutable
data class SpeakerColor(val bg: Color, val fg: Color)

object SpeakrColors {
    private fun c(hex: Long) = Color(0xFF000000 or hex)

    val TAG_FALLBACK = c(0x6B7280)
    val FOLDER_FALLBACK = c(0x10B981)

    private val LIGHT = listOf(
        0xE3F2FD to 0x0D47A1, 0xF3E5F5 to 0x6A1B9A, 0xE8F5E9 to 0x1B5E20, 0xFFF3E0 to 0xB23C00,
        0xFCE4EC to 0xAD1457, 0xE0F7FA to 0x006064, 0xFFF9C4 to 0x8A5A00, 0xEFEBE9 to 0x5D4037,
        0xE8EAF6 to 0x283593, 0xF1F8E9 to 0x476F26, 0xFFEBEE to 0xC62828, 0xECEFF1 to 0x37474F,
        0xFFF8E1 to 0x8A5200, 0xEDE7F6 to 0x4527A0, 0xE0F2F1 to 0x00695C, 0xFBE9E7 to 0xBF360C,
    ).map { (b, f) -> SpeakerColor(c(b.toLong()), c(f.toLong())) }

    private val DARK = listOf(
        0x1E3A5F to 0xA5C9EA, 0x4A2C5A to 0xD4A5D4, 0x1F4A3C to 0xA8D5A8, 0x5A3A1F to 0xE6B366,
        0x5A2C3E to 0xE6A5C4, 0x1F4A47 to 0xA5D5D0, 0x4A4A1F to 0xE6E266, 0x3E2723 to 0xD7CCC8,
        0x1A237E to 0x9FA8DA, 0x33691E to 0xC5E1A5, 0x5A1F1F to 0xEF9A9A, 0x263238 to 0xB0BEC5,
        0x4A3F1F to 0xFFE082, 0x311B92 to 0xB39DDB, 0x004D40 to 0x80CBC4, 0x4E2C1F to 0xFFAB91,
    ).map { (b, f) -> SpeakerColor(c(b.toLong()), c(f.toLong())) }

    fun speakerIndex(speakers: List<String>): Map<String, Int> {
        val out = LinkedHashMap<String, Int>()
        speakers.forEach { if (it.isNotBlank() && it !in out) out[it] = out.size % LIGHT.size }
        return out
    }

    fun speakerColor(index: Int, dark: Boolean): SpeakerColor =
        (if (dark) DARK else LIGHT)[index.mod(LIGHT.size)]

    fun parseHex(hex: String?, fallback: Color): Color =
        hex?.trim()?.removePrefix("#")?.takeIf { it.length == 6 }?.toLongOrNull(16)?.let { c(it) } ?: fallback

    fun contrastOn(bg: Color): Color {
        val l = 0.299f * bg.red + 0.587f * bg.green + 0.114f * bg.blue
        return if (l > 0.65f) Color.Black else Color.White
    }
}
