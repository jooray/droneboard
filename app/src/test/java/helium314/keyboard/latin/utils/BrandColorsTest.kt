// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The brand color schemes used before Android 12 (DESIGN.md, "App settings"): cards must stand out from the page
 * a little, text must stay readable, and no surface role the settings use may fall back to Material's baseline.
 */
class BrandColorsTest {
    private val schemes = listOf("light" to BrandColors.light, "dark" to BrandColors.dark)

    private fun contrast(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }

    @Test fun pageIsTheSurface() {
        for ((name, s) in schemes)
            assertEquals(s.surface, s.background, "$name: page background and surface differ")
    }

    @Test fun cardsAreASubtleButVisibleStepFromThePage() {
        for ((name, s) in schemes) {
            val c = contrast(s.surface, s.surfaceContainerLow)
            // Material's baseline step is about 1.05 (light) and 1.09 (dark), which is hard to see on many phones
            assertTrue(c in 1.08f..1.3f, "$name: card against page is $c")
        }
    }

    @Test fun iconTilesShowOnTheCards() {
        for ((name, s) in schemes) {
            val c = contrast(s.secondaryContainer, s.surfaceContainerLow)
            assertTrue(c >= 1.08f, "$name: icon tile against card is $c")
        }
    }

    @Test fun dialogsAndSearchFieldStandOutMoreThanCards() {
        for ((name, s) in schemes)
            assertTrue(
                contrast(s.surface, s.surfaceContainerHigh) > contrast(s.surface, s.surfaceContainerLow),
                "$name: surfaceContainerHigh is not above the cards"
            )
    }

    @Test fun textIsReadable() {
        for ((name, s) in schemes) {
            assertTrue(contrast(s.onSurface, s.surface) >= 7f, "$name: onSurface on the page")
            assertTrue(contrast(s.onSurface, s.surfaceContainerLow) >= 7f, "$name: onSurface on a card")
            // descriptions and trailing values on cards
            assertTrue(contrast(s.onSurfaceVariant, s.surfaceContainerLow) >= 4.5f, "$name: onSurfaceVariant on a card")
            assertTrue(contrast(s.primary, s.surface) >= 4.5f, "$name: section labels")
            assertTrue(contrast(s.onSecondaryContainer, s.secondaryContainer) >= 4.5f, "$name: icon in its tile")
            assertTrue(contrast(s.onPrimaryContainer, s.primaryContainer) >= 4.5f, "$name: add word button")
        }
    }

    @Test fun noSurfaceRoleFallsBackToTheBaseline() {
        val roles: List<Pair<String, (ColorScheme) -> Color>> = listOf(
            "surface" to { it.surface },
            "background" to { it.background },
            "onSurface" to { it.onSurface },
            "onSurfaceVariant" to { it.onSurfaceVariant },
            "surfaceVariant" to { it.surfaceVariant },
            // surfaceContainerLowest is left out: in light it is white in both, which has no purple to lose
            "surfaceContainerLow" to { it.surfaceContainerLow },
            "surfaceContainer" to { it.surfaceContainer },
            "surfaceContainerHigh" to { it.surfaceContainerHigh },
            "surfaceContainerHighest" to { it.surfaceContainerHighest },
            "surfaceTint" to { it.surfaceTint },
            "outline" to { it.outline },
            "outlineVariant" to { it.outlineVariant },
            "primaryContainer" to { it.primaryContainer },
            "secondaryContainer" to { it.secondaryContainer },
        )
        val baselines = mapOf("light" to lightColorScheme(), "dark" to darkColorScheme())
        for ((name, s) in schemes) {
            val baseline = baselines.getValue(name)
            for ((role, get) in roles)
                assertNotEquals(get(baseline), get(s), "$name: $role is Material's baseline")
        }
    }
}
