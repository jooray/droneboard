// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.ShadowDictionaryFacilitatorImpl
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.settings.Settings
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The number row of password fields must not make the keys smaller than in other fields (issue #16). */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodService::class, ShadowDictionaryFacilitatorImpl::class])
class PasswordKeyboardHeightTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val switcher = KeyboardSwitcher.getInstance()

    init { switcher.onCreateInputView(latinIME, true) }

    @AfterTest fun tearDown() = latinIME.prefs().edit(commit = true) {
        remove(Settings.PREF_SHOW_NUMBER_ROW); remove(Settings.PREF_SHOW_NUMBER_ROW_FOR_PASSWORDS)
    }

    /** height of the keyboard and of its "q" key */
    private fun heights(type: Int): Pair<Int, Int> {
        val info = EditorInfo().apply { packageName = "com.example"; inputType = type }
        ShadowInputMethodService.reset()
        ShadowInputMethodService.currentPackageName = info.packageName
        ShadowInputMethodService.currentInputType = type
        latinIME.onStartInput(info, false)
        latinIME.onStartInputView(info, false)
        val kb = switcher.keyboard!!
        return kb.mOccupiedHeight to (kb.getKey('q'.code) ?: kb.getKey('Q'.code))!!.height
    }

    private val text = InputType.TYPE_CLASS_TEXT
    private val password = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
    private val pin = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD

    @Config(qualifiers = "w411dp-h923dp-port-420dpi")
    @Test fun keysKeepTheirHeightInPasswordFields() {
        val (boardText, keyText) = heights(text)
        val (boardPassword, keyPassword) = heights(password)
        assertTrue(kotlin.math.abs(keyPassword - keyText) <= keyText * 0.03f, "text $keyText password $keyPassword")
        assertTrue(boardPassword > boardText)
        // emoji and clipboard take the keyboard's place: opening them must not change the height
        val settings = Settings.getValues()
        assertEquals(
            ResourceUtils.getKeyboardHeight(latinIME.resources, settings, password),
            ResourceUtils.getSecondaryKeyboardHeight(latinIME.resources, settings)
        )
    }

    @Config(qualifiers = "w923dp-h411dp-land-420dpi")
    @Test fun landscapeKeepsRoomForTheApp() {
        val (boardText, _) = heights(text)
        val (boardPassword, _) = heights(password)
        assertTrue(boardPassword >= boardText)
        assertTrue(boardPassword <= maxOf(boardText, (latinIME.resources.displayMetrics.heightPixels * 0.46f).toInt()))
    }

    @Config(qualifiers = "w411dp-h923dp-port-420dpi")
    @Test fun onlyTheExtraRowAddsHeight() {
        val board = heights(text).first
        latinIME.prefs().edit(commit = true) { putBoolean(Settings.PREF_SHOW_NUMBER_ROW_FOR_PASSWORDS, false) }
        Settings.getInstance().loadSettings(latinIME)
        assertEquals(board, heights(password).first)
        latinIME.prefs().edit(commit = true) { putBoolean(Settings.PREF_SHOW_NUMBER_ROW, true) }
        Settings.getInstance().loadSettings(latinIME)
        assertEquals(heights(text).first, heights(password).first)
    }
}
