package com.sanelink.app.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A [SegmentedRow] on the guide's sheet, its color drawn from [container]. [squeezeCorner] is
 * where a lone row's corners go while pressed.
 */
@Composable
internal fun GuideRow(
    index: Int,
    count: Int,
    container: State<Color>,
    interaction: MutableInteractionSource,
    modifier: Modifier = Modifier,
    action: Modifier = Modifier,
    squeezeCorner: Dp = RowOuterCorner,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit
) {
    SegmentedRow(
        index = index,
        count = count,
        color = { container.value },
        interaction = interaction,
        modifier = modifier,
        action = action.padding(contentPadding),
        loneSqueezeCorner = squeezeCorner,
        content = content
    )
}
