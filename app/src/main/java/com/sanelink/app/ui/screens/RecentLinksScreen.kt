package com.sanelink.app.ui.screens

import com.sanelink.app.ui.components.AutoFitTitleText
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.gestures.animateScrollBy
import com.sanelink.app.ui.components.recentLinkDomain
import com.sanelink.app.ui.components.monogramNotch
import com.sanelink.app.ui.components.PressableSurface
import com.sanelink.app.ui.components.DomainMonogram
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Surface
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import com.sanelink.app.ui.theme.rememberExitingValue
import com.sanelink.app.ui.components.LocalBottomBarHeight
import androidx.compose.runtime.CompositionLocalProvider
import android.content.Context
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanelink.app.R
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.core.history.RecentLink
import com.sanelink.app.core.history.RecentLinks
import com.sanelink.app.ui.components.ExpressiveSingleActionButtonBar
import com.sanelink.app.ui.components.RecentLinkRow
import com.sanelink.app.ui.components.RecentRowModel
import com.sanelink.app.ui.components.RecentRowVariant
import com.sanelink.app.ui.components.copyFromRecent
import com.sanelink.app.ui.components.recentTimeOfDay
import com.sanelink.app.ui.components.relativeTime
import com.sanelink.app.ui.components.toRowModel
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.DisplayNumberFont
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.util.performClickHapticIfEnabled
import com.sanelink.app.util.performConfirmHapticIfEnabled
import com.sanelink.app.util.shareLink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.min

/** Top corners of the raised sheet: the same curve as the dashboard's Recent sheet. */
private val SheetCorner = 40.dp

/** Room between the sheet's top edge and the first day; the curve itself runs on past it. */
private val SheetLead = 16.dp

/** List position of the item that starts the sheet (the title and site filter come first). */
private const val SHEET_TOP_INDEX = 1
private const val SHEET_TOP_KEY = "sheet-top"

/** A site in the log and how many of its links are kept. */
private class SiteCount(val domain: String, val count: Int)

/** One day of links, worked out once per change of the log. */
private class DayGroup(
    val key: Int,
    val title: String,
    val subline: String,
    val a11y: String,
    val trackers: Int,
    val isToday: Boolean,
    val rows: List<RecentRowModel>
)

private class Journal(val groups: List<DayGroup>)

