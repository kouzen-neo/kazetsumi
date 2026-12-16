package com.kazetsumi.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.kazetsumi.app.AppContainer
import com.kazetsumi.app.KazetsumiApplication
import com.kazetsumi.app.R
import com.kazetsumi.app.ui.theme.Dimens

private const val COVER_ASPECT = 2f / 3f

/** Cover opacity for titles that cannot be downloaded from the source. */
private const val DIMMED_ALPHA = 0.4f

/** The container behind every screen's ViewModel. */
@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as KazetsumiApplication).container

@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> VM,
): VM {
    val container = appContainer()
    return viewModel(key = key) { create(container) }
}

/** A 2:3 cover; [model] is a URL or a File. */
@Composable
fun Cover(
    model: Any?,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(Dimens.CoverCorner)
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            modifier
                .aspectRatio(COVER_ASPECT)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

/** Cover with its title below, for grids. */
@Composable
fun CoverTile(
    cover: Any?,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    dimmed: Boolean = false,
    /** Short label drawn on the cover's top corner, such as "In library". */
    badge: String? = null,
) {
    val coverAlpha by animateFloatAsState(if (dimmed) DIMMED_ALPHA else 1f, label = "coverAlpha")
    Column(
        Modifier.clip(RoundedCornerShape(Dimens.CoverCorner)).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
    ) {
        Box {
            Cover(cover, Modifier.fillMaxWidth().graphicsLayer { alpha = coverAlpha })
            if (badge != null) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    maxLines = 1,
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(Dimens.SpaceXs)
                            .clip(RoundedCornerShape(Dimens.CoverBadgeCorner))
                            .background(MaterialTheme.colorScheme.inverseSurface)
                            .padding(horizontal = Dimens.SpaceS, vertical = Dimens.SpaceXs),
                )
            }
        }
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Plain icon, a title, a line of text and one optional action, centred. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier.fillMaxSize().padding(Dimens.SpaceXl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM, Alignment.CenterVertically),
    ) {
        Icon(icon, null, Modifier.size(Dimens.EmptyIconSize), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null) Button(onClick = onAction) { Text(actionLabel) }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CenteredLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator(Modifier.size(Dimens.LoadingIndicatorSize))
    }
}

/** Error line with a retry button. */
@Composable
fun ErrorBlock(
    message: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(Dimens.SpaceL),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM),
    ) {
        Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        if (onRetry != null) Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}
