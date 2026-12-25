package com.kazetsumi.app.ui.manga

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kazetsumi.app.R
import com.kazetsumi.app.library.LibraryStore
import com.kazetsumi.app.settings.Settings
import com.kazetsumi.app.ui.components.appContainer
import com.kazetsumi.app.ui.library.categoryLabel
import com.kazetsumi.app.ui.library.categoryOptions
import com.kazetsumi.app.ui.library.isValidCustomCategory
import com.kazetsumi.app.ui.theme.Dimens
import kotlinx.coroutines.launch

/** Picks the category of one manga; custom categories are added and removed here too. */
@Composable
fun CategoryDialog(
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val container = appContainer()
    val customText by container.settings.customCategories.flow
        .collectAsStateWithLifecycle()
    val custom = Settings.splitLines(customText)
    val library by container.library.manga.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.category_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                val options = categoryOptions(custom, used = library.map { it.category }.toSet())
                (listOf(LibraryStore.CATEGORY_NONE) + options).forEach { category ->
                    CategoryRow(
                        label = if (category.isEmpty()) stringResource(R.string.category_none) else categoryLabel(category),
                        selected = category == selected,
                        onSelect = { onSelect(category) },
                        onDelete =
                            if (category in custom) {
                                {
                                    container.settings.removeCategory(category)
                                    container.appScope.launch { container.library.clearCategory(category) }
                                }
                            } else {
                                null
                            },
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.categories_new)) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                container.settings.addCategory(name)
                                onSelect(name.trim())
                            },
                            enabled = isValidCustomCategory(name, custom),
                        ) { Icon(Icons.Rounded.Add, stringResource(R.string.categories_add)) }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = Dimens.SpaceS),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}

@Composable
private fun CategoryRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.TouchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onDelete != null) {
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
        }
    }
}
