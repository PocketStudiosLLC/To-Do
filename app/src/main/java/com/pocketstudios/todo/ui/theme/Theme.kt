package com.pocketstudios.todo.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color

enum class ThemeMode { DARK, LIGHT }

/** Gym's 8 presets plus Lavender, the app icon's color, as the default (spec §5). */
enum class ThemeColor(val label: String) {
    LAVENDER("Lavender"), BLUE("Blue"), TEAL("Teal"), GREEN("Green"), ORANGE("Orange"),
    RED("Red"), PINK("Pink"), PURPLE("Purple"), AMBER("Amber"),
}

/** Tonal values for one preset: tone 40/90 for light mode, 80/30 for dark mode (copied from Gym). */
private data class Tones(
    val swatch: Color,
    val light: Color,
    val lightContainer: Color,
    val onLightContainer: Color,
    val dark: Color,
    val darkContainer: Color,
    val onDarkContainer: Color,
)

private val presets = mapOf(
    // Dark primary is the icon's own lavender so the app matches its icon.
    ThemeColor.LAVENDER to Tones(Color(0xFF8B85FF), Color(0xFF5A52C7), Color(0xFFE3DFFF), Color(0xFF170065), Color(0xFF8B85FF), Color(0xFF3F37A9), Color(0xFFE3DFFF)),
    ThemeColor.BLUE to Tones(Color(0xFF1E88E5), Color(0xFF0061A4), Color(0xFFD1E4FF), Color(0xFF001D36), Color(0xFF9ECAFF), Color(0xFF00497D), Color(0xFFD1E4FF)),
    ThemeColor.TEAL to Tones(Color(0xFF00897B), Color(0xFF006A60), Color(0xFF74F8E5), Color(0xFF00201C), Color(0xFF53DBC9), Color(0xFF005048), Color(0xFF74F8E5)),
    ThemeColor.GREEN to Tones(Color(0xFF43A047), Color(0xFF006E1C), Color(0xFF94F990), Color(0xFF002204), Color(0xFF78DC77), Color(0xFF005313), Color(0xFF94F990)),
    ThemeColor.ORANGE to Tones(Color(0xFFF4511E), Color(0xFFA23F00), Color(0xFFFFDBCC), Color(0xFF351000), Color(0xFFFFB693), Color(0xFF7C2E00), Color(0xFFFFDBCC)),
    ThemeColor.RED to Tones(Color(0xFFE53935), Color(0xFFBB1614), Color(0xFFFFDAD5), Color(0xFF410001), Color(0xFFFFB4A9), Color(0xFF930006), Color(0xFFFFDAD5)),
    ThemeColor.PINK to Tones(Color(0xFFD81B60), Color(0xFFB4005C), Color(0xFFFFD9E2), Color(0xFF3E001B), Color(0xFFFFB1C8), Color(0xFF8A0045), Color(0xFFFFD9E2)),
    ThemeColor.PURPLE to Tones(Color(0xFF8E24AA), Color(0xFF8B25A6), Color(0xFFFFD6FE), Color(0xFF35003F), Color(0xFFF5AEFF), Color(0xFF6F008A), Color(0xFFFFD6FE)),
    ThemeColor.AMBER to Tones(Color(0xFFFFB300), Color(0xFF7C5800), Color(0xFFFFDEA6), Color(0xFF271900), Color(0xFFFBBC2E), Color(0xFF5E4200), Color(0xFFFFDEA6)),
)

fun swatchColor(color: ThemeColor): Color = presets.getValue(color).swatch

/** Color for message-reminder dots and icons, distinct from the accent. */
val MessageColor = Color(0xFF53DBC9)

private fun schemeFor(mode: ThemeMode, color: ThemeColor): ColorScheme {
    val t = presets.getValue(color)
    return when (mode) {
        ThemeMode.DARK -> darkColorScheme(
            primary = t.dark,
            onPrimary = t.onLightContainer,
            primaryContainer = t.darkContainer,
            onPrimaryContainer = t.onDarkContainer,
            secondary = t.dark,
            secondaryContainer = t.darkContainer,
            onSecondaryContainer = t.onDarkContainer,
            tertiary = t.dark,
            background = Color(0xFF121212),
            onBackground = Color(0xFFE6E1E5),
            surface = Color(0xFF121212),
            onSurface = Color(0xFFE6E1E5),
            surfaceVariant = Color(0xFF2A2A2E),
            onSurfaceVariant = Color(0xFFC7C5CE),
            surfaceContainerLowest = Color(0xFF0D0D0D),
            surfaceContainerLow = Color(0xFF1A1A1C),
            surfaceContainer = Color(0xFF1E1E21),
            surfaceContainerHigh = Color(0xFF262629),
            surfaceContainerHighest = Color(0xFF303034),
            outline = Color(0xFF8F909A),
            outlineVariant = Color(0xFF45464F),
        )
        ThemeMode.LIGHT -> lightColorScheme(
            primary = t.light,
            onPrimary = Color.White,
            primaryContainer = t.lightContainer,
            onPrimaryContainer = t.onLightContainer,
            secondary = t.light,
            secondaryContainer = t.lightContainer,
            onSecondaryContainer = t.onLightContainer,
            tertiary = t.light,
            background = Color(0xFFFCFCFF),
            surface = Color(0xFFFCFCFF),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF5F5F8),
            surfaceContainer = Color(0xFFEFEFF2),
            surfaceContainerHigh = Color(0xFFE9E9EC),
            surfaceContainerHighest = Color(0xFFE3E3E6),
        )
    }
}

/**
 * Transparent mode (same as Gym): page backgrounds go clear so the phone's wallpaper, shown by the
 * window, comes through unchanged, and cards, bars and sheets turn slightly see-through.
 */
private fun ColorScheme.glass(): ColorScheme = copy(
    background = Color.Transparent,
    surface = Color.Transparent,
    surfaceContainerLowest = surfaceContainerLowest.copy(alpha = 0.55f),
    surfaceContainerLow = surfaceContainerLow.copy(alpha = 0.62f),
    surfaceContainer = surfaceContainer.copy(alpha = 0.68f),
    surfaceContainerHigh = surfaceContainerHigh.copy(alpha = 0.9f),
    surfaceContainerHighest = surfaceContainerHighest.copy(alpha = 0.92f),
)

@Composable
fun TodoTheme(mode: ThemeMode, color: ThemeColor, wallpaper: Boolean = false, content: @Composable () -> Unit) {
    val scheme = schemeFor(mode, color)
    MaterialTheme(colorScheme = if (wallpaper) scheme.glass() else scheme) {
        // In Transparent mode nothing paints an opaque background, so clear each frame ourselves;
        // otherwise some devices leave the previous screen's pixels behind (ghosting).
        Box(
            Modifier.fillMaxSize().then(
                if (wallpaper) Modifier.drawBehind { drawRect(Color.Transparent, blendMode = BlendMode.Clear) } else Modifier
            )
        ) { content() }
    }
}
