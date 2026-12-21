// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import helium314.keyboard.latin.settings.Settings
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsRefreshTest {
    @Test fun emojiHistoryDoesNotRefreshSettings() {
        assertFalse(SettingsActivity.refreshesSettings(Settings.PREF_RECENT_EMOJIS))
        assertFalse(SettingsActivity.refreshesSettings(Settings.PREF_LAST_SHOWN_EMOJI_CATEGORY_ID))
        assertFalse(SettingsActivity.refreshesSettings(Settings.PREF_LAST_SHOWN_EMOJI_CATEGORY_PAGE_ID))
        assertTrue(SettingsActivity.refreshesSettings(Settings.PREF_SHOW_HINTS))
        assertTrue(SettingsActivity.refreshesSettings(null)) // a cleared file: everything changed
    }
}
