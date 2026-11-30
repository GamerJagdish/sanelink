package com.sanelink.app.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/*
 * A pager inside another pager (Rules' Built-in | Custom inside the main screens). At the
 * inner pager's edge a swipe carries on into the outer pager, but on release the outer pager
 * never sees the fling: the inner pager's snap keeps it, and the outer pager's page wrapper
 * swallows what's left. Without the fling the outer pager only switches past halfway, so
 * leaving Rules took a long drag. These two pieces hand the fling over.
 */

/**
 * [snap] for an inner pager, except at its own edges: a fling outward isn't kept, so it can be
 * handed to the outer pager (see [rememberOuterPagerHandoff]).
 */
@Composable
fun rememberEdgeReleasingFling(state: PagerState, snap: TargetedFlingBehavior): TargetedFlingBehavior =
    remember(state, snap) {
        object : TargetedFlingBehavior {
            override suspend fun ScrollScope.performFling(
                initialVelocity: Float,
                onRemainingDistanceUpdated: (Float) -> Unit
            ): Float {
                // Positive is toward the next page
                val outward = (initialVelocity > 0f && !state.canScrollForward) ||
                    (initialVelocity < 0f && !state.canScrollBackward)
                return if (outward) {
                    onRemainingDistanceUpdated(0f)
                    initialVelocity
                } else {
                    with(snap) { performFling(initialVelocity, onRemainingDistanceUpdated) }
                }
            }
        }
    }

/**
 * Put around an inner pager: takes the fling it releases at its edge and flicks [outer] to the
 * neighbouring screen, as a swipe on [outer] itself would. A drag that ends slowly settles
 * [outer] on the nearest screen.
 */
@Composable
fun rememberOuterPagerHandoff(inner: PagerState, outer: PagerState?, spec: AnimationSpec<Float>): NestedScrollConnection {
    val minVelocity = with(LocalDensity.current) { 400.dp.toPx() }
    return remember(inner, outer, spec, minVelocity) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = Offset.Zero

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val pager = outer ?: return Velocity.Zero
                val position = pager.currentPage + pager.currentPageOffsetFraction
                val fast = abs(available.x) >= minVelocity
                val target = when {
                    // Only the outward fling is released, so the edge says which way it went:
                    // on to the next screen that way, however far the drag got
                    fast && !inner.canScrollBackward -> ceil(position).toInt() - 1
                    fast && !inner.canScrollForward -> floor(position).toInt() + 1
                    pager.currentPageOffsetFraction != 0f -> pager.currentPage
                    else -> return Velocity.Zero
                }.coerceIn(0, pager.pageCount - 1)
                pager.animateScrollToPage(target, animationSpec = spec)
                return available
            }
        }
    }
}
