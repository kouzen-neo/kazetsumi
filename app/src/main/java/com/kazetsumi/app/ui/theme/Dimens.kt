package com.kazetsumi.app.ui.theme

import androidx.compose.ui.unit.dp

/** Spacing and sizes on the 4 dp grid from docs/design.md. */
object Dimens {
    val SpaceXs = 4.dp
    val SpaceS = 8.dp
    val SpaceM = 12.dp
    val SpaceL = 16.dp
    val SpaceXl = 24.dp

    /** Small icon beside a label (header buttons, status lines). */
    val IconS = 18.dp

    /** Icon inside a small button. */
    val IconXs = 16.dp

    /** Height of a compact button inside a list card. */
    val SmallButton = 32.dp

    /** Cover width in a download row. */
    val DownloadCover = 44.dp
    val ScreenMargin = SpaceL
    val HeaderTop = 12.dp
    val SearchHeight = 52.dp
    val SmallIconSize = 20.dp
    val SettingsRowPadding = 20.dp
    val SettingsTextInset = 60.dp
    val LoadingIndicatorSize = 48.dp

    val NavBarHeight = 64.dp
    val NavBarSideMargin = 20.dp
    val NavBarBottomMargin = 12.dp
    val NavBarShadow = 14.dp
    val NavBarInnerPadding = 6.dp
    val NavIconSize = 24.dp

    /** Bottom space screens leave so the last item clears the floating bar. */
    val NavBarClearance = NavBarHeight + NavBarBottomMargin * 2 + SpaceL

    val CoverCorner = 12.dp
    val CoverBadgeCorner = 8.dp
    val CoverMinWidth = 110.dp
    val ListCoverWidth = 56.dp
    val RecentCoverWidth = 96.dp
    val DetailCoverWidth = 120.dp

    /** Outline of a picked card in selection mode. */
    val SelectedBorder = 2.dp

    /** Letter square of a site on the browser start page. */
    val SiteInitial = 40.dp
    val EmptyIconSize = 72.dp

    val AddressBarHeight = 48.dp
    val TabCountSize = 22.dp
    val TabCountCorner = 6.dp
    val TabCountBorder = 2.dp
    val TabCardCorner = 16.dp
    val TabCardBorder = 2.dp
}
