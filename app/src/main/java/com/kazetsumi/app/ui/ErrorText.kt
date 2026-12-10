package com.kazetsumi.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kazetsumi.app.R
import com.kazetsumi.app.engine.EngineFailure
import com.kazetsumi.app.engine.ErrorKind

/** A sentence that names the cause and, where possible, the fix. */
@Composable
fun errorText(failure: EngineFailure): String =
    when (failure.kind) {
        ErrorKind.UNSUPPORTED -> stringResource(R.string.error_unsupported)
        ErrorKind.DNS -> stringResource(R.string.error_dns)
        ErrorKind.BLOCKED_CONNECTION -> stringResource(R.string.error_blocked_connection)
        ErrorKind.BLOCKED_TLS -> stringResource(R.string.error_blocked_tls)
        ErrorKind.CLOUDFLARE -> stringResource(R.string.error_cloudflare)
        ErrorKind.LOGIN_REQUIRED -> stringResource(R.string.error_login_required)
        ErrorKind.NOT_FOUND -> stringResource(R.string.error_not_found)
        ErrorKind.SITE_CHANGED -> stringResource(R.string.error_site_changed)
        ErrorKind.NETWORK -> stringResource(R.string.error_network)
        ErrorKind.UNKNOWN -> stringResource(R.string.error_unknown, failure.message)
        ErrorKind.ENGINE -> stringResource(R.string.error_engine, failure.message)
    }
