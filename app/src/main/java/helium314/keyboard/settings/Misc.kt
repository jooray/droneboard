// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.VectorDrawable
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.ExpandButton
import helium314.keyboard.latin.utils.dpToPx
import helium314.keyboard.settings.preferences.SettingsCard
import helium314.keyboard.settings.preferences.settingsCard

@Composable
fun WithSmallTitle(
    description: String,
    content: @Composable () -> Unit,
) {
    Column {
        Text(description, style = MaterialTheme.typography.titleSmall)
        content()
    }
}


/** Icon if resource is a vector image, (bitmap) Image otherwise */
@Composable
fun IconOrImage(@DrawableRes resId: Int, name: String?, sizeDp: Int) {
    val ctx = LocalContext.current
    // inflating the drawable only to learn its type is not free; a resource id does not change its type
    val isVector = remember(resId) { ContextCompat.getDrawable(ctx, resId) is VectorDrawable }
    if (isVector)
        Icon(painterResource(resId), name, Modifier.size(sizeDp.dp))
    else {
        val px = sizeDp.dpToPx(LocalResources.current)
        val bitmap = remember(resId, px) { ContextCompat.getDrawable(ctx, resId)!!.toBitmap(px, px).asImageBitmap() }
        Image(bitmap, name)
    }
}

@Composable
fun KeyboardIconsSet.GetIconOrEmpty(name: String?) {
    val iconId = iconIds[name?.lowercase()]
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        if (iconId != null)
            Icon(painterResourceCompat(iconId), name, Modifier.fillMaxSize(0.8f))
    }
}

/** [painterResource], but also works for non-vector/bitmaps (needs a size for bitmap creation) */
@Composable
fun painterResourceCompat(@DrawableRes resId: Int, sizeDp: Int = 40): Painter {
    val ctx = LocalContext.current
    val drawable = ContextCompat.getDrawable(ctx, resId)
    return if (drawable is VectorDrawable || drawable is BitmapDrawable)
        painterResource(resId)
    else {
        val px = sizeDp.dpToPx(LocalResources.current)
        BitmapPainter(drawable!!.toBitmap(px, px).asImageBitmap())
    }
}

@Composable
fun <T>DropDownField(
    items: List<T>,
    selectedItem: T,
    onSelected: (T) -> Unit,
    extraButton: @Composable (() -> Unit)? = null,
    itemContent: @Composable (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(
        Modifier.clickable { expanded = !expanded }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
        ) {
            Box(Modifier.weight(1f)) {
                itemContent(selectedItem)
            }
            ExpandButton(items.size > 1) { expanded = !expanded }
            if (extraButton != null)
                extraButton()
        }
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false }
    ) {
        items.forEach {
            DropdownMenuItem(
                text = { itemContent(it) },
                onClick = { expanded = false; onSelected(it) }
            )
        }
    }
}

/**
 * A setting that picks from a menu, as a settings card (DESIGN.md, "App settings"): [title] on top, the
 * [itemLabel] of [selectedItem] below it like a description. At the end, on one vertically centred line, the
 * [itemActions] of the selected item, the expand button and [extraButton], all 48 dp icon buttons.
 * A tap on the card or on the expand button opens the menu whenever there is an item, also a single one, so its
 * actions stay reachable. Every menu entry shows its label and its own [itemActions].
 */
@Composable
fun <T> DropDownCard(
    title: String,
    items: List<T>,
    selectedItem: T,
    onSelected: (T) -> Unit,
    itemLabel: @Composable (T) -> String,
    itemActions: (@Composable RowScope.(T) -> Unit)? = null,
    extraButton: (@Composable RowScope.() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val canExpand = items.isNotEmpty()
    Box(
        Modifier.settingsCard(
            onClick = if (canExpand) ({ expanded = true }) else null,
            role = Role.DropdownList,
            onClickLabel = stringResource(R.string.show_choices)
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SettingsCard.horizontalPadding)
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    itemLabel(selectedItem),
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // the same colour as the trailing buttons of a Preference
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    itemActions?.invoke(this, selectedItem)
                    ExpandButton(canExpand) { expanded = !expanded }
                    extraButton?.invoke(this)
                }
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(itemLabel(item)) },
                    onClick = { expanded = false; onSelected(item) },
                    trailingIcon = itemActions?.let { actions ->
                        { Row(verticalAlignment = Alignment.CenterVertically) { actions(item) } }
                    }
                )
            }
        }
    }
}

@Composable
fun isWideScreen(): Boolean {
    val width = LocalConfiguration.current.screenWidthDp
    val height = LocalConfiguration.current.screenHeightDp
    return height < 500 && width > height
}

val contentTextDirectionStyle = TextStyle(textDirection = TextDirection.Content)
