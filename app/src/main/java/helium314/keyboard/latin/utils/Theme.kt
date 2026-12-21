// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

@Composable
fun Theme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val material3 = Typography()
    val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(LocalContext.current)
        else dynamicLightColorScheme(LocalContext.current)
    } else {
        // no Material You before Android 12: use the Droneboard brand colors (slate, fog and red)
        if (dark) BrandColors.dark else BrandColors.light
    }
    MaterialTheme(
        colorScheme = colorScheme,
        // settings look (DESIGN.md, "App settings"): semi-bold row titles
        typography = Typography(
            titleLarge = material3.titleLarge.copy(fontWeight = FontWeight.Bold),
            titleMedium = material3.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            titleSmall = material3.titleSmall.copy(fontWeight = FontWeight.Bold)
        ),
        //shapes = Shapes(),
        content = content
    )
}

const val previewDark = true

/**
 * The brand color schemes used before Android 12, where there are no dynamic colors (DESIGN.md, "App settings").
 * Every surface role the settings use is set here, so nothing falls back to Material's baseline purple: the page
 * (`surface`, `background`), the cards (`surfaceContainerLow`), the search field and dialogs
 * (`surfaceContainerHigh`), menus (`surfaceContainer`), switch tracks (`surfaceContainerHighest`), icon tiles
 * (`secondaryContainer`), the "add word" button (`primaryContainer`), secondary text and outlines.
 * A card is a clearly visible but subtle step from the page (`BrandColorsTest` checks the contrast).
 */
object BrandColors {
    // slate and fog: the light page is almost white, the cards are fog
    val light = lightColorScheme(
        primary = Color(0xFF2E3A44),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD3DCE1),
        onPrimaryContainer = Color(0xFF1B242B),
        inversePrimary = Color(0xFFC9D1D3),
        secondary = Color(0xFFB23A2E),
        // a shade darker than the cards, so that the icon tile shows on them
        secondaryContainer = Color(0xFFD3DCE1),
        onSecondaryContainer = Color(0xFF2E3A44),
        background = Color(0xFFF8FAFB),
        onBackground = Color(0xFF1B2125),
        surface = Color(0xFFF8FAFB),
        onSurface = Color(0xFF1B2125),
        surfaceVariant = Color(0xFFDEE3E7),
        onSurfaceVariant = Color(0xFF4A555D),
        surfaceTint = Color(0xFF2E3A44),
        inverseSurface = Color(0xFF2C3236),
        inverseOnSurface = Color(0xFFEEF1F3),
        outline = Color(0xFF74808A),
        outlineVariant = Color(0xFFC4CCD2),
        surfaceBright = Color(0xFFF8FAFB),
        surfaceDim = Color(0xFFD5DBDF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFE9EDF0),
        surfaceContainer = Color(0xFFE4E9EC),
        surfaceContainerHigh = Color(0xFFDFE4E8),
        surfaceContainerHighest = Color(0xFFD9DFE3),
    )

    // Night Water and slate: the dark page is a little darker than the brand header, the cards slate
    val dark = darkColorScheme(
        primary = Color(0xFFC9D1D3),
        onPrimary = Color(0xFF2E3A44),
        primaryContainer = Color(0xFF37444E),
        onPrimaryContainer = Color(0xFFDCE3E6),
        inversePrimary = Color(0xFF2E3A44),
        secondaryContainer = Color(0xFF37444E),
        onSecondaryContainer = Color(0xFFDCE3E6),
        background = Color(0xFF121619),
        onBackground = Color(0xFFE1E5E8),
        surface = Color(0xFF121619),
        onSurface = Color(0xFFE1E5E8),
        surfaceVariant = Color(0xFF3B454C),
        onSurfaceVariant = Color(0xFFC0C8CE),
        surfaceTint = Color(0xFFC9D1D3),
        inverseSurface = Color(0xFFE1E5E8),
        inverseOnSurface = Color(0xFF2C3236),
        outline = Color(0xFF8A949B),
        outlineVariant = Color(0xFF3F494F),
        surfaceBright = Color(0xFF383F44),
        surfaceDim = Color(0xFF121619),
        surfaceContainerLowest = Color(0xFF0D1013),
        surfaceContainerLow = Color(0xFF1F2529),
        surfaceContainer = Color(0xFF232A2F),
        surfaceContainerHigh = Color(0xFF2A3237),
        surfaceContainerHighest = Color(0xFF343D43),
    )
}
