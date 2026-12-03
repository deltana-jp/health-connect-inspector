package jp.co.deltana.hcinspector.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// A muted cyan palette for a developer tool. Colors are fixed so they don't depend on the device wallpaper.

internal val LightColors = lightColorScheme(
    primary = Color(0xFF00677F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8EAFF),
    onPrimaryContainer = Color(0xFF001F28),
    secondary = Color(0xFF4C626B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCFE6F1),
    onSecondaryContainer = Color(0xFF071E26),
    tertiary = Color(0xFF5A5C7E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE0E0FF),
    onTertiaryContainer = Color(0xFF171937),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF6F8FA),
    onBackground = Color(0xFF171C1F),
    surface = Color(0xFFF6F8FA),
    onSurface = Color(0xFF171C1F),
    surfaceVariant = Color(0xFFDCE4E9),
    onSurfaceVariant = Color(0xFF40484C),
    outline = Color(0xFF70787D),
    outlineVariant = Color(0xFFC0C8CC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F3F5),
    surfaceContainer = Color(0xFFEAEEF0),
    surfaceContainerHigh = Color(0xFFE4E8EA),
    surfaceContainerHighest = Color(0xFFDEE3E5),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF5DD5FC),
    onPrimary = Color(0xFF003544),
    primaryContainer = Color(0xFF004D61),
    onPrimaryContainer = Color(0xFFB8EAFF),
    secondary = Color(0xFFB3CAD4),
    onSecondary = Color(0xFF1E333C),
    secondaryContainer = Color(0xFF354A53),
    onSecondaryContainer = Color(0xFFCFE6F1),
    tertiary = Color(0xFFC3C3EB),
    onTertiary = Color(0xFF2C2E4D),
    tertiaryContainer = Color(0xFF424465),
    onTertiaryContainer = Color(0xFFE0E0FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0E1316),
    onBackground = Color(0xFFDEE3E6),
    surface = Color(0xFF0E1316),
    onSurface = Color(0xFFDEE3E6),
    surfaceVariant = Color(0xFF40484C),
    onSurfaceVariant = Color(0xFFC0C8CC),
    outline = Color(0xFF8A9296),
    outlineVariant = Color(0xFF40484C),
    surfaceContainerLowest = Color(0xFF090E10),
    surfaceContainerLow = Color(0xFF161C1F),
    surfaceContainer = Color(0xFF1A2023),
    surfaceContainerHigh = Color(0xFF252B2E),
    surfaceContainerHighest = Color(0xFF2F3538),
)

/** Colors for "success" and "warning" states, which the Material color scheme lacks. */
data class StatusColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

internal val LightStatusColors = StatusColors(
    success = Color(0xFF1B7F4B),
    successContainer = Color(0xFFD3F5E1),
    onSuccessContainer = Color(0xFF00391D),
    warning = Color(0xFF8A5A00),
    warningContainer = Color(0xFFFFE6BF),
    onWarningContainer = Color(0xFF2C1A00),
)

internal val DarkStatusColors = StatusColors(
    success = Color(0xFF7DDBA4),
    successContainer = Color(0xFF0F4A2C),
    onSuccessContainer = Color(0xFFC9F5DA),
    warning = Color(0xFFF5C062),
    warningContainer = Color(0xFF4F3800),
    onWarningContainer = Color(0xFFFFE6BF),
)
