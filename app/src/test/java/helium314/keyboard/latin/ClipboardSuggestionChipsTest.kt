// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
import android.view.LayoutInflater
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.databinding.ClipboardSuggestionBinding
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/**
 * The chip with the whole copied text comes first; the link, e-mail and code pills taken out of it
 * follow (issue #2: tapping the first chip must paste everything that was copied).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ClipboardSuggestionChipsTest {
    @Test fun fullTextChipComesFirst() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.setTheme(android.R.style.Theme_DeviceDefault)
        val binding = ClipboardSuggestionBinding.inflate(LayoutInflater.from(context))
        val link = TextView(context).apply { text = "example.com" }
        val code = TextView(context).apply { text = "482913" }

        ClipboardHistoryManager.addQuickClipChips(binding.clipboardSuggestionChips, listOf(link, code), 32, 6)

        val row = binding.clipboardSuggestionChips
        assertEquals(3, row.childCount)
        assertSame(binding.clipboardSuggestionMainChip, row.getChildAt(0))
        assertSame(link, row.getChildAt(1))
        assertSame(code, row.getChildAt(2))
    }
}
