// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.os.Bundle
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import androidx.core.content.edit
import helium314.keyboard.ShadowDictionaryFacilitatorImpl
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.PointerTracker
import helium314.keyboard.keyboard.internal.BatchInputArbiter
import helium314.keyboard.keyboard.internal.GestureStrokeRecognitionParams
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.inputlogic.InputLogic
import helium314.keyboard.latin.inputlogic.SpaceState
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.SuggestionStripView
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowLooper
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowInputMethodService::class,
    ShadowDictionaryFacilitatorImpl::class,
    ShadowLooper::class,
])
class GestureRestartTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val keyboardSwitcher = KeyboardSwitcher.getInstance()
    private val composerField = InputLogic::class.java.getDeclaredField("mWordComposer").apply { isAccessible = true }
    private val spaceStateField = InputLogic::class.java.getDeclaredField("mSpaceState").apply { isAccessible = true }

    init {
        ShadowLog.setupLogging()
        ShadowLog.stream = System.out
        keyboardSwitcher.onCreateInputView(latinIME, true)
        keyboardSwitcher.reloadMainKeyboard()
    }

    private fun editorInfo(pkg: String, inputType: Int) = EditorInfo().apply {
        packageName = pkg
        this.inputType = inputType
    }

    private fun startField(pkg: String, inputType: Int, restarting: Boolean = false) {
        ShadowInputMethodService.currentPackageName = pkg
        ShadowInputMethodService.currentInputType = inputType
        val info = editorInfo(pkg, inputType)
        latinIME.onStartInput(info, restarting)
        latinIME.onStartInputView(info, restarting)
        val mkv = keyboardSwitcher.mainKeyboardView!!
        mkv.setMainDictionaryAvailability(true)
        mkv.setGestureHandlingEnabledByUser(true, true, true)
    }

    private fun keyCenter(code: Int): Pair<Float, Float> {
        val kb = keyboardSwitcher.keyboard!!
        val key = kb.getKey(code) ?: kb.getKey(Character.toUpperCase(code))!!
        return (key.x + key.width / 2f) to (key.y + key.height / 2f)
    }

    private fun dispatchTouch(action: Int, x: Float, y: Float, downTime: Long, eventTime: Long) {
        val me = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
        try {
            keyboardSwitcher.mainKeyboardView!!.onTouchEvent(me)
        } finally {
            me.recycle()
        }
    }

    @BeforeTest
    fun setUp() {
        ShadowInputMethodService.reset()
        keyboardSwitcher.reloadMainKeyboard()
    }

    @AfterTest
    fun tearDown() {
        PointerTracker.cancelAllPointerTrackers()
        dispatchTouch(MotionEvent.ACTION_CANCEL, 0f, 0f, 1000L, 1000L)
    }

    @Test
    fun firefoxAdjustedInputTypeIsRecognizedAsSameInputType() {
        val rawType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_IME_MULTI_LINE or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        val info = editorInfo("org.mozilla.firefox", rawType)
        val attrs = InputAttributes(info, false, "helium314.keyboard")
        assertTrue(attrs.isSameInputType(editorInfo("org.mozilla.firefox", rawType)))
        assertTrue(attrs.isSameAppTextFieldForOngoingGesture(editorInfo("org.mozilla.firefox", rawType)))
    }

    @Test
    fun sameAppRestartWithChangedInputTypeDoesNotKillOngoingSwipe() {
        val pkg = "com.twitter.android"
        val initialType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        val tweakedType = initialType or InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE
        startField(pkg, initialType, restarting = false)

        val (ax, ay) = keyCenter('a'.code)
        val (sx, sy) = keyCenter('s'.code)
        val (dx, dy) = keyCenter('d'.code)
        val (fx, fy) = keyCenter('f'.code)
        val downTime = 10_000L

        // Finger touches down for the 2nd swipe right before the app restarts input with tweaked flags
        dispatchTouch(MotionEvent.ACTION_DOWN, ax, ay, downTime, downTime)
        assertTrue(PointerTracker.isAnyDetectingOrInGesture())
        assertTrue(PointerTracker.getPointerTracker(0).isInOperation)

        startField(pkg, tweakedType, restarting = true)
        assertTrue(PointerTracker.getPointerTracker(0).isInOperation)
        assertTrue(PointerTracker.isAnyDetectingOrInGesture())

        // Continue swiping across keys: gesture must still start and reach InputLogic
        dispatchTouch(MotionEvent.ACTION_MOVE, sx, sy, downTime, downTime + 15L)
        dispatchTouch(MotionEvent.ACTION_MOVE, dx, dy, downTime, downTime + 45L)
        dispatchTouch(MotionEvent.ACTION_MOVE, fx, fy, downTime, downTime + 75L)
        assertTrue(latinIME.mInputLogic.isInBatchInput)

        dispatchTouch(MotionEvent.ACTION_UP, fx, fy, downTime, downTime + 90L)
        assertFalse(PointerTracker.isAnyDetectingOrInGesture())
    }

    @Test
    fun sameAppRestartWithRestartingFalseAndFinishInputDoesNotKillOngoingSwipe() {
        val pkg = "com.twitter.android"
        val type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        startField(pkg, type, restarting = false)

        val (ax, ay) = keyCenter('a'.code)
        val (sx, sy) = keyCenter('s'.code)
        val (dx, dy) = keyCenter('d'.code)
        val (fx, fy) = keyCenter('f'.code)
        val downTime = 20_000L

        // User starts swiping word 2
        dispatchTouch(MotionEvent.ACTION_DOWN, ax, ay, downTime, downTime)
        assertTrue(PointerTracker.isAnyDetectingOrInGesture())

        // App triggers Android doStartInput(restarting=false): onFinishInputView(true) -> onFinishInput() -> onStartInput(false) -> onStartInputView(false)
        latinIME.onFinishInputView(true)
        latinIME.onFinishInput()
        startField(pkg, type, restarting = false)

        assertTrue(PointerTracker.getPointerTracker(0).isInOperation)
        assertTrue(PointerTracker.isAnyDetectingOrInGesture())

        dispatchTouch(MotionEvent.ACTION_MOVE, sx, sy, downTime, downTime + 15L)
        dispatchTouch(MotionEvent.ACTION_MOVE, dx, dy, downTime, downTime + 45L)
        dispatchTouch(MotionEvent.ACTION_MOVE, fx, fy, downTime, downTime + 75L)
        assertTrue(latinIME.mInputLogic.isInBatchInput)

        dispatchTouch(MotionEvent.ACTION_UP, fx, fy, downTime, downTime + 90L)
        assertFalse(PointerTracker.isAnyDetectingOrInGesture())
    }

    @Test
    fun switchingToPasswordOrDifferentAppStillCancelsOngoingSwipe() {
        val pkg = "com.twitter.android"
        val textType = InputType.TYPE_CLASS_TEXT
        val passwordType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        startField(pkg, textType, restarting = false)

        val (ax, ay) = keyCenter('a'.code)
        dispatchTouch(MotionEvent.ACTION_DOWN, ax, ay, 30_000L, 30_000L)
        assertTrue(PointerTracker.getPointerTracker(0).isInOperation)

        // Switching to a password field in the same app must cancel active tracking
        startField(pkg, passwordType, restarting = false)
        assertFalse(PointerTracker.getPointerTracker(0).isInOperation)
        dispatchTouch(MotionEvent.ACTION_UP, ax, ay, 30_000L, 30_050L)

        // Switching to a different app must also cancel active tracking
        startField(pkg, textType, restarting = false)
        dispatchTouch(MotionEvent.ACTION_DOWN, ax, ay, 31_000L, 31_000L)
        assertTrue(PointerTracker.getPointerTracker(0).isInOperation)
        startField("com.other.app", textType, restarting = false)
        assertFalse(PointerTracker.getPointerTracker(0).isInOperation)
        dispatchTouch(MotionEvent.ACTION_UP, ax, ay, 31_000L, 31_050L)
    }

    @Test
    fun sameFieldStartInputPreservesPhantomSpaceAndCapsDuringBatchInput() {
        val pkg = "com.twitter.android"
        val type = InputType.TYPE_CLASS_TEXT
        startField(pkg, type, restarting = false)

        val (ax, ay) = keyCenter('a'.code)
        val (sx, sy) = keyCenter('s'.code)
        val (dx, dy) = keyCenter('d'.code)
        val downTime = 40_000L

        dispatchTouch(MotionEvent.ACTION_DOWN, ax, ay, downTime, downTime)
        dispatchTouch(MotionEvent.ACTION_MOVE, sx, sy, downTime, downTime + 15L)
        dispatchTouch(MotionEvent.ACTION_MOVE, dx, dy, downTime, downTime + 45L)
        assertTrue(latinIME.mInputLogic.isInBatchInput)

        val composer = composerField.get(latinIME.mInputLogic) as WordComposer
        composer.capitalizedModeAtStartComposingTime = CapsMode.MANUAL
        spaceStateField.setInt(latinIME.mInputLogic, SpaceState.PHANTOM)

        // Same-field restart while swipe is in progress must not drop phantom space or manual shift
        latinIME.mInputLogic.startInput("", Settings.getValues(), false)
        assertTrue(latinIME.mInputLogic.isInBatchInput)
        assertEquals(SpaceState.PHANTOM, spaceStateField.getInt(latinIME.mInputLogic))
        assertEquals(CapsMode.MANUAL, composer.capitalizedModeAtStartComposingTime)

        dispatchTouch(MotionEvent.ACTION_UP, dx, dy, downTime, downTime + 70L)
    }

    @Test
    fun uptimeOverflowDoesNotTriggerFastTypingCooldown() {
        val arbiter = BatchInputArbiter(0, GestureStrokeRecognitionParams.DEFAULT)
        arbiter.setKeyboardGeometry(100, 400)
        var started = false
        val listener = object : BatchInputArbiter.BatchInputArbiterListener {
            override fun onStartBatchInput() { started = true }
            override fun onUpdateBatchInput(aggregatedPointers: InputPointers, moveEventTime: Long) {}
            override fun onStartUpdateBatchInputTimer() {}
            override fun onEndBatchInput(aggregatedPointers: InputPointers, upEventTime: Long) {}
        }

        // 29 days of device uptime (> Integer.MAX_VALUE ms) with no prior tap (lastLetterTypingTime = 0)
        val downTime = 2_500_000_000L
        arbiter.addDownEventPoint(100, 200, downTime, 0L, 1)
        arbiter.addMoveEventPoint(160, 200, downTime + 10L, true, listener)
        arbiter.addMoveEventPoint(220, 200, downTime + 35L, true, listener)
        assertTrue(arbiter.mayStartBatchInput(listener))
        assertTrue(started)
    }

    @Test
    fun inlineAutofillSurvivesNeutralStripAndSameFieldRestartUntilRemovedOrFieldChanges() {
        val stripField = LatinIME::class.java.getDeclaredField("mSuggestionStripView").apply { isAccessible = true }
        val strip = keyboardSwitcher.stripContainer?.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)
        assertNotNull(strip)
        stripField.set(latinIME, strip)

        val pkg = "org.mozilla.firefox"
        val passwordType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        startField(pkg, passwordType, restarting = false)

        // Show inline autofill chip (like Bitwarden response)
        val chip = TextView(latinIME).apply { text = "user@example.com" }
        strip.setExternalSuggestionView(chip, true)
        assertTrue(strip.isInlineAutofillVisible)

        // Neutral strip updates and same-field restarts must not wipe inline autofill
        latinIME.setNeutralSuggestionStrip()
        assertTrue(strip.isInlineAutofillVisible)
        startField(pkg, passwordType, restarting = true)
        assertTrue(strip.isInlineAutofillVisible)
        assertEquals(View.VISIBLE, strip.findViewById<View>(R.id.suggestions_strip).visibility)
        assertEquals(View.GONE, strip.findViewById<View>(R.id.toolbar_container).visibility)

        // Explicit close clears it
        latinIME.removeExternalSuggestions()
        assertFalse(strip.isInlineAutofillVisible)

        // Moving to a new field (restarting = false) also clears stale inline autofill
        strip.setExternalSuggestionView(TextView(latinIME), true)
        assertTrue(strip.isInlineAutofillVisible)
        startField("com.other.app", InputType.TYPE_CLASS_TEXT, restarting = false)
        assertFalse(strip.isInlineAutofillVisible)
    }

    @Test
    @Config(sdk = [35])
    fun inlineSuggestionsRequestAllowedInExpandableAndToolbarKeysModes() {
        latinIME.prefs().edit(commit = true) { putString(Settings.PREF_TOOLBAR_MODE, ToolbarMode.EXPANDABLE.name) }
        startField("com.example.app", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, false)
        assertNotNull(latinIME.onCreateInlineSuggestionsRequest(Bundle()))

        latinIME.prefs().edit(commit = true) { putString(Settings.PREF_TOOLBAR_MODE, ToolbarMode.TOOLBAR_KEYS.name) }
        startField("com.example.app", InputType.TYPE_CLASS_TEXT, false)
        assertNotNull(latinIME.onCreateInlineSuggestionsRequest(Bundle()))

        latinIME.prefs().edit(commit = true) { putString(Settings.PREF_TOOLBAR_MODE, ToolbarMode.HIDDEN.name) }
        startField("com.example.app", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, false)
        assertNull(latinIME.onCreateInlineSuggestionsRequest(Bundle()))

        // Restore default toolbar mode for subsequent tests
        latinIME.prefs().edit(commit = true) { putString(Settings.PREF_TOOLBAR_MODE, ToolbarMode.EXPANDABLE.name) }
    }
}
