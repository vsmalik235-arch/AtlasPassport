package com.atlaspassport.app.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = InkNavy,
    onPrimary = Color.White,
    primaryContainer = InkNavyContainer,
    onPrimaryContainer = OnInkNavyContainer,
    secondary = CompassTerracotta,
    onSecondary = Color.White,
    secondaryContainer = CompassTerracottaContainer,
    onSecondaryContainer = OnCompassTerracottaContainer,
    tertiary = PassportGold,
    onTertiary = InkNavyDark,
    tertiaryContainer = PassportGoldContainer,
    onTertiaryContainer = OnPassportGoldContainer,
    background = ParchmentBackground,
    onBackground = OnParchment,
    surface = ParchmentSurface,
    onSurface = OnParchment,
    surfaceVariant = ParchmentSurfaceVariant,
    onSurfaceVariant = OnParchmentMuted,
    outline = ParchmentOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = InkNavyContainer,
    onPrimary = OnInkNavyContainer,
    primaryContainer = Color(0xFF273954),
    onPrimaryContainer = OnDarkAtlas,
    secondary = CompassTerracottaLight,
    onSecondary = Color(0xFF2F0900),
    secondaryContainer = Color(0xFF5A2517),
    onSecondaryContainer = CompassTerracottaContainer,
    tertiary = PassportGold,
    onTertiary = InkNavyDark,
    tertiaryContainer = Color(0xFF4F3B0E),
    onTertiaryContainer = PassportGoldContainer,
    background = DarkAtlasBackground,
    onBackground = OnDarkAtlas,
    surface = DarkAtlasSurface,
    onSurface = OnDarkAtlas,
    surfaceVariant = DarkAtlasSurfaceVariant,
    onSurfaceVariant = OnDarkAtlasMuted,
    outline = DarkAtlasOutline
)

@Composable
fun AtlasPassportTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AtlasTypography,
        content = content
    )
}
