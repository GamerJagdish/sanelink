package com.sanelink.app.ui.screens

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.sanelink.app.ui.components.cappedSp
import com.sanelink.app.ui.components.rememberCompact
import com.sanelink.app.ui.components.rememberPageGutter
import com.sanelink.app.ui.components.topScrollFade
import com.sanelink.app.ui.components.rememberOuterPagerHandoff
import com.sanelink.app.ui.components.rememberEdgeReleasingFling
import androidx.compose.ui.unit.offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.sanelink.app.R
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.core.sanitizer.BuiltInSwitches
import com.sanelink.app.core.sanitizer.RuleIndex
import com.sanelink.app.ui.components.AddRulePill
import com.sanelink.app.ui.components.CatalogEntry
import com.sanelink.app.ui.components.CustomEmpty
import com.sanelink.app.ui.components.CustomRuleRow
import com.sanelink.app.ui.components.ExpressiveConnectedButtonGroup
import com.sanelink.app.ui.components.ExpressiveConnectedButtonItem
import com.sanelink.app.ui.components.ExpressiveSearchBar
import com.sanelink.app.ui.components.FilterPill
import com.sanelink.app.ui.components.GLOBAL_RULES_ID
import com.sanelink.app.ui.components.JumpToDialog
import com.sanelink.app.ui.components.ListSheetCorner
import com.sanelink.app.ui.components.ListSheetLead
import com.sanelink.app.ui.components.LocalBottomBarHeight
import com.sanelink.app.ui.components.dock.DockMessage
import com.sanelink.app.ui.components.dock.LocalDock
import com.sanelink.app.ui.components.LocalHazeState
import com.sanelink.app.ui.components.MasterRuleRow
import com.sanelink.app.ui.components.MorphingShape
import com.sanelink.app.ui.components.PageOriginKeys
import com.sanelink.app.ui.components.PatchState
import com.sanelink.app.ui.components.ProviderRow
import com.sanelink.app.ui.components.RuleLetterHead
import com.sanelink.app.ui.components.RulesNoMatches
import com.sanelink.app.ui.components.bringChipIntoView
import com.sanelink.app.ui.components.buildEntries
import com.sanelink.app.ui.components.listSheet
import com.sanelink.app.ui.components.sheetTop
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.util.performClickHapticIfEnabled
import com.sanelink.app.util.performConfirmHapticIfEnabled
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The space between the Built-in | Custom switch and each list, where scrolled rows fade out. */
private val ListGap = 12.dp

/** The Built-in page's quick filters. */
enum class RuleFilter(val label: String) {
    All("All"), YourSites("Your sites"), Off("Off"), Edited("Edited"), Patched("Patched"), Unwraps("Unwraps links")
}

private const val SHEET_TOP_KEY = "sheet-top"
private const val SHEET_TOP_INDEX = 1

/** Above this many rows the Built-in list gets letter headings. */
private const val LETTER_HEADS_FROM = 24

private const val REGEX_CHARS = "\\^$.|?*+()[]{}"

/** A word that could be a tracker's name ("fbclid", "utm_source"). */
private val TOKEN = Regex("^[A-Za-z0-9_.\\[\\]-]{2,}$")

/** What the rule index found for the search, and for which query. */
private class SearchHits(
    val forQuery: String = "",
    val params: Map<String, List<String>> = emptyMap(),
    val link: List<String>? = null,
    val customLink: Set<String> = emptySet()
)

private sealed interface BuiltInItem {
    val key: Any
}

private class HeadItem(val letter: Char, val count: Int, val first: Boolean) : BuiltInItem {
    override val key: Any get() = "h-$letter"
}

private class RowItem(val entry: CatalogEntry, val index: Int, val count: Int) : BuiltInItem {
    override val key: Any get() = entry.id
}

