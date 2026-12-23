// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The icons in the navigation bar must be visible on the keyboard's background (issue #17). */
@RunWith(RobolectricTestRunner::class)
class NavigationBarIconsTest {
    @Test fun darkIconsOnLightBackgrounds() {
        assertTrue(needsDarkIcons(0xFFE8EAED.toInt())) // light theme
        assertTrue(needsDarkIcons(0xFFB1B6BF.toInt())) // its Holo style, darker at the bottom
    }

    @Test fun whiteIconsOnDarkBackgrounds() {
        assertFalse(needsDarkIcons(0xFF263238.toInt()))
        assertFalse(needsDarkIcons(0xFF000000.toInt()))
        assertFalse(needsDarkIcons(0xFF7070AE.toInt())) // violet theme
    }
}
