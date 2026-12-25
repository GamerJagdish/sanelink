package com.sanelink.app.ui.screens

import com.sanelink.app.ui.components.HeaderBar
import com.sanelink.app.ui.components.rememberCompact
import com.sanelink.app.ui.components.topScrollFade
import androidx.compose.ui.platform.LocalConfiguration
import com.sanelink.app.util.clipboardText
import com.sanelink.app.util.performConfirmHapticIfEnabled
import com.sanelink.app.ui.components.relativeTime
import com.sanelink.app.ui.components.toRowModel
import com.sanelink.app.ui.components.RecentRowVariant
import com.sanelink.app.ui.components.RecentLinkRow
import com.sanelink.app.util.shareLink
import androidx.compose.ui.text.style.TextOverflow
import com.sanelink.app.ui.components.ProtectionStatus
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sanelink.app.R
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.core.history.RecentLink
import com.sanelink.app.core.history.RecentLinks
import com.sanelink.app.core.model.SanitizationStats
import com.sanelink.app.ui.components.LocalBottomBarHeight
import com.sanelink.app.ui.components.LocalHazeState
import com.sanelink.app.ui.components.MAX_LINK_INPUT
import com.sanelink.app.ui.components.dock.DockMessage
import com.sanelink.app.ui.components.dock.LocalDock
import com.sanelink.app.ui.components.PageOriginKeys
import com.sanelink.app.ui.components.ProtectionHero
import com.sanelink.app.ui.components.TestAndCleanCard
import com.sanelink.app.ui.components.TotalsPair
import com.sanelink.app.ui.components.copyFromRecent
import com.sanelink.app.ui.components.pageOrigin
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.util.performClickHapticIfEnabled
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/** The space between the header and the page, where scrolled content fades out. */
private val HeaderGap = 12.dp + HeaderBar.Shift

/** Top corners of the Recent sheet. */
private val SheetCorner = 40.dp

/**
 * The dashboard, top to bottom: the protection hero, its proof (the totals pair), the
 * Test & clean tool, and the Recent sheet, a full-width raised plane that runs to the bottom
 * of the screen. Gaps grow down the page (status + proof, then the tool, then the log).
 */
