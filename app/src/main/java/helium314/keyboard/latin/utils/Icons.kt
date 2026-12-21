// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R

@Composable
fun NextScreenIcon() {
    Icon(
        painterResource(R.drawable.ic_arrow_left), null,
        if (LocalLayoutDirection.current == LayoutDirection.Ltr) Modifier.scale(-1f, 1f) else Modifier
    )
}

/** the icons of the action buttons are 24 dp (DESIGN.md, "Icons"), whatever size their drawable has */
private val actionIconModifier = Modifier.size(24.dp)

@Composable
fun EditButton(enabled: Boolean = true, contentDescription: String = "edit", onClick: () -> Unit) {
    IconButton(onClick, enabled = enabled) { Icon(painterResource(R.drawable.ic_edit), contentDescription, actionIconModifier) }
}

@Composable
fun DeleteButton(onClick: () -> Unit) {
    IconButton(onClick) { Icon(painterResource(R.drawable.ic_bin), stringResource(R.string.delete), actionIconModifier) }
}

@Composable
fun AddButton(contentDescription: String, onClick: () -> Unit) {
    IconButton(onClick) { Icon(painterResource(R.drawable.ic_plus), contentDescription, actionIconModifier) }
}

@Composable
fun SearchIcon() {
    Icon(painterResource(R.drawable.sym_keyboard_search_lxx), stringResource(R.string.label_search_key))
}

@Composable
fun CloseIcon(@StringRes resId: Int) {
    Icon(painterResource(R.drawable.ic_close), stringResource(resId))
}

@Composable
fun DefaultButton(isDefault: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = !isDefault) {
        Icon(painterResource(R.drawable.ic_settings_default), stringResource(R.string.button_default), actionIconModifier)
    }
}

@Composable
fun ExpandButton(enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painterResource(R.drawable.ic_arrow_left),
            stringResource(R.string.button_expand),
            actionIconModifier.rotate(-90f)
        )
    }
}

/** round tonal button, like the search button of the settings top bar */
@Composable
fun BackButton(onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick) {
        Icon(
            painterResource(R.drawable.ic_arrow_back),
            stringResource(R.string.spoken_description_action_previous)
        )
    }
}

/** delete in the settings top bar: a round tonal button like back and search, the bin in the error colour */
@Composable
fun TopBarDeleteButton(onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_bin), stringResource(R.string.delete), tint = MaterialTheme.colorScheme.error)
    }
}

@Preview
@Composable
private fun Preview() {
    Theme(previewDark) {
        Surface {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                NextScreenIcon()
                SearchIcon()
                CloseIcon(R.string.dialog_close)
                EditButton { }
                DeleteButton { }
                AddButton("add") { }
                TopBarDeleteButton { }
                DefaultButton(false) { }
                ExpandButton { }
            }
        }
    }
}
