// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.preferences

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.settings.IconOrImage
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.previewDark

// partially taken from StreetComplete / SCEE

/**
 * The settings look (DESIGN.md, "App settings"): every row is its own rounded card on the page
 * background, an icon sits in a tonal tile, a section starts with a short accent bar.
 * Look proposed by hermeticvm in #13.
 */
object SettingsCard {
    val shape = RoundedCornerShape(20.dp)
    val iconShape = RoundedCornerShape(12.dp)
    val markerShape = RoundedCornerShape(2.dp)
    val horizontalMargin = 12.dp
    val gap = 4.dp // between two cards
    val minHeight = 60.dp
    val horizontalPadding = 14.dp
    val verticalPadding = 10.dp
    val iconTileSize = 40.dp
    const val ICON_SIZE_DP = 24
}

/**
 * One settings card: margin, rounded background, ripple clipped to the shape when clickable, padding.
 * Use it for list rows that are not a [Preference] so every screen has the same cards.
 * [role] and [onClickLabel] tell accessibility services what a tap does.
 */
@Composable
fun Modifier.settingsCard(onClick: (() -> Unit)?): Modifier = settingsCard(onClick, role = null, onClickLabel = null)

@Composable
fun Modifier.settingsCard(onClick: (() -> Unit)?, role: Role?, onClickLabel: String?): Modifier =
    settingsCardWith(
        if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, role = role) { onClick() } else null
    )

/**
 * A settings card that is one switch: a tap anywhere toggles it, and accessibility services see one switch.
 * The [androidx.compose.material3.Switch] drawn inside must get `onCheckedChange = null`, or it would be a second one.
 */
@Composable
fun Modifier.settingsToggleCard(checked: Boolean, onCheckedChange: (Boolean) -> Unit): Modifier =
    settingsCardWith(Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange))

@Composable
private fun Modifier.settingsCardWith(interaction: Modifier?): Modifier {
    val color = MaterialTheme.colorScheme.surfaceContainerLow
    return this
        .fillMaxWidth()
        .padding(horizontal = SettingsCard.horizontalMargin, vertical = SettingsCard.gap / 2)
        .then(
            if (interaction != null) Modifier.clip(SettingsCard.shape).background(color).then(interaction)
            else Modifier.background(color, SettingsCard.shape)
        )
        .heightIn(min = SettingsCard.minHeight)
        .padding(horizontal = SettingsCard.horizontalPadding, vertical = SettingsCard.verticalPadding)
}

@Composable
fun PreferenceCategory(
    title: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = SettingsCard.horizontalMargin + 8.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            Modifier
                .size(width = 4.dp, height = 16.dp)
                .background(MaterialTheme.colorScheme.primary, SettingsCard.markerShape)
        )
        Text(
            text = title,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleSmall
        )
    }
}

/** the icon of a settings card, in its tonal tile */
@Composable
fun SettingsIconTile(@DrawableRes icon: Int) {
    Box(
        Modifier
            .size(SettingsCard.iconTileSize)
            .background(MaterialTheme.colorScheme.secondaryContainer, SettingsCard.iconShape),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer) {
            IconOrImage(icon, null, SettingsCard.ICON_SIZE_DP)
        }
    }
}

@Composable
fun Preference(
    name: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    description: String? = null,
    @DrawableRes icon: Int? = null,
    value: @Composable (RowScope.() -> Unit)? = null,
) = PreferenceCard(name, modifier.settingsCard(onClick), description, icon, value)

/**
 * A [Preference] that is a switch: the whole card toggles and is one switch for accessibility services
 * (Material's advice for a list item with a switch). [extra] are further buttons after the switch.
 */
@Composable
fun SwitchCard(
    name: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    @DrawableRes icon: Int? = null,
    extra: @Composable (RowScope.() -> Unit)? = null,
) = PreferenceCard(name, modifier.settingsToggleCard(checked, onCheckedChange), description, icon) {
    // no onCheckedChange: the card is the switch; the size keeps the card as tall as with a tappable switch
    Switch(checked = checked, onCheckedChange = null, modifier = Modifier.minimumInteractiveComponentSize())
    extra?.invoke(this)
}

@Composable
private fun PreferenceCard(
    name: String,
    cardModifier: Modifier,
    description: String?,
    @DrawableRes icon: Int?,
    value: @Composable (RowScope.() -> Unit)?,
) {
    Row(
        modifier = cardModifier,
        horizontalArrangement = Arrangement.spacedBy(SettingsCard.horizontalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null)
            SettingsIconTile(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = name, style = MaterialTheme.typography.titleMedium)
            if (description != null) {
                CompositionLocalProvider(
                    LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                    LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Text(
                        text = description,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
        if (value != null) {
            CompositionLocalProvider(
                LocalTextStyle provides LocalTextStyle.current.copy(
                    textAlign = TextAlign.End,
                    hyphens = Hyphens.Auto
                ),
                LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(
                        space = 8.dp,
                        alignment = Alignment.End
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) { value() }
            }
        }
    }
}

@Preview
@Composable
private fun PreferencePreview() {
    Theme(previewDark) {
        Surface {
            Column {
                PreferenceCategory("Preference Category")
                Preference(
                    name = "Preference",
                    onClick = {},
                )
                Preference(
                    name = "Preference with icon",
                    onClick = {},
                    icon = R.drawable.ic_settings_about
                )
                SliderPreference(
                    name = "SliderPreference",
                    key = "",
                    default = 1,
                    description = { it.toString() },
                    range = -5f..5f
                )
                Preference(
                    name = "Preference with icon and description",
                    description = "some text",
                    onClick = {},
                    icon = R.drawable.ic_settings_about
                )
                SwitchCard(
                    name = "Preference with switch",
                    checked = true,
                    onCheckedChange = {}
                )
                SwitchPreference(
                    name = "SwitchPreference",
                    key = "none",
                    default = true
                )
                Preference(
                    name = "Preference",
                    onClick = {},
                    description = "A long description which may actually be several lines long, so it should wrap."
                ) {
                    Icon(painterResource(R.drawable.ic_arrow_left), null)
                }
                Preference(
                    name = "Long preference name that wraps",
                    onClick = {},
                ) {
                    Text("Long preference value")
                }
                Preference(
                    name = "Long preference name 2",
                    onClick = {},
                    description = "hello I am description"
                ) {
                    Text("Long preference value")
                }
            }
        }
    }
}
