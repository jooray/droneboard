// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.DrawableContainer
import android.graphics.drawable.LayerDrawable
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.R
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class KeyBottomEdgeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** alpha of every layer in [d], split into the bottom edge and the rest */
    private fun layers(d: Drawable?, edges: MutableList<Int>, faces: MutableList<Int>) {
        when (d) {
            is LayerDrawable -> for (i in 0 until d.numberOfLayers) {
                if (d.getId(i) == R.id.key_bottom_edge) edges.add(d.getDrawable(i).alpha)
                else { faces.add(d.getDrawable(i).alpha); layers(d.getDrawable(i), edges, faces) }
            }
            is DrawableContainer -> (d.constantState as DrawableContainer.DrawableContainerState).children.forEach { layers(it, edges, faces) }
        }
    }

    @Test fun onlyTheEdgeGoes() {
        for (res in listOf(R.drawable.btn_keyboard_key_rounded_base_border, R.drawable.btn_keyboard_key_functional_rounded_base_border,
                R.drawable.btn_keyboard_key_lxx_base_border)) {
            val hidden = ContextCompat.getDrawable(context, res)!!.mutate()
            KeyBottomEdge.hide(hidden)
            val edges = mutableListOf<Int>(); val faces = mutableListOf<Int>()
            layers(hidden, edges, faces)
            assertTrue(edges.isNotEmpty(), "$res has a bottom edge layer")
            assertTrue(edges.all { it == 0 }, "$res edge hidden")
            assertTrue(faces.all { it == 255 }, "$res faces untouched")
            // another instance of the same resource keeps its edge
            val other = mutableListOf<Int>()
            layers(ContextCompat.getDrawable(context, res), other, mutableListOf())
            assertEquals(edges.size, other.size)
            assertTrue(other.all { it == 255 }, "$res: a fresh copy still has the edge")
        }
    }
}
