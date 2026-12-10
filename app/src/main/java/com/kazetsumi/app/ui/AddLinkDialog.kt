package com.kazetsumi.app.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.kazetsumi.app.R
import kotlinx.coroutines.launch

/** Paste any manga or chapter link; it opens the chapter list. */
@Composable
fun AddLinkDialog(
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }

    suspend fun clipboardText() =
        clipboard
            .getClipEntry()
            ?.clipData
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.text
            ?.toString()
    LaunchedEffect(Unit) { clipboardText()?.takeIf { it.startsWith("http") && url.isEmpty() }?.let { url = it } }
    val submit = { if (url.isNotBlank()) onOpen(url.trim()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_link)) },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(stringResource(R.string.url_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { submit() }),
                trailingIcon = {
                    TextButton(onClick = { scope.launch { clipboardText()?.let { url = it } } }) { Text(stringResource(R.string.paste)) }
                },
            )
        },
        confirmButton = { TextButton(onClick = submit, enabled = url.isNotBlank()) { Text(stringResource(R.string.load_chapters)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