/**
 * The Rules tab, as an index: a search that understands names, trackers and pasted links, and
 * the Built-in | Custom switch, pinned under the header; then each page as one raised sheet of
 * monogram rows (the Recent links sheet), with quick filters or Add custom rule just above it.
 * Built-in opens with a master switch that remembers which rules you had off, and big letters
 * once the list is long. Swiping between the two pages (and on to Dashboard or Settings) stays.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(
    subTabPagerState: PagerState,
    onAddCustomRule: () -> Unit = {},
    onEditCustomRule: (CustomRule) -> Unit = {},
    onSelectBuiltInRule: (String) -> Unit = {},
    builtInListState: LazyListState = rememberLazyListState(),
    customListState: LazyListState = rememberLazyListState(),
    // The page open over this tab, so its row's monogram can stay turned while it's open
    openedOriginKey: String? = null,
    // The main screens' pager, which a flick past Built-in or Custom hands over to
    parentPagerState: PagerState? = null,
    modifier: Modifier = Modifier
) {
    val app = SaneLinkApp.instance
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val gutter = rememberPageGutter()
    val compact = rememberCompact()
    val bottomBar = LocalBottomBarHeight.current
    val hazeState = LocalHazeState.current

    // Deleting a custom rule takes effect at once, with Undo in the dock instead of a dialog
    val dock = LocalDock.current

    val clearUrlsData by app.repository.clearUrlsData.collectAsState()
    val customRules by app.repository.customRules.collectAsState()
    val disabled by app.repository.disabledProviderIds.collectAsState()
    val bundled by app.repository.bundledPatchedProviderIds.collectAsState()
    val user by app.repository.userPatchedProviderIds.collectAsState()
    val recent by app.preferences.recentLinks.collectAsState(initial = emptyList())

    // Switches flip at once; the saved state catches up
    val pending = remember { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(disabled) {
        pending.keys.toList().forEach { id -> if ((id !in disabled) == pending[id]) pending.remove(id) }
    }
    val customPending = remember { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(customRules) {
        val enabled = customRules.associate { it.id to it.isEnabled }
        customPending.keys.toList().forEach { id -> if (enabled[id] == null || enabled[id] == customPending[id]) customPending.remove(id) }
    }
    // Each flip is cleared once its own write has landed (a newer flip of the same switch takes
    // over), so a quick on-off-on can never leave a stale value covering later changes
    val writes = remember { HashMap<String, Int>() }
    val onToggleProvider = remember {
        { id: String, enable: Boolean ->
            val token = (writes[id] ?: 0) + 1
            writes[id] = token
            pending[id] = enable
            scope.launch { context.performClickHapticIfEnabled() }
            scope.launch {
                try {
                    app.repository.toggleProvider(id, enable)
                    withTimeoutOrNull(1_000) { app.repository.disabledProviderIds.first { (id !in it) == enable } }
                } finally {
                    if (writes[id] == token) pending.remove(id)
                }
            }
            Unit
        }
    }
    val onToggleCustom = remember {
        { id: String, enable: Boolean ->
            val key = "custom:$id"
            val token = (writes[key] ?: 0) + 1
            writes[key] = token
            customPending[id] = enable
            scope.launch { context.performClickHapticIfEnabled() }
            scope.launch {
                try {
                    app.repository.toggleCustomRule(id, enable)
                    withTimeoutOrNull(1_000) {
                        app.repository.customRules.first { rules -> rules.firstOrNull { it.id == id }?.isEnabled != !enable }
                    }
                } finally {
                    if (writes[key] == token) customPending.remove(id)
                }
            }
            Unit
        }
    }
    val onOpenProvider = remember(onSelectBuiltInRule) { { id: String -> onSelectBuiltInRule(id) } }
    val onAskDelete: (CustomRule) -> Unit = remember(dock) {
        { rule: CustomRule ->
            scope.launch {
                val index = app.repository.customRules.value.indexOfFirst { it.id == rule.id }
                app.repository.deleteCustomRule(rule.id)
                context.performClickHapticIfEnabled()
                // Deletes in a row collect into one message; each Undo brings back the latest
                dock?.offerUndo(
                    kind = "custom-rule-deleted",
                    icon = R.drawable.ic_delete,
                    describe = { n -> if (n == 1) "Rule deleted" else "$n rules deleted" }
                ) { app.repository.launchDetached { restoreCustomRule(rule, index.coerceAtLeast(0)) } }
            }
            Unit
        }
    }

    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim()
    val qLower = q.lowercase()
    val linkMode = remember(q) { RuleIndex.isLink(q) }
    val linkHost = remember(q, linkMode) { if (linkMode) RuleIndex.hostOf(q) else "" }
    val entries = remember(clearUrlsData, bundled, user) { buildEntries(clearUrlsData, bundled, user) }
    val byId = remember(entries) { entries.associateBy { it.id } }
    val keys = clearUrlsData.providers.keys

    // Tracker and link search run on the rule index, off the main thread
    val index by produceState<RuleIndex?>(null, clearUrlsData) {
        value = withContext(Dispatchers.Default) { RuleIndex(clearUrlsData) }
    }
    val needsIndex = linkMode || TOKEN.matches(q)
    val hits by produceState(SearchHits(), index, q, linkMode, customRules) {
        if (!needsIndex) {
            value = SearchHits(forQuery = q)
            return@produceState
        }
        // Still loading: the previous answer stays, marked as not this query's
        val idx = index ?: return@produceState
        delay(120)
        value = withContext(Dispatchers.Default) {
            if (linkMode) SearchHits(forQuery = q, link = idx.providersFor(q), customLink = idx.customFor(q, customRules))
            else SearchHits(forQuery = q, params = idx.paramHits(q))
        }
    }
    val hitsPending = needsIndex && hits.forQuery != q
    // While a new link is looked up, the heading stays with the rules on screen
    val shownLinkHost = if (hitsPending && RuleIndex.isLink(hits.forQuery)) RuleIndex.hostOf(hits.forQuery) else linkHost
    // "Your sites": the rules your recent links went through (null until worked out)
    val loadedMatchCounts by produceState<Map<String, Int>?>(null, index, recent) {
        val idx = index ?: return@produceState
        value = withContext(Dispatchers.Default) { idx.matchCounts(recent.take(500).map { it.original }) }
    }
    val matchCounts = loadedMatchCounts ?: emptyMap()

    // Filters: the picked pill, and the one the list shows (it follows with a fade-through).
    // A filter's rows are a snapshot, so a rule you switch back on inside "Off" stays put.
    var filter by rememberSaveable { mutableStateOf(RuleFilter.All) }
    var shownFilter by rememberSaveable { mutableStateOf(RuleFilter.All) }
    var members by remember { mutableStateOf<Set<String>?>(null) }
    var pickNonce by remember { mutableIntStateOf(0) }
    var handledNonce by remember { mutableIntStateOf(0) }
    val listAlpha = remember { Animatable(1f) }
    var swapping by remember { mutableStateOf(false) }

    fun inFilter(f: RuleFilter, e: CatalogEntry): Boolean = when (f) {
        RuleFilter.All -> true
        RuleFilter.YourSites -> (matchCounts[e.id] ?: 0) > 0
        RuleFilter.Off -> e.id in disabled
        RuleFilter.Edited -> e.patch == PatchState.USER
        RuleFilter.Patched -> e.patch == PatchState.BUNDLED
        RuleFilter.Unwraps -> e.redirects && e.id != GLOBAL_RULES_ID
    }
    fun snapshot(f: RuleFilter): Set<String>? =
        if (f == RuleFilter.All) null else entries.filter { inFilter(f, it) }.mapTo(HashSet()) { it.id }

    LaunchedEffect(filter, pickNonce) {
        val animate = filter != shownFilter || pickNonce != handledNonce
        handledNonce = pickNonce
        if (animate && !reducedMotion) listAlpha.animateTo(0f, motion.fastEffects)
        try {
            if (animate) swapping = true
            shownFilter = filter
            members = snapshot(filter)
            if (animate) {
                builtInListState.scrollToItem(0)
                // Let the new rows lay out once without item animations
                withFrameNanos { }
                withFrameNanos { }
            }
        } finally {
            swapping = false
        }
        listAlpha.animateTo(1f, motion.defaultEffects)
    }
    // New match counts (a link cleaned meanwhile) only matter to the filter that shows them
    LaunchedEffect(entries, qLower, matchCounts.takeIf { shownFilter == RuleFilter.YourSites }) { members = snapshot(shownFilter) }
    fun pickFilter(f: RuleFilter) {
        if (f == filter) pickNonce++ else filter = f
        scope.launch { context.performClickHapticIfEnabled() }
    }

    // Typing starts both lists from the top
    var lastQuery by remember { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (query != lastQuery) {
            lastQuery = query
            builtInListState.scrollToItem(0)
            customListState.scrollToItem(0)
        }
    }

    fun matchesSearch(e: CatalogEntry): Boolean = when {
        linkMode -> hits.link?.contains(e.id) == true
        qLower.isEmpty() -> true
        else -> qLower in e.search || e.id in hits.params
    }
    val shownRows: List<CatalogEntry> = remember(entries, shownFilter, members, qLower, linkMode, hits, matchCounts) {
        if (linkMode) {
            hits.link.orEmpty().mapNotNull { byId[it] }
        } else {
            val m = members ?: snapshot(shownFilter)
            var list = entries.filter { (m == null || it.id in m) && matchesSearch(it) }
            if (shownFilter == RuleFilter.All && qLower.isEmpty()) list = list.filter { it.id != GLOBAL_RULES_ID }
            if (shownFilter == RuleFilter.YourSites) list = list.sortedByDescending { matchCounts[it.id] ?: 0 }
            val every = list.firstOrNull { it.id == GLOBAL_RULES_ID }
            if (every != null) listOf(every) + (list - every) else list
        }
    }
    val showMaster = shownFilter == RuleFilter.All && qLower.isEmpty() && !linkMode
    val grouped = shownRows.size > LETTER_HEADS_FROM && !linkMode && shownFilter != RuleFilter.YourSites
    val builtItems: List<BuiltInItem> = remember(shownRows, grouped) {
        if (!grouped) {
            shownRows.mapIndexed { i, e -> RowItem(e, i, shownRows.size) }
        } else {
            // "Every site" leads on its own; the rest sit under their letters
            val every = shownRows.filter { it.id == GLOBAL_RULES_ID }
            val lettered = shownRows.filter { it.id != GLOBAL_RULES_ID }.groupBy { it.letter }
            every.map { RowItem(it, 0, 1) } + lettered.entries.flatMapIndexed { g, (letter, list) ->
                listOf(HeadItem(letter, list.size, first = g == 0 && every.isEmpty())) +
                    list.mapIndexed { i, e -> RowItem(e, i, list.size) }
            }
        }
    }
    // Where each letter sits in the list (lead, sheet top, then the master pair or link heading)
    val itemsBefore = 2 + (if (showMaster) 2 else 0) + (if (linkMode) 1 else 0)
    val headIndex = remember(builtItems, itemsBefore) {
        buildMap { builtItems.forEachIndexed { i, item -> if (item is HeadItem) put(item.letter, itemsBefore + i) } }
    }
    var jumpOpen by remember { mutableStateOf(false) }

    // Custom rules: search fields, or the rules a pasted link would go through
    val shownCustom = remember(customRules, qLower, linkMode, hits) {
        when {
            linkMode -> customRules.filter { it.id in hits.customLink }
            qLower.isEmpty() -> customRules
            else -> customRules.filter { rule ->
                rule.name.contains(qLower, ignoreCase = true) ||
                    rule.urlPattern.contains(qLower, ignoreCase = true) ||
                    (rule.matchDomain?.contains(qLower, ignoreCase = true) == true) ||
                    (rule.swapToDomain?.contains(qLower, ignoreCase = true) == true) ||
                    rule.stripParameters.any { it.contains(qLower, ignoreCase = true) } ||
                    (rule.rewritePattern?.contains(qLower, ignoreCase = true) == true)
            }
        }
    }
    // Tab counts follow the search only, never a pill, so no number repeats
    val builtInCount = if (qLower.isEmpty()) entries.size else entries.count { matchesSearch(it) }
    val customCount = shownCustom.size

    // Pills show while they hold rules (or are picked)
    val offCount = keys.count { it in disabled }
    val pillCounts = mapOf(
        RuleFilter.YourSites to matchCounts.size,
        RuleFilter.Off to offCount,
        RuleFilter.Edited to entries.count { it.patch == PatchState.USER },
        RuleFilter.Patched to entries.count { it.patch == PatchState.BUNDLED },
        RuleFilter.Unwraps to entries.count { it.redirects && it.id != GLOBAL_RULES_ID }
    )
    val topSite = remember(matchCounts, byId) { matchCounts.maxByOrNull { it.value }?.key?.let { byId[it]?.monogramKey } }
    val pills = RuleFilter.entries.filter { it == RuleFilter.All || it == filter || (pillCounts[it] ?: 0) > 0 }
    val allOn = keys.isNotEmpty() && keys.none { it in disabled }
    val anyOn = keys.any { it !in disabled }
    // Built-in rules back on, by the master switch or one by one: their Undo has nothing left to do
    // (and would turn back on rules switched off since)
    LaunchedEffect(anyOn, dock) {
        if (anyOn) dock?.withdrawUndo(BUILT_INS_OFF_UNDO)
    }

    // Both pages paint their sheet's top at the same height mid-swipe, so the curves meet
    val leadPx = with(density) { ListSheetLead.toPx() }
    val cornerPx = with(density) { ListSheetCorner.toPx() }
    val sharedTop: () -> Float? = remember(subTabPagerState, builtInListState, customListState, leadPx, cornerPx) {
        {
            val p = (subTabPagerState.currentPage + subTabPagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
            val a = builtInListState.sheetTop(SHEET_TOP_KEY, SHEET_TOP_INDEX, leadPx, cornerPx)
            val b = customListState.sheetTop(SHEET_TOP_KEY, SHEET_TOP_INDEX, leadPx, cornerPx)
            when {
                a == null -> b
                b == null -> a
                else -> lerp(a, b, p)
            }
        }
    }
    val sheetColor = scheme.surfaceContainerHigh
    val placement = remember(motion) { motion.defaultPageSpec<IntOffset>() }
    val fade = motion.fastEffects
    // The pills fold away in link mode; the rows below move with the sheet, not after it
    val pillsShown = remember { MutableTransitionState(!linkMode) }
    pillsShown.targetState = !linkMode
    val quiet = swapping || !pillsShown.isIdle
    val itemFade = if (quiet) null else fade
    val itemPlacement = if (quiet) null else placement
    // The search's shape eases its color along with its morph
    val searchShapeColor by animateColorAsState(
        if (q.isEmpty()) scheme.surfaceContainerHighest else scheme.secondaryContainer, motion.defaultColorEffects, label = "searchShape"
    )
    val searchIconColor by animateColorAsState(
        if (q.isEmpty()) scheme.onSurfaceVariant else scheme.onSecondaryContainer, motion.defaultColorEffects, label = "searchIcon"
    )

    // M3 search: the bar grows wider while it's focused (its side margins shrink to 12dp)
    var searchFocused by remember { mutableStateOf(false) }
    val searchFocus = LocalFocusManager.current
    val searchKeyboard = LocalSoftwareKeyboardController.current
    fun leaveSearch() {
        if (!searchFocused) return
        searchFocus.clearFocus()
        searchKeyboard?.hide()
    }
    // Keyboard put away (back gesture): the search is done too, so the bar settles back
    val imeShown = WindowInsets.isImeVisible
    LaunchedEffect(imeShown) {
        if (!imeShown) leaveSearch()
    }
    // At rest it sits 12dp inside the page's gutter, so growing to 12dp margins reads clearly
    val searchMargin = animateDpAsState(if (searchFocused) 12.dp else gutter + 12.dp, motion.defaultSpatialSpec(), label = "searchMargin")

    Column(modifier = modifier.fillMaxSize()) {
        Column(Modifier.padding(top = 12.dp)) {
            ExpressiveSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search or paste a link",
                monospace = linkMode,
                leading = {
                    // The search's own shape: plain, typing, or a link
                    MorphingShape(
                        shape = when {
                            linkMode -> MaterialShapes.Clover4Leaf
                            q.isNotEmpty() -> MaterialShapes.Puffy
                            else -> MaterialShapes.Circle
                        },
                        color = searchShapeColor,
                        modifier = Modifier.size(36.dp),
                        turnDegrees = if (linkMode) 90f else 45f
                    ) {
                        Icon(
                            painter = painterResource(if (linkMode) R.drawable.ic_link else R.drawable.ic_search),
                            contentDescription = null,
                            tint = searchIconColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                modifier = Modifier
                    .onFocusChanged { searchFocused = it.hasFocus }
                    // The margin is read while laying out, so the growth doesn't recompose
                    .layout { measurable, constraints ->
                        val inset = searchMargin.value.roundToPx()
                        val placeable = measurable.measure(constraints.offset(horizontal = -2 * inset))
                        layout(constraints.maxWidth, placeable.height) { placeable.place(inset, 0) }
                    }
            )
            Spacer(Modifier.height(12.dp))
            ExpressiveConnectedButtonGroup(
                items = listOf(
                    ExpressiveConnectedButtonItem(label = "Built-in", count = builtInCount),
                    ExpressiveConnectedButtonItem(label = "Custom", count = customCount)
                ),
                selectedIndex = subTabPagerState.currentPage,
                onSelect = { page ->
                    if (page != subTabPagerState.currentPage) scope.launch { context.performClickHapticIfEnabled() }
                    scope.launch { subTabPagerState.animateScrollToPage(page, animationSpec = motion.defaultPageSpec()) }
                },
                modifier = Modifier
                    .padding(horizontal = gutter)
                    .fillMaxWidth()
            )
        }

        Box(
            Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
                // The gap under the switch (the top of each list): empty at rest, where rows
                // scrolling up fade out instead of being cut off at its edge
                .topScrollFade(MaterialTheme.colorScheme.background, height = ListGap)
                // Any touch on the lists (a tap, a scroll) ends the search; seen before the rows
                // and never consumed, so the touch still does what it was for
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        leaveSearch()
                    }
                }
        ) {
            // Lateral: Built-in and Custom are peers that slide under the finger; at either end
            // the swipe carries on to the neighbouring main screen
            HorizontalPager(
                state = subTabPagerState,
                beyondViewportPageCount = 1,
                // At either edge a flick carries on to Dashboard or Settings as easily as a
                // flick on those screens does
                flingBehavior = rememberEdgeReleasingFling(
                    subTabPagerState,
                    PagerDefaults.flingBehavior(
                        state = subTabPagerState,
                        snapAnimationSpec = motion.defaultPageSpec()
                    )
                ),
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(rememberOuterPagerHandoff(subTabPagerState, parentPagerState, motion.defaultPageSpec()))
            ) { page ->
                if (page == 0) {
                    RulesSheetList(builtInListState, sharedTop, sheetColor) {
                        item(key = "lead", contentType = "lead") {
                            Column {
                                Spacer(Modifier.height(ListGap))
                                AnimatedVisibility(
                                    visibleState = pillsShown,
                                    enter = motion.expandIn(reducedMotion),
                                    exit = motion.collapseOut(reducedMotion)
                                ) {
                                    FilterRow(
                                        pills = pills,
                                        selected = filter,
                                        counts = pillCounts,
                                        topSite = topSite,
                                        gutter = gutter,
                                        onPick = { pickFilter(it) }
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                        item(key = SHEET_TOP_KEY, contentType = "sheet-top") {
                            // The sheet's top edge; the list paints the sheet itself
                            Spacer(Modifier.fillMaxWidth().height(ListSheetLead))
                        }
                        if (showMaster) {
                            item(key = "master", contentType = "master") {
                                MasterRuleRow(
                                    index = 0,
                                    count = 2,
                                    allOn = allOn,
                                    anyOn = anyOn,
                                    offCount = offCount,
                                    compact = compact,
                                    onToggle = {
                                        pending.clear()
                                        scope.launch { context.performConfirmHapticIfEnabled() }
                                        scope.launch {
                                            if (anyOn) {
                                                // Null: a second tap got here before the first one showed
                                                val replaced = app.repository.turnAllProvidersOff() ?: return@launch
                                                dock?.offerUndo(
                                                    kind = BUILT_INS_OFF_UNDO,
                                                    icon = R.drawable.ic_shield,
                                                    describe = { "Built-in rules off" },
                                                    // A switch: one state to go back to, however often it's flipped
                                                    collect = false
                                                ) { app.repository.launchDetached { restoreProviders(replaced) } }
                                            } else {
                                                // Back to how it was, which may be only a few rules
                                                // on. Then say so, with a way to have them all.
                                                val stillOff = app.repository.turnAllProvidersOn()
                                                if (stillOff > keys.size / 2) dock?.show(
                                                    DockMessage.Undoable(
                                                        kind = "built-in-rules-still-off",
                                                        describe = { "$stillOff rules still off" },
                                                        icon = R.drawable.ic_shield,
                                                        actionLabel = "Turn on",
                                                        actionIcon = R.drawable.ic_check,
                                                        undos = listOf {
                                                            app.repository.launchDetached { restoreProviders(BuiltInSwitches(emptySet())) }
                                                        }
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    modifier = rowMotion(itemFade, itemPlacement)
                                        .padding(horizontal = gutter)
                                        .padding(bottom = 3.dp)
                                        .graphicsLayer { alpha = listAlpha.value }
                                )
                            }
                            byId[GLOBAL_RULES_ID]?.let { every ->
                                item(key = "every", contentType = "row") {
                                    ProviderRow(
                                        entry = every,
                                        index = 1,
                                        count = 2,
                                        on = pending[every.id] ?: (every.id !in disabled),
                                        opened = openedOriginKey == PageOriginKeys.builtInRule(every.id),
                                        hit = null,
                                        hitMore = 0,
                                        links = null,
                                        compact = compact,
                                        onToggle = onToggleProvider,
                                        onOpen = onOpenProvider,
                                        modifier = rowMotion(itemFade, itemPlacement)
                                            .padding(horizontal = gutter)
                                            .padding(bottom = 24.dp)
                                            .graphicsLayer { alpha = listAlpha.value }
                                    )
                                }
                            }
                        }
                        if (linkMode) {
                            item(key = "link-head", contentType = "link-head") {
                                Text(
                                    text = "Rules for " + shownLinkHost.replace(".", ".\u200B"),
                                    style = TextStyle(
                                        fontFamily = DisplayFont,
                                        fontWeight = FontWeight(900),
                                        fontSize = cappedSp(22f),
                                        lineHeight = 1.18.em
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = rowMotion(itemFade, itemPlacement)
                                        .padding(start = gutter + 8.dp, end = gutter, top = 4.dp, bottom = 10.dp)
                                        .semantics { heading() }
                                )
                            }
                        }
                        items(builtItems, key = { it.key }, contentType = { if (it is HeadItem) "head" else "row" }) { item ->
                            when (item) {
                                is HeadItem -> RuleLetterHead(
                                    letter = item.letter,
                                    count = item.count,
                                    first = item.first,
                                    gutter = gutter,
                                    onJump = { jumpOpen = true },
                                    modifier = rowMotion(itemFade, itemPlacement)
                                        .graphicsLayer { alpha = listAlpha.value }
                                )
                                is RowItem -> {
                                    val e = item.entry
                                    // A literal rule shows as itself; a pattern shows as the word it caught
                                    val paramHits = hits.params[e.id]?.map { if (it.none { c -> c in REGEX_CHARS }) it else q }?.distinct()
                                    ProviderRow(
                                        entry = e,
                                        index = item.index,
                                        count = item.count,
                                        on = pending[e.id] ?: (e.id !in disabled),
                                        opened = openedOriginKey == PageOriginKeys.builtInRule(e.id),
                                        hit = if (!linkMode && qLower.isNotEmpty() && qLower !in e.search) paramHits?.firstOrNull() else null,
                                        hitMore = if (!linkMode && qLower.isNotEmpty() && qLower !in e.search) ((paramHits?.size ?: 0) - 1).coerceAtLeast(0) else 0,
                                        links = if (shownFilter == RuleFilter.YourSites) matchCounts[e.id] else null,
                                        compact = compact,
                                        onToggle = onToggleProvider,
                                        onOpen = onOpenProvider,
                                        modifier = rowMotion(itemFade, itemPlacement)
                                            .padding(horizontal = gutter)
                                            .padding(bottom = if (item.index == item.count - 1) 0.dp else 3.dp)
                                            .graphicsLayer { alpha = listAlpha.value }
                                    )
                                }
                            }
                        }
                        val countsPending = shownFilter == RuleFilter.YourSites && loadedMatchCounts == null
                        if (shownRows.isEmpty() && !showMaster && !hitsPending && !countsPending) {
                            item(key = "none", contentType = "none") {
                                val other = if (qLower.isNotEmpty()) shownCustom.size else 0
                                RulesNoMatches(
                                    title = if (linkMode) "No rules for $shownLinkHost" else "No matching rules",
                                    body = when {
                                        other > 0 -> null
                                        linkMode -> null
                                        shownFilter != RuleFilter.All && qLower.isNotEmpty() ->
                                            "Nothing in ${shownFilter.label} matches “$q”."
                                        shownFilter != RuleFilter.All -> null
                                        else -> "Try a site like amazon or a tracker like fbclid."
                                    },
                                    action = when {
                                        other > 0 -> "See $other in Custom"
                                        linkMode -> null
                                        shownFilter != RuleFilter.All && qLower.isEmpty() -> "Show all rules"
                                        shownFilter != RuleFilter.All -> "Search all rules"
                                        else -> null
                                    },
                                    onAction = {
                                        if (other > 0) {
                                            scope.launch { subTabPagerState.animateScrollToPage(1, animationSpec = motion.defaultPageSpec()) }
                                        } else {
                                            pickFilter(RuleFilter.All)
                                        }
                                    },
                                    modifier = rowMotion(itemFade, itemPlacement)
                                )
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val emptyMin = maxHeight - ListGap - 76.dp - bottomBar - 24.dp
                        RulesSheetList(customListState, sharedTop, sheetColor) {
                            item(key = "lead", contentType = "lead") {
                                AddRulePill(
                                    onClick = onAddCustomRule,
                                    modifier = Modifier.padding(start = gutter, end = gutter, top = ListGap + 2.dp, bottom = 10.dp)
                                )
                            }
                            item(key = SHEET_TOP_KEY, contentType = "sheet-top") {
                                Spacer(Modifier.fillMaxWidth().height(ListSheetLead))
                            }
                            when {
                                customRules.isEmpty() -> item(key = "empty", contentType = "empty") {
                                    CustomEmpty(
                                        minHeight = emptyMin,
                                        modifier = rowMotion(itemFade, itemPlacement)
                                    )
                                }
                                shownCustom.isEmpty() && !hitsPending -> item(key = "none", contentType = "none") {
                                    val other = if (qLower.isNotEmpty()) builtInCount else 0
                                    RulesNoMatches(
                                        title = if (linkMode) "No rules for $shownLinkHost" else "No matching rules",
                                        body = if (other > 0) null else "None of your rules match “$q”.",
                                        action = if (other > 0) "See $other in Built-in" else null,
                                        onAction = {
                                            scope.launch { subTabPagerState.animateScrollToPage(0, animationSpec = motion.defaultPageSpec()) }
                                        },
                                        modifier = rowMotion(itemFade, itemPlacement)
                                    )
                                }
                                else -> itemsIndexed(shownCustom, key = { _, rule -> rule.id }, contentType = { _, _ -> "row" }) { i, rule ->
                                    CustomRuleRow(
                                        rule = rule,
                                        index = i,
                                        count = shownCustom.size,
                                        on = customPending[rule.id] ?: rule.isEnabled,
                                        opened = openedOriginKey == PageOriginKeys.customRule(rule.id),
                                        compact = compact,
                                        onToggle = onToggleCustom,
                                        onEdit = onEditCustomRule,
                                        onAskDelete = onAskDelete,
                                        modifier = rowMotion(itemFade, itemPlacement)
                                            .padding(horizontal = gutter)
                                            .padding(bottom = if (i == shownCustom.lastIndex) 0.dp else 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (jumpOpen) {
        val letters = builtItems.filterIsInstance<HeadItem>().map { it.letter to it.count }
        val current = remember {
            val firstVisible = builtInListState.firstVisibleItemIndex
            headIndex.entries.filter { it.value <= firstVisible }.maxByOrNull { it.value }?.key
        }
        JumpToDialog(
            letters = letters,
            current = current,
            onPick = { letter ->
                jumpOpen = false
                scope.launch { context.performClickHapticIfEnabled() }
                // Below the faded gap at the top of the list, where it landed before the gap moved in
                val gapPx = with(density) { ListGap.roundToPx() }
                headIndex[letter]?.let { target -> scope.launch { builtInListState.scrollToItem(target, -gapPx) } }
            },
            onDismiss = { jumpOpen = false }
        )
    }
}

/** One page's list, on the raised sheet it shares with the other page. */
@Composable
private fun RulesSheetList(state: LazyListState, sheetTop: () -> Float?, sheetColor: Color, content: LazyListScope.() -> Unit) {
    val overscroll = rememberOverscrollEffect()
    LazyColumn(
        state = state,
        // The stretch moves the painted sheet with the rows, so its curve never steps
        overscrollEffect = overscroll?.withoutVisualEffect(),
        contentPadding = PaddingValues(bottom = LocalBottomBarHeight.current + 24.dp),
        modifier = Modifier
            .fillMaxSize()
            .then(if (overscroll != null) Modifier.overscroll(overscroll) else Modifier)
            .listSheet(top = sheetTop, color = sheetColor),
        content = content
    )
}

