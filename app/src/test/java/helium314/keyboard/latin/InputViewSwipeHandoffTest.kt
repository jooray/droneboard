// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.app.Activity
import android.graphics.Rect
import android.os.Looper
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.edit
import helium314.keyboard.ShadowDictionaryFacilitatorImpl
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.PointerTracker
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.inputlogic.InputLogic
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.suggestions.SuggestionStripView
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowLooper
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowInputMethodService::class,
    ShadowDictionaryFacilitatorImpl::class,
    ShadowLooper::class,
])
class InputViewSwipeHandoffTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val hostActivity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val keyboardSwitcher = KeyboardSwitcher.getInstance()
    private val composerField = InputLogic::class.java.getDeclaredField("mWordComposer").apply { isAccessible = true }
    private var inputView: InputView
    private var suggestionStripView: SuggestionStripView

    init {
        ShadowLog.setupLogging()
        ShadowLog.stream = System.out
        val created = keyboardSwitcher.onCreateInputView(latinIME, true) as InputView
        inputView = created
        suggestionStripView = created.findViewById(R.id.suggestion_strip_view)
        keyboardSwitcher.reloadMainKeyboard()
    }

    private fun startAlphabetField(gestureEnabled: Boolean = true, swipeDownToHide: Boolean = false) {
        latinIME.prefs().edit(commit = true) {
            putBoolean(Settings.PREF_GESTURE_INPUT, gestureEnabled)
            putBoolean(Settings.PREF_TOOLBAR_SWIPE_DOWN_TO_HIDE, swipeDownToHide)
        }
        val info = EditorInfo().apply {
            packageName = "com.twitter.android"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        }
        ShadowInputMethodService.currentPackageName = info.packageName
        ShadowInputMethodService.currentInputType = info.inputType
        latinIME.onStartInput(info, false)
        latinIME.onStartInputView(info, false)
        val mkv = keyboardSwitcher.mainKeyboardView!!
        var ancestor: View? = mkv
        while (ancestor != null && ancestor !is InputView) {
            ancestor = ancestor.parent as? View
        }
        inputView = ancestor as InputView
        if (inputView.parent == null) {
            hostActivity.setContentView(inputView)
        }
        suggestionStripView = inputView.findViewById(R.id.suggestion_strip_view)
        mkv.setMainDictionaryAvailability(true)
        mkv.setGestureHandlingEnabledByUser(gestureEnabled, true, true)
        layoutInputView()
    }

    private fun layoutInputView() {
        val kb = keyboardSwitcher.keyboard!!
        val width = kb.mOccupiedWidth.coerceAtLeast(320)
        val wSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
        val hSpec = View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST)
        inputView.requestLayout()
        inputView.measure(wSpec, hSpec)
        inputView.layout(0, 0, inputView.measuredWidth, inputView.measuredHeight)
    }

    private fun viewOffsetInInputView(view: View): Pair<Int, Int> {
        val rect = Rect(0, 0, view.width, view.height)
        inputView.offsetDescendantRectToMyCoords(view, rect)
        return rect.left to rect.top
    }

    private fun keyCenterInInputView(code: Int): Pair<Float, Float> {
        val mkv = keyboardSwitcher.mainKeyboardView!!
        val kb = keyboardSwitcher.keyboard!!
        val key = kb.getKey(code) ?: kb.getKey(Character.toUpperCase(code))!!
        val (ox, oy) = viewOffsetInInputView(mkv)
        return (ox + key.x + key.width / 2f) to (oy + key.y + key.height / 2f)
    }

    private fun dispatchInputViewTouch(action: Int, x: Float, y: Float, downTime: Long, eventTime: Long) {
        val me = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
        try {
            inputView.dispatchTouchEvent(me)
        } finally {
            me.recycle()
        }
    }

    private fun populateSuggestions(vararg words: String): MutableList<String> {
        val picked = mutableListOf<String>()
        suggestionStripView.setListener(object : SuggestionStripView.Listener {
            override fun pickSuggestionManually(word: SuggestedWordInfo?) {
                if (word != null) picked.add(word.word)
            }
            override fun onCodeInput(primaryCode: Int, x: Int, y: Int, isKeyRepeat: Boolean) {}
            override fun removeSuggestion(word: String?) {}
            override fun removeExternalSuggestions() {}
            override fun onSwipeDownOnToolbar() {}
        }, inputView)
        val infos = ArrayList(words.map {
            SuggestedWordInfo(it, "", 100, SuggestedWordInfo.KIND_CORRECTION, Dictionary.DICTIONARY_USER_TYPED, 0, 0)
        })
        val suggested = SuggestedWords(
            infos, infos, infos.firstOrNull(), false, false, false, InputStyle.TYPING, SuggestedWords.NOT_A_SEQUENCE_NUMBER
        )
        suggestionStripView.setToolbarVisibility(false)
        suggestionStripView.setSuggestions(suggested, false)
        layoutInputView()
        return picked
    }

    @BeforeTest
    fun setUp() {
        ShadowInputMethodService.reset()
        keyboardSwitcher.reloadMainKeyboard()
    }

    @AfterTest
    fun tearDown() {
        PointerTracker.cancelAllPointerTrackers()
        dispatchInputViewTouch(MotionEvent.ACTION_CANCEL, 0f, 0f, 1000L, 1000L)
    }

    @Test
    fun topRowKeysOwnTopPaddingAndStartGestureDirectly() {
        startAlphabetField()
        val picked = populateSuggestions("protected", "project", "protests")
        val mkv = keyboardSwitcher.mainKeyboardView!!
        val kb = keyboardSwitcher.keyboard!!
        assertTrue(kb.mTopPadding > 0, "Default keyboard theme should have positive top padding")

        // Top-row key 'u' should include y = 0 in its hit box.
        val uKey = kb.getKey('u'.code) ?: kb.getKey('U'.code)
        assertNotNull(uKey)
        assertEquals(0, uKey.hitBox.top)

        // Touch down inside MainKeyboardView's top padding (y = 1px) directly above 'u',
        // then swipe u -> s -> i -> n -> g.
        val (mkvX, mkvY) = viewOffsetInInputView(mkv)
        val (ux, _) = keyCenterInInputView('u'.code)
        val (sx, sy) = keyCenterInInputView('s'.code)
        val (ix, iy) = keyCenterInInputView('i'.code)
        val (nx, ny) = keyCenterInInputView('n'.code)
        val (gx, gy) = keyCenterInInputView('g'.code)

        val downY = mkvY + 1f
        assertTrue(downY < mkvY + kb.mTopPadding)
        dispatchInputViewTouch(MotionEvent.ACTION_DOWN, ux, downY, 1000L, 1000L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, (ux + sx) / 2f, sy * 0.7f + downY * 0.3f, 1000L, 1020L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, sx, sy, 1000L, 1045L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, ix, iy, 1000L, 1075L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, nx, ny, 1000L, 1105L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, gx, gy, 1000L, 1135L)

        assertTrue(PointerTracker.isInGesture(), "Swipe starting in top padding must enter gesture mode")
        assertTrue(picked.isEmpty(), "Suggestion strip must not steal top-padding touchdown")

        dispatchInputViewTouch(MotionEvent.ACTION_UP, gx, gy, 1000L, 1150L)
        assertFalse(PointerTracker.isInGesture())
        assertTrue(picked.isEmpty())
    }

    @Test
    fun downwardSwipeFromSuggestionStripHandsOffToKeyboardWithoutPickingSuggestion() {
        startAlphabetField()
        val picked = populateSuggestions("protected", "project", "protests")
        val (_, stripY) = viewOffsetInInputView(suggestionStripView)
        val stripBottom = stripY + suggestionStripView.height
        assertTrue(suggestionStripView.height > 0)

        // Land 3px inside the bottom edge of SuggestionStripView right above 'u',
        // then swipe down across s -> i -> n -> g.
        val (ux, _) = keyCenterInInputView('u'.code)
        val (sx, sy) = keyCenterInInputView('s'.code)
        val (ix, iy) = keyCenterInInputView('i'.code)
        val (nx, ny) = keyCenterInInputView('n'.code)
        val (gx, gy) = keyCenterInInputView('g'.code)

        val downY = (stripBottom - 3).toFloat()
        dispatchInputViewTouch(MotionEvent.ACTION_DOWN, ux, downY, 2000L, 2000L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, (ux + sx) / 2f, sy, 2000L, 2025L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, sx, sy, 2000L, 2050L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, ix, iy, 2000L, 2080L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, nx, ny, 2000L, 2110L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, gx, gy, 2000L, 2140L)

        assertTrue(PointerTracker.isInGesture(), "Downward drag from suggestion strip into keyboard must enter gesture mode")
        assertTrue(picked.isEmpty(), "Handed-off touch must cancel the suggestion press")

        dispatchInputViewTouch(MotionEvent.ACTION_UP, gx, gy, 2000L, 2155L)
        assertFalse(PointerTracker.isInGesture())
        assertTrue(picked.isEmpty())
    }

    @Test
    fun normalTapInsideSuggestionStripStillPicksSuggestion() {
        startAlphabetField()
        val picked = populateSuggestions("protected", "project", "protests")
        val strip = suggestionStripView.findViewById<LinearLayout>(R.id.suggestions_strip)
        val wordView = (0 until strip.childCount)
            .map { strip.getChildAt(it) }
            .filterIsInstance<TextView>()
            .first { it.text.toString() == "protests" }
        val (wx, wy) = viewOffsetInInputView(wordView)
        val tapX = wx + wordView.width / 2f
        val tapY = wy + wordView.height / 2f

        dispatchInputViewTouch(MotionEvent.ACTION_DOWN, tapX, tapY, 3000L, 3000L)
        dispatchInputViewTouch(MotionEvent.ACTION_UP, tapX, tapY, 3000L, 3040L)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(listOf("protests"), picked)
        assertFalse(PointerTracker.isInGesture())
    }

    @Test
    fun cancelingSuggestionPressByDraggingSlightlyDownDoesNotTypeStrayLetter() {
        startAlphabetField()
        val picked = populateSuggestions("protected", "project", "protests")
        val (_, stripY) = viewOffsetInInputView(suggestionStripView)
        val mkv = keyboardSwitcher.mainKeyboardView!!
        val (_, mkvY) = viewOffsetInInputView(mkv)
        val touchSlop = ViewConfiguration.get(latinIME).scaledTouchSlop

        val (ux, _) = keyCenterInInputView('u'.code)
        val downY = (stripY + suggestionStripView.height - 4).toFloat()
        // Move slowly just past touchSlop into the top of MainKeyboardView, then lift without swiping.
        val moveY = maxOf(mkvY + 2f, downY + touchSlop + 2f)

        dispatchInputViewTouch(MotionEvent.ACTION_DOWN, ux, downY, 4000L, 4000L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, ux, moveY, 4000L, 4500L)
        assertFalse(PointerTracker.isInGesture(), "Slow short drag must not enter gesture mode")
        dispatchInputViewTouch(MotionEvent.ACTION_UP, ux, moveY, 4000L, 4520L)

        assertTrue(picked.isEmpty(), "Dragged-off tap must not pick suggestion")
        val composer = composerField.get(latinIME.mInputLogic) as WordComposer
        assertFalse(composer.isComposingWord, "Non-gesture drag-off from strip must not type a stray key")
    }

    @Test
    fun handoffDoesNotTriggerWhenSwipeDownToHideToolbarIsEnabled() {
        startAlphabetField(gestureEnabled = true, swipeDownToHide = true)
        populateSuggestions("protected", "project", "protests")
        val (_, stripY) = viewOffsetInInputView(suggestionStripView)
        val stripBottom = stripY + suggestionStripView.height

        val (ux, _) = keyCenterInInputView('u'.code)
        val (sx, sy) = keyCenterInInputView('s'.code)
        val (gx, gy) = keyCenterInInputView('g'.code)

        dispatchInputViewTouch(MotionEvent.ACTION_DOWN, ux, (stripBottom - 3).toFloat(), 5000L, 5000L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, sx, sy, 5000L, 5030L)
        dispatchInputViewTouch(MotionEvent.ACTION_MOVE, gx, gy, 5000L, 5060L)

        assertFalse(PointerTracker.isInGesture(), "Toolbar swipe-down-to-hide preference must not be hijacked")
        dispatchInputViewTouch(MotionEvent.ACTION_UP, gx, gy, 5000L, 5080L)
    }
}
