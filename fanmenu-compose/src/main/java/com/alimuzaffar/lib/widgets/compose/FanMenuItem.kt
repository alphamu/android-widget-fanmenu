package com.alimuzaffar.lib.widgets.compose

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter

/**
 * One button of a [FanMenu].
 *
 * @param color the color of the button itself
 * @param selectedIcon shown instead of [icon] while the button is the selected one
 */
@Immutable
public class FanMenuItem(
    public val label: String,
    public val color: Color,
    public val icon: Painter? = null,
    public val selectedIcon: Painter? = icon,
)
