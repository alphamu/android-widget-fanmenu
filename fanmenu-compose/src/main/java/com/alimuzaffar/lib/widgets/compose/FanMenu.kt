package com.alimuzaffar.lib.widgets.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * A menu whose buttons grow out of the bottom end corner and then open like a fan.
 *
 * The buttons are as wide as the menu, less its [contentPadding]. While the menu is open it takes
 * all touches in its area, while it is closed it takes none.
 *
 * @param onDismissRequest called for a tap next to the buttons, usually sets [expanded] to false
 * @param selectedIndex the button that is selected, or -1
 * @param background fades in and out together with the menu
 * @param contentPadding the end and bottom padding are where the fan has its pivot, use them to
 * place that behind another button
 * @param iconPadding between the icon and the label
 * @param angleBetweenButtons in degrees
 * @param animationDurationMillis for growing, and again for opening like a fan
 * @param dragEnabled whether the fan can be moved by touch
 * @param rememberMovedPosition whether the fan stays where it was moved to, until it is closed. If
 * not, it always bounces back
 * @param stayingAngles how far the fan can be moved, in degrees upwards, without bouncing back
 * @param onAnimationFinished called with [expanded] when the menu has finished opening or closing
 */
@Composable
public fun FanMenu(
    items: List<FanMenuItem>,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onItemClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedIndex: Int = -1,
    textStyle: TextStyle = TextStyle(color = Color.White, fontSize = 14.sp),
    background: Color = Color.Transparent,
    contentPadding: PaddingValues = PaddingValues(),
    buttonHeight: Dp = 32.dp,
    iconPadding: Dp = 8.dp,
    angleBetweenButtons: Float = 10f,
    animationDurationMillis: Int = 200,
    dragEnabled: Boolean = true,
    rememberMovedPosition: Boolean = false,
    stayingAngles: ClosedFloatingPointRange<Float> = -1000f..1000f,
    onAnimationFinished: (expanded: Boolean) -> Unit = {},
) {
    var restingAngle by rememberSaveable { mutableFloatStateOf(0f) }
    val motion = remember { FanMenuMotion(expanded, restingAngle) }
    val finished by rememberUpdatedState(onAnimationFinished)
    LaunchedEffect(expanded) {
        if (!expanded) restingAngle = 0f
        if (motion.toggle(expanded, animationDurationMillis)) finished(expanded)
    }

    val touch = if (expanded) {
        val dismiss by rememberUpdatedState(onDismissRequest)
        val layoutDirection = LocalLayoutDirection.current
        val scope = rememberCoroutineScope()
        Modifier
            .pointerInput(Unit) { detectTapGestures { dismiss() } }
            .pointerInput(
                dragEnabled, rememberMovedPosition, stayingAngles, layoutDirection, contentPadding,
                buttonHeight, animationDurationMillis,
            ) {
                if (!dragEnabled) return@pointerInput
                fun stopDragging() {
                    motion.isDragging = false
                    val angle = motion.movedAngle.value
                    val stays = rememberMovedPosition && angle in stayingAngles
                    restingAngle = if (stays) angle else 0f
                    if (!stays) scope.launch { motion.bounceBack(animationDurationMillis / 2) }
                }
                val radius = buttonHeight.toPx() / 2
                val fromEnd = contentPadding.calculateEndPadding(layoutDirection).toPx() + radius
                val fromBottom = contentPadding.calculateBottomPadding().toPx() + radius
                val isRtl = layoutDirection == LayoutDirection.Rtl
                detectDragGestures(
                    onDragStart = { motion.isDragging = true },
                    onDragEnd = ::stopDragging,
                    onDragCancel = ::stopDragging,
                ) { change, amount ->
                    change.consume()
                    val x = if (isRtl) fromEnd - change.position.x else {
                        change.position.x - (size.width - fromEnd)
                    }
                    val position = Offset(x, change.position.y - (size.height - fromBottom))
                    val moved = if (isRtl) Offset(-amount.x, amount.y) else amount
                    scope.launch { motion.drag(position, moved, minRadius = radius * 4) }
                }
            }
    } else {
        Modifier
    }

    val isVisible by remember { derivedStateOf { motion.grow.value > 0f || motion.grow.isRunning } }
    Box(
        modifier
            .drawBehind { drawRect(background, alpha = motion.background.value) }
            .then(touch)
            .padding(contentPadding),
    ) {
        if (!expanded && !isVisible) return@Box
        items.forEachIndexed { index, item ->
            FanMenuButton(
                item = item,
                motion = motion,
                angle = index * angleBetweenButtons,
                // As long as the fan is folded, the last button hides all others.
                isHiddenWhenFolded = index < items.lastIndex,
                isEnabled = expanded,
                isSelected = index == selectedIndex,
                onClick = { onItemClick(index) },
                textStyle = textStyle,
                iconPadding = iconPadding,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(buttonHeight),
            )
        }
    }
}

@Composable
private fun FanMenuButton(
    item: FanMenuItem,
    motion: FanMenuMotion,
    angle: Float,
    isHiddenWhenFolded: Boolean,
    isEnabled: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    textStyle: TextStyle,
    iconPadding: Dp,
    modifier: Modifier,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val interactions = remember { MutableInteractionSource() }
    val isFocused by interactions.collectIsFocusedAsState()
    Row(
        modifier
            .graphicsLayer {
                val upwards = angle * motion.spread.value + motion.movedAngle.value
                rotationZ = if (isRtl) -upwards else upwards
                val pivot = size.height / 2 / size.width
                transformOrigin = TransformOrigin(if (isRtl) pivot else 1 - pivot, 0.5f)
                alpha = if (isHiddenWhenFolded && motion.spread.value == 0f) 0f else 1f
            }
            .drawBehind {
                val length = size.width * motion.grow.value
                val left = if (isRtl) 0f else size.width - length
                drawRoundRect(
                    item.color, Offset(left, 0f), Size(length, size.height),
                    CornerRadius(size.height / 2),
                )
                if (isFocused) {
                    val width = 2.dp.toPx()
                    drawRoundRect(
                        textStyle.color.takeOrElse { Color.Black },
                        Offset(left + width / 2, width / 2),
                        Size((length - width).coerceAtLeast(0f), size.height - width),
                        CornerRadius((size.height - width) / 2),
                        Stroke(width),
                    )
                }
            }
            .then(
                if (isEnabled) {
                    Modifier
                        .semantics { selected = isSelected }
                        .clickable(interactions, null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier.clearAndSetSemantics {}
                },
            )
            .graphicsLayer { clip = motion.grow.value < 1f }
            .graphicsLayer {
                val hidden = size.width * (1 - motion.grow.value)
                translationX = if (isRtl) -hidden else hidden
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = if (isSelected) item.selectedIcon else item.icon
        if (icon != null) Image(icon, null, Modifier.fillMaxHeight().aspectRatio(1f).padding(1.dp))
        BasicText(
            item.label,
            Modifier
                .graphicsLayer {
                    // Drawing text at a new angle makes Android render every glyph again. While the
                    // fan moves, this makes it render the text once and turn the result instead.
                    compositingStrategy =
                        if (motion.isMoving) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                }
                .padding(horizontal = iconPadding),
            style = textStyle,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
        )
    }
}
