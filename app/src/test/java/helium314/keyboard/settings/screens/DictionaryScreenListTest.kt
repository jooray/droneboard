// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.dictionary.DictionaryInfoUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.locale
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The Dictionaries screen must show a dictionary right after it was added and drop it right after it was
 * deleted. The screen recomposes when the add or delete dialog closes and then reads the list again, so
 * these functions must read the files on every call and never answer from a cache.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class])
class DictionaryScreenListTest {
    private val context = Robolectric.setupService(LatinIME::class.java)
    private val internal = "Built-in"

    private fun userDict(locale: Locale, type: String): File {
        val dir = File(DictionaryInfoUtils.getCacheDirectoryForLocale(locale, context)!!)
        return File(dir, "${type}_${DictionaryInfoUtils.USER_DICTIONARY_SUFFIX}").apply { writeText("x") }
    }

    @Test fun addedAndDeletedDictionaryShowsAtOnce() {
        val esperanto = Locale.forLanguageTag("eo") // nothing bundled for it
        assertFalse(esperanto in dictionaryScreenLocales(context))
        assertEquals("", dictionaryTypesSummary(context, esperanto, internal))

        val main = userDict(esperanto, "main")
        assertTrue(esperanto in dictionaryScreenLocales(context))
        assertEquals("main", dictionaryTypesSummary(context, esperanto, internal))

        val emoji = userDict(esperanto, "emoji")
        assertEquals(setOf("main", "emoji"), dictionaryTypesSummary(context, esperanto, internal).split(", ").toSet())

        main.delete()
        emoji.delete()
        assertFalse(esperanto in dictionaryScreenLocales(context))
        assertEquals("", dictionaryTypesSummary(context, esperanto, internal))
    }

    @Test fun bundledDictionaryIsReplacedByAddedMain() {
        val german = Locale.GERMAN // main_de.dict is bundled
        assertTrue(german in dictionaryScreenLocales(context))
        assertEquals(internal, dictionaryTypesSummary(context, german, internal))

        val main = userDict(german, "main")
        assertEquals("main", dictionaryTypesSummary(context, german, internal))
        main.delete()
        assertEquals(internal, dictionaryTypesSummary(context, german, internal))
    }

    @Test fun localesWithAddedDictionariesComeBeforeOtherNotEnabledOnes() {
        val esperanto = Locale.forLanguageTag("eo")
        val main = userDict(esperanto, "main")
        val list = dictionaryScreenLocales(context)
        val enabledLanguages = SubtypeSettings.getEnabledSubtypes(true).map { it.locale().language }.toSet()
        val firstNotEnabled = list.indexOfFirst { it.language !in enabledLanguages }
        assertEquals(esperanto, list[firstNotEnabled])
        main.delete()
    }
}
