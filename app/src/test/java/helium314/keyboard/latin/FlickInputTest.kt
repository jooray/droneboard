// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.text.InputType
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.ShadowDictionaryFacilitatorImpl
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.keyboard.FlickInput
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.PointerTracker
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Flick keys down for the hinted symbol: the geometry, and whole strokes through the main keyboard view. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowInputMethodService::class,
    ShadowDictionaryFacilitatorImpl::class,
    ShadowLooper::class,
])
class FlickInputTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val keyboardSwitcher = KeyboardSwitcher.getInstance()
    private var time = 100_000L

    init {
        keyboardSwitcher.onCreateInputView(latinIME, true)
        keyboardSwitcher.reloadMainKeyboard()
    }

    private fun start(flick: Boolean, gesture: Boolean = true, sensitivity: Int = 3) {
        latinIME.prefs().edit(commit = true) {
            putBoolean(Settings.PREF_FLICK_SYMBOLS, flick)
            putInt(Settings.PREF_FLICK_SENSITIVITY, sensitivity)
            putBoolean(Settings.PREF_GESTURE_INPUT, gesture)
        }
        ShadowInputMethodService.reset()
        val info = EditorInfo().apply {
            packageName = "com.example.notes"
            inputType = InputType.TYPE_CLASS_TEXT
        }
        ShadowInputMethodService.currentPackageName = info.packageName
        ShadowInputMethodService.currentInputType = info.inputType
        latinIME.onStartInput(info, false)
        latinIME.onStartInputView(info, false)
        keyboardSwitcher.reloadMainKeyboard()
        val mkv = keyboardSwitcher.mainKeyboardView!!
        mkv.setMainDictionaryAvailability(true)
        mkv.setGestureHandlingEnabledByUser(gesture, true, true)
        assertEquals(flick, Settings.getValues().mFlickSymbols)
    }

    @AfterTest
    fun tearDown() {
        PointerTracker.cancelAllPointerTrackers()
        touch(MotionEvent.ACTION_CANCEL, 0f, 0f, time)
        latinIME.prefs().edit(commit = true) { remove(Settings.PREF_FLICK_SYMBOLS); remove(Settings.PREF_FLICK_SENSITIVITY) }
    }

    private fun key(code: Int): Key {
        val kb = keyboardSwitcher.keyboard!!
        return kb.getKey(code) ?: kb.getKey(Character.toUpperCase(code))!!
    }

    private fun touch(action: Int, x: Float, y: Float, downTime: Long, eventTime: Long = downTime) {
        val me = MotionEvent.obtain(downTime, eventTime, action, x, y, 0)
        try {
            keyboardSwitcher.mainKeyboardView!!.onTouchEvent(me)
        } finally {
            me.recycle()
        }
    }

    /** One finger: down at the first point, through the others 20 ms apart, up at the last. */
    private fun stroke(vararg points: Pair<Float, Float>, beforeUp: () -> Unit = {}) {
        time += 5_000 // far from the previous stroke: no fast-typing state
        val down = time
        touch(MotionEvent.ACTION_DOWN, points[0].first, points[0].second, down)
        points.drop(1).forEachIndexed { i, (x, y) -> touch(MotionEvent.ACTION_MOVE, x, y, down, down + 20L * (i + 1)) }
        beforeUp()
        val (x, y) = points.last()
        touch(MotionEvent.ACTION_UP, x, y, down, down + 20L * points.size)
        ShadowLooper.idleMainLooper()
    }

    private fun center(k: Key) = (k.x + k.width / 2f) to (k.y + k.height / 2f)
    private fun below(k: Key, keyHeights: Float, sideways: Float = 0f) =
        (k.x + k.width / 2f + sideways * k.width) to (k.y + k.height / 2f + keyHeights * k.height)

    private val typed get() = ShadowInputMethodService.text

    // ---- geometry ----

    @Test fun thresholdGrowsAsSensitivityFalls() {
        val h = 100
        val pulls = (1..5).map { FlickInput.threshold(it, h) }
        assertEquals(pulls.sortedDescending(), pulls)
        assertEquals(FlickInput.threshold(1, h), FlickInput.threshold(0, h)) // out of range is clamped
        assertEquals(FlickInput.threshold(5, h), FlickInput.threshold(9, h))
    }

    @Test fun shapeOfAFlick() {
        val w = 60; val h = 100
        assertTrue(FlickInput.isFlick(0, 50, w, h, 3))
        assertFalse(FlickInput.isFlick(0, 30, w, h, 3)) // not far enough at normal
        assertTrue(FlickInput.isFlick(0, 32, w, h, 4))
        assertFalse(FlickInput.isFlick(0, -50, w, h, 5)) // up is not a flick
        assertFalse(FlickInput.isFlick(80, 50, w, h, 3)) // mostly sideways
        assertTrue(FlickInput.isFlick(20, 60, w, h, 3)) // a bit sideways is fine
        assertFalse(FlickInput.stillPossible(30, 100, w, h)) // half a key to the side one row down: may be a swipe (o to k)
        assertTrue(FlickInput.isFlick(30, 100, w, h, 3)) // a slanted flick when it did not become one
        assertFalse(FlickInput.stillPossible(0, 160, w, h)) // longer than a clean flick: may be a swipe
        assertFalse(FlickInput.isFlick(0, 190, w, h, 3))
        assertTrue(FlickInput.stillPossible(5, -10, w, h)) // jitter right after the touch
        assertFalse(FlickInput.stillPossible(0, -40, w, h))
    }

    // ---- through the keyboard ----

    @Test fun keysThatTakeAFlick() {
        start(flick = true)
        val e = key('e'.code)
        assertEquals("3", e.hintLabel)
        assertEquals('3'.code, FlickInput.symbolOf(e)!!.mCode)
        assertNull(FlickInput.symbolOf(key(KeyCode.DELETE)))
        assertNull(FlickInput.symbolOf(key(KeyCode.SHIFT)))
        assertNull(FlickInput.symbolOf(key(Constants.CODE_SPACE)))
    }

    @Test fun flickTypesTheHint() {
        start(flick = true)
        val e = key('e'.code)
        stroke(center(e), below(e, 0.3f), below(e, 0.6f)) { assertFalse(latinIME.mInputLogic.isInBatchInput) }
        assertEquals("3", typed)
    }

    @Test fun flickWithoutGestureTyping() {
        start(flick = true, gesture = false)
        val e = key('e'.code)
        stroke(center(e), below(e, 0.6f))
        assertEquals("3", typed)
    }

    @Test fun offByDefaultSamePullTypesNoSymbol() {
        start(flick = false)
        val e = key('e'.code)
        stroke(center(e), below(e, 0.3f), below(e, 0.6f))
        assertFalse(typed.contains("3"))
    }

    @Test fun shortPullTypesTheLetter() {
        start(flick = true)
        val e = key('e'.code)
        stroke(center(e), below(e, 0.15f))
        assertEquals("e", typed)
    }

    @Test fun pullBackUpTypesTheLetter() {
        start(flick = true)
        val e = key('e'.code)
        stroke(center(e), below(e, 0.6f), below(e, 0.05f))
        assertEquals("e", typed)
    }

    @Test fun sensitivityDecidesTheShortPull() {
        start(flick = true, sensitivity = 5)
        val e = key('e'.code)
        stroke(center(e), below(e, 0.3f))
        assertEquals("3", typed)
        start(flick = true, sensitivity = 1)
        stroke(center(e), below(e, 0.3f))
        assertEquals("e", typed)
    }

    /** A swipe that starts downward ("t" to "h") and then turns is gesture typing, not a flick on "t". */
    @Test fun swipeThatTurnsIsAGesture() {
        start(flick = true)
        val t = key('t'.code)
        val h = key('h'.code)
        val e = key('e'.code)
        var inGesture = false
        stroke(center(t), below(t, 0.5f, 0.2f), center(h), center(key('g'.code)), center(e)) {
            inGesture = latinIME.mInputLogic.isInBatchInput
        }
        assertTrue(inGesture)
        assertFalse(typed.contains("5"))
    }

    @Test fun sidewaysSwipeIsAGestureRightAway() {
        start(flick = true)
        val a = key('a'.code)
        var inGesture = false
        stroke(center(a), center(key('s'.code)), center(key('d'.code)), center(key('f'.code))) {
            inGesture = latinIME.mInputLogic.isInBatchInput
        }
        assertTrue(inGesture)
    }

    @Test fun longStrokeDownIsNotAFlick() {
        start(flick = true)
        val e = key('e'.code)
        stroke(center(e), below(e, 0.6f), below(e, 1.2f), below(e, 2.0f))
        assertFalse(typed.contains("3"))
    }

    /** The delete and space swipes do exactly what they do with flick off. */
    @Test fun keySwipesUnchanged() {
        fun run(flick: Boolean, code: Int, toX: (Key) -> Float): Triple<String, Int, Int> {
            start(flick = flick)
            ShadowInputMethodService.text = "hello world again"
            ShadowInputMethodService.selectionStart = 11
            ShadowInputMethodService.selectionEnd = 11
            latinIME.mInputLogic.startInput("", Settings.getValues(), false)
            val k = key(code)
            val y = k.y + k.height / 2f
            stroke(center(k), (center(k).first + toX(k)) / 2 to y, toX(k) to y)
            return Triple(typed, ShadowInputMethodService.selectionStart, ShadowInputMethodService.selectionEnd)
        }
        val deleteLeft = { k: Key -> k.x - k.width * 3f }
        assertEquals(run(false, KeyCode.DELETE, deleteLeft), run(true, KeyCode.DELETE, deleteLeft))
        val spaceRight = { k: Key -> k.x + k.width * 0.9f }
        val spaceResult = run(true, Constants.CODE_SPACE, spaceRight)
        assertEquals(run(false, Constants.CODE_SPACE, spaceRight), spaceResult)
        assertEquals("hello world again", spaceResult.first) // the space swipe moved the cursor, typed nothing
    }

    /** Two-letter words one row down and half a key aside stay words: "ok" and "uh" are not o's or u's symbol. */
    @Test fun diagonalSwipeOneRowDownIsAWord() {
        start(flick = true)
        for ((from, to) in listOf('o' to 'k', 'u' to 'h')) {
            ShadowInputMethodService.reset()
            latinIME.mInputLogic.startInput("", Settings.getValues(), false)
            val a = key(from.code); val b = key(to.code)
            val (ax, ay) = center(a); val (bx, by) = center(b)
            var inGesture = false
            stroke(ax to ay, (ax + bx) / 2 to (ay + by) / 2, bx to by) { inGesture = latinIME.mInputLogic.isInBatchInput }
            assertTrue(inGesture, "$from$to")
            assertFalse(typed.contains(a.hintLabel!!), "$from$to typed ${a.hintLabel}")
        }
    }

    /**
     * Thumbs pull down at an angle and overshoot. Such a stroke that did not become a gesture still means the symbol
     * of the key it started on, never the letter of the key it happened to end on (issue #15).
     */
    @Test fun slantedFlickDoesNotTypeTheKeyBelow() {
        for (gesture in listOf(true, false)) for ((down, side) in listOf(0.6f to 0.45f, 0.8f to -0.5f, 1.0f to 0.6f, 1.7f to 0f)) {
            start(flick = true, gesture = gesture)
            latinIME.mInputLogic.startInput("", Settings.getValues(), false)
            val t = key('t'.code)
            var inGesture = false
            stroke(*(0..12).map { below(t, down * it / 12, side * it / 12) }.toTypedArray()) {
                inGesture = latinIME.mInputLogic.isInBatchInput
            }
            // one that has not reached the key below is a flick with gesture typing on, too
            if (down < 0.85f || !gesture) assertFalse(inGesture, "gesture typing $gesture, down $down, sideways $side")
            if (!inGesture) assertEquals("5", typed, "gesture typing $gesture, down $down, sideways $side")
        }
    }

    /** The same right after another key: the fast-typing workaround must not split the stroke into two taps. */
    @Test fun slantedFlickWhileTypingFast() {
        start(flick = true, gesture = false)
        val t = key('t'.code)
        val e = key('e'.code)
        stroke(center(e))
        time -= 4_900
        stroke(center(t), below(t, 0.3f, 0.2f), below(t, 0.6f, 0.4f), below(t, 0.8f, 0.5f))
        assertEquals("e5", typed)
    }

    @Test fun noFlickWhenHintsAreHidden() {
        latinIME.prefs().edit(commit = true) { putBoolean(Settings.PREF_SHOW_HINTS, false) }
        try {
            start(flick = true)
            val e = key('e'.code)
            stroke(center(e), below(e, 0.3f), below(e, 0.6f))
            assertFalse(typed.contains("3"))
        } finally {
            latinIME.prefs().edit(commit = true) { remove(Settings.PREF_SHOW_HINTS) }
        }
    }
}
