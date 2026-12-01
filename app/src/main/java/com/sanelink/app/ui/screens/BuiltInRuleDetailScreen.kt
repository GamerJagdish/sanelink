package com.sanelink.app.ui.screens

import com.sanelink.app.ui.components.HeaderBar
import com.sanelink.app.ui.components.topScrollFade
import com.sanelink.app.ui.components.bringIntoViewClearOf
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.core.history.RecentLink
import com.sanelink.app.core.model.ClearUrlsData
import com.sanelink.app.core.model.DomainSwap
import com.sanelink.app.core.model.ProviderRule
import com.sanelink.app.core.model.SanitizerResult
import com.sanelink.app.core.model.UserPatch
import com.sanelink.app.core.sanitizer.DomainSwapper
import com.sanelink.app.core.sanitizer.ProviderMatcher
import com.sanelink.app.core.sanitizer.UrlSanitizer
import com.sanelink.app.core.sanitizer.ruleSampleUrl
import com.sanelink.app.ui.components.AddDecision
import com.sanelink.app.ui.components.AddFeedback
import com.sanelink.app.ui.components.AddTrackerField
import com.sanelink.app.ui.components.AddedChip
import com.sanelink.app.ui.components.AfterResultWell
import com.sanelink.app.ui.components.AutoFitTitleText
import com.sanelink.app.ui.components.CoveredLink
import com.sanelink.app.ui.components.DomainSwapEditor
import com.sanelink.app.ui.components.EditableBeforeWell
import com.sanelink.app.ui.components.ExpressiveDualActionButtonBar
import com.sanelink.app.ui.components.ExpressiveSingleActionButtonBar
import com.sanelink.app.ui.components.GLOBAL_RULES_ID
import com.sanelink.app.ui.components.HowItWorksRows
import com.sanelink.app.ui.components.KeepChip
import com.sanelink.app.ui.components.ListSheetLead
import com.sanelink.app.ui.components.LocalBottomBarHeight
import com.sanelink.app.ui.components.ResetRuleRow
import com.sanelink.app.ui.components.RuleMasthead
import com.sanelink.app.ui.components.RuleOuterCorner
import com.sanelink.app.ui.components.RuleSheetHead
import com.sanelink.app.ui.components.RulesNoMatches
import com.sanelink.app.ui.components.SamplePills
import com.sanelink.app.ui.components.StringStateListSaver
import com.sanelink.app.ui.components.TrackerBlock
import com.sanelink.app.ui.components.buildEntries
import com.sanelink.app.ui.components.chipsWithLeaving
import com.sanelink.app.ui.components.decideAdd
import com.sanelink.app.ui.components.listSheet
import com.sanelink.app.ui.components.parseDomainSwapInput
import com.sanelink.app.ui.components.pastedSample
import com.sanelink.app.ui.components.patchDiff
import com.sanelink.app.ui.components.rememberOff
import com.sanelink.app.ui.components.ruleProvenance
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.pageTransition
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.ui.theme.titleSwapTransition
import com.sanelink.app.util.performClickHapticIfEnabled
import com.sanelink.app.util.performConfirmHapticIfEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The space between the header and the masthead, where scrolled content fades out. */
private val HeaderGap = HeaderBar.Shift

/**
 * Values carried over from the custom rule editor when the user chooses to patch the matching
 * built-in rule instead, so nothing they typed is lost.
 */
data class PatchPrefill(
    val params: List<String> = emptyList(),
    val swapFrom: String? = null,
    val swapTo: String? = null
) {
    val hasContent: Boolean get() = params.isNotEmpty() || !swapTo.isNullOrBlank()
}

/** Keeps a carried-over [PatchPrefill] across rotation. */
val PatchPrefillSaver: Saver<PatchPrefill?, Any> = Saver(
    save = { prefill ->
        prefill?.let { arrayListOf(ArrayList(it.params), it.swapFrom.orEmpty(), it.swapTo.orEmpty()) } ?: arrayListOf<Any>()
    },
    restore = { saved ->
        val list = saved as List<*>
        if (list.isEmpty()) {
            null
        } else {
            PatchPrefill(
                params = (list[0] as List<*>).map { it as String },
                swapFrom = (list[1] as String).ifEmpty { null },
                swapTo = (list[2] as String).ifEmpty { null }
            )
        }
    }
)

/** How many of your recent links are scanned for ones this rule covers. */
private const val CoveredScanLimit = 500

/** Covered links offered as samples. */
private const val CoveredShown = 4

/**
 * A built-in rule, opened from its Rules row: the row's monogram, name and switch as a
 * masthead, then a raised sheet to try the rule on your own links, see its trackers and how it
 * works. "Edit rule" keeps the masthead and Try it in place and turns the lower part into keep
 * toggles, an add field and an "open on another site" editor; the links above update live.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BuiltInRuleDetailScreen(
    providerId: String,
    initialPatchMode: Boolean = false,
    prefill: PatchPrefill? = null,
    onClose: () -> Unit,
    onSavePatch: (UserPatch) -> Unit,
    onResetPatch: () -> Unit
) {
    val app = SaneLinkApp.instance
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scheme = MaterialTheme.colorScheme
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val gutter = if (configuration.screenWidthDp < 340) 16.dp else 20.dp
    val compact = configuration.screenWidthDp < 360 || density.fontScale > 1.3f

    val clearUrlsData by app.repository.clearUrlsData.collectAsState()
    val disabledProviderIds by app.repository.disabledProviderIds.collectAsState()
    val bundledPatchedProviderIds by app.repository.bundledPatchedProviderIds.collectAsState()
    val userPatchedProviderIds by app.repository.userPatchedProviderIds.collectAsState()

    val rule = clearUrlsData.providers[providerId] ?: ProviderRule()
    val isProviderActive = !disabledProviderIds.contains(providerId)
    val isBundled = bundledPatchedProviderIds.contains(providerId)
    val isUser = userPatchedProviderIds.contains(providerId)
    val everySite = providerId == GLOBAL_RULES_ID
    // Only once the rules have loaded, or every page would flash "Rule not found" on a cold start
    val missing = clearUrlsData.providers.isNotEmpty() && providerId !in clearUrlsData.providers
    // Worked out exactly as its Rules row does
    val entry = remember(providerId, rule, isBundled, isUser) {
        buildEntries(
            ClearUrlsData(mapOf(providerId to rule)),
            if (isBundled) setOf(providerId) else emptySet(),
            if (isUser) setOf(providerId) else emptySet()
        ).first()
    }

    var isPatchMode by rememberSaveable { mutableStateOf(initialPatchMode) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var savedPulse by remember { mutableIntStateOf(0) }

    // The switch flips at once; the saved state catches up
    var pendingOn by remember { mutableStateOf<Boolean?>(null) }
    var toggleWrites by remember { mutableIntStateOf(0) }
    LaunchedEffect(disabledProviderIds) {
        if (pendingOn == !disabledProviderIds.contains(providerId)) pendingOn = null
    }
    val on = pendingOn ?: isProviderActive
    fun toggle(enable: Boolean, haptic: Boolean = true) {
        pendingOn = enable
        val token = ++toggleWrites
        if (haptic) scope.launch { context.performClickHapticIfEnabled() }
        scope.launch {
            try {
                app.repository.toggleProvider(providerId, enable)
                withTimeoutOrNull(1_000) { app.repository.disabledProviderIds.first { (providerId !in it) == enable } }
            } finally {
                if (toggleWrites == token) pendingOn = null
            }
        }
    }

    // Patch Customization State. Keyed on the rules too, so a saved patch is the new baseline.
    val userPatch = remember(providerId, userPatchedProviderIds, clearUrlsData) { app.repository.getUserPatch(providerId) }
    // Edit against the rule without the user's patch, so kept parameters stay listed and can be re-enabled.
    val unpatchedRule = remember(providerId, clearUrlsData) { app.repository.builtInRule(providerId) ?: rule }
    val baseRules = remember(unpatchedRule) { (unpatchedRule.rules + unpatchedRule.referralMarketing).distinct() }
    // What the custom rule editor carried over is pending until it is saved, cancelled or reset.
    // Only read inside the lists' init blocks, never a key, so clearing it on Save doesn't reset
    // the lists from the old patch before the saved one lands.
    var prefillPending by rememberSaveable { mutableStateOf(prefill?.hasContent == true) }
    val pendingPrefill = prefill?.takeIf { prefillPending }
    val removedRules = rememberSaveable(userPatch, prefill, saver = StringStateListSaver) {
        mutableStateListOf<String>().apply {
            userPatch?.removedRules?.let { addAll(it) }
            // A carried-over parameter the user had marked "Kept" should be stripped again.
            pendingPrefill?.params?.forEach { p -> removeAll { it.equals(p, ignoreCase = true) } }
        }
    }
    val addedRules = rememberSaveable(userPatch, prefill, saver = StringStateListSaver) {
        mutableStateListOf<String>().apply {
            userPatch?.addedRules?.let { addAll(it) }
            pendingPrefill?.params
                ?.filter { p ->
                    baseRules.none { it.equals(p, ignoreCase = true) } &&
                        none { it.equals(p, ignoreCase = true) }
                }
                ?.let { addAll(it) }
        }
    }
    var newParamInput by rememberSaveable { mutableStateOf("") }

    // Frontend swap ("open on a different site"), plain domains only
    val defaultSwapFrom = remember(rule, providerId) {
        DomainSwapper.guessDomain(rule.urlPattern, providerId).orEmpty()
    }
    var swapFromText by rememberSaveable(userPatch, defaultSwapFrom, prefill) {
        mutableStateOf(
            pendingPrefill?.swapFrom?.takeIf { !pendingPrefill.swapTo.isNullOrBlank() }
                ?: userPatch?.frontendSwaps?.firstOrNull()?.from
                ?: defaultSwapFrom
        )
    }
    var swapToText by rememberSaveable(userPatch, prefill) {
        mutableStateOf(
            pendingPrefill?.swapTo?.takeIf { it.isNotBlank() }
                ?: userPatch?.frontendSwaps?.firstOrNull()?.to.orEmpty()
        )
    }
    val swapInput = parseDomainSwapInput(swapFromText, swapToText)
    val draftSwap = if (swapInput.isValid) DomainSwap(swapInput.from!!, swapInput.to!!) else null

    // Leaving patch mode without saving (Cancel or system back) discards the edits
    val discardPatchEdits = {
        removedRules.clear()
        userPatch?.removedRules?.let { removedRules.addAll(it) }
        addedRules.clear()
        userPatch?.addedRules?.let { addedRules.addAll(it) }
        swapFromText = userPatch?.frontendSwaps?.firstOrNull()?.from ?: defaultSwapFrom
        swapToText = userPatch?.frontendSwaps?.firstOrNull()?.to.orEmpty()
        newParamInput = ""
        prefillPending = false
        focusManager.clearFocus()
        keyboardController?.hide()
        isPatchMode = false
    }

    // Back leaves patch mode first; otherwise the page host closes the page (predictive back)
    BackHandler(enabled = isPatchMode) { discardPatchEdits() }

    val activePatchParams = remember(baseRules, removedRules.toList(), addedRules.toList()) {
        (baseRules.filterNot { removedRules.contains(it) } + addedRules).distinct()
    }

    // ---- Try it: your own links this rule covers, or its example ----
    val recent: List<RecentLink>? by app.preferences.recentLinks.collectAsState(initial = null)
    val links by produceState<List<CoveredLink>?>(null, recent, providerId, rule.urlPattern, rule.exceptions) {
        val all = recent ?: return@produceState
        val matchRule = rule
        value = withContext(Dispatchers.Default) {
            val matcher = ProviderMatcher.from(providerId, matchRule) ?: return@withContext emptyList()
            all.asSequence()
                .take(CoveredScanLimit)
                .mapNotNull { r -> UrlSanitizer.urlsIn(r.original).firstOrNull(matcher::appliesTo)?.let { CoveredLink(r, it) } }
                .distinctBy { it.url }
                .take(CoveredShown)
                .toList()
        }
    }
    // From the unpatched rule, so saving a patch doesn't change the example under you
    val example = remember(providerId, unpatchedRule) { ruleSampleUrl(providerId, unpatchedRule) }
    var userSample by rememberSaveable(providerId) { mutableStateOf<String?>(null) }
    val coveredLinks = links
    // Nothing until the links are known, so the example never flashes before your own link
    val sample = userSample ?: coveredLinks?.firstOrNull()?.url ?: (if (coveredLinks == null) null else example)

    // The field mirrors the sample. Only values it didn't send (a pill, Paste) move the cursor.
    var fieldValue by remember { mutableStateOf(TextFieldValue(sample.orEmpty(), TextRange(sample.orEmpty().length))) }
    var lastReportedText by remember { mutableStateOf(sample.orEmpty()) }
    LaunchedEffect(sample) {
        val s = sample.orEmpty()
        if (s != lastReportedText) {
            lastReportedText = s
            fieldValue = TextFieldValue(text = s, selection = TextRange(s.length))
        }
    }

    // ---- Preview engines: built off the main thread, never per keystroke ----
    val viewEngine by app.repository.sanitizer.collectAsState()
    val customRules by app.repository.customRules.collectAsState()
    val draftEngine by produceState<UrlSanitizer?>(
        null, isPatchMode, activePatchParams, draftSwap, clearUrlsData, unpatchedRule, customRules, disabledProviderIds
    ) {
        if (!isPatchMode) {
            value = null
            return@produceState
        }
        val params = activePatchParams
        val kept = removedRules.toList()
        val swaps = listOfNotNull(draftSwap)
        val base = unpatchedRule
        val providers = clearUrlsData.providers
        val customs = customRules
        // Previewing your edits turns this rule on; every other one stays as you set it
        val disabled = disabledProviderIds - providerId
        // The old engine stays in place while the new one builds, so the wells never blink
        value = withContext(Dispatchers.Default) {
            // Preview with the live engine's inputs: this provider's rule replaced by the edited one.
            val edited = base.copy(
                rules = params,
                referralMarketing = emptyList(),
                frontendSwaps = swaps + base.frontendSwaps,
                keptParams = kept
            )
            UrlSanitizer(ClearUrlsData(providers + (providerId to edited)), customs, disabled)
        }
    }
    val engine = if (isPatchMode) draftEngine else viewEngine
    val result by produceState<Pair<String, SanitizerResult>?>(null, sample, engine) {
        val s = sample
        if (s.isNullOrBlank()) {
            value = null
            return@produceState
        }
        val e = engine ?: return@produceState
        value = s to withContext(Dispatchers.Default) { e.sanitizeSingleUrl(s) }
    }
    val current = result?.second
    val hasSample = !sample.isNullOrBlank()
    val modified = hasSample && current?.wasModified == true
    val removedCount = if (hasSample) current?.removedParameters?.count { !it.startsWith("redirect:") } ?: 0 else 0
    val draftDiffers = addedRules.isNotEmpty() || removedRules.isNotEmpty() || draftSwap != null
    val afterLabel = when {
        !modified -> "Already sane"
        isPatchMode && draftDiffers -> "With your edits"
        else -> "Clean link"
    }
    val clean = if (hasSample) current?.cleanText else null

    // ---- Masthead line ----
    val addedCount = addedRules.count { a -> baseRules.none { it.equals(a, ignoreCase = true) } }
    val keptCount = removedRules.count { it in baseRules }
    val fromCustom = prefillPending
    val diff = remember(fromCustom, addedCount, keptCount, draftSwap, scheme) {
        patchDiff(fromCustom, addedCount, keptCount, draftSwap?.to, scheme)
    }
    val provenance = remember(isBundled, isUser, scheme) { ruleProvenance(isBundled, isUser, scheme) }
    val subline = when {
        missing -> null
        isPatchMode -> diff.first
        else -> provenance?.first
    }
    val spoken = if (isPatchMode) "Editing ${entry.title}, ${diff.second}" else entry.title + provenance?.second?.let { ", $it" }.orEmpty()

    // ---- Save ----
    val changed = addedRules.toSet() != userPatch?.addedRules.orEmpty().toSet() ||
        removedRules.toSet() != userPatch?.removedRules.orEmpty().toSet() ||
        draftSwap != userPatch?.frontendSwaps?.firstOrNull()
    val canSave = (swapInput.isEmpty || swapInput.isValid) && (changed || fromCustom)
    fun save() {
        val patch = UserPatch(
            providerId = providerId,
            isEnabled = true,
            addedRules = addedRules.toList(),
            removedRules = removedRules.toList(),
            frontendSwaps = listOfNotNull(draftSwap)
        )
        val empty = patch.addedRules.isEmpty() && patch.removedRules.isEmpty() && patch.frontendSwaps.isEmpty()
        // An "Edited" tag never sits on a rule identical to the built-in one
        if (empty) {
            if (isUser) onResetPatch()
        } else {
            onSavePatch(patch)
        }
        // The preview ran with this rule on, so saving edits (or a custom rule's hand-off, whose
        // trackers this rule may already strip) turns it on too
        if (!on && (!empty || prefillPending)) toggle(true, haptic = false)
        prefillPending = false
        scope.launch { context.performConfirmHapticIfEnabled() }
        focusManager.clearFocus()
        keyboardController?.hide()
        isPatchMode = false
        savedPulse++
    }

    // ---- Adding trackers ----
    val decision = remember(newParamInput, baseRules, removedRules.toList(), addedRules.toList()) {
        decideAdd(newParamInput, baseRules, removedRules, addedRules)
    }
    val feedback = when (decision) {
        AddDecision.Invalid -> AddFeedback.Invalid
        is AddDecision.AlreadyStripped -> AddFeedback.AlreadyStripped
        else -> AddFeedback.None
    }
    val pops = remember { mutableStateMapOf<String, Int>() }
    fun pop(name: String) {
        val k = name.lowercase()
        pops[k] = (pops[k] ?: 0) + 1
    }
    fun addTracker() {
        when (val d = decision) {
            is AddDecision.Add -> {
                addedRules.add(d.name)
                newParamInput = ""
                scope.launch { context.performClickHapticIfEnabled() }
            }
            is AddDecision.Unkeep -> {
                removedRules.remove(d.name)
                pop(d.name)
                newParamInput = ""
                scope.launch { context.performClickHapticIfEnabled() }
            }
            is AddDecision.AlreadyStripped -> pop(d.name)
            else -> Unit
        }
    }

    fun pickSample(url: String) {
        userSample = url
        focusManager.clearFocus()
        scope.launch { context.performClickHapticIfEnabled() }
    }

    fun paste() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip
        val text = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(context).toString() else ""
        if (text.isBlank()) {
            Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
            return
        }
        val pastedRule = rule
        scope.launch {
            // The link in the text, preferring one this rule covers, as the covered-link pills pick
            userSample = withContext(Dispatchers.Default) {
                val matcher = ProviderMatcher.from(providerId, pastedRule)
                pastedSample(text) { url -> matcher?.appliesTo(url) == true }
            }
            context.performClickHapticIfEnabled()
        }
    }

    val scroll = rememberScrollState()
    var sheetTopPx by remember { mutableFloatStateOf(Float.NaN) }
    var nameBottomPx by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    // The bar takes the name over only once the masthead's name has scrolled into the fade under it
    val gapPx = with(LocalDensity.current) { HeaderGap.toPx() }
    val nameAway by remember(gapPx) { derivedStateOf { scroll.value > nameBottomPx - gapPx } }
    val title = when {
        isPatchMode -> "Edit rule"
        nameAway -> entry.title
        else -> "Built-in rule"
    }
    val off = rememberOff(on)
    val guessedDomain = remember(rule.urlPattern, providerId, everySite) {
        if (everySite) null else DomainSwapper.guessDomain(rule.urlPattern, providerId)
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = scheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    AnimatedContent(
                        targetState = title,
                        modifier = Modifier.fillMaxWidth(),
                        transitionSpec = { motion.titleSwapTransition(reducedMotion) },
                        label = "builtInTitleTransition"
                    ) { titleText ->
                        AutoFitTitleText(
                            text = titleText,
                            modifier = Modifier.padding(horizontal = 8.dp),
                            autoScroll = true
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = scheme.background,
                    scrolledContainerColor = scheme.background
                ),
                // The space under the title is the page's, where it fades scrolled content
                windowInsets = HeaderBar.windowInsets,
                expandedHeight = HeaderBar.Height
            )
        },
        bottomBar = {
            val barShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            if (missing) {
                ExpressiveSingleActionButtonBar(
                    text = "Close",
                    onClick = onClose,
                    containerColor = scheme.surfaceContainerHighest,
                    shape = barShape,
                    tonalElevation = 0.dp
                )
            } else {
                // The bar stays; only its buttons fade through between modes
                Surface(color = scheme.surfaceContainerHighest, shape = barShape) {
                    AnimatedContent(
                        targetState = isPatchMode,
                        transitionSpec = { motion.fadeThrough(reducedMotion) },
                        label = "ruleBar"
                    ) { editing ->
                        if (editing) {
                            ExpressiveDualActionButtonBar(
                                primaryText = "Save",
                                secondaryText = "Cancel",
                                primaryEnabled = canSave,
                                onPrimaryClick = { save() },
                                onSecondaryClick = discardPatchEdits,
                                containerColor = Color.Transparent,
                                tonalElevation = 0.dp
                            )
                        } else {
                            ExpressiveDualActionButtonBar(
                                primaryText = "Edit rule",
                                secondaryText = "Close",
                                onPrimaryClick = {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                    isPatchMode = true
                                },
                                onSecondaryClick = onClose,
                                containerColor = Color.Transparent,
                                tonalElevation = 0.dp
                            )
                        }
                    }
                }
            }
        }
    ) { inner ->
        val overscroll = rememberOverscrollEffect()
        // Bringing a focused field into view (Open on another site, Add a tracker) keeps it clear
        // of the Save bar the sheet runs under, not just of the keyboard; the content inside keeps
        // the usual behavior for its own scrollers
        val defaultBringIntoView = LocalBringIntoViewSpec.current
        // A little air above the bar too, so the field doesn't sit flush against it
        val barPx = with(density) { (inner.calculateBottomPadding() + 12.dp).toPx() }
        // And below the faded gap under the header
        val gapPx = with(density) { HeaderGap.toPx() }
        val clearOfBar = remember(defaultBringIntoView, barPx, gapPx) { bringIntoViewClearOf(defaultBringIntoView, barPx, gapPx) }
        CompositionLocalProvider(
            LocalBottomBarHeight provides inner.calculateBottomPadding(),
            LocalBringIntoViewSpec provides clearOfBar
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = inner.calculateTopPadding())
                    // The stretch moves the painted sheet with the content, so its curve never steps
                    .then(if (overscroll != null) Modifier.overscroll(overscroll) else Modifier)
                    // The gap under the header: empty at rest, where content scrolling up fades out
                    .topScrollFade(scheme.background, height = HeaderGap)
                    // One sheet behind everything under the masthead, read only while drawing
                    .listSheet(
                        top = { if (sheetTopPx.isNaN()) null else sheetTopPx - scroll.value },
                        color = scheme.surfaceContainerHigh
                    )
                    .verticalScroll(scroll, overscrollEffect = overscroll?.withoutVisualEffect())
                    .imeNestedScroll()
            ) {
                CompositionLocalProvider(LocalBringIntoViewSpec provides defaultBringIntoView) {
                    Spacer(Modifier.height(HeaderBar.Shift))
                    RuleMasthead(
                        entry = entry,
                        everySite = everySite,
                        on = on,
                        editing = isPatchMode,
                        showSwitch = !missing,
                        subline = subline,
                        spoken = spoken,
                        compact = compact,
                        gutter = gutter,
                        savedPulse = savedPulse,
                        onToggle = { toggle(it) },
                        onNameBottom = { nameBottomPx = it }
                    )
                    // The sheet's top edge; the column paints the sheet itself
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .height(if (compact) 12.dp else ListSheetLead)
                            .onPlaced { sheetTopPx = it.positionInParent().y }
                    )
                    if (missing) {
                        RulesNoMatches(title = "Rule not found", body = null, action = "Close", onAction = onClose)
                    } else {
                        val trackersShown = if (removedCount > 0) removedCount else null
                        val cleanedOnly = trackersShown == null && modified
                        RuleSheetHead(
                            title = "Try it",
                            first = true,
                            gutter = gutter,
                            amount = trackersShown,
                            amountPrefix = "−",
                            check = cleanedOnly,
                            spoken = when {
                                trackersShown != null -> "Try it, " + if (trackersShown == 1) "1 tracker removed" else "$trackersShown trackers removed"
                                cleanedOnly -> "Try it, link cleaned"
                                hasSample && current != null -> "Try it, already sane"
                                else -> "Try it"
                            },
                            live = true
                        )
                        if (coveredLinks != null && (coveredLinks.isNotEmpty() || sample != example)) {
                            SamplePills(
                                links = coveredLinks,
                                everySite = everySite,
                                example = example,
                                current = sample,
                                gutter = gutter,
                                onPick = { pickSample(it) }
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                // Room for the wells while your links are looked up, so nothing jumps
                                .heightIn(min = if (coveredLinks == null && userSample == null) 160.dp else 0.dp)
                        ) {
                            if (coveredLinks != null || userSample != null) {
                                Column(Modifier.padding(horizontal = gutter)) {
                                    EditableBeforeWell(
                                        value = fieldValue,
                                        onValueChange = { v ->
                                            fieldValue = v
                                            if (v.text != lastReportedText) {
                                                lastReportedText = v.text
                                                userSample = v.text
                                            }
                                        },
                                        result = current,
                                        resultFor = result?.first,
                                        compact = compact,
                                        joined = clean != null,
                                        onPaste = { paste() },
                                        onDone = {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                        }
                                    )
                                    AfterResultWell(clean = clean, label = afterLabel, compact = compact)
                                }
                            }
                        }

                        // Only the lower part goes a level deeper; the masthead and Try it stay put
                        AnimatedContent(
                            targetState = isPatchMode,
                            transitionSpec = {
                                motion.pageTransition(forward = targetState, reducedMotion = reducedMotion) using
                                    SizeTransform(clip = false) { _, _ -> motion.defaultPageSpec() }
                            },
                            label = "ruleLower"
                        ) { editing ->
                            if (editing) {
                                EditLower(
                                    baseRules = baseRules,
                                    removedRules = removedRules,
                                    addedRules = addedRules,
                                    activeCount = activePatchParams.size,
                                    input = newParamInput,
                                    onInputChange = { newParamInput = it },
                                    feedback = feedback,
                                    canAdd = decision is AddDecision.Add || decision is AddDecision.Unkeep,
                                    onAdd = { addTracker() },
                                    pops = pops,
                                    onToggleKeep = { p ->
                                        if (removedRules.contains(p)) removedRules.remove(p) else removedRules.add(p)
                                        scope.launch { context.performClickHapticIfEnabled() }
                                    },
                                    swapFromText = swapFromText,
                                    onSwapFromChange = { swapFromText = it },
                                    swapToText = swapToText,
                                    onSwapToChange = { swapToText = it },
                                    everySite = everySite,
                                    gutter = gutter,
                                    compact = compact
                                )
                            } else {
                                ViewLower(
                                    rule = rule,
                                    userPatch = userPatch,
                                    everySite = everySite,
                                    guessedDomain = guessedDomain,
                                    off = off,
                                    gutter = gutter,
                                    compact = compact
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = isUser,
                            enter = motion.expandIn(reducedMotion),
                            exit = motion.collapseOut(reducedMotion)
                        ) {
                            Column {
                                Spacer(Modifier.height(28.dp))
                                ResetRuleRow(
                                    onClick = {
                                        showResetConfirm = true
                                        scope.launch { context.performClickHapticIfEnabled() }
                                    },
                                    gutter = gutter
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(inner.calculateBottomPadding() + 24.dp))
                }
            }
        }
    }

    // Confirmation dialog before resetting user patch: the page's only error-colored action
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = {
                Text(
                    text = "Reset to built-in?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Your edits to ${entry.title} go away and its built-in rule applies again.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        removedRules.clear()
                        addedRules.clear()
                        swapFromText = defaultSwapFrom
                        swapToText = ""
                        prefillPending = false
                        onResetPatch()
                        isPatchMode = false
                        scope.launch { context.performConfirmHapticIfEnabled() }
                    }
                ) {
                    Text(
                        text = "Reset",
                        color = scheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surfaceContainerHigh
        )
    }
}

/** View mode's lower part: the trackers the rule strips and how it works. */
@Composable
private fun ViewLower(
    rule: ProviderRule,
    userPatch: UserPatch?,
    everySite: Boolean,
    guessedDomain: String?,
    off: State<Float>,
    gutter: Dp,
    compact: Boolean
) {
    val added = userPatch?.addedRules.orEmpty()
    val kept = userPatch?.removedRules.orEmpty()
    val stripped = remember(rule, added) {
        (rule.rules + rule.referralMarketing).distinct().filterNot { it in added }
    }
    // The same count as the rule's row
    val count = rule.rules.size + rule.referralMarketing.size
    Column(Modifier.fillMaxWidth()) {
        if (stripped.isNotEmpty() || added.isNotEmpty() || kept.isNotEmpty()) {
            RuleSheetHead(
                title = "Trackers",
                first = false,
                gutter = gutter,
                amount = count.takeIf { it > 0 },
                spoken = if (count == 1) "Trackers, 1 stripped" else "Trackers, $count stripped"
            )
            TrackerBlock(stripped = stripped, added = added, kept = kept, off = off, gutter = gutter, compact = compact)
        }
        RuleSheetHead(title = "How it works", first = false, gutter = gutter)
        HowItWorksRows(rule = rule, everySite = everySite, guessedDomain = guessedDomain, off = off, gutter = gutter, compact = compact)
    }
}

/** Edit mode's lower part: keep toggles and added trackers, the add field and the site swap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditLower(
    baseRules: List<String>,
    removedRules: SnapshotStateList<String>,
    addedRules: SnapshotStateList<String>,
    activeCount: Int,
    input: String,
    onInputChange: (String) -> Unit,
    feedback: AddFeedback,
    canAdd: Boolean,
    onAdd: () -> Unit,
    pops: Map<String, Int>,
    onToggleKeep: (String) -> Unit,
    swapFromText: String,
    onSwapFromChange: (String) -> Unit,
    swapToText: String,
    onSwapToChange: (String) -> Unit,
    everySite: Boolean,
    gutter: Dp,
    compact: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    // Removed chips still shrinking away, with the place they had. Display only: the rule has
    // dropped them already, so Save, Cancel, the count and the preview never wait on an animation.
    val leaving = remember { mutableStateMapOf<String, Int>() }
    val chips = chipsWithLeaving(addedRules.toList(), leaving)
    Column(Modifier.fillMaxWidth()) {
        RuleSheetHead(
            title = "Trackers",
            first = false,
            gutter = gutter,
            amount = activeCount,
            spoken = if (activeCount == 1) "Trackers, 1 stripped" else "Trackers, $activeCount stripped"
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .padding(horizontal = gutter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(RuleOuterCorner))
                .background(scheme.surfaceBright)
                .padding(if (compact) 12.dp else 16.dp)
        ) {
            if (baseRules.isNotEmpty() || chips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    baseRules.forEachIndexed { i, param ->
                        key("base", param) {
                            KeepChip(
                                param = param,
                                kept = removedRules.contains(param),
                                wakeIndex = i,
                                popKey = pops[param.lowercase()] ?: 0,
                                onToggle = { onToggleKeep(param) }
                            )
                        }
                    }
                    chips.forEach { param ->
                        key("added", param) {
                            AddedChip(
                                param = param,
                                popKey = pops[param.lowercase()] ?: 0,
                                // Back in the rule (re-added, or restored by Cancel): it grows back
                                leaving = param !in addedRules,
                                onRemove = {
                                    val at = addedRules.indexOf(param)
                                    if (addedRules.remove(param)) leaving[param] = at
                                },
                                onGone = { leaving.remove(param) }
                            )
                        }
                    }
                }
            }
            AddTrackerField(
                value = input,
                onValueChange = onInputChange,
                feedback = feedback,
                canAdd = canAdd,
                onAdd = onAdd
            )
        }
        // Every site has no one site to open elsewhere, and its swaps are never applied
        if (!everySite) {
            RuleSheetHead(title = "Open on another site", first = false, gutter = gutter, wrap = true, minTitleSize = 18.sp)
            DomainSwapEditor(
                fromText = swapFromText,
                onFromChange = onSwapFromChange,
                toText = swapToText,
                onToChange = onSwapToChange,
                modifier = Modifier.padding(horizontal = gutter),
                containerColor = scheme.surfaceBright,
                border = null,
                shape = RoundedCornerShape(RuleOuterCorner),
                pillFields = true,
                showPreview = false
            )
        }
    }
}