/** How a row (or a pill) comes, goes and moves in its list. Null specs switch a part off. */
private fun LazyItemScope.rowMotion(
    fade: FiniteAnimationSpec<Float>?,
    placement: FiniteAnimationSpec<IntOffset>?
): Modifier = Modifier.animateItem(fadeInSpec = fade, placementSpec = placement, fadeOutSpec = fade)

/** The Built-in page's quick filters, scrolling sideways; a picked pill slides fully into view. */
@Composable
private fun FilterRow(
    pills: List<RuleFilter>,
    selected: RuleFilter,
    counts: Map<RuleFilter, Int>,
    topSite: String?,
    gutter: androidx.compose.ui.unit.Dp,
    onPick: (RuleFilter) -> Unit
) {
    val motion = LocalMotionScheme.current
    val row = rememberLazyListState()
    LaunchedEffect(selected) {
        val index = pills.indexOf(selected)
        if (index >= 0) row.bringChipIntoView(index, motion.defaultPageSpec())
    }
    LazyRow(
        state = row,
        contentPadding = PaddingValues(horizontal = gutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
    ) {
        items(pills, key = { it.name }) { f ->
            val n = counts[f]
            FilterPill(
                label = f.label,
                count = if (f == RuleFilter.All) null else n,
                selected = f == selected,
                onClick = { onPick(f) },
                spoken = if (f == RuleFilter.All) "Show all rules" else "${f.label}, ${n ?: 0} " + if (n == 1) "rule" else "rules",
                monogram = if (f == RuleFilter.YourSites) topSite else null,
                modifier = rowMotion(motion.fastEffects, motion.defaultPageSpec())
            )
        }
    }
}

/** The dock's Undo for turning every built-in rule off. */
private const val BUILT_INS_OFF_UNDO = "built-in-rules-off"
