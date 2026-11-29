package com.splashmobileproductions.scorekeep.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

// Brand palette derived from the original Score Keep yellow (#FFDA45).
private val LightColors = lightColorScheme(
    primary = Color(0xFF705D00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE16D),
    onPrimaryContainer = Color(0xFF221B00),
    secondary = Color(0xFF665E40),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEEE2BC),
    onSecondaryContainer = Color(0xFF211B04),
    tertiary = Color(0xFF43664E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC5ECCE),
    onTertiaryContainer = Color(0xFF002110),
    background = Color(0xFFFFF9EE),
    onBackground = Color(0xFF1E1B13),
    surface = Color(0xFFFFF9EE),
    onSurface = Color(0xFF1E1B13),
    surfaceVariant = Color(0xFFEAE2D0),
    onSurfaceVariant = Color(0xFF4B4639),
    outline = Color(0xFF7C7767),
    outlineVariant = Color(0xFFCDC6B4),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF3E3),
    surfaceContainer = Color(0xFFF4EDDD),
    surfaceContainerHigh = Color(0xFFEEE8D7),
    surfaceContainerHighest = Color(0xFFE9E2D2),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE5C449),
    onPrimary = Color(0xFF3A3000),
    primaryContainer = Color(0xFF544600),
    onPrimaryContainer = Color(0xFFFFE16D),
    secondary = Color(0xFFD1C6A1),
    onSecondary = Color(0xFF363016),
    secondaryContainer = Color(0xFF4E472A),
    onSecondaryContainer = Color(0xFFEEE2BC),
    tertiary = Color(0xFFA9D0B3),
    onTertiary = Color(0xFF143723),
    tertiaryContainer = Color(0xFF2C4E38),
    onTertiaryContainer = Color(0xFFC5ECCE),
    background = Color(0xFF15130B),
    onBackground = Color(0xFFE8E2D4),
    surface = Color(0xFF15130B),
    onSurface = Color(0xFFE8E2D4),
    surfaceVariant = Color(0xFF4B4639),
    onSurfaceVariant = Color(0xFFCDC6B4),
    outline = Color(0xFF969080),
    outlineVariant = Color(0xFF4B4639),
    surfaceContainerLowest = Color(0xFF100E07),
    surfaceContainerLow = Color(0xFF1E1B13),
    surfaceContainer = Color(0xFF222017),
    surfaceContainerHigh = Color(0xFF2D2A21),
    surfaceContainerHighest = Color(0xFF38352B),
)

/** Colors used to tell players apart on the scoreboard. */
@Immutable
data class PlayerColor(val container: Color, val onContainer: Color, val accent: Color)

private val lightPlayerColors = listOf(
    PlayerColor(Color(0xFFD6E3FF), Color(0xFF001B3E), Color(0xFF3A6EC9)),
    PlayerColor(Color(0xFFFFDAD6), Color(0xFF410002), Color(0xFFD33A2C)),
    PlayerColor(Color(0xFFC2EFC0), Color(0xFF002106), Color(0xFF2E8B3E)),
    PlayerColor(Color(0xFFFFDCC2), Color(0xFF2E1500), Color(0xFFE07B12)),
    PlayerColor(Color(0xFFEADDFF), Color(0xFF21005D), Color(0xFF7E57C2)),
    PlayerColor(Color(0xFFB8F0EA), Color(0xFF00201E), Color(0xFF00897B)),
    PlayerColor(Color(0xFFFFD8E8), Color(0xFF3E0021), Color(0xFFD81B60)),
    PlayerColor(Color(0xFFFFE16D), Color(0xFF221B00), Color(0xFFB59A00)),
    PlayerColor(Color(0xFFDFE0FF), Color(0xFF000965), Color(0xFF3F51B5)),
    PlayerColor(Color(0xFFF5DED0), Color(0xFF2C160B), Color(0xFF8D6E63)),
)

private val darkPlayerColors = listOf(
    PlayerColor(Color(0xFF284777), Color(0xFFD6E3FF), Color(0xFFA9C7FF)),
    PlayerColor(Color(0xFF8C1D18), Color(0xFFFFDAD6), Color(0xFFFFB4AB)),
    PlayerColor(Color(0xFF1E5128), Color(0xFFC2EFC0), Color(0xFF8FD88F)),
    PlayerColor(Color(0xFF6E3900), Color(0xFFFFDCC2), Color(0xFFFFB77C)),
    PlayerColor(Color(0xFF4F378B), Color(0xFFEADDFF), Color(0xFFD0BCFF)),
    PlayerColor(Color(0xFF005049), Color(0xFFB8F0EA), Color(0xFF80D5CB)),
    PlayerColor(Color(0xFF7D2950), Color(0xFFFFD8E8), Color(0xFFFFB0CE)),
    PlayerColor(Color(0xFF544600), Color(0xFFFFE16D), Color(0xFFE5C449)),
    PlayerColor(Color(0xFF343E92), Color(0xFFDFE0FF), Color(0xFFBBC3FF)),
    PlayerColor(Color(0xFF5D4032), Color(0xFFF5DED0), Color(0xFFE7BDA8)),
)

val LocalPlayerColors = staticCompositionLocalOf { lightPlayerColors }

/** Color for a participant's color index, cycling when there are many players. */
@Composable
fun playerColor(index: Int): PlayerColor {
    val colors = LocalPlayerColors.current
    return colors[index.mod(colors.size)]
}

private val BaseTypography = Typography()

/** Score numbers use tabular figures so columns line up and digits don't jump while counting. */
val ScoreTextStyle = TextStyle(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold)

@Composable
fun ScoreKeepTheme(
    darkTheme: Boolean,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalPlayerColors provides if (darkTheme) darkPlayerColors else lightPlayerColors,
    ) {
        MaterialTheme(colorScheme = colorScheme, typography = BaseTypography, content = content)
    }
}
