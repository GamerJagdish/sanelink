package com.sanelink.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import com.sanelink.app.ui.theme.DisplayFont
import kotlin.math.min

/** The off tone of a row that never turns off (see [RuleRowShell]). */
internal val NotOff: State<Float> = object : State<Float> {
    override val value: Float = 0f
}

/**
 * A row's leading badge: an icon on a shape from the expressive library, the same build as
 * the Rules tab's monograms. [turn] spins the shape, [pop] scales the whole badge and [muted]
 * greys it (0 to 1); all three are read while drawing.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ShapeBadge(
    polygon: RoundedPolygon,
    container: Color,
    content: Color,
    @DrawableRes icon: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    turn: () -> Float = { 0f },
    pop: () -> Float = { 1f },
    muted: () -> Float = { 0f }
) {
    val scheme = MaterialTheme.colorScheme
    val shape = polygon.toShape()
    val mutedContainer = scheme.surfaceContainerHighest
    val mutedContent = scheme.onSurfaceVariant
    val painter = painterResource(icon)
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = pop()
                scaleY = pop()
            }
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    rotationZ = turn()
                    this.shape = shape
                    clip = true
                }
                .drawBehind { drawRect(lerp(container, mutedContainer, muted())) }
        )
        Box(
            Modifier
                .size(size * 0.45f)
                .drawBehind {
                    with(painter) {
                        draw(this@drawBehind.size, colorFilter = ColorFilter.tint(lerp(content, mutedContent, muted())))
                    }
                }
        )
    }
}

/** A big display-face heading over a group of rows on a raised sheet (set like a rule letter). */
@Composable
internal fun SheetSectionHead(text: String, first: Boolean, gutter: Dp, modifier: Modifier = Modifier) {
    val fontScale = LocalDensity.current.fontScale
    Box(
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() }
            .heightIn(min = 48.dp)
            .padding(start = gutter + 8.dp, end = gutter, top = if (first) 4.dp else 24.dp, bottom = 10.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = DisplayFont,
                fontWeight = FontWeight(900),
                fontSize = (26f * min(fontScale, 1.3f) / fontScale).sp,
                lineHeight = 1.15.em,
                letterSpacing = (-0.5).sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * A dialog built like the letter picker: a 40dp sheet with a display-face title, an optional
 * line under it, its [content] (usually [SheetOptionRow]s) and a [footer] of text buttons.
 * It scrolls when large text makes it taller than the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetDialog(
    title: String,
    onDismiss: () -> Unit,
    body: String? = null,
    contentSpacing: Dp = 3.dp,
    footer: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(ListSheetCorner), color = scheme.surfaceContainerHigh) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Text(
                    text = title,
                    style = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight(900), fontSize = 24.sp, lineHeight = 28.sp),
                    color = scheme.onSurface,
                    maxLines = 2,
                    autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 24.sp),
                    modifier = Modifier.semantics { heading() }
                )
                if (body != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(contentSpacing), content = content)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    content = footer
                )
            }
        }
    }
}

/** One choice in a [SheetDialog]: a rule-row shell with a shape badge, a title and a line. */
@Composable
internal fun SheetOptionRow(
    index: Int,
    count: Int,
    polygon: RoundedPolygon,
    badge: Color,
    onBadge: Color,
    @DrawableRes icon: Int,
    title: String,
    line: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val interaction = remember { MutableInteractionSource() }
    RuleRowShell(
        index = index,
        count = count,
        off = NotOff,
        interaction = interaction,
        action = Modifier
            .clickable(interaction, ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 64.dp)
    ) {
        ShapeBadge(polygon, badge, onBadge, icon, 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = titleColor)
            if (line != null) {
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
