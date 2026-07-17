package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    secondary = DarkSecondary,
    tertiary = DarkTertiary,
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    onPrimary = DarkOnPrimary,
    onSecondary = DarkOnSecondary,
    onBackground = DarkOnBackground,
    onSurface = DarkOnSurface,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    secondary = LightSecondary,
    tertiary = LightTertiary,
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    onPrimary = LightOnPrimary,
    onSecondary = LightOnSecondary,
    onBackground = LightOnBackground,
    onSurface = LightOnSurface,
    outline = LightOutline
)

// --- Premium Custom Game Themes ---

private val SpaceCyberColorScheme = darkColorScheme(
    primary = Color(0xFF8B5CF6),      // Electric Violet
    secondary = Color(0xFF06B6D4),    // Cyber Cyan
    tertiary = Color(0xFFEC4899),     // Synthwave Pink
    background = Color(0xFF090A15),   // Midnight Abyss
    surface = Color(0xFF14172E),      // Tech Matrix Surface
    onPrimary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFFFFFFFF),
    onBackground = Color(0xFFE2E8F0),
    onSurface = Color(0xFFF1F5F9),
    outline = Color(0xFF334155)
)

private val CrimsonVampColorScheme = darkColorScheme(
    primary = Color(0xFFE11D48),      // Crimson Red
    secondary = Color(0xFFFDA4AF),    // Vampire Rose
    tertiary = Color(0xFF991B1B),     // Obsidian Blood
    background = Color(0xFF0A0204),   // Dark Gothic Vault
    surface = Color(0xFF18060A),      // Sanguine Chamber
    onPrimary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFF000000),
    onBackground = Color(0xFFF3F4F6),
    onSurface = Color(0xFFF9FAFB),
    outline = Color(0xFF4C0519)
)

private val ForestZenColorScheme = darkColorScheme(
    primary = Color(0xFF22C55E),      // Ancient Moss
    secondary = Color(0xFF86EFAC),    // Fresh Mint Sprout
    tertiary = Color(0xFFEAB308),     // Bamboo Straw
    background = Color(0xFF050906),   // Deep Earth Canopy
    surface = Color(0xFF0E1A11),      // Sacred Grove Stones
    onPrimary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFF0F172A),
    onBackground = Color(0xFFECFDF5),
    onSurface = Color(0xFFF0FDF4),
    outline = Color(0xFF15803D)
)

private val GoldEmperorColorScheme = darkColorScheme(
    primary = Color(0xFFF59E0B),      // Gilded Sun
    secondary = Color(0xFFD97706),    // Ancient Amber
    tertiary = Color(0xFF8B5CF6),     // Imperial Violet
    background = Color(0xFF090704),   // Gilded Palace Shadows
    surface = Color(0xFF1A130A),      // Gilded Onyx Pillar
    onPrimary = Color(0xFF1E1B10),
    onSecondary = Color(0xFFFFFFFF),
    onBackground = Color(0xFFFEF3C7),
    onSurface = Color(0xFFFFFBEB),
    outline = Color(0xFF78350F)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    activeTheme: String = "default",
    content: @Composable () -> Unit,
) {
    val colorScheme = when (activeTheme) {
        "space_cyber" -> SpaceCyberColorScheme
        "crimson_vamp" -> CrimsonVampColorScheme
        "forest_zen" -> ForestZenColorScheme
        "gold_emperor" -> GoldEmperorColorScheme
        else -> {
            if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) DarkColorScheme else LightColorScheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
