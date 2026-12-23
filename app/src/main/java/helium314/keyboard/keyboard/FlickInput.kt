// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import helium314.keyboard.keyboard.internal.PopupKeySpec
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Droneboard: pull a key down to type the symbol shown in its corner, like Gboard's "flick keys to enter symbols".
 * Off by default (Settings > Preferences). [PointerTracker] asks these questions; the geometry is here so that it
 * can be tested without a touch screen.
 *
 * A flick is a stroke that starts on a character key with a hint and is let go at least [threshold] further down.
 * While it has the shape of a clean flick ([stillPossible]: mostly downward, not much sideways, not longer than
 * [MAX_PULL] key heights), gesture typing waits; the moment it leaves that shape it may become a swipe, with every
 * point since the finger went down. Thumbs pull at an angle and overshoot, so a stroke that did not become a swipe
 * is still a flick as long as it went [roughlyDown]; it never slides onto the key below.
 * A finger that pulls back up before letting go types the letter. Holding still until the long-press popup opens
 * gives the popup, as before; a pull past the threshold stops the long-press timer.
 */
object FlickInput {
    /** The pull a flick needs, in key heights, for sensitivity 1 (lowest: the longest pull) to 5 (highest). */
    private val THRESHOLDS = floatArrayOf(0.65f, 0.5f, 0.4f, 0.3f, 0.22f)
    /** A stroke that goes further down than this many key heights is a swipe, never a flick. */
    const val MAX_PULL = 1.5f
    /**
     * Sideways room: this share of the key width, plus [SIDE_PER_PULL] of the downward pull, at most [SIDE_MAX] key
     * widths. A flick goes nearly straight down; a swipe to the key below and to the side (o to k, u to h: half a key
     * width) leaves the shape and stays a word.
     */
    private const val SIDE_SLOP = 0.25f
    private const val SIDE_PER_PULL = 0.25f
    private const val SIDE_MAX = 0.4f
    /**
     * A pull shorter than this many key heights has not reached the key below, so it is hardly a swipe to it: it may
     * go more to the side ([SHORT_SIDE_PER_PULL] of the pull, at most [SHORT_SIDE_MAX] key widths).
     */
    private const val SHORT_PULL = 0.85f
    private const val SHORT_SIDE_PER_PULL = 0.5f
    private const val SHORT_SIDE_MAX = 0.6f
    /** The same for a stroke that is not a swipe: a bit further down, up to about 35 degrees off straight. */
    private const val ROUGH_PULL = 1.8f
    private const val ROUGH_SIDE_PER_PULL = 0.7f
    /** Upward jitter that is tolerated, in key heights. */
    private const val UP_SLOP = 0.25f

    const val MIN_SENSITIVITY = 1
    const val MAX_SENSITIVITY = 5

    /** The downward pull in pixels a flick on a key [keyHeight] high needs at [sensitivity]. */
    @JvmStatic
    fun threshold(sensitivity: Int, keyHeight: Int): Float =
        keyHeight * THRESHOLDS[sensitivity.coerceIn(MIN_SENSITIVITY, MAX_SENSITIVITY) - MIN_SENSITIVITY]

    /** The stroke, [dx] and [dy] pixels from where the finger went down (y grows downward), can still be a flick. */
    @JvmStatic
    fun stillPossible(dx: Int, dy: Int, keyWidth: Int, keyHeight: Int): Boolean {
        if (dy < -UP_SLOP * keyHeight || dy > MAX_PULL * keyHeight) return false
        val short = dy < SHORT_PULL * keyHeight
        val perPull = if (short) SHORT_SIDE_PER_PULL else SIDE_PER_PULL
        val most = if (short) SHORT_SIDE_MAX else SIDE_MAX
        return abs(dx) <= min(SIDE_SLOP * keyWidth + perPull * max(dy, 0), most * keyWidth)
    }

    /** The stroke went down at a slant or a bit too far: not a clean flick, but nothing else either. */
    @JvmStatic
    fun roughlyDown(dx: Int, dy: Int, keyWidth: Int, keyHeight: Int): Boolean =
        stillPossible(dx, dy, keyWidth, keyHeight)
            || (dy > 0 && dy <= ROUGH_PULL * keyHeight && abs(dx) <= min(ROUGH_SIDE_PER_PULL * dy, keyWidth.toFloat()))

    /** Letting go at [dx], [dy] ends a flick (unless the stroke has become a swipe). */
    @JvmStatic
    fun isFlick(dx: Int, dy: Int, keyWidth: Int, keyHeight: Int, sensitivity: Int): Boolean =
        roughlyDown(dx, dy, keyWidth, keyHeight) && dy >= threshold(sensitivity, keyHeight)

    /**
     * What a flick on [key] types: the popup key that is drawn as the key's hint. Null for keys that don't take a
     * flick: functional keys, keys without a hint label (an icon hint does not count), and hints that are not a
     * character or text.
     */
    @JvmStatic
    fun symbolOf(key: Key): PopupKeySpec? {
        if (key.code <= 0 || key.isModifier) return null
        val hint = key.hintLabel ?: return null
        return key.popupKeys?.firstOrNull { spec ->
            spec.mLabel == hint && (spec.mCode > 0
                || (spec.mCode == KeyCode.MULTIPLE_CODE_POINTS && !spec.mOutputText.isNullOrEmpty()))
        }
    }
}