@Composable
fun HomeScreen(
    onOpenRecentLinks: () -> Unit,
    onOpenAutoSanitize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val app = SaneLinkApp.instance
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val hazeState = LocalHazeState.current
    val dock = LocalDock.current
    val keyboard = LocalSoftwareKeyboardController.current
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()

    val protection = rememberProtectionStatus()
    // Null until loaded, so the first real values don't animate in as if they had changed
    val stats by app.preferences.stats.collectAsState(initial = null)
    val recentLinks by app.preferences.recentLinks.collectAsState(initial = emptyList())
    val historyLimit by app.preferences.historyLimit.collectAsState(initial = RecentLinks.DEFAULT_LIMIT)

    var sandboxInput by rememberSaveable { mutableStateOf("") }
    // Follows rule changes (custom rules, patches, disabled providers) while on screen
    val sanitizer by app.repository.sanitizer.collectAsState()

    val sandboxResult = remember(sandboxInput, sanitizer) {
        if (sandboxInput.isNotBlank()) sanitizer.sanitize(sandboxInput) else null
    }

    val scroll = rememberScrollState()
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewport = maxHeight
        val gutter = if (maxWidth < 340.dp) 16.dp else 20.dp
        val sheetColor = MaterialTheme.colorScheme.surfaceContainerHigh
        val showSheet = historyLimit != RecentLinks.OFF
        // Where the sheet and the tester sit in the scrolling column (layout phase only)
        var sheetTop by remember { mutableFloatStateOf(Float.NaN) }
        var testTop by remember { mutableFloatStateOf(0f) }

        fun pasteNote(text: String) {
            // The note comes up where the keyboard is. Only hidden: clearing the focus with a
            // hardware keyboard hands it to the Rules search, which takes the pager along
            keyboard?.hide()
            dock?.show(DockMessage.Note(text, R.drawable.ic_content_copy))
                ?: Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }

        /** Pastes the clipboard into the tester and brings it into view; the verdict is the feedback. */
        fun pasteLink() {
            val text = context.clipboardText().trim()
            if (text.isEmpty()) return pasteNote("Clipboard is empty")
            if (text.length > MAX_LINK_INPUT) return pasteNote("That's too long to test")
            sandboxInput = text
            scope.launch { context.performClickHapticIfEnabled() }
            scope.launch {
                // Lands where the page's content starts at rest, clear of the fade in the header gap
                val gapPx = with(density) { HeaderGap.toPx() }
                val viewportPx = with(density) { viewport.toPx() }
                val target = (testTop - gapPx).roundToInt().coerceAtLeast(0)
                if (testTop - scroll.value !in gapPx..viewportPx * 0.35f) {
                    // Wait for the result to grow the page so the scroll can reach the tester
                    withTimeoutOrNull(600) { snapshotFlow { scroll.maxValue }.first { it >= target } }
                    val to = target.coerceAtMost(scroll.maxValue)
                    if (reducedMotion) scroll.scrollTo(to) else scroll.animateScrollTo(to, motion.defaultPageSpec())
                }
            }
        }

        // No padding on this column: the sheet painting below lines up with its children
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
                // The gap under the header: empty at rest, and content scrolling up fades out in it
                // instead of meeting the header at a hard edge
                .topScrollFade(MaterialTheme.colorScheme.background, height = HeaderGap)
                .verticalScroll(scroll)
                .heightIn(min = viewport)
                .drawBehind {
                    // When the page is shorter than the screen, the sheet still reaches the bottom
                    if (showSheet && !sheetTop.isNaN()) {
                        val y = sheetTop + SheetCorner.toPx()
                        if (size.height > y) {
                            drawRect(sheetColor, topLeft = Offset(0f, y), size = Size(size.width, size.height - y))
                        }
                    }
                }
        ) {
            Spacer(Modifier.height(HeaderGap))
            // Rebuilt once the status is known, so it appears in that state instead of morphing
            key(protection != null) {
                ProtectionHero(
                    status = protection ?: ProtectionStatus.FULL,
                    onToggle = { enabled ->
                        scope.launch { app.preferences.setAutoSanitize(enabled) }
                    },
                    onOpenSetup = onOpenAutoSanitize,
                    modifier = Modifier.padding(horizontal = gutter)
                )
            }
            Spacer(Modifier.height(12.dp))
            key(stats != null) {
                TotalsPair(stats = stats ?: SanitizationStats(), modifier = Modifier.padding(horizontal = gutter))
            }
            Spacer(Modifier.height(16.dp))
            TestAndCleanCard(
                inputText = sandboxInput,
                onInputChanged = { sandboxInput = it },
                result = sandboxResult,
                onCopyClean = { copyFromRecent(context, it, isOriginal = false) },
                onShare = { shareLink(context, it) },
                onPaste = { pasteLink() },
                onTooLong = { pasteNote("That's too long to test") },
                modifier = Modifier
                    .padding(horizontal = gutter)
                    .onPlaced { testTop = it.positionInParent().y }
            )
            if (showSheet) {
                Spacer(Modifier.height(28.dp))
                RecentSheet(
                    links = recentLinks.take(3),
                    total = recentLinks.size,
                    gutter = gutter,
                    sheetColor = sheetColor,
                    onCopyClean = { copyFromRecent(context, it.clean, isOriginal = false) },
                    onSeeAll = onOpenRecentLinks,
                    onPlacedTop = { sheetTop = it }
                )
            } else {
                // Ends above the docked nav bar
                Spacer(Modifier.height(LocalBottomBarHeight.current + 24.dp))
            }
        }

    }
}

/**
 * Recent links as a raised sheet (like the M3 Expressive payments example): a big title,
 * "See all", and the latest links as borderless rows on the brightest surface, each set like
 * a payment with its tracker count as the amount. The page grows out of the header and rows.
 */
