package com.mssaldos.liquidaciones.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/** Tema oscuro de marca (el de los mockups): negro, dorado y crema. */
private val MsDarkColorScheme = darkColorScheme(
    primary = MsGold,
    onPrimary = MsBlack,
    primaryContainer = MsGoldContainer,
    onPrimaryContainer = MsGoldLight,
    inversePrimary = MsGoldDark,
    secondary = MsGoldLight,
    onSecondary = MsBlack,
    secondaryContainer = MsSurfaceVariant,
    onSecondaryContainer = MsGoldLight,
    tertiary = MsCream,
    onTertiary = MsBlack,
    tertiaryContainer = MsSurfaceHigh,
    onTertiaryContainer = MsCream,
    background = MsBlack,
    onBackground = MsCream,
    surface = MsSurface,
    onSurface = MsCream,
    surfaceVariant = MsSurfaceVariant,
    onSurfaceVariant = MsCreamMuted,
    surfaceTint = MsGold,
    inverseSurface = MsCream,
    inverseOnSurface = MsBlack,
    error = MsError,
    onError = MsBlack,
    errorContainer = MsErrorContainer,
    onErrorContainer = MsError,
    outline = MsOutline,
    outlineVariant = MsOutlineVariant,
    scrim = MsBlack
)

/** Tema claro (crema) de respaldo. */
private val MsLightColorScheme = lightColorScheme(
    primary = MsLightPrimary,
    onPrimary = MsLightSurface,
    primaryContainer = MsGoldLight,
    onPrimaryContainer = MsLightOnSurface,
    secondary = MsGoldDark,
    onSecondary = MsLightSurface,
    secondaryContainer = MsLightSurfaceVariant,
    onSecondaryContainer = MsLightOnSurface,
    tertiary = MsLightOnSurface,
    onTertiary = MsLightSurface,
    background = MsLightBackground,
    onBackground = MsLightOnSurface,
    surface = MsLightSurface,
    onSurface = MsLightOnSurface,
    surfaceVariant = MsLightSurfaceVariant,
    onSurfaceVariant = MsLightOnSurfaceVariant,
    outline = MsLightOutline,
    error = MsError,
    onError = MsLightSurface
)

/**
 * Tema Material 3 de la app.
 *
 * @param darkTheme true por defecto: los mockups y el logo usan la paleta oscura (negro + dorado).
 */
@Composable
fun MsTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) MsDarkColorScheme else MsLightColorScheme,
        typography = MsTypography,
        shapes = MsShapes,
        content = content
    )
}
