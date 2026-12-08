package dev.huecoder.md3agent.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Expand_more
import dev.huecoder.md3agent.R
import dev.huecoder.md3agent.ui.haptics.rememberHaptics

@Composable
fun ExpandableBlock(
    title: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    initiallyExpanded: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    val haptics = rememberHaptics()
    val reveal = animateReveal(expanded)
    val tint = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier.fillMaxWidth()) {
        val header: @Composable (Modifier) -> Unit = { headerModifier ->
            Row(
                modifier = headerModifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable {
                        haptics.tick()
                        expanded = !expanded
                    }
                    .padding(vertical = HEADER_VERTICAL_PADDING),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading?.invoke()
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    MaterialSymbols.Rounded.Expand_more,
                    contentDescription = stringResource(if (expanded) R.string.common_collapse else R.string.common_expand),
                    tint = tint,
                    modifier = Modifier.size(CHEVRON_SIZE).graphicsLayer { rotationZ = HALF_TURN * reveal.value },
                )
            }
        }
        if (trailing == null) {
            header(Modifier)
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                header(Modifier.weight(1f))
                trailing()
            }
        }
        Collapsible(reveal) {
            QuoteRail(Modifier.padding(top = 4.dp, bottom = 4.dp)) { content() }
        }
    }
}

/**
 * Draws the vertical quote rail beside [content].
 *
 * This used to be a `Row(Modifier.height(IntrinsicSize.Min))` with a `fillMaxHeight()` rail box.
 * Under an intrinsic-height query a `weight(1f)` child is measured at width 0, so a very long body
 * (e.g. a 200 KB reasoning trace) collapsed into a single column ~972 000 px tall. Compose packs a
 * [androidx.compose.ui.unit.Constraints] into a Long and cannot represent a dimension of 0x3FFFF
 * (262 143) px or more, so opening the block threw
 * `IllegalArgumentException: Can't represent a width of 0 and height of 972016 in Constraints`.
 *
 * Drawing the rail with [drawBehind] at the real measured height removes the intrinsic pass
 * entirely — the content is only ever measured at its true width. The geometry matches the old
 * layout: the rail sits [RAIL_INSET] from the left and is [RAIL_WIDTH] wide, the content starts
 * after the rail plus [RAIL_GAP].
 */
@Composable
fun QuoteRail(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.outlineVariant, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val railWidth = with(density) { RAIL_WIDTH.toPx() }
    val railRadius = railWidth / 2f
    val railOffsetX = with(density) { (RAIL_WIDTH + RAIL_GAP).toPx() }
    Box(
        modifier
            .padding(start = RAIL_INSET + RAIL_WIDTH + RAIL_GAP)
            .drawBehind {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(-railOffsetX, 0f),
                    size = Size(railWidth, size.height),
                    cornerRadius = CornerRadius(railRadius, railRadius),
                )
            },
    ) { content() }
}

private const val HALF_TURN = 180f
private val HEADER_VERTICAL_PADDING = 6.dp
private val CHEVRON_SIZE = 18.dp
private val RAIL_INSET = 7.dp
private val RAIL_WIDTH = 2.dp
private val RAIL_GAP = 14.dp