/**
 * Recent links, as a journal: a big title with a row of site chips that narrows the log to one
 * site, then one raised sheet (the dashboard's Recent sheet, grown to full length) holding every
 * day, each with its own heading and tracker balance, and the links as the same rows as the
 * dashboard. Rows open on tap and copy on a long press; Delete (with Undo) is here only, and
 * Clear sits beside Close, in reach (it clears just the chosen site when one is picked).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentLinksScreen(onBack: () -> Unit) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val context = LocalContext.current
    val density = LocalDensity.current
    val app = SaneLinkApp.instance
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    // Null until loaded, so opening the page never flashes the empty state first
    val loadedLinks by app.preferences.recentLinks.collectAsState(initial = null)
    val links = loadedLinks.orEmpty()
    val limit by app.preferences.historyLimit.collectAsState(initial = RecentLinks.DEFAULT_LIMIT)

    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
    var copiedId by remember { mutableStateOf<String?>(null) }
    var removingId by remember { mutableStateOf<String?>(null) }
    var restoredId by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    // The chip that's picked, and the site the list shows: the list swaps with a fade-through,
    // so it follows the chip a beat later
    var site by rememberSaveable { mutableStateOf<String?>(null) }
    var shownSite by rememberSaveable { mutableStateOf<String?>(null) }
    val listAlpha = remember { Animatable(1f) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(copiedId) {
        if (copiedId != null) {
            delay(1400)
            copiedId = null
        }
    }

    val sites = remember(links) {
        links.groupBy { recentLinkDomain(it) }
            .map { (domain, items) -> SiteCount(domain, items.size) }
            .sortedByDescending { it.count }
    }
    // A site whose last link was deleted drops its chip: back to every site (once the log has
    // loaded, so a restored pick isn't thrown away before its links arrive)
    LaunchedEffect(sites, loadedLinks == null) {
        if (loadedLinks != null && site != null && sites.none { it.domain == site }) site = null
    }
    // The list follows the picked chip with a fade-through: the old days fade out, then the
    // new ones fade in. Keyed on the saved pick, so it catches up after a recreation too.
    LaunchedEffect(site) {
        if (shownSite == site) {
            listAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        val emptied = shownSite != null && sites.none { it.domain == shownSite }
        // A site that just lost its last link has nothing left to fade out
        if (!reducedMotion) {
            if (emptied) listAlpha.snapTo(0f) else listAlpha.animateTo(0f, motion.fastEffects)
        }
        expandedId = null
        restoredId = null
        shownSite = site
        listAlpha.animateTo(1f, motion.defaultEffects)
    }
    val shownLinks = remember(links, shownSite) {
        shownSite?.let { d -> links.filter { recentLinkDomain(it) == d } } ?: links
    }
    val journal = remember(shownLinks, context) { buildJournal(context, shownLinks) }
    val configuration = LocalConfiguration.current
    val fontScale = density.fontScale
    val compact = configuration.screenWidthDp < 360 || fontScale > 1.3f
    val gutter = if (configuration.screenWidthDp < 340) 16.dp else 20.dp
    val listState = rememberLazyListState()
    val sheetColor = scheme.surfaceContainerHigh
    val overscroll = rememberOverscrollEffect()

    fun pickSite(domain: String?) {
        if (domain == site) return
        site = domain
        scope.launch { context.performClickHapticIfEnabled() }
    }

    fun deleteAfterCollapse(link: RecentLink, domain: String) {
        scope.launch {
            app.preferences.deleteRecentLink(link.id)
            removingId = null
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar("Deleted $domain", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) {
                restoredId = link.id
                app.preferences.restoreRecentLink(link)
                context.performClickHapticIfEnabled()
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.background,
        topBar = {
            // The same centered header as every other page
            CenterAlignedTopAppBar(
                title = {
                    AutoFitTitleText(
                        text = "Recent links",
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = scheme.background,
                    scrolledContainerColor = scheme.background
                )
            )
        },
        bottomBar = {
            ExpressiveSingleActionButtonBar(
                text = "Close",
                onClick = onBack,
                containerColor = scheme.surfaceContainerHighest,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                tonalElevation = 0.dp,
                leading = {
                    // Clear sits in reach beside Close, smaller and quieter than it
                    if (loadedLinks != null) AnimatedVisibility(
                        visible = links.isNotEmpty(),
                        enter = fadeIn(motion.defaultEffectsSpec()) + expandHorizontally(motion.defaultSpatialSpec()),
                        exit = fadeOut(motion.fastEffectsSpec()) + shrinkHorizontally(motion.defaultSpatialSpec())
                    ) {
                        Row {
                            PressableSurface(
                                onClick = { confirmClear = true },
                                color = scheme.surfaceContainerHigh,
                                contentColor = scheme.onSurfaceVariant,
                                restingCorner = 24,
                                modifier = Modifier
                                    .size(48.dp)
                                    .semantics {
                                        role = Role.Button
                                        contentDescription = site?.let { "Clear $it links" } ?: "Clear all recent links"
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                        }
                    }
                }
            )
        },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(20.dp),
                    containerColor = scheme.inverseSurface,
                    contentColor = scheme.inverseOnSurface,
                    actionColor = scheme.inversePrimary
                )
            }
        }
    ) { inner ->
        if (loadedLinks == null) return@Scaffold
        // The list keeps what it showed while it fades out to the empty state
        val shownJournal = rememberExitingValue(journal.takeIf { links.isNotEmpty() }) ?: journal
        // An opened row scrolls clear of the Close bar
        CompositionLocalProvider(LocalBottomBarHeight provides inner.calculateBottomPadding()) {
        AnimatedContent(
            targetState = links.isEmpty(),
            transitionSpec = { motion.fadeThrough(reducedMotion) },
            label = "recentEmpty"
        ) { empty ->
            if (empty) {
                JournalEmpty(
                    isOff = limit == RecentLinks.OFF,
                    sheetColor = sheetColor,
                    bottomPadding = inner.calculateBottomPadding(),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = inner.calculateTopPadding())
                )
            } else {
                LazyColumn(
                    state = listState,
                    // The stretch moves the painted sheet with the items, so its curve never steps
                    overscrollEffect = overscroll?.withoutVisualEffect(),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = inner.calculateTopPadding())
                        .then(if (overscroll != null) Modifier.overscroll(overscroll) else Modifier)
                        .drawBehind {
                            // One sheet behind every day, curve included: painted once, so it can't
                            // crack, and its curve runs on past the short lead item into the first day
                            val r = SheetCorner.toPx()
                            val visible = listState.layoutInfo.visibleItemsInfo
                            val first = visible.firstOrNull() ?: return@drawBehind
                            val top = visible.firstOrNull { it.key == SHEET_TOP_KEY }?.offset?.toFloat()
                                ?: when {
                                    first.index == SHEET_TOP_INDEX + 1 -> first.offset - SheetLead.toPx()
                                    first.index > SHEET_TOP_INDEX -> -2 * r
                                    else -> return@drawBehind
                                }
                            if (top >= size.height) return@drawBehind
                            drawRoundRect(sheetColor, topLeft = Offset(0f, top), size = Size(size.width, 2 * r), cornerRadius = CornerRadius(r))
                            val y = maxOf(top + r, 0f)
                            if (size.height > y) {
                                drawRect(sheetColor, topLeft = Offset(0f, y), size = Size(size.width, size.height - y))
                            }
                        },
                    contentPadding = PaddingValues(bottom = inner.calculateBottomPadding() + 24.dp)
                ) {
                    item(key = "masthead") {
                        JournalTop(
                            sites = sites,
                            total = links.size,
                            selected = site,
                            onSelect = ::pickSite,
                            gutter = gutter
                        )
                    }
                    item(key = SHEET_TOP_KEY) {
                        // The sheet's top edge; the list paints the sheet itself
                        Spacer(Modifier.fillMaxWidth().height(SheetLead))
                    }
                    shownJournal.groups.forEachIndexed { g, group ->
                        item(key = "day-${group.key}", contentType = "day") {
                            // Folds with its last row; comes back growing in with a restored one
                            val headerVisibility = remember(group.key) {
                                MutableTransitionState(group.rows.none { it.link.id == restoredId })
                            }
                            headerVisibility.targetState = group.rows.any { it.link.id != removingId }
                            AnimatedVisibility(
                                visibleState = headerVisibility,
                                enter = motion.expandIn(reducedMotion),
                                exit = motion.collapseOut(reducedMotion),
                                modifier = Modifier.graphicsLayer { alpha = listAlpha.value }
                            ) {
                                DayHeader(group, first = g == 0, gutter = gutter, fontScale = fontScale)
                            }
                        }
                        itemsIndexed(group.rows, key = { _, row -> row.link.id }, contentType = { _, _ -> "row" }) { i, row ->
                            val link = row.link
                            val visibility = remember(link.id) { MutableTransitionState(link.id != restoredId) }
                            visibility.targetState = link.id != removingId
                            // A deleted row collapses first, then leaves the log (no hole, no jump)
                            LaunchedEffect(visibility.isIdle, visibility.currentState) {
                                if (visibility.isIdle && !visibility.currentState && removingId == link.id) {
                                    deleteAfterCollapse(link, row.domain)
                                }
                                // A restored row grows in once, not every time it scrolls back
                                if (visibility.isIdle && visibility.currentState && restoredId == link.id) {
                                    restoredId = null
                                }
                            }
                            AnimatedVisibility(
                                visibleState = visibility,
                                enter = motion.expandIn(reducedMotion),
                                exit = motion.collapseOut(reducedMotion),
                                modifier = Modifier.graphicsLayer { alpha = listAlpha.value }
                            ) {
                                Box(
                                    Modifier
                                        .padding(horizontal = gutter)
                                        .padding(bottom = if (i < group.rows.lastIndex) 3.dp else 0.dp)
                                ) {
                                    RecentLinkRow(
                                        row = row,
                                        index = i,
                                        count = group.rows.size,
                                        variant = RecentRowVariant.Page,
                                        expanded = expandedId == link.id,
                                        copied = copiedId == link.id,
                                        aboveExpanded = i > 0 && expandedId == group.rows[i - 1].link.id,
                                        belowExpanded = i < group.rows.lastIndex && expandedId == group.rows[i + 1].link.id,
                                        timeLabel = if (group.isToday) relativeTime(link.timestamp) else recentTimeOfDay(context, link.timestamp),
                                        compact = compact,
                                        onToggle = { expandedId = if (expandedId == link.id) null else link.id },
                                        onHoldCopy = {
                                            copiedId = link.id
                                            copyFromRecent(context, link.clean, isOriginal = false)
                                            scope.launch { context.performConfirmHapticIfEnabled() }
                                        },
                                        onCopyClean = {
                                            copiedId = link.id
                                            copyFromRecent(context, link.clean, isOriginal = false)
                                        },
                                        onCopyOriginal = {
                                            copyFromRecent(context, link.original, isOriginal = true)
                                            scope.launch { context.performClickHapticIfEnabled() }
                                        },
                                        onShare = { shareLink(context, link.clean) },
                                        onDelete = {
                                            if (expandedId == link.id) expandedId = null
                                            removingId = link.id
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (confirmClear) {
        // With a site picked, Clear clears that site's links only
        val clearSite = site
        val ids = clearSite?.let { d -> links.filter { recentLinkDomain(it) == d }.map { it.id }.toSet() }
        val count = ids?.size ?: links.size
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            icon = {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = scheme.error)
            },
            title = {
                Text(if (clearSite != null) "Clear $clearSite links?" else "Clear recent links?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    when {
                        count == 1 -> "This link will be deleted. This can't be undone."
                        clearSite != null -> "All $count links from $clearSite will be deleted. This can't be undone."
                        else -> "All $count links will be deleted. This can't be undone."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        // Clearing is final: an Undo still on screen must not bring a link back
                        snackbar.currentSnackbarData?.dismiss()
                        scope.launch {
                            if (ids != null) {
                                if (!reducedMotion) listAlpha.animateTo(0f, motion.fastEffects)
                                app.preferences.deleteRecentLinks(ids)
                                site = null
                            } else {
                                app.preferences.clearRecentLinks()
                            }
                        }
                        expandedId = null
                        confirmClear = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = scheme.error)
                ) { Text(if (clearSite != null) "Clear" else "Clear all", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
            shape = RoundedCornerShape(32.dp),
            containerColor = scheme.surfaceContainer
        )
    }
}

/**
 * Under the header (when the log holds more than one site): a row of site chips, each with the
 * site's monogram and how many of its links are kept, that narrows the journal to one site.
 * The totals live on the dashboard; this page is for finding a link.
 */
