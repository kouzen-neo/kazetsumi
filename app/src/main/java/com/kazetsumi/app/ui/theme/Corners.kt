package com.kazetsumi.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Corner radii by element size: the larger the element, the smaller its corners relative to
 * it. The navigation bar and main buttons stay pill-shaped.
 */
object Corners {
    /** Cards and grouped lists. */
    val Card = 16.dp

    /** Text fields and search bars. */
    val Field = 12.dp

    /** Chips and filters. */
    val Chip = 10.dp
}

/** Corner sizes for Material components (menus, sheets, dialogs). */
val AppShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(Corners.Chip),
        medium = RoundedCornerShape(Corners.Card),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )
