package com.sanelink.app.ui.screens

import com.sanelink.app.ui.components.HeaderBar
import com.sanelink.app.ui.components.PageTopBar
import com.sanelink.app.ui.components.cappedSp
import com.sanelink.app.ui.components.rememberCompact
import com.sanelink.app.ui.components.rememberPageGutter
import com.sanelink.app.ui.components.topScrollFade
import com.sanelink.app.ui.components.bringIntoViewClearOf
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.sanelink.app.R
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.core.history.queryNames
import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.core.model.SanitizerResult
import com.sanelink.app.core.sanitizer.CustomRuleDraft
import com.sanelink.app.core.sanitizer.CustomRuleFields
import com.sanelink.app.core.sanitizer.CustomRuleValidator
import com.sanelink.app.core.sanitizer.DomainSwapper
import com.sanelink.app.core.sanitizer.RegexBudget
import com.sanelink.app.core.sanitizer.RegexStoppedException
import com.sanelink.app.core.sanitizer.UrlSanitizer
import com.sanelink.app.ui.components.EditorField
import com.sanelink.app.ui.components.EditorRow
import com.sanelink.app.ui.components.EditorWell
import com.sanelink.app.ui.components.ExpressiveConnectedButtonGroup
import com.sanelink.app.ui.components.ExpressiveDualActionButtonBar
import com.sanelink.app.ui.components.ExpressiveSwitch
import com.sanelink.app.ui.components.FilterPill
import com.sanelink.app.ui.components.KnownFrontends
import com.sanelink.app.ui.components.ListSheetLead
import com.sanelink.app.ui.components.MorphingMonogram
import com.sanelink.app.ui.components.MorphingShape
import com.sanelink.app.ui.components.PressableSurface
import com.sanelink.app.ui.components.RuleRowShell
import com.sanelink.app.ui.components.RuleTestAfterWell
import com.sanelink.app.ui.components.RuleTestBeforeWell
import com.sanelink.app.ui.components.RuleTestUnchangedWell
import com.sanelink.app.ui.components.SectionHead
import com.sanelink.app.ui.components.StringStateListSaver
import com.sanelink.app.ui.components.listSheet
import com.sanelink.app.ui.components.parseDomainSwapInput
import com.sanelink.app.ui.components.rememberSettledKey
import com.sanelink.app.ui.components.trackerNames
import com.sanelink.app.ui.components.withTypedTrackers
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.SaneLinkMotionScheme
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.delayed
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.quickFade
import com.sanelink.app.ui.theme.rememberExitingValue
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.util.clipboardText
import com.sanelink.app.util.formatProviderName
import com.sanelink.app.util.performClickHapticIfEnabled
import com.sanelink.app.util.performConfirmHapticIfEnabled
import com.sanelink.app.util.providerMonogramKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/** The space between the header and the page, where scrolled content fades out. */
private val HeaderGap = 4.dp + HeaderBar.Shift

/** One-tap starting points. Plain domains only; no regex. */
private data class RulePreset(
    val label: String,
    val name: String,
    val website: String,
    val swapTo: String,
    val params: List<String>
)

private val rulePresets = listOf(
    RulePreset("Reddit → Redlib", "Reddit to Redlib", "reddit.com", "redlib.catsarch.com", listOf("share_id", "rdt", "correlation_id")),
    RulePreset("X → FixupX", "X to FixupX", "x.com", "fixupx.com", listOf("s", "t")),
    RulePreset("YouTube → Invidious", "YouTube to Invidious", "youtube.com", "yewtu.be", listOf("si", "feature", "pp")),
    RulePreset("Instagram → InstaFix", "Instagram to InstaFix", "instagram.com", "ddinstagram.com", emptyList()),
)

private const val MODE_SIMPLE = 0
private const val MODE_ADVANCED = 1

/** Longer test links are skipped: a runaway user regex could stall on them. */
private const val MAX_TEST_LINK = 2_000
private const val MAX_SUGGESTIONS = 8

/** How long one live test may run the user's regexes before it says the pattern is too slow. */
private const val TEST_BUDGET_MILLIS = 500L

/** How long the rule must stay saveable before the badge pops for it. */
private const val READY_SETTLE_MILLIS = 350L

/** The fields that can hold focus, for their focus looks. */
private enum class EditorFocus { NAME, SITE, PATTERN, TRACKER, TARGET, FIND, REPLACE, TEST }

/** What the live test shows for the pasted link. */
private sealed interface RulePreview {
    data object NotALink : RulePreview
    data object TooLong : RulePreview
    /** A pattern (this rule's or another's) ran out of time on this link. */
    data object TooSlow : RulePreview
    data class Result(
        val link: String,
        val result: SanitizerResult,
        /** The rule being written matches this link. */
        val covered: Boolean,
        /** Lower-case trackers this rule removes (empty when it doesn't cover the link). */
        val yours: Set<String>,
        /** Query names still in the clean link that the rule doesn't strip yet. */
        val leftover: List<String>
    ) : RulePreview
}

/** For the result's fade-through: only a change of kind fades, a new result of the same kind updates in place. */
private fun RulePreview.kind(): Int = when (this) {
    RulePreview.NotALink -> 0
    RulePreview.TooLong -> 1
    RulePreview.TooSlow -> 6
    is RulePreview.Result -> (if (covered) 2 else 4) + if (result.wasModified) 0 else 1
}

/** A tracker chip's way in and out, and its pop when the same tracker is added again. */
private class ChipMotion(val visible: MutableTransitionState<Boolean>, val delayMillis: Int) {
    val pop = Animatable(1f)
}

/**
 * The custom rule editor: the rule's own card at the top (its name, typed as a headline, and the
 * site it's for, with the badge its row will wear), then a raised sheet of labelled rows for
 * what it does, and a live test that runs the real engine on a pasted link.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditCustomRuleScreen(
    ruleToEdit: CustomRule?,
    onBack: () -> Unit,
    onSave: (CustomRule) -> Unit,
    onPatchBuiltIn: (providerId: String, prefill: PatchPrefill) -> Unit = { _, _ -> }
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val gutter = rememberPageGutter()
    val compact = rememberCompact()
    val repository = SaneLinkApp.instance.repository
    fun click() {
        scope.launch { context.performClickHapticIfEnabled() }
    }

    // What the editor opens with; also what "unsaved edits" are measured against
    val initial = remember(ruleToEdit?.id) { CustomRuleFields.of(ruleToEdit) }
    // New rules and rules made in simple mode open in simple mode; regex rules open in advanced.
    var mode by rememberSaveable(ruleToEdit?.id) { mutableIntStateOf(if (initial.simple) MODE_SIMPLE else MODE_ADVANCED) }
    var name by rememberSaveable(ruleToEdit?.id) { mutableStateOf(initial.name) }
    var website by rememberSaveable(ruleToEdit?.id) { mutableStateOf(initial.website) }
    var swapTo by rememberSaveable(ruleToEdit?.id) { mutableStateOf(initial.swapTo) }
    val params = rememberSaveable(ruleToEdit?.id, saver = StringStateListSaver) {
        mutableStateListOf<String>().apply { addAll(initial.params) }
    }
    // New rules keep SaneLink's built-in cleaning by default; existing rules keep their setting.
    var keepBuiltIn by rememberSaveable(ruleToEdit?.id) { mutableStateOf(initial.keepBuiltIn) }

    // Advanced (regex) fields
    var urlPattern by rememberSaveable(ruleToEdit?.id) { mutableStateOf(initial.urlPattern) }
    var rewritePattern by rememberSaveable(ruleToEdit?.id) { mutableStateOf(initial.rewritePattern) }
    var rewriteReplacement by rememberSaveable(ruleToEdit?.id) { mutableStateOf(initial.rewriteReplacement) }

    // Local only, never counted as an edit. A tracker left in the field is added on Save.
    var testLink by rememberSaveable(ruleToEdit?.id) { mutableStateOf("") }
    var trackerInput by rememberSaveable(ruleToEdit?.id) { mutableStateOf("") }
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    // The built-in rule to patch once discarding is confirmed; null when that just closes the page
    var patchAfterDiscard by rememberSaveable { mutableStateOf<String?>(null) }
    val draftId = rememberSaveable(ruleToEdit?.id) { ruleToEdit?.id ?: UUID.randomUUID().toString() }

    // Tracker chips leave before their tracker is dropped, so the row reflows after the exit
    val chipMotions = remember { HashMap<String, ChipMotion>() }
    fun chipFor(param: String): ChipMotion =
        chipMotions.getOrPut(param.lowercase()) { ChipMotion(MutableTransitionState(true), 0) }
    fun enteringChip(delayMillis: Int) = ChipMotion(MutableTransitionState(false).apply { targetState = true }, delayMillis)
    // A chip on its way out no longer counts
    val liveParams = params.filter { chipMotions[it.lowercase()]?.visible?.targetState != false }
    // What Save and Patch built-in use: a tracker still in the field (not added with +) counts too
    val savedParams = withTypedTrackers(liveParams, trackerInput)

    fun addTrackers(text: String) {
        var entering = 0
        trackerNames(text)
            .forEach { param ->
                val existing = params.firstOrNull { it.equals(param, ignoreCase = true) }
                if (existing == null) {
                    chipMotions[param.lowercase()] = enteringChip(25 * entering++)
                    params.add(param)
                } else {
                    val chip = chipFor(existing)
                    if (!chip.visible.targetState) {
                        chip.visible.targetState = true
                    } else if (!reducedMotion) {
                        scope.launch {
                            chip.pop.animateTo(1.12f, motion.fastSpatial)
                            chip.pop.animateTo(1f, motion.fastSpatial)
                        }
                    }
                }
            }
    }

    fun dropTracker(param: String) {
        params.remove(param)
        if (params.none { it.equals(param, ignoreCase = true) }) chipMotions.remove(param.lowercase())
    }

    val domain = DomainSwapper.normalizeDomain(website)
    val swapInput = parseDomainSwapInput(website, swapTo)

    val clearUrlsData by repository.clearUrlsData.collectAsState()
    var dismissedConflictProvider by rememberSaveable { mutableStateOf<String?>(null) }
    // The providers' patterns compile once per rule set, off the main thread, not per keystroke
    val providerPatterns by produceState<List<ProviderPattern>?>(null, clearUrlsData) {
        value = withContext(Dispatchers.Default) { compileProviderPatterns(clearUrlsData) }
    }
    val isEditing = ruleToEdit != null
    // Only for a new rule: a saved one would stay in place and outrank the patch
    val matchingProvider = remember(isEditing, mode, name, domain, swapInput, urlPattern, providerPatterns, dismissedConflictProvider) {
        if (isEditing) return@remember null
        findMatchingProvider(
            providers = providerPatterns.orEmpty(),
            // The site says more than the automatic name, which also holds the site to open on
            name = name.takeUnless { it == CustomRuleDraft.autoName(domain, swapInput.to.takeIf { swapInput.isValid }) }.orEmpty(),
            sites = if (mode == MODE_SIMPLE) listOfNotNull(domain) else sitesInPattern(urlPattern),
            regexText = if (mode == MODE_ADVANCED) urlPattern else ""
        )?.takeIf { it != dismissedConflictProvider }
    }

    val focusManager = LocalFocusManager.current

    // Validation: broken regexes and empty rules can't be saved
    val urlPatternError = remember(urlPattern) { CustomRuleValidator.regexError(urlPattern) }
    val rewriteError = remember(rewritePattern, rewriteReplacement) {
        CustomRuleValidator.rewriteError(rewritePattern, rewriteReplacement)
    }
    val isNoOpSimpleRule = CustomRuleValidator.isNoOpSimpleRule(keepBuiltIn, savedParams.size, swapInput.isValid)
    // A typed "Open on" that isn't a usable site blocks saving (its field says why) instead of being dropped
    val canSave = when (mode) {
        MODE_SIMPLE -> domain != null && (swapInput.isEmpty || swapInput.isValid) && !isNoOpSimpleRule
        else -> name.isNotBlank() && urlPattern.isNotBlank() && urlPatternError == null && rewriteError == null
    }
    val saveHint = CustomRuleValidator.saveHint(
        simple = mode == MODE_SIMPLE,
        domainValid = domain != null,
        isNoOp = isNoOpSimpleRule,
        name = name,
        pattern = urlPattern,
        patternError = urlPatternError,
        rewriteError = rewriteError,
        swapTyped = !swapInput.isEmpty
    )

    val fields = CustomRuleFields(
        simple = mode == MODE_SIMPLE,
        name = name,
        website = website,
        swapTo = swapTo,
        // A typed tracker counts, so Back asks before dropping it
        params = savedParams,
        keepBuiltIn = keepBuiltIn,
        urlPattern = urlPattern,
        rewritePattern = rewritePattern,
        rewriteReplacement = rewriteReplacement
    )
    val dirty = fields != initial
    val autoName = fields.autoName
    // What the regex form shows; the switch to Simple empties it, but not while it fades out
    val regexFields = rememberExitingValue(fields.takeIf { mode == MODE_ADVANCED })

    // Switches the form, or fills it from a preset (the trackers and the switch belong to both forms)
    fun show(next: CustomRuleFields) {
        mode = if (next.simple) MODE_SIMPLE else MODE_ADVANCED
        name = next.name
        website = next.website
        swapTo = next.swapTo
        urlPattern = next.urlPattern
        rewritePattern = next.rewritePattern
        rewriteReplacement = next.rewriteReplacement
    }

    fun draft(forPreview: Boolean, isEnabled: Boolean, trackers: List<String> = liveParams): CustomRule? = CustomRuleDraft.build(
        simple = mode == MODE_SIMPLE,
        id = draftId,
        name = fields.currentName,
        domain = domain,
        target = swapInput.to.takeIf { swapInput.isValid },
        params = trackers,
        keepBuiltIn = keepBuiltIn,
        urlPattern = urlPattern,
        rewritePattern = rewritePattern,
        rewriteReplacement = rewriteReplacement,
        isEnabled = isEnabled,
        forPreview = forPreview
    )

    // Saved or discarded: the page is on its way out and no longer asks anything
    var leaving by remember { mutableStateOf(false) }
    // Adds what is still typed in the tracker field as chips, as + would
    fun flushTrackerInput() {
        if (trackerInput.isNotBlank()) {
            addTrackers(trackerInput)
            trackerInput = ""
        }
    }
    val onSaveAction: () -> Unit = save@{
        if (!canSave) return@save
        draft(forPreview = false, isEnabled = ruleToEdit?.isEnabled ?: true, trackers = savedParams)?.let { rule ->
            flushTrackerInput()
            leaving = true
            scope.launch { context.performConfirmHapticIfEnabled() }
            onSave(rule)
        }
    }
    val onCancel: () -> Unit = { if (dirty && !leaving) showDiscard = true else onBack() }

    // Live test: the draft (tested as on) among the other saved rules, at the place saving puts it
    val previewDraft = remember(fields, draftId) { draft(forPreview = true, isEnabled = true) }
    val baseSanitizer by repository.sanitizer.collectAsState()
    val savedRules by repository.customRules.collectAsState()
    val preview by produceState<RulePreview?>(null, previewDraft, testLink, baseSanitizer, savedRules) {
        if (testLink.isBlank()) {
            value = null
            return@produceState
        }
        val link = UrlSanitizer.urlsIn(testLink).firstOrNull()
        if (link == null) {
            value = RulePreview.NotALink
            return@produceState
        }
        if (link.length > MAX_TEST_LINK) {
            value = RulePreview.TooLong
            return@produceState
        }
        // The last result stays up while typing; a newer keystroke cancels this run
        delay(150)
        val rules = testRules(savedRules, previewDraft, ruleToEdit?.id)
        value = try {
            // Every user regex runs here, off the main thread, on a budget: a runaway pattern stops
            // when it runs out or when a newer keystroke cancels this run, instead of piling up
            withContext(Dispatchers.Default) {
                val job = coroutineContext.job
                val budget = RegexBudget(TEST_BUDGET_MILLIS, isActive = { job.isActive })
                val (result, trace) = baseSanitizer.withCustomRules(rules).sanitizeSingleUrlTraced(link, budget)
                // The engine says what the rule did, redirect targets and earlier rules' rewrites included
                val covered = previewDraft != null && previewDraft.id in trace.matched
                val stripped = previewDraft?.stripParameters.orEmpty()
                RulePreview.Result(
                    link = link,
                    result = result,
                    covered = covered,
                    yours = if (covered) trace.removedBy(previewDraft.id).map { it.lowercase() }.toSet() else emptySet(),
                    leftover = if (covered) {
                        queryNames(result.cleanText)
                            .filter { n -> stripped.none { it.equals(n, ignoreCase = true) } }
                            .take(MAX_SUGGESTIONS)
                    } else {
                        emptyList()
                    }
                )
            }
        } catch (_: RegexStoppedException) {
            // Called off: the newer run shows its own result
            ensureActive()
            RulePreview.TooSlow
        }
    }

    // The hero badge: the flower until there's a site, then the site's own monogram, keyed as its row keys it
    val heroKey = if (mode == MODE_SIMPLE) {
        domain?.let(::providerMonogramKey)
    } else {
        (previewDraft?.matchDomain ?: fields.currentName.trim().takeIf { it.isNotBlank() })?.let(::providerMonogramKey)
    }
    val heroSettled by rememberSettledKey(heroKey)
    val heroLanded = heroSettled != null
    val heroPop = remember { Animatable(1f) }
    val landingSeen = remember { mutableStateOf(false) }
    LaunchedEffect(heroLanded) {
        if (!landingSeen.value) {
            landingSeen.value = true
            return@LaunchedEffect
        }
        if (heroLanded) click()
    }
    // Ready: the badge pops once, the first time the rule settles into saveable (the Save button
    // enabling says the rest). A rule that opens saveable has nothing to celebrate, and a regex
    // that's valid only between two keystrokes doesn't count.
    var readyCelebrated by rememberSaveable(ruleToEdit?.id) { mutableStateOf(canSave) }
    LaunchedEffect(canSave) {
        if (readyCelebrated || !canSave) return@LaunchedEffect
        delay(READY_SETTLE_MILLIS)
        readyCelebrated = true
        click()
        // Not tied to this effect, so a next keystroke can't leave the badge half-popped
        if (!reducedMotion) {
            scope.launch {
                heroPop.animateTo(1.1f, motion.fastSpatial)
                heroPop.animateTo(1f, motion.fastSpatial)
            }
        }
    }

    var focus by remember { mutableStateOf<EditorFocus?>(null) }
    val requesters = remember { EditorFocus.entries.associateWith { FocusRequester() } }
    fun focusOn(field: EditorFocus): () -> Unit = { requesters.getValue(field).requestFocus() }
    fun onFocus(field: EditorFocus): (Boolean) -> Unit = { has ->
        if (has) focus = field else if (focus == field) focus = null
    }

    // Carries what was typed into the built-in rule's patch editor
    fun patchBuiltIn(providerId: String) {
        leaving = true
        val carried = fields.toSimple()
        flushTrackerInput()
        onPatchBuiltIn(providerId, PatchPrefill(params = carried.params, swapFrom = carried.site, swapTo = carried.target))
    }

    // Unsaved edits ask first (an in-page state: the page itself still closes through PageHost)
    BackHandler(enabled = dirty && !showDiscard && !leaving) { showDiscard = true }
    if (showDiscard) {
        DiscardDialog(
            isEditing = isEditing,
            onDiscard = {
                showDiscard = false
                val providerId = patchAfterDiscard
                if (providerId != null) {
                    patchBuiltIn(providerId)
                } else {
                    leaving = true
                    onBack()
                }
            },
            onKeep = {
                showDiscard = false
                patchAfterDiscard = null
            }
        )
    }

    // Removed chips drop their tracker once their exit has played
    params.toList().forEach { param ->
        key(param) {
            val chip = chipFor(param)
            LaunchedEffect(chip, chip.visible.targetState) {
                if (chip.visible.targetState) return@LaunchedEffect
                withTimeoutOrNull(800) { snapshotFlow { chip.visible.isIdle }.first { it } }
                dropTracker(param)
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = scheme.background,
        topBar = {
            PageTopBar(if (isEditing) "Edit Custom Rule" else "Add Custom Rule")
        },
        bottomBar = {
            ExpressiveDualActionButtonBar(
                primaryText = if (isEditing) "Update rule" else "Save rule",
                secondaryText = "Cancel",
                primaryEnabled = canSave,
                onPrimaryClick = onSaveAction,
                onSecondaryClick = onCancel,
                containerColor = scheme.surfaceContainerHighest,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                tonalElevation = 0.dp
            )
        }
    ) { innerPadding ->
        val scroll = rememberScrollState()
        val overscroll = rememberOverscrollEffect()
        // Where the sheet starts, in the scrolled content; read only while drawing
        var sheetTop by remember { mutableFloatStateOf(Float.NaN) }
        // Bringing a focused field into view keeps it clear of the bar the sheet runs under;
        // the content inside keeps the usual behavior for its own scrollers (text fields, presets)
        val defaultBringIntoView = LocalBringIntoViewSpec.current
        // A little air above the bar too, so the field doesn't sit flush against it
        val barPx = with(density) { (innerPadding.calculateBottomPadding() + 12.dp).toPx() }
        // And below the faded gap under the header
        val gapPx = with(density) { HeaderGap.toPx() }
        val clearOfBar = remember(defaultBringIntoView, barPx, gapPx) { bringIntoViewClearOf(defaultBringIntoView, barPx, gapPx) }
        CompositionLocalProvider(LocalBringIntoViewSpec provides clearOfBar) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // Only the top: the sheet runs on under the bar, so its rounded corners show the sheet
                    .padding(top = innerPadding.calculateTopPadding())
                    // The stretch moves the painted sheet with the content, so its curve never steps
                    .then(if (overscroll != null) Modifier.overscroll(overscroll) else Modifier)
                    // The gap under the header: empty at rest, where content scrolling up fades out
                    .topScrollFade(scheme.background, height = HeaderGap)
                    // Painted in viewport space (before the scroll), so it always reaches the bar
                    .listSheet(top = { sheetTop.takeUnless { it.isNaN() }?.minus(scroll.value) }, color = scheme.surfaceContainerHigh)
                    .verticalScroll(scroll, overscrollEffect = overscroll?.withoutVisualEffect())
                    .imeNestedScroll()
            ) {
                CompositionLocalProvider(LocalBringIntoViewSpec provides defaultBringIntoView) {
                    ExpressiveConnectedButtonGroup(
                        options = listOf("Simple", "Regex"),
                        selectedIndex = mode,
                        onSelect = { selected ->
                            if (selected != mode) {
                                click()
                                show(if (selected == MODE_ADVANCED) fields.toRegex() else fields.toSimple())
                            }
                            focusManager.clearFocus()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = gutter)
                            .padding(top = HeaderGap)
                    )

                    // Presets: only when creating a rule. Picked while the form still equals it.
                    if (!isEditing) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = gutter),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        ) {
                            items(rulePresets, key = { it.label }) { preset ->
                                val matches = mode == MODE_SIMPLE &&
                                    website == preset.website &&
                                    swapTo == preset.swapTo &&
                                    liveParams.map { it.lowercase() }.toSet() == preset.params.map { it.lowercase() }.toSet()
                                FilterPill(
                                    label = preset.label,
                                    count = null,
                                    selected = matches,
                                    onClick = {
                                        show(fields.toSimple().copy(name = preset.name, website = preset.website, swapTo = preset.swapTo))
                                        params.clear()
                                        chipMotions.clear()
                                        preset.params.forEachIndexed { i, p -> chipMotions[p.lowercase()] = enteringChip(25 * i) }
                                        params.addAll(preset.params)
                                        keepBuiltIn = true
                                        dismissedConflictProvider = null
                                        click()
                                    },
                                    spoken = "Start from ${preset.name}",
                                    monogram = preset.website
                                )
                            }
                        }
                    }

                    RuleCard(
                        name = fields.currentName,
                        onNameChange = { name = it.replace("\n", "") },
                        namePlaceholder = when {
                            mode == MODE_ADVANCED -> "Name this rule"
                            else -> autoName?.replace(".", ".​") ?: "New rule"
                        },
                        // The automatic name is only a placeholder, which TalkBack doesn't read
                        nameSpoken = "Rule name" + autoName?.takeIf { name.isEmpty() && mode == MODE_SIMPLE }?.let { ", $it" }.orEmpty(),
                        nameFocused = focus == EditorFocus.NAME,
                        nameRequester = requesters.getValue(EditorFocus.NAME),
                        onNameFocus = onFocus(EditorFocus.NAME),
                        onNameDone = { focusManager.clearFocus() },
                        mode = mode,
                        website = website,
                        onWebsiteChange = { website = it.trim() },
                        websiteError = if (website.isNotBlank() && domain == null) "Enter a website like reddit.com" else null,
                        urlPattern = regexFields?.urlPattern.orEmpty(),
                        onUrlPatternChange = { urlPattern = it.replace("\n", "") },
                        urlPatternError = urlPatternError,
                        focus = focus,
                        requesters = requesters,
                        onFocus = { onFocus(it) },
                        onSiteTap = focusOn(if (mode == MODE_SIMPLE) EditorFocus.SITE else EditorFocus.PATTERN),
                        badge = heroSettled,
                        badgePop = { heroPop.value },
                        hint = saveHint,
                        compact = compact,
                        modifier = Modifier
                            .padding(horizontal = gutter)
                            .padding(top = 16.dp)
                    )

                    // A built-in rule already covers this site: offer to patch it instead
                    // (keeps showing the last match while it collapses)
                    val shownMatch = rememberExitingValue(matchingProvider)
                    AnimatedVisibility(
                        visible = matchingProvider != null,
                        enter = motion.expandIn(reducedMotion),
                        exit = motion.collapseOut(reducedMotion)
                    ) {
                        shownMatch?.let { matchedId ->
                            BuiltInMatchCard(
                                providerName = formatProviderName(matchedId),
                                onPatch = {
                                    if (fields.hasOwnRegex) {
                                        patchAfterDiscard = matchedId
                                        showDiscard = true
                                    } else {
                                        patchBuiltIn(matchedId)
                                    }
                                },
                                onKeep = { dismissedConflictProvider = matchedId },
                                modifier = Modifier
                                    .padding(horizontal = gutter)
                                    .padding(top = 12.dp)
                            )
                        }
                    }

                    Spacer(
                        Modifier
                            .height(20.dp)
                            .onPlaced { sheetTop = it.positionInParent().y + it.size.height }
                    )
                    Spacer(Modifier.height(ListSheetLead))

                    // Trackers
                    SectionHead("Trackers", first = true, gutter = gutter)
                    TrackersGroup(
                        input = trackerInput,
                        onInputChange = { trackerInput = it },
                        onCommit = {
                            if (trackerInput.isNotBlank()) {
                                addTrackers(trackerInput)
                                trackerInput = ""
                                click()
                            }
                        },
                        params = params,
                        chipsShown = liveParams.isNotEmpty(),
                        chipFor = { chipFor(it) },
                        onRemove = { param ->
                            chipFor(param).visible.targetState = false
                            click()
                        },
                        focused = focus == EditorFocus.TRACKER,
                        requester = requesters.getValue(EditorFocus.TRACKER),
                        onFocus = onFocus(EditorFocus.TRACKER),
                        onTap = focusOn(EditorFocus.TRACKER),
                        compact = compact,
                        modifier = Modifier.padding(horizontal = gutter)
                    )

                    // Open on (simple) or Rewrite (regex): swaps with the mode, the sheet itself never moves
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = { motion.fadeThrough(reducedMotion) },
                        label = "openOnOrRewrite"
                    ) { currentMode ->
                        Column(Modifier.fillMaxWidth()) {
                            if (currentMode == MODE_SIMPLE) {
                                SectionHead("Open on", first = false, gutter = gutter)
                                val frontends = domain?.let { KnownFrontends[it] }.orEmpty()
                                OpenOnGroup(
                                    value = swapTo,
                                    onValueChange = { swapTo = it.trim() },
                                    target = swapInput.to,
                                    error = when {
                                        swapTo.isBlank() -> null
                                        swapInput.to == null -> "Enter a website like fixupx.com"
                                        swapInput.to == swapInput.from -> "Pick a different website"
                                        else -> null
                                    },
                                    frontends = frontends,
                                    onPick = { frontend ->
                                        swapTo = if (swapInput.to == frontend) "" else frontend
                                        click()
                                    },
                                    onDone = { focusManager.clearFocus() },
                                    focused = focus == EditorFocus.TARGET,
                                    requester = requesters.getValue(EditorFocus.TARGET),
                                    onFocus = onFocus(EditorFocus.TARGET),
                                    onTap = focusOn(EditorFocus.TARGET),
                                    compact = compact,
                                    modifier = Modifier.padding(horizontal = gutter)
                                )
                            } else {
                                SectionHead("Rewrite", first = false, gutter = gutter)
                                RewriteGroup(
                                    find = regexFields?.rewritePattern.orEmpty(),
                                    onFindChange = { rewritePattern = it.replace("\n", "") },
                                    replace = regexFields?.rewriteReplacement.orEmpty(),
                                    onReplaceChange = { rewriteReplacement = it.replace("\n", "") },
                                    findError = if (rewritePattern.isNotBlank()) rewriteError else null,
                                    replaceError = if (rewritePattern.isBlank()) rewriteError else null,
                                    onDone = { focusManager.clearFocus() },
                                    focus = focus,
                                    requesters = requesters,
                                    onFocus = { onFocus(it) },
                                    compact = compact,
                                    modifier = Modifier.padding(horizontal = gutter)
                                )
                            }
                        }
                    }

                    KeepBuiltInRow(
                        on = keepBuiltIn,
                        compact = compact,
                        onToggle = {
                            keepBuiltIn = !keepBuiltIn
                            click()
                        },
                        modifier = Modifier
                            .padding(horizontal = gutter)
                            .padding(top = 12.dp)
                    )

                    // Try it: the real engine on a pasted link, local only
                    SectionHead("Try it", first = false, gutter = gutter)
                    TryItGroup(
                        link = testLink,
                        onLinkChange = { testLink = it },
                        placeholder = if (mode == MODE_SIMPLE && domain != null) "Paste a $domain link" else "Paste a link",
                        preview = preview,
                        onPaste = {
                            val text = context.clipboardText()
                            if (text.isBlank()) {
                                Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
                            } else {
                                testLink = text.trim()
                                click()
                            }
                        },
                        onClear = { testLink = "" },
                        onAddTracker = { param ->
                            addTrackers(param)
                            click()
                        },
                        onDone = { focusManager.clearFocus() },
                        focused = focus == EditorFocus.TEST,
                        requester = requesters.getValue(EditorFocus.TEST),
                        onFocus = onFocus(EditorFocus.TEST),
                        onTap = focusOn(EditorFocus.TEST),
                        compact = compact,
                        modifier = Modifier.padding(horizontal = gutter)
                    )

                    // Scrolls the last row clear of the bar it now runs under
                    Spacer(Modifier.height(innerPadding.calculateBottomPadding() + 24.dp))
                }
            }
        }
    }
}

/**
 * The rules the live test runs: the saved ones with [draft] in its place (or first, for a new
 * rule, where saving puts it). Without a draft, the rule being edited is left out.
 */
private fun testRules(saved: List<CustomRule>, draft: CustomRule?, editingId: String?): List<CustomRule> {
    if (draft == null) return if (editingId == null) saved else saved.filterNot { it.id == editingId }
    val index = saved.indexOfFirst { it.id == draft.id }
    return if (index >= 0) saved.toMutableList().also { it[index] = draft } else listOf(draft) + saved
}

/**
 * The rule's card, in the color of the "Add custom rule" pill it grows out of: the name typed
 * straight into a headline, the site well (the row being built, at hero size) and a calm hint
 * of what's still missing.
 */
@Composable
private fun RuleCard(
    name: String,
    onNameChange: (String) -> Unit,
    namePlaceholder: String,
    nameSpoken: String,
    nameFocused: Boolean,
    nameRequester: FocusRequester,
    onNameFocus: (Boolean) -> Unit,
    onNameDone: () -> Unit,
    mode: Int,
    website: String,
    onWebsiteChange: (String) -> Unit,
    websiteError: String?,
    urlPattern: String,
    onUrlPatternChange: (String) -> Unit,
    urlPatternError: String?,
    focus: EditorFocus?,
    requesters: Map<EditorFocus, FocusRequester>,
    onFocus: (EditorFocus) -> (Boolean) -> Unit,
    onSiteTap: () -> Unit,
    badge: String?,
    badgePop: () -> Float,
    hint: String?,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(if (compact) 16.dp else 20.dp)) {
            NameHeadline(
                value = name,
                onValueChange = onNameChange,
                placeholder = namePlaceholder,
                spoken = nameSpoken,
                focused = nameFocused,
                requester = nameRequester,
                onFocus = onNameFocus,
                onDone = onNameDone
            )

            val simple = mode == MODE_SIMPLE
            EditorWell(
                focused = focus == EditorFocus.SITE || focus == EditorFocus.PATTERN,
                isError = if (simple) websiteError != null else urlPatternError != null,
                compact = compact,
                onTap = onSiteTap,
                leading = { MorphingMonogram(settled = badge, size = if (compact) 48.dp else 64.dp, pop = badgePop) },
                modifier = Modifier.padding(top = 16.dp)
            ) {
                // The badge sits outside, so it morphs while the field fades through
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = { motion.fadeThrough(reducedMotion) },
                    label = "siteWellMode"
                ) { currentMode ->
                    if (currentMode == MODE_SIMPLE) {
                        EditorField(
                            value = website,
                            onValueChange = onWebsiteChange,
                            label = "Website",
                            placeholder = "reddit.com",
                            focused = focus == EditorFocus.SITE,
                            error = websiteError,
                            focusRequester = requesters.getValue(EditorFocus.SITE),
                            onFocus = onFocus(EditorFocus.SITE),
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = GoogleSansCode,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Next,
                                autoCorrectEnabled = false
                            )
                        )
                    } else {
                        EditorField(
                            value = urlPattern,
                            onValueChange = onUrlPatternChange,
                            label = "Link pattern",
                            placeholder = "^https?://(?:www\\.)?reddit\\.com",
                            focused = focus == EditorFocus.PATTERN,
                            error = urlPatternError,
                            focusRequester = requesters.getValue(EditorFocus.PATTERN),
                            onFocus = onFocus(EditorFocus.PATTERN),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = GoogleSansCode,
                                color = scheme.onSurface
                            ),
                            singleLine = false,
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Next,
                                autoCorrectEnabled = false
                            )
                        )
                    }
                }
            }

            // What's still missing, never red: the Save button enabling says it's ready
            val shownHint = rememberExitingValue(hint)
            AnimatedVisibility(
                visible = hint != null,
                enter = motion.expandIn(reducedMotion),
                exit = motion.collapseOut(reducedMotion)
            ) {
                AnimatedContent(
                    targetState = shownHint.orEmpty(),
                    transitionSpec = { motion.fadeThrough(reducedMotion) },
                    label = "saveHint",
                    modifier = Modifier
                        .padding(top = 12.dp, start = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                ) { text ->
                    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = scheme.onPrimaryContainer)
                }
            }
        }
    }
}

/** The rule's name, typed straight into a display headline (capped at 1.3x, wrapping freely). */
@Composable
private fun NameHeadline(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    spoken: String,
    focused: Boolean,
    requester: FocusRequester,
    onFocus: (Boolean) -> Unit,
    onDone: () -> Unit
) {
    val motion = LocalMotionScheme.current
    val scheme = MaterialTheme.colorScheme
    val keyboardController = LocalSoftwareKeyboardController.current
    val headSize = cappedSp(26f)
    val style = TextStyle(
        fontFamily = DisplayFont,
        fontWeight = FontWeight(900),
        fontSize = headSize,
        lineHeight = 1.15.em,
        letterSpacing = (-0.5).sp,
        color = scheme.onPrimaryContainer
    )
    // The pencil says the headline is editable whenever it isn't being edited
    val editAlpha = animateFloatAsState(if (focused) 0f else 1f, motion.defaultEffects, label = "nameEditIcon")
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures { requester.requestFocus() } }
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = style,
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier
                .weight(1f)
                .focusRequester(requester)
                .onFocusChanged {
                    onFocus(it.isFocused)
                    if (it.isFocused) keyboardController?.show()
                }
                .semantics { contentDescription = spoken },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = style,
                            color = scheme.onPrimaryContainer.copy(alpha = 0.5f),
                            maxLines = 2,
                            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = max(headSize.value, 16f).sp),
                            modifier = Modifier.clearAndSetSemantics { }
                        )
                    }
                    inner()
                }
            }
        )
        Icon(
            painter = painterResource(R.drawable.ic_edit),
            contentDescription = null,
            tint = scheme.onPrimaryContainer.copy(alpha = 0.6f),
            modifier = Modifier
                .padding(start = 8.dp, top = 6.dp)
                .size(20.dp)
                .graphicsLayer { alpha = editAlpha.value }
                .clearAndSetSemantics { }
        )
    }
}

/** A built-in rule already covers this site: patch it (the edits carry over) or keep the custom rule. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuiltInMatchCard(
    providerName: String,
    onPatch: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.secondaryContainer,
        contentColor = scheme.onSecondaryContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                text = "$providerName is already built in",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Patch it to keep its trackers and add yours.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 14.dp)
            ) {
                PressableSurface(
                    onClick = onPatch,
                    color = scheme.secondary,
                    contentColor = scheme.onSecondary,
                    restingCorner = 20,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.Button }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
                    ) {
                        Text("Patch built-in", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(4.dp))
                        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                PressableSurface(
                    onClick = onKeep,
                    color = scheme.surfaceContainerLowest,
                    contentColor = scheme.onSurface,
                    restingCorner = 20,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.Button }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                        Text("Keep custom", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/** Trackers: an add row, then the struck chips of what the rule removes (tap one to remove it). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackersGroup(
    input: String,
    onInputChange: (String) -> Unit,
    onCommit: () -> Unit,
    params: List<String>,
    chipsShown: Boolean,
    chipFor: (String) -> ChipMotion,
    onRemove: (String) -> Unit,
    focused: Boolean,
    requester: FocusRequester,
    onFocus: (Boolean) -> Unit,
    onTap: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    Column(modifier) {
        EditorRow(
            index = 0,
            count = if (chipsShown) 2 else 1,
            focused = focused,
            isError = false,
            compact = compact,
            onTap = onTap,
            trailing = { AddSquare(enabled = input.isNotBlank(), onClick = onCommit) }
        ) {
            EditorField(
                value = input,
                onValueChange = onInputChange,
                label = "Add a tracker",
                placeholder = "share_id",
                focused = focused,
                error = null,
                focusRequester = requester,
                onFocus = onFocus,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = GoogleSansCode,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false
                ),
                // Focus stays in the field, ready for the next one
                keyboardActions = KeyboardActions(onDone = { onCommit() })
            )
        }
        AnimatedVisibility(
            visible = chipsShown,
            enter = motion.expandIn(reducedMotion),
            exit = motion.collapseOut(reducedMotion)
        ) {
            EditorRow(
                index = 1,
                count = 2,
                focused = false,
                isError = false,
                compact = compact,
                onTap = null,
                modifier = Modifier.padding(top = 3.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    params.forEach { param ->
                        key(param) {
                            RemovableTrackerChip(name = param, chip = chipFor(param), onRemove = { onRemove(param) })
                        }
                    }
                }
            }
        }
    }
}

/** A tracker the rule removes: struck, in the tracker color. Tap removes it once its exit has played. */
@Composable
private fun RemovableTrackerChip(name: String, chip: ChipMotion, onRemove: () -> Unit) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    AnimatedVisibility(
        visibleState = chip.visible,
        enter = if (reducedMotion) {
            fadeIn(motion.fastEffects)
        } else {
            scaleIn(motion.fastSpatialSpec<Float>().delayed(chip.delayMillis), initialScale = 0.8f) +
                fadeIn(motion.fastEffects.delayed(chip.delayMillis))
        },
        exit = if (reducedMotion) {
            fadeOut(motion.fastEffects)
        } else {
            scaleOut(motion.fastSpatialSpec(), targetScale = 0.8f) + fadeOut(motion.fastEffects)
        }
    ) {
        Surface(
            onClick = onRemove,
            shape = CircleShape,
            color = scheme.tertiaryContainer,
            contentColor = scheme.onTertiaryContainer,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    scaleX = chip.pop.value
                    scaleY = chip.pop.value
                }
                .semantics {
                    role = Role.Button
                    contentDescription = "Remove $name"
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                    .clearAndSetSemantics { }
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.LineThrough),
                    fontFamily = GoogleSansCode,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(4.dp))
                Icon(painterResource(R.drawable.ic_close), contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** The tracker add button: tertiary while there's something to add. */
@Composable
private fun AddSquare(enabled: Boolean, onClick: () -> Unit) {
    val motion = LocalMotionScheme.current
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (enabled) scheme.tertiary else scheme.surfaceContainerHighest, motion.defaultColorEffects, label = "addContainer"
    )
    val content by animateColorAsState(
        if (enabled) scheme.onTertiary else scheme.onSurfaceVariant.copy(alpha = 0.38f), motion.defaultColorEffects, label = "addContent"
    )
    PressableSurface(
        onClick = { if (enabled) onClick() },
        color = container,
        contentColor = content,
        restingCorner = 16,
        modifier = Modifier
            .size(48.dp)
            .semantics {
                role = Role.Button
                contentDescription = "Add tracker"
                if (!enabled) disabled()
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(22.dp))
        }
    }
}

/** Open on: the site to open links on (its monogram leading), and the known frontends as pills. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenOnGroup(
    value: String,
    onValueChange: (String) -> Unit,
    target: String?,
    error: String?,
    frontends: List<String>,
    onPick: (String) -> Unit,
    onDone: () -> Unit,
    focused: Boolean,
    requester: FocusRequester,
    onFocus: (Boolean) -> Unit,
    onTap: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val targetSettled by rememberSettledKey(target)
    Column(modifier) {
        EditorRow(
            index = 0,
            count = if (frontends.isNotEmpty()) 2 else 1,
            focused = focused,
            isError = error != null,
            compact = compact,
            onTap = onTap,
            leading = { MorphingMonogram(settled = targetSettled, size = if (compact) 40.dp else 48.dp) },
            trailing = if (value.isNotEmpty()) {
                {
                    IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(48.dp)) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear site to open on", modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                null
            },
            trailingGap = 4.dp
        ) {
            EditorField(
                value = value,
                onValueChange = onValueChange,
                label = "Open links on",
                placeholder = frontends.firstOrNull() ?: "fixupx.com",
                focused = focused,
                error = error,
                focusRequester = requester,
                onFocus = onFocus,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = GoogleSansCode,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false
                ),
                keyboardActions = KeyboardActions(onDone = { onDone() })
            )
        }
        val shownFrontends = rememberExitingValue(frontends.takeIf { it.isNotEmpty() }).orEmpty()
        AnimatedVisibility(
            visible = frontends.isNotEmpty(),
            enter = motion.expandIn(reducedMotion),
            exit = motion.collapseOut(reducedMotion)
        ) {
            EditorRow(
                index = 1,
                count = 2,
                focused = false,
                isError = false,
                compact = compact,
                onTap = null,
                modifier = Modifier.padding(top = 3.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    shownFrontends.forEach { frontend ->
                        FilterPill(
                            label = frontend,
                            count = null,
                            selected = target == frontend,
                            onClick = { onPick(frontend) },
                            spoken = "Open on $frontend",
                            monogram = frontend
                        )
                    }
                }
            }
        }
    }
}

/** Rewrite (regex mode): what to find in a link and what to put in its place. */
@Composable
private fun RewriteGroup(
    find: String,
    onFindChange: (String) -> Unit,
    replace: String,
    onReplaceChange: (String) -> Unit,
    findError: String?,
    replaceError: String?,
    onDone: () -> Unit,
    focus: EditorFocus?,
    requesters: Map<EditorFocus, FocusRequester>,
    onFocus: (EditorFocus) -> (Boolean) -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val codeStyle = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = GoogleSansCode,
        color = MaterialTheme.colorScheme.onSurface
    )
    Column(modifier) {
        EditorRow(
            index = 0,
            count = 2,
            focused = focus == EditorFocus.FIND,
            isError = findError != null,
            compact = compact,
            onTap = { requesters.getValue(EditorFocus.FIND).requestFocus() }
        ) {
            EditorField(
                value = find,
                onValueChange = onFindChange,
                label = "Find",
                placeholder = "^https?://(?:www\\.)?reddit\\.com/(.*)",
                focused = focus == EditorFocus.FIND,
                error = findError,
                focusRequester = requesters.getValue(EditorFocus.FIND),
                onFocus = onFocus(EditorFocus.FIND),
                textStyle = codeStyle,
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next, autoCorrectEnabled = false)
            )
        }
        EditorRow(
            index = 1,
            count = 2,
            focused = focus == EditorFocus.REPLACE,
            isError = replaceError != null,
            compact = compact,
            onTap = { requesters.getValue(EditorFocus.REPLACE).requestFocus() },
            modifier = Modifier.padding(top = 3.dp)
        ) {
            EditorField(
                value = replace,
                onValueChange = onReplaceChange,
                label = "Replace with",
                placeholder = "https://redlib.catsarch.com/$1",
                focused = focus == EditorFocus.REPLACE,
                error = replaceError,
                focusRequester = requesters.getValue(EditorFocus.REPLACE),
                onFocus = onFocus(EditorFocus.REPLACE),
                textStyle = codeStyle,
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onDone = { onDone() })
            )
        }
    }
}

/** Keep built-in cleaning: one row that is the switch, its shape the master row's (on and off). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KeepBuiltInRow(on: Boolean, compact: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shapeColor by animateColorAsState(
        if (on) scheme.primaryContainer else scheme.surfaceContainerHighest, motion.defaultColorEffects, label = "keepShape"
    )
    val iconColor by animateColorAsState(
        if (on) scheme.onPrimaryContainer else scheme.onSurfaceVariant, motion.defaultColorEffects, label = "keepIcon"
    )
    RuleRowShell(
        index = 0,
        count = 1,
        off = remember { mutableFloatStateOf(0f) },
        interaction = interaction,
        action = Modifier
            .toggleable(value = on, interactionSource = interaction, indication = ripple(), role = Role.Switch) { onToggle() }
            .semantics {
                contentDescription = "Keep built-in cleaning"
                stateDescription = if (on) "On" else "Off"
            }
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 12.dp else 14.dp),
        modifier = modifier
    ) {
        MorphingShape(
            shape = if (on) MaterialShapes.Cookie12Sided else MaterialShapes.Boom,
            color = shapeColor,
            modifier = Modifier
                .size(if (compact) 40.dp else 48.dp)
                .clearAndSetSemantics { },
            turnDegrees = 60f
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_shield),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
        Column(
            Modifier
                .weight(1f)
                .clearAndSetSemantics { }
        ) {
            Text(
                text = "Keep built-in cleaning",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface
            )
            AnimatedContent(
                targetState = on,
                transitionSpec = { motion.fadeThrough(reducedMotion) },
                label = "keepSubline"
            ) { isOn ->
                Text(
                    text = if (isOn) "Built-in rules still clean these links" else "Only this rule cleans these links",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        ExpressiveSwitch(checked = on, onCheckedChange = null, modifier = Modifier.clearAndSetSemantics { })
    }
}

/** Try it: a pasted link and what the draft (with the other saved rules) does to it. */
@Composable
private fun TryItGroup(
    link: String,
    onLinkChange: (String) -> Unit,
    placeholder: String,
    preview: RulePreview?,
    onPaste: () -> Unit,
    onClear: () -> Unit,
    onAddTracker: (String) -> Unit,
    onDone: () -> Unit,
    focused: Boolean,
    requester: FocusRequester,
    onFocus: (Boolean) -> Unit,
    onTap: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val showResult = link.isNotBlank() && preview != null
    Column(modifier) {
        EditorRow(
            index = 0,
            count = if (showResult) 2 else 1,
            focused = focused,
            isError = false,
            compact = compact,
            onTap = onTap,
            trailing = { PasteOrClear(filled = link.isNotEmpty(), onPaste = onPaste, onClear = onClear) }
        ) {
            EditorField(
                value = link,
                onValueChange = onLinkChange,
                label = "Test link",
                placeholder = placeholder,
                focused = focused,
                error = null,
                focusRequester = requester,
                onFocus = onFocus,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = GoogleSansCode,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                singleLine = false,
                maxLines = 3,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                    autoCorrectEnabled = false
                ),
                keyboardActions = KeyboardActions(onDone = { onDone() })
            )
        }
        val shownPreview = rememberExitingValue(preview)
        AnimatedVisibility(
            visible = showResult,
            enter = motion.expandIn(reducedMotion),
            exit = motion.collapseOut(reducedMotion)
        ) {
            EditorRow(
                index = 1,
                count = 2,
                focused = false,
                isError = false,
                compact = compact,
                onTap = null,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.padding(top = 3.dp)
            ) {
                shownPreview?.let { TestResult(preview = it, onAddTracker = onAddTracker, motion = motion, reducedMotion = reducedMotion) }
            }
        }
    }
}

/** The paste / clear square of the test link: paste while empty, clear once filled. */
@Composable
private fun PasteOrClear(filled: Boolean, onPaste: () -> Unit, onClear: () -> Unit) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    PressableSurface(
        onClick = { if (filled) onClear() else onPaste() },
        color = scheme.surfaceContainerHighest,
        contentColor = scheme.onSurfaceVariant,
        restingCorner = 16,
        modifier = Modifier
            .size(48.dp)
            .semantics {
                role = Role.Button
                contentDescription = if (filled) "Clear link" else "Paste link"
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = filled,
                transitionSpec = {
                    if (reducedMotion) {
                        motion.quickFade()
                    } else {
                        (scaleIn(motion.fastSpatialSpec(), initialScale = 0.6f) + fadeIn(motion.fastEffects)) togetherWith
                            fadeOut(motion.fastEffects)
                    }
                },
                label = "pasteOrClear"
            ) { isFilled ->
                Icon(
                    painter = painterResource(if (isFilled) R.drawable.ic_close else R.drawable.ic_content_copy),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/** What the live test found: the Before and After wells, or why there's nothing to show. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TestResult(
    preview: RulePreview,
    onAddTracker: (String) -> Unit,
    motion: SaneLinkMotionScheme,
    reducedMotion: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = preview,
        contentKey = { it.kind() },
        transitionSpec = { motion.fadeThrough(reducedMotion) },
        label = "testResult",
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) { shown ->
        Column(Modifier.fillMaxWidth()) {
            when (shown) {
                RulePreview.NotALink -> Text(
                    text = "Paste a full link, like https://…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
                RulePreview.TooLong -> Text(
                    text = "This link is too long to test",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
                RulePreview.TooSlow -> Text(
                    text = "This pattern is too slow to test on this link",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
                is RulePreview.Result -> {
                    if (!shown.covered) {
                        Text(
                            text = "This rule doesn't cover this link",
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    if (shown.result.wasModified) {
                        RuleTestBeforeWell(
                            original = shown.link,
                            clean = shown.result.cleanText,
                            removed = shown.result.removedParameters,
                            yours = shown.yours
                        )
                        Spacer(Modifier.height(2.dp))
                        RuleTestAfterWell(clean = shown.result.cleanText)
                    } else {
                        RuleTestUnchangedWell(link = shown.link)
                    }
                    if (shown.leftover.isNotEmpty()) {
                        Text(
                            text = "Still in the link",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            shown.leftover.forEach { param ->
                                key(param) {
                                    val visible = remember { MutableTransitionState(true) }
                                    AnimatedVisibility(
                                        visibleState = visible,
                                        enter = fadeIn(motion.fastEffects),
                                        exit = if (reducedMotion) {
                                            fadeOut(motion.fastEffects)
                                        } else {
                                            scaleOut(motion.fastSpatialSpec(), targetScale = 0.8f) + fadeOut(motion.fastEffects)
                                        }
                                    ) {
                                        AddTrackerChip(name = param) {
                                            visible.targetState = false
                                            onAddTracker(param)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A query name still in the clean link: one tap strips it too. */
@Composable
private fun AddTrackerChip(name: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = scheme.surfaceContainerHighest,
        contentColor = scheme.onSurface,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics {
                role = Role.Button
                contentDescription = "Strip $name"
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
                .clearAndSetSemantics { }
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = GoogleSansCode,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

/** Unsaved edits: discard them, or keep editing. The only place this page uses the error color. */
@Composable
private fun DiscardDialog(isEditing: Boolean, onDiscard: () -> Unit, onKeep: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(if (isEditing) "Discard changes?" else "Discard this rule?", fontWeight = FontWeight.Bold) },
        confirmButton = {
            TextButton(
                onClick = onDiscard,
                colors = ButtonDefaults.textButtonColors(contentColor = scheme.error)
            ) { Text("Discard", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onKeep) { Text("Keep editing") } },
        shape = RoundedCornerShape(32.dp),
        containerColor = scheme.surfaceContainer
    )
}

/** A built-in provider the editor may suggest patching, with its pattern compiled once. */
internal class ProviderPattern(val id: String, val lowerId: String, val regex: Regex?)

/** The providers [findMatchingProvider] looks at, in order. Catch-all providers are never suggested. */
internal fun compileProviderPatterns(clearUrlsData: ClearUrlsData): List<ProviderPattern> =
    clearUrlsData.providers.entries
        .filterNot { (id, rule) -> id.equals("globalRules", ignoreCase = true) || rule.urlPattern == ".*" }
        .map { (id, rule) ->
            ProviderPattern(
                id = id,
                lowerId = id.lowercase(),
                regex = rule.urlPattern.takeIf { it.isNotBlank() }
                    ?.let { runCatching { Regex(it, RegexOption.IGNORE_CASE) }.getOrNull() }
            )
        }

private val EscapedLetter = Regex("\\\\[a-z]")
private val NameChoice = Regex("\\((?:\\?:)?([a-z0-9-]+(?:\\|[a-z0-9-]+)+)\\)((?:\\.[a-z]{2,})+)")
private val SiteInPattern = Regex("(?<![a-z0-9-])(?:[a-z0-9-]+\\.)+[a-z]{2,}(?![a-z0-9-])")

/** A link pattern as plain words: `\.` is a dot, other escapes (`\Q`, `\b`) are spaces. */
private fun plainPattern(pattern: String): String =
    pattern.lowercase().replace("\\.", ".").replace("\\/", "/").replace("\\-", "-").replace(EscapedLetter, " ")

/** The sites a link pattern names: `^https?://(?:www\.)?(?:twitter|x)\.com` → twitter.com, x.com. */
internal fun sitesInPattern(pattern: String): List<String> {
    val spelledOut = plainPattern(pattern).replace(NameChoice) { choice ->
        choice.groupValues[1].split('|').joinToString(" ") { it + choice.groupValues[2] }
    }
    return SiteInPattern.findAll(spelledOut).mapNotNull { DomainSwapper.normalizeDomain(it.value) }.distinct().toList()
}

/** Whether [word] stands in this text on its own, not inside a longer name ("bing" in "climbing"). */
private fun String.hasWord(word: String): Boolean {
    fun partOfName(c: Char?) = c != null && (c.isLetterOrDigit() || c == '-')
    var at = indexOf(word)
    while (at >= 0) {
        if (!partOfName(getOrNull(at - 1)) && !partOfName(getOrNull(at + word.length))) return true
        at = indexOf(word, at + 1)
    }
    return false
}

/**
 * Finds a built-in provider that already covers what the user is creating: by name, by testing
 * the provider's pattern against the rule's [sites], or by its id standing in the user's regex
 * (advanced mode). An id as short as "x" says nothing on its own: only its site counts.
 */
internal fun findMatchingProvider(
    providers: List<ProviderPattern>,
    name: String,
    sites: List<String>,
    regexText: String
): String? {
    val cleanName = name.trim().lowercase()
    val cleanRegex = plainPattern(regexText.trim())
    if (cleanName.isBlank() && sites.isEmpty() && cleanRegex.isBlank()) return null
    val probeUrls = sites.flatMap { listOf("https://$it/", "https://www.$it/") }

    return providers.firstOrNull { provider ->
        val pId = provider.lowerId
        val providerRegex = provider.regex
        (cleanName.isNotBlank() && (cleanName == pId || (pId.length >= 3 && cleanName.contains(pId)))) ||
            (providerRegex != null && (probeUrls.any { providerRegex.containsMatchIn(it) } || providerRegex.containsMatchIn(regexText))) ||
            (pId.length >= 3 && cleanRegex.hasWord(pId))
    }?.id
}