@Composable
private fun JournalTop(
    sites: List<SiteCount>,
    total: Int,
    selected: String?,
    onSelect: (String?) -> Unit,
    gutter: Dp
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val chips = rememberLazyListState()
    // The row keeps its chips while it folds away
    val shownSites = rememberExitingValue(sites.takeIf { it.size > 1 }) ?: sites
    // A picked chip that sits partly off an edge slides fully into view
    LaunchedEffect(selected) {
        val index = if (selected == null) 0 else sites.indexOfFirst { it.domain == selected } + 1
        if (index < 0) return@LaunchedEffect
        val info = chips.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == index }
            ?: return@LaunchedEffect chips.animateScrollToItem(index)
        val endLimit = info.viewportEndOffset - info.afterContentPadding
        val delta = when {
            item.offset + item.size > endLimit -> item.offset + item.size - endLimit
            item.offset < 0 -> item.offset
            else -> 0
        }
        if (delta != 0) chips.animateScrollBy(delta.toFloat(), motion.defaultPageSpec())
    }
    Column(Modifier.padding(bottom = 20.dp)) {
        AnimatedVisibility(
            visible = sites.size > 1,
            enter = motion.expandIn(reducedMotion),
            exit = motion.collapseOut(reducedMotion)
        ) {
          Column {
            Spacer(Modifier.height(4.dp))
            LazyRow(
                state = chips,
                contentPadding = PaddingValues(horizontal = gutter),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "all") {
                    SiteChip(domain = null, count = total, selected = selected == null, onClick = { onSelect(null) })
                }
                items(shownSites, key = { it.domain }) { s ->
                    SiteChip(domain = s.domain, count = s.count, selected = selected == s.domain, onClick = { onSelect(s.domain) })
                }
            }
          }
        }
    }
}

