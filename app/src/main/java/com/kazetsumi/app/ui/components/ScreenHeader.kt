package com.kazetsumi.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.kazetsumi.app.ui.theme.Dimens

/** Menu that opens from the title of a [ScreenHeader]. */
class TitleMenu(
    /** What tapping the title does, for screen readers. */
    val label: String,
    val open: Boolean,
    val onOpenChange: (Boolean) -> Unit,
    val items: @Composable ColumnScope.() -> Unit,
)

/**
 * Title bar of a main tab: a large bold title on the left and icon actions on the right,
 * the header every tab uses. Detail screens keep a regular top app bar with Back.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    /** Turns the title into a button with a menu. */
    titleMenu: TitleMenu? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            // Opaque, so lists scrolling under the header do not show through the title.
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(start = Dimens.ScreenMargin, end = Dimens.SpaceS, top = Dimens.HeaderTop, bottom = Dimens.SpaceS),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
    ) {
        Column(Modifier.weight(1f)) {
            Box {
                Row(
                    if (titleMenu == null) {
                        Modifier
                    } else {
                        Modifier.clickable(onClickLabel = titleMenu.label, role = Role.DropdownList) { titleMenu.onOpenChange(true) }
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                    )
                    if (titleMenu != null) Icon(Icons.Rounded.ArrowDropDown, null)
                }
                if (titleMenu != null) {
                    DropdownMenu(expanded = titleMenu.open, onDismissRequest = { titleMenu.onOpenChange(false) }, content = titleMenu.items)
                }
            }
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        actions()
    }
}
