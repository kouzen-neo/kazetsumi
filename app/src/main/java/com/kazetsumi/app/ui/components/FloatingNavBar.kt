package com.kazetsumi.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import com.kazetsumi.app.ui.theme.Dimens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials

/** The small move a tab's icon makes when it is picked, matching its picture. */
enum class IconMotion {
    /** Library: the book tilts open and settles. */
    Tilt,

    /** Browse: the compass needle turns once. */
    Turn,

    /** Downloads: the arrow drops onto its line. */
    Drop,

    /** More: the dots bounce. */
    Bounce,
}

data class NavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val motion: IconMotion,
    val badge: Int = 0,
)

private val PillSpring = spring<Float>(dampingRatio = 1f, stiffness = 520f)
private val BounceSpring = spring<Float>(dampingRatio = 0.45f, stiffness = 600f)
private const val PRESSED_SCALE = 0.85f
private const val ICON_LIT_MS = 180
private const val SHADOW_ALPHA = 0.22f
private const val TILT_DEGREES = -18f
private const val TURN_DEGREES = 360f
private const val DROP_FRACTION = 0.35f
private const val BOUNCE_SCALE = 1.25f
private val MotionSpring = spring<Float>(dampingRatio = 0.4f, stiffness = 300f)

/**
 * Floating pill navigation bar over frosted glass: content scrolls on underneath and shows
 * through blurred (real blur on Android 12+, a translucent scrim before that).
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun FloatingNavBar(
    items: List<NavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(percent = 50)
    val barColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val shadow = Color.Black.copy(alpha = SHADOW_ALPHA)
    Surface(
        shape = shape,
        color = Color.Transparent,
        modifier =
            modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = Dimens.NavBarSideMargin, vertical = Dimens.NavBarBottomMargin)
                .fillMaxWidth()
                .height(Dimens.NavBarHeight)
                .shadow(Dimens.NavBarShadow, shape, clip = false, ambientColor = shadow, spotColor = shadow)
                .clip(shape)
                .hazeEffect(state = hazeState, style = HazeMaterials.thin(barColor)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(Dimens.NavBarInnerPadding)) {
            val slotPx = with(LocalDensity.current) { (maxWidth / items.size).toPx() }
            val pill = remember { Animatable(slotPx * selectedIndex) }
            LaunchedEffect(selectedIndex, slotPx) { pill.animateTo(slotPx * selectedIndex, PillSpring) }
            Box(
                Modifier
                    .width(maxWidth / items.size)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = pill.value }
                    .background(MaterialTheme.colorScheme.secondaryContainer, shape),
            )
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly) {
                items.forEachIndexed { index, item ->
                    NavTab(item, index == selectedIndex) {
                        if (index != selectedIndex) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(index)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.NavTab(
    item: NavItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, BounceSpring, label = "tabScale")
    val lit by animateFloatAsState(if (selected) 1f else 0f, tween(ICON_LIT_MS), label = "tabLit")
    val tint = lerp(MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.onSecondaryContainer, lit)
    // 0 at rest; animates to 1 and springs back when the tab becomes selected.
    val move = remember { Animatable(0f) }
    var wasSelected by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected && !wasSelected) {
            move.snapTo(0f)
            move.animateTo(1f, tween(ICON_LIT_MS))
            move.animateTo(0f, MotionSpring)
        }
        wasSelected = selected
    }
    Column(
        modifier =
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.selectable(selected, interaction, indication = null, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BadgedBox(badge = { if (item.badge > 0) Badge { Text(item.badge.toString()) } }) {
            Box(
                Modifier.size(Dimens.NavIconSize).graphicsLayer {
                    val m = move.value
                    when (item.motion) {
                        IconMotion.Tilt -> rotationZ = TILT_DEGREES * m
                        IconMotion.Turn -> rotationZ = TURN_DEGREES * m
                        IconMotion.Drop -> translationY = size.height * DROP_FRACTION * m
                        IconMotion.Bounce -> {
                            scaleX = 1f + (BOUNCE_SCALE - 1f) * m
                            scaleY = scaleX
                        }
                    }
                },
            ) {
                Icon(item.icon, null, tint = tint, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 1f - lit })
                Icon(item.selectedIcon, null, tint = tint, modifier = Modifier.fillMaxSize().graphicsLayer { alpha = lit })
            }
        }
        Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}