/**
 * One site in the filter row: its monogram, name and link count. Picked, it fills with the
 * secondary color and squares off, and its monogram turns a notch (back again when let go).
 */
@Composable
private fun SiteChip(domain: String?, count: Int, selected: Boolean, onClick: () -> Unit) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) scheme.secondary else scheme.surfaceContainerHigh, motion.defaultColorEffects, label = "chipContainer"
    )
    val content by animateColorAsState(
        if (selected) scheme.onSecondary else scheme.onSurface, motion.defaultColorEffects, label = "chipContent"
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        when {
            pressed -> 10.dp
            selected -> 14.dp
            else -> 22.dp
        },
        motion.fastSpatialSpec(),
        label = "chipCorner"
    )
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, motion.fastSpatial, label = "chipScale")
    val turn = remember { Animatable(0f) }
    var firstSelected by remember { mutableStateOf(true) }
    LaunchedEffect(selected) {
        if (firstSelected) {
            firstSelected = false
            return@LaunchedEffect
        }
        if (domain == null || reducedMotion) return@LaunchedEffect
        val notch = monogramNotch(domain)
        if (notch != 0f) turn.animateTo(turn.targetValue + if (selected) notch else -notch, motion.defaultSpatial)
    }
    val label = domain ?: "All"
    val spoken = (if (domain == null) "All sites" else domain) + if (count == 1) ", 1 link" else ", $count links"
    Surface(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(corner),
        color = container,
        contentColor = content,
        interactionSource = interaction,
        modifier = Modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { contentDescription = spoken }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(start = if (domain != null) 6.dp else 18.dp, end = 16.dp)
                .clearAndSetSemantics { }
        ) {
            if (domain != null) {
                DomainMonogram(domain = domain, size = 32.dp, turn = { turn.value })
                Spacer(Modifier.width(8.dp))
            }
            Text(text = label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            Text(
                text = "%,d".format(count),
                style = TextStyle(fontFamily = DisplayNumberFont, fontWeight = FontWeight(900), fontSize = 15.sp),
                color = if (selected) content else content.copy(alpha = 0.72f),
                maxLines = 1
            )
        }
    }
}

