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
 * A flick is a stroke that starts on a character key with a hint, goes down by at least [threshold] and is let go
 * while it still has the shape of a flick ([stillPossible]): mostly downward, not much sideways, not longer than
 * [MAX_PULL] key heights. While a stroke can still become a flick, gesture typing waits; the moment it leaves that
 * shape (sideways, back up a lot, or too long) it is an ordinary swipe with every point since the finger went down.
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
    fun stillPossible(dx: Int, dy: Int, keyWidth: Int, keyHeight: Int): Boolean =
        dy >= -UP_SLOP * keyHeight && dy <= MAX_PULL * keyHeight
            && abs(dx) <= min(SIDE_SLOP * keyWidth + SIDE_PER_PULL * max(dy, 0), SIDE_MAX * keyWidth)

    /** Letting go at [dx], [dy] ends a flick. */
    @JvmStatic
    fun isFlick(dx: Int, dy: Int, keyWidth: Int, keyHeight: Int, sensitivity: Int): Boolean =
        stillPossible(dx, dy, keyWidth, keyHeight) && dy >= threshold(sensitivity, keyHeight)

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
