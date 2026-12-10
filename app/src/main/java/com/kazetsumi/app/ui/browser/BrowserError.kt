package com.kazetsumi.app.ui.browser

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PublicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.kazetsumi.app.R
import com.kazetsumi.app.ui.theme.Dimens

/** A main-frame load that failed, shown over the WebView instead of Chromium's error page. */
data class PageError(
    val host: String,
    val code: Int,
    val description: String,
    /** The host was already loaded through DoH and still failed. */
    val triedDoh: Boolean = false,
) {
    /** DNS and connection failures are what ISP blocking looks like from inside the app. */
    val maybeBlocked get() = code in BLOCKING_CODES

    companion object {
        val BLOCKING_CODES =
            setOf(
                WebViewClient.ERROR_HOST_LOOKUP,
                WebViewClient.ERROR_CONNECT,
                WebViewClient.ERROR_TIMEOUT,
                WebViewClient.ERROR_FAILED_SSL_HANDSHAKE,
            )
    }
}

/** Names the cause and offers the fixes: DoH in the browser, Private DNS, or retry. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BrowserError(
    error: PageError,
    browserDoh: Boolean,
    onUseDoh: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SpaceXl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM, Alignment.CenterVertically),
    ) {
        Icon(Icons.Rounded.PublicOff, null, Modifier.size(Dimens.EmptyIconSize), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(R.string.browser_error_title, error.host),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(
                when {
                    !error.maybeBlocked -> R.string.browser_error_other
                    error.triedDoh -> R.string.browser_error_needs_vpn
                    else -> R.string.browser_error_blocked
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.browser_error_detail, error.description),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (error.maybeBlocked && !browserDoh) Button(onClick = onUseDoh) { Text(stringResource(R.string.browser_use_doh)) }
        if (error.maybeBlocked) {
            FilledTonalButton(
                onClick = { openNetworkSettings(context) },
            ) { Text(stringResource(R.string.browser_private_dns)) }
        }
        TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

/** Android has no public screen for Private DNS alone; it lives under the network settings. */
private fun openNetworkSettings(context: Context) {
    val intents = listOf(Intent(Settings.ACTION_WIRELESS_SETTINGS), Intent(Settings.ACTION_SETTINGS))
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: ActivityNotFoundException) {
            Log.w("BrowserError", "No activity for ${intent.action}: ${e.message}")
        }
    }
}
