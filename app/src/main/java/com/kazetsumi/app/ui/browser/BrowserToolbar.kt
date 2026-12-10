package com.kazetsumi.app.ui.browser

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.engine.SiteInfo
import com.kazetsumi.app.settings.BooleanSetting
import com.kazetsumi.app.ui.theme.Dimens

/** What the menu's top row and items do; each is a plain action on the current tab or the browser. */
class BrowserActions(
    val onExit: () -> Unit,
    val onGo: (String) -> Unit,
    val onBack: () -> Unit,
    val onForward: () -> Unit,
    val onReload: () -> Unit,
    val onStop: () -> Unit,
    val onNewTab: () -> Unit,
    val onShowTabs: () -> Unit,
    val onSupportedSites: () -> Unit,
)

/** Chrome-style bar: exit, address pill, tab count, and the overflow menu. */
@Composable
fun BrowserToolbar(
    tab: BrowserTab,
    tabCount: Int,
    canGoBack: Boolean,
    canGoForward: Boolean,
    browserDoh: BooleanSetting,
    blockAds: BooleanSetting,
    addressFocus: FocusRequester,
    actions: BrowserActions,
    /** Supported sites matching what is typed in the address bar. */
    suggest: (String) -> List<SiteInfo>,
) {
    val focusManager = LocalFocusManager.current
    var typed by remember(tab.id) { mutableStateOf<String?>(null) }
    val suggestions = remember(typed) { typed?.let(suggest).orEmpty() }
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Dimens.SpaceXs, vertical = Dimens.SpaceS),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = actions.onExit) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.browser_exit)) }
                AddressField(tab, addressFocus, actions.onGo, { typed = it }, Modifier.weight(1f))
                IconButton(onClick = actions.onShowTabs) { TabCount(tabCount) }
                OverflowMenu(tab, canGoBack, canGoForward, browserDoh, blockAds, actions)
            }
            suggestions.forEach { site ->
                SiteSuggestion(site) {
                    focusManager.clearFocus()
                    typed = null
                    actions.onGo(site.url)
                }
            }
            if (tab.loading) {
                LinearProgressIndicator(progress = { tab.progress / PERCENT }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AddressField(
    tab: BrowserTab,
    focus: FocusRequester,
    onGo: (String) -> Unit,
    onTyped: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    // While typing, the page's own address changes must not overwrite the text.
    var typed by remember(tab.id) { mutableStateOf<String?>(null) }
    val text = typed ?: tab.url

    fun setTyped(value: String?) {
        typed = value
        onTyped(value)
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(Dimens.AddressBarHeight),
    ) {
        Box(Modifier.padding(horizontal = Dimens.SpaceL), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) {
                Text(stringResource(R.string.browser_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            BasicTextField(
                value = text,
                onValueChange = { setTyped(it) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions =
                    KeyboardActions(onGo = {
                        focusManager.clearFocus()
                        onGo(text)
                        setTyped(null)
                    }),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(focus)
                        .onFocusChanged {
                            if (focused && !it.isFocused) setTyped(null)
                            focused = it.isFocused
                        },
            )
        }
    }
}

/** A supported site under the address bar while typing. */
@Composable
private fun SiteSuggestion(
    site: SiteInfo,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.SpaceL, vertical = Dimens.SpaceM),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        Icon(Icons.Rounded.Language, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(site.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                site.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The square with the number of open tabs, as in Chrome. */
@Composable
private fun TabCount(count: Int) {
    Box(
        Modifier
            .size(Dimens.TabCountSize)
            .border(Dimens.TabCountBorder, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(Dimens.TabCountCorner)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            if (count > MAX_SHOWN_TABS) ":D" else count.toString(),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

@Composable
private fun OverflowMenu(
    tab: BrowserTab,
    canGoBack: Boolean,
    canGoForward: Boolean,
    browserDoh: BooleanSetting,
    blockAds: BooleanSetting,
    actions: BrowserActions,
) {
    var open by remember { mutableStateOf(false) }
    val doh by browserDoh.flow.collectAsStateWithLifecycle()
    val ads by blockAds.flow.collectAsStateWithLifecycle()

    fun run(action: () -> Unit) {
        open = false
        action()
    }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.browser_menu)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Row(Modifier.padding(horizontal = Dimens.SpaceS)) {
                IconButton(onClick = { run(actions.onBack) }, enabled = canGoBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                }
                IconButton(onClick = { run(actions.onForward) }, enabled = canGoForward) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.browser_forward))
                }
                if (tab.loading) {
                    IconButton(onClick = { run(actions.onStop) }) { Icon(Icons.Rounded.Close, stringResource(R.string.browser_stop)) }
                } else {
                    IconButton(onClick = { run(actions.onReload) }) { Icon(Icons.Rounded.Refresh, stringResource(R.string.browser_reload)) }
                }
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.browser_new_tab)) },
                leadingIcon = { Icon(Icons.Rounded.Add, null) },
                onClick = { run(actions.onNewTab) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.supported_sites)) },
                leadingIcon = { Icon(Icons.Rounded.Language, null) },
                onClick = { run(actions.onSupportedSites) },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.browser_menu_doh)) },
                trailingIcon = { Switch(checked = doh, onCheckedChange = null) },
                onClick = { browserDoh.set(!doh) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.browser_menu_block_ads)) },
                trailingIcon = { Switch(checked = ads, onCheckedChange = null) },
                onClick = { blockAds.set(!ads) },
            )
        }
    }
}

private const val PERCENT = 100f
private const val MAX_SHOWN_TABS = 99
