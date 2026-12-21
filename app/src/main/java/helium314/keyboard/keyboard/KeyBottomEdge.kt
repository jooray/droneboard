// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableContainer
import android.graphics.drawable.LayerDrawable
import helium314.keyboard.latin.R

/**
 * Droneboard: the key backgrounds with borders draw a 1dp darker line under each key, the layer
 * [R.id.key_bottom_edge] of their layer lists. With Settings > Theme & layout > "Bottom edge of keys" off it is made
 * transparent; the key face keeps its size and place. [drawable] must be mutated already, as the backgrounds of
 * [KeyboardView] are, so other users of the same resource keep the edge.
 */
object KeyBottomEdge {
    @JvmStatic
    fun hide(drawable: Drawable?) {
        when (drawable) {
            is LayerDrawable -> for (i in 0 until drawable.numberOfLayers) {
                if (drawable.getId(i) == R.id.key_bottom_edge) drawable.getDrawable(i).alpha = 0
                else hide(drawable.getDrawable(i))
            }
            // a selector: every state's drawable (getChildren creates the ones not loaded yet)
            is DrawableContainer -> (drawable.constantState as? DrawableContainer.DrawableContainerState)
                ?.children?.forEach { hide(it) }
        }
    }
}
