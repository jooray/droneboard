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
        if (dark) darkColorScheme(
            primary = Color(0xFFC9D1D3),
            onPrimary = Color(0xFF2E3A44),
            // cards and icon tiles of the settings: slate, not Material's baseline purple
            surfaceContainerLow = Color(0xFF1F2529),
            secondaryContainer = Color(0xFF37444E),
            onSecondaryContainer = Color(0xFFDCE3E6),
        )
        else lightColorScheme(
            primary = Color(0xFF2E3A44),
            secondary = Color(0xFFB23A2E),
            // cards and icon tiles of the settings: fog, not Material's baseline purple
            surfaceContainerLow = Color(0xFFECEFF1),
            secondaryContainer = Color(0xFFDCE3E6),
            onSecondaryContainer = Color(0xFF2E3A44),
        )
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