@Composable
private fun RecentSheet(
    links: List<RecentLink>,
    total: Int,
    gutter: Dp,
    sheetColor: Color,
    onCopyClean: (RecentLink) -> Unit,
    onSeeAll: () -> Unit,
    onPlacedTop: (Float) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var copiedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(copiedId) {
        if (copiedId != null) {
            delay(1400)
            copiedId = null
        }
    }
    // One row open at a time; tap opens, holding a closed row copies
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    val compact = rememberCompact()
    val rows = remember(links) { links.map { it.toRowModel() } }
    // What "5 min. ago" is counted from: kept current while the app is in front, so coming back
    // to it never shows the labels from when it was left
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now by produceState(System.currentTimeMillis(), lifecycle, links) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = System.currentTimeMillis()
                delay(DateUtils.MINUTE_IN_MILLIS)
            }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .onPlaced { onPlacedTop(it.positionInParent().y) }
            .background(sheetColor, RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner))
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // Before the padding, so the grown page starts at the sheet's painted edge
                .pageOrigin(PageOriginKeys.HOME_RECENT_LINKS, cornerRadius = SheetCorner, color = sheetColor)
                .padding(start = gutter, end = gutter, top = 24.dp, bottom = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 4.dp, bottom = 14.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Recent",
                        style = TextStyle(
                            fontFamily = DisplayFont,
                            fontWeight = FontWeight(900),
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            letterSpacing = (-0.5).sp
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // Low floor: at large font scales it still fits beside See all
                        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 30.sp),
                        modifier = Modifier.semantics { heading() }
                    )
                    if (total > 0) {
                        Text(
                            text = if (LocalConfiguration.current.screenWidthDp < 360) "Hold a link to copy it" else "Tap for details, hold to copy",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (total > 0) {
                    Spacer(Modifier.width(8.dp))
                    SeeAllPill(onClick = onSeeAll)
                }
            }

            if (links.isEmpty()) {
                EmptyRecent()
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    rows.forEachIndexed { i, row ->
                        val link = row.link
                        key(link.id) {
                            RecentLinkRow(
                                row = row,
                                index = i,
                                count = rows.size,
                                variant = RecentRowVariant.Dashboard,
                                topGap = HeaderGap,
                                expanded = expandedId == link.id,
                                copied = copiedId == link.id,
                                aboveExpanded = i > 0 && expandedId == rows[i - 1].link.id,
                                belowExpanded = i < rows.lastIndex && expandedId == rows[i + 1].link.id,
                                timeLabel = relativeTime(link.timestamp, now),
                                compact = compact,
                                onToggle = { expandedId = if (expandedId == link.id) null else link.id },
                                onHoldCopy = {
                                    copiedId = link.id
                                    onCopyClean(link)
                                    scope.launch { context.performConfirmHapticIfEnabled() }
                                },
                                onCopyClean = {
                                    // The Copy button plays its own tick
                                    copiedId = link.id
                                    onCopyClean(link)
                                },
                                onCopyOriginal = {
                                    copyFromRecent(context, link.original, isOriginal = true)
                                    scope.launch { context.performClickHapticIfEnabled() }
                                },
                                onShare = { shareLink(context, link.clean) },
                                onDelete = null
                            )
                        }
                    }
                }
            }
        }
        // The last row scrolls clear of the docked nav bar
        Spacer(Modifier.height(LocalBottomBarHeight.current + 24.dp))
    }
}

/** "See all": a filled pill in the links color. Never with a count. */
@Composable
private fun SeeAllPill(onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, motion.fastSpatial, label = "seeAllScale")
    val corner by animateDpAsState(if (pressed) 12.dp else 20.dp, motion.fastSpatialSpec(), label = "seeAllCorner")
    Surface(
        onClick = onClick,
        color = scheme.secondary,
        contentColor = scheme.onSecondary,
        shape = RoundedCornerShape(corner),
        interactionSource = interaction,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 10.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Text("See all", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Spacer(Modifier.width(2.dp))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Nothing cleaned yet: one bright row with a shaped history badge. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyRecent() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surfaceBright,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(20.dp)) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialShapes.Ghostish.toShape())
                    .background(scheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_history),
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    text = "Nothing cleaned yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface
                )
                Text(
                    text = "Links SaneLink cleans will show up here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }
}
