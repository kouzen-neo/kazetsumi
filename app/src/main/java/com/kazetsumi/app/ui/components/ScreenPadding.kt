package com.kazetsumi.app.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kazetsumi.app.ui.theme.Dimens

/**
 * Content padding for a screen's list or grid: the screen margin at the sides, the Scaffold's
 * top inset (plus [extraTop]) above, and [bottom] below.
 */
fun screenContentPadding(
    scaffold: PaddingValues,
    bottom: Dp,
    extraTop: Dp = 0.dp,
): PaddingValues =
    PaddingValues(
        start = Dimens.ScreenMargin,
        end = Dimens.ScreenMargin,
        top = scaffold.calculateTopPadding() + extraTop,
        bottom = bottom,
    )