/** A day's heading on the sheet: the day in display type and its tracker balance. */
@Composable
private fun DayHeader(group: DayGroup, first: Boolean, gutter: Dp, fontScale: Float) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = gutter + 8.dp, end = gutter + 4.dp, top = if (first) 4.dp else 28.dp, bottom = 12.dp)
            .clearAndSetSemantics {
                heading()
                contentDescription = group.a11y
            }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = group.title,
                style = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight(900), fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp),
                color = scheme.onSurface,
                maxLines = if (fontScale > 1.3f) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 26.sp),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            if (group.trackers > 0) {
                Text(
                    text = "−${group.trackers}",
                    style = TextStyle(
                        fontFamily = DisplayNumberFont,
                        fontWeight = FontWeight(900),
                        fontSize = (26f * min(fontScale, 1.3f) / fontScale).sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = scheme.tertiary,
                    maxLines = 1
                )
            } else {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = scheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = group.subline,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Nothing kept: the same raised sheet the page grew from, with an empty-state shape. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun JournalEmpty(
    isOff: Boolean,
    sheetColor: androidx.compose.ui.graphics.Color,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .padding(top = 8.dp)
            .background(sheetColor, RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner)),
        contentAlignment = Alignment.Center
    ) {
        // Centered above the Close bar, and scrollable when large text doesn't fit
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 40.dp, end = 40.dp, top = 24.dp, bottom = bottomPadding + 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(MaterialShapes.Ghostish.toShape())
                    .background(if (isOff) scheme.surfaceContainerHighest else scheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_history),
                    contentDescription = null,
                    tint = if (isOff) scheme.onSurfaceVariant else scheme.onSecondaryContainer,
                    modifier = Modifier.size(48.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = if (isOff) "Recent links are off" else "Nothing cleaned yet",
                style = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight(900), fontSize = 28.sp, lineHeight = 32.sp),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 28.sp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isOff) {
                    "Turn them on in Settings to keep the links SaneLink cleans."
                } else {
                    "Links SaneLink cleans will show up here."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Groups the newest-first log into days (newest first). */
private fun buildJournal(context: Context, links: List<RecentLink>): Journal {
    val cal = Calendar.getInstance()
    fun dayKey(ts: Long): Int {
        cal.timeInMillis = ts
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }
    val now = System.currentTimeMillis()
    val today = dayKey(now)
    val yesterday = dayKey(startOfDayBefore(now))
    val thisYear = today / 1000
    val byDay = LinkedHashMap<Int, MutableList<RecentLink>>()
    for (link in links) {
        byDay.getOrPut(dayKey(link.timestamp)) { mutableListOf() }.add(link)
    }
    val groups = byDay.entries.sortedByDescending { it.key }.map { (key, items) ->
        val ts = items.first().timestamp
        val daysAgo = calendarDaysBetween(ts, now)
        val shortDate = DateUtils.formatDateTime(
            context, ts,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL or DateUtils.FORMAT_NO_YEAR
        )
        val weekday = DateUtils.formatDateTime(context, ts, DateUtils.FORMAT_SHOW_WEEKDAY)
        val isDateTitle = key != today && key != yesterday && daysAgo > 6
        val title = when {
            key == today -> "Today"
            key == yesterday -> "Yesterday"
            !isDateTitle -> weekday
            else -> DateUtils.formatDateTime(
                context, ts,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or
                    (if (key / 1000 == thisYear) DateUtils.FORMAT_NO_YEAR else 0)
            )
        }
        val count = items.size
        val countText = if (count == 1) "1 link" else "$count links"
        val dayTrackers = items.sumOf { l -> l.removed.count { !it.startsWith("redirect:") } }
        val subline = (if (isDateTitle) weekday else shortDate) + " · " + countText
        val fullDate = DateUtils.formatDateTime(context, ts, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY)
        val a11y = "$title, $fullDate, $countText, " +
            when (dayTrackers) {
                0 -> "no trackers removed"
                1 -> "1 tracker removed"
                else -> "$dayTrackers trackers removed"
            }
        DayGroup(
            key = key,
            title = title,
            subline = subline,
            a11y = a11y,
            trackers = dayTrackers,
            isToday = key == today,
            rows = items.sortedByDescending { it.timestamp }.map { it.toRowModel() }
        )
    }
    return Journal(groups)
}

/** Midday of the calendar day before [now]'s: safe across daylight-saving shifts. */
private fun startOfDayBefore(now: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = now
    cal.add(Calendar.DAY_OF_YEAR, -1)
    cal.set(Calendar.HOUR_OF_DAY, 12)
    return cal.timeInMillis
}

/** Whole calendar days from [from]'s day to [to]'s day (0 on the same day). */
private fun calendarDaysBetween(from: Long, to: Long): Int {
    fun dayStart(ts: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = ts
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val a = dayStart(from)
    val b = dayStart(to)
    var days = 0
    while (a.before(b) && days < 400) {
        a.add(Calendar.DAY_OF_YEAR, 1)
        days++
    }
    return days
}
