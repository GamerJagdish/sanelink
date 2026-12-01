package com.sanelink.app.ui.screens

import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sanelink.app.R
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.service.ClipboardCleaner
import com.sanelink.app.service.ClipboardMonitor
import com.sanelink.app.shizuku.ShizukuManager
import com.sanelink.app.ui.components.HeaderBar
import com.sanelink.app.ui.components.topScrollFade
import com.sanelink.app.ui.components.AutoCoverageLanes
import com.sanelink.app.ui.components.AutoFitTitleText
import com.sanelink.app.ui.components.AutoLaneModel
import com.sanelink.app.ui.components.AutoSectionHead
import com.sanelink.app.ui.components.AutoStatusShape
import com.sanelink.app.ui.components.AutoStepAction
import com.sanelink.app.ui.components.AutoStepExtra
import com.sanelink.app.ui.components.AutoStepRow
import com.sanelink.app.ui.components.AutoStepState
import com.sanelink.app.ui.components.ExpressiveSegmentedListItem
import com.sanelink.app.ui.components.ExpressiveSingleActionButtonBar
import com.sanelink.app.ui.components.ExpressiveSwitch
import com.sanelink.app.ui.components.FilterPill
import com.sanelink.app.ui.components.ListSheetCorner
import com.sanelink.app.ui.components.ListSheetLead
import com.sanelink.app.ui.components.MorphingShape
import com.sanelink.app.ui.components.PressableSurface
import com.sanelink.app.ui.components.ProtectionStatus
import com.sanelink.app.ui.components.autoStatusPolygon
import com.sanelink.app.ui.components.listSheet
import com.sanelink.app.ui.components.rememberAutoMastheadColors
import com.sanelink.app.ui.components.sheetTop
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.util.performClickHapticIfEnabled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import com.sanelink.app.edition.Edition
import com.sanelink.app.edition.EditionHost
import com.sanelink.app.edition.LogModeAccess
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import kotlinx.coroutines.launch

/** The space between the header and the page, where scrolled content fades out. */
private val HeaderGap = 4.dp + HeaderBar.Shift

// ---- Shared state -------------------------------------------------------------------------

/** Overall state of background cleaning, derived from the live monitor status. */
internal enum class AutoSanitizeState { PAUSED, NEEDS_SETUP, PARTIAL, FULL }

/** How copies are currently detected, for display. */
private enum class DetectionMethod { DIRECT, SHIZUKU, ADB, COPY_BUTTONS, NONE }

private val needsSystemSignal = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

private fun deriveState(
    autoEnabled: Boolean,
    serviceEnabled: Boolean,
    status: ClipboardMonitor.Status,
    shizuku: ShizukuManager.State,
    // Shizuku's shell process cleans every copy itself: full protection, no accessibility needed
    shizukuCleaning: Boolean = false,
    grants: LiteGrants = LiteGrants()
): AutoSanitizeState = when {
    !autoEnabled -> AutoSanitizeState.PAUSED
    shizukuCleaning -> AutoSanitizeState.FULL
    // Lite: Shizuku or device logs catch every copy, so there is no partial state
    Edition.lite -> when {
        !needsSystemSignal -> AutoSanitizeState.FULL
        status.logAccessGranted && !status.logAccessDenied && grants.overlay &&
            !status.logsSilent && !status.readerBlocked -> AutoSanitizeState.FULL
        else -> AutoSanitizeState.NEEDS_SETUP
    }
    !serviceEnabled -> AutoSanitizeState.NEEDS_SETUP
    !needsSystemSignal -> AutoSanitizeState.FULL
    status.shizukuActive || shizuku == ShizukuManager.State.ACTIVE -> AutoSanitizeState.FULL
    status.logAccessGranted && !status.logAccessDenied -> AutoSanitizeState.FULL
    else -> AutoSanitizeState.PARTIAL
}

private fun deriveMethod(
    serviceEnabled: Boolean,
    status: ClipboardMonitor.Status,
    shizuku: ShizukuManager.State,
    shizukuCleaning: Boolean = false,
    grants: LiteGrants = LiteGrants()
): DetectionMethod = when {
    shizukuCleaning -> DetectionMethod.SHIZUKU
    Edition.lite -> when {
        !needsSystemSignal -> DetectionMethod.DIRECT
        status.logAccessGranted && !status.logAccessDenied && grants.overlay &&
            !status.logsSilent && !status.readerBlocked -> DetectionMethod.ADB
        else -> DetectionMethod.NONE
    }
    !serviceEnabled -> DetectionMethod.NONE
    !needsSystemSignal -> DetectionMethod.DIRECT
    status.shizukuActive || shizuku == ShizukuManager.State.ACTIVE -> DetectionMethod.SHIZUKU
    status.logAccessGranted && !status.logAccessDenied -> DetectionMethod.ADB
    else -> DetectionMethod.COPY_BUTTONS
}

private fun AutoSanitizeState.toProtection(): ProtectionStatus = when (this) {
    AutoSanitizeState.FULL -> ProtectionStatus.FULL
    AutoSanitizeState.PARTIAL -> ProtectionStatus.PARTIAL
    AutoSanitizeState.NEEDS_SETUP -> ProtectionStatus.NEEDS_SETUP
    AutoSanitizeState.PAUSED -> ProtectionStatus.PAUSED
}

/** Whether SaneLink is exempt from battery optimization, re-checked on every resume. */
@Composable
private fun rememberIgnoringBatteryOptimizations(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    fun check(): Boolean =
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true
    var exempt by remember { mutableStateOf(check()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) exempt = check()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return exempt
}

/** Lite's grants for device-log cleaning (Android 10+), as last read. */
internal data class LiteGrants(val overlay: Boolean = false, val notifications: Boolean = true)

/** [LiteGrants], re-read whenever SaneLink resumes or a grant was just made. */
internal object LiteGrantsState {
    private val _grants = MutableStateFlow(LiteGrants())
    val grants: StateFlow<LiteGrants> = _grants.asStateFlow()

    fun refresh(context: Context) {
        if (!Edition.lite) return
        _grants.value = LiteGrants(LogModeAccess.overlayGranted(context), LogModeAccess.notificationsGranted(context))
    }
}

/**
 * Tracks whether our accessibility service is enabled (never, in lite), re-checking on every
 * resume, along with the other grants auto-clean depends on.
 */
@Composable
internal fun rememberAccessibilityServiceEnabled(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enabled by remember {
        LiteGrantsState.refresh(context)
        mutableStateOf(isAccessibilityServiceEnabled(context))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = isAccessibilityServiceEnabled(context)
                ClipboardMonitor.refreshPermissionState(context)
                LiteGrantsState.refresh(context)
                ShizukuManager.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return enabled
}

/** The full build's accessibility service, by name: lite doesn't have the class. */
private const val ACCESSIBILITY_SERVICE_CLASS = "com.sanelink.app.service.ClipboardAccessibilityService"

internal fun isAccessibilityServiceEnabled(context: Context): Boolean {
    if (Edition.lite) return false
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    val enabledByManager = am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        ?.any {
            it.resolveInfo.serviceInfo.packageName == context.packageName &&
                it.resolveInfo.serviceInfo.name == ACCESSIBILITY_SERVICE_CLASS
        } == true
    if (enabledByManager) return true

    val expected = "${context.packageName}/$ACCESSIBILITY_SERVICE_CLASS"
    val enabledString = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabledString.split(":").any { it.equals(expected, ignoreCase = true) }
}

/**
 * The dashboard toggle's stored value, kept hot for the life of the process: the dashboard warms
 * it, so the setup page composes with the real value in hand instead of drawing "on" for a frame
 * and then morphing to paused. Null only until DataStore's first read.
 */
private val autoSanitizeToggle: StateFlow<Boolean?> by lazy {
    SaneLinkApp.instance.preferences.autoSanitizeEnabled.stateIn<Boolean?>(
        CoroutineScope(SupervisorJob() + Dispatchers.Default),
        SharingStarted.Eagerly,
        null
    )
}

/**
 * The live auto-sanitize state: the dashboard toggle, the accessibility service and detection.
 * Null until the toggle's stored value has loaded.
 */
@Composable
internal fun rememberAutoSanitizeState(): AutoSanitizeState? {
    val serviceEnabled = rememberAccessibilityServiceEnabled()
    val status by ClipboardMonitor.status.collectAsState()
    val shizuku by ShizukuManager.state.collectAsState()
    val cleaning by ShizukuManager.cleaning.collectAsState()
    val grants by LiteGrantsState.grants.collectAsState()
    val autoEnabled by autoSanitizeToggle.collectAsState()
    return autoEnabled?.let { deriveState(it, serviceEnabled, status, shizuku, cleaning, grants) }
}

/** [rememberAutoSanitizeState] as the dashboard hero shows it; null until it is known. */
@Composable
fun rememberProtectionStatus(): ProtectionStatus? = rememberAutoSanitizeState()?.toProtection()

// ---- Full page ----------------------------------------------------------------------------

private const val SHEET_TOP_KEY = "sheet-top"
private const val SHEET_TOP_INDEX = 1
private const val KEY_A11Y = "a11y"
private const val KEY_HEAD_COPY = "head-copy"

/**
 * Setup and live status for background clipboard cleaning, as a sibling of Recent links and
 * Rules: a masthead in the dashboard hero's anatomy (with its switch, and two lanes that say
 * which copies are caught right now), then one raised sheet of setup steps.
 *
 * Full: the accessibility service is required (hosts the monitor and lets it briefly take
 * focus). Android 10+ optional boost: Shizuku or a one-time ADB grant so every copy is detected,
 * not just recognisable "Copy" buttons.
 * Lite: no accessibility service. Shizuku cleans copies itself; device logs plus "Display over
 * other apps" keep cleaning without it, with lite's foreground service as the host.
 * Optional on every phone: the battery exemption.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AutoSanitizeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val app = SaneLinkApp.instance
    val scope = rememberCoroutineScope()
    val serviceEnabled = rememberAccessibilityServiceEnabled()
    val status by ClipboardMonitor.status.collectAsState()
    val shizuku by ShizukuManager.state.collectAsState()
    // Null only if the page opens before the dashboard ever read the toggle: the content then
    // waits for it rather than showing the wrong masthead and morphing away from it
    val storedAutoEnabled by autoSanitizeToggle.collectAsState()
    val autoEnabled = storedAutoEnabled ?: true
    val exempt = rememberIgnoringBatteryOptimizations()
    val cleaning by ShizukuManager.cleaning.collectAsState()
    val grants by LiteGrantsState.grants.collectAsState()
    val lite = Edition.lite
    val state = deriveState(autoEnabled, serviceEnabled, status, shizuku, cleaning, grants)
    val method = deriveMethod(serviceEnabled, status, shizuku, cleaning, grants)
    val facts = AutoSetupFacts(
        serviceEnabled = serviceEnabled,
        catchesSelectedText = needsSystemSignal,
        asksForLogs = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        shizuku = shizuku,
        status = status,
        exempt = exempt,
        shizukuCleaning = cleaning,
        lite = lite,
        overlayGranted = grants.overlay,
        notificationsGranted = grants.notifications
    )
    // Follows the live state until a pill is tapped, so a late Shizuku refresh can't leave
    // the wrong path picked
    var picked by rememberSaveable { mutableStateOf<AutoCopyPath?>(null) }
    val path = picked ?: facts.livePath()
    val fromFile = remember(context) { installedFromFile(context) }
    val sublines = remember(facts, scheme) { AutoStep.entries.associateWith { sublineFor(it, facts, scheme) } }

    // Pick up an ADB grant made while this page is open, without needing a restart. Lite also
    // needs "Display over other apps" before its watcher can start.
    fun logGrantsComplete() = ClipboardMonitor.status.value.logAccessGranted &&
        (!lite || LiteGrantsState.grants.value.overlay)
    val pageLifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(status.logAccessGranted, grants.overlay) {
        while (needsSystemSignal && !logGrantsComplete()) {
            delay(2_000)
            ClipboardMonitor.refreshPermissionState(context)
            LiteGrantsState.refresh(context)
            // Only while SaneLink is on screen: granted from Settings, it starts on the way back
            // (Android declines log access asked for in the background, with no prompt)
            if (logGrantsComplete() && pageLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                EditionHost.sync(context)
                ClipboardMonitor.onAppForeground(context)
            }
        }
    }

    val configuration = LocalConfiguration.current
    val compact = configuration.screenWidthDp < 360 || density.fontScale > 1.3f
    val gutter = if (configuration.screenWidthDp < 340) 16.dp else 20.dp
    val listState = rememberLazyListState()
    val leadPx = with(density) { ListSheetLead.toPx() }
    val cornerPx = with(density) { ListSheetCorner.toPx() }
    val overscroll = rememberOverscrollEffect()
    val keys = remember {
        buildList {
            add("masthead"); add(SHEET_TOP_KEY)
            if (!lite) add(KEY_A11Y)
            if (needsSystemSignal) {
                add(KEY_HEAD_COPY); add("paths"); add("path")
            }
            add("head-run"); add("battery"); add("footer")
        }
    }

    fun showStep(target: String) {
        scope.launch { context.performClickHapticIfEnabled() }
        scope.launch {
            // Lands just below the faded gap under the header, never in it
            val gapPx = with(density) { HeaderGap.roundToPx() }
            val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == target }
            if (info != null && !reducedMotion) {
                listState.animateScrollBy((info.offset - gapPx).toFloat(), motion.defaultPageSpec())
            } else {
                listState.scrollToItem(keys.indexOf(target), -gapPx)
            }
        }
    }

    fun pickPath(p: AutoCopyPath) {
        if (picked == p && path == p) return
        picked = p
        scope.launch { context.performClickHapticIfEnabled() }
    }

    fun row(step: AutoStep) = sublines.getValue(step)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = scheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    AutoFitTitleText(
                        text = "Auto-Sanitize",
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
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
            ExpressiveSingleActionButtonBar(
                text = "Close",
                onClick = onBack,
                containerColor = scheme.surfaceContainerHighest,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                tonalElevation = 0.dp
            )
        }
    ) { inner ->
        LazyColumn(
            state = listState,
            // The stretch moves the painted sheet with the items, so its curve never steps
            overscrollEffect = overscroll?.withoutVisualEffect(),
            modifier = Modifier
                .fillMaxSize()
                .padding(top = inner.calculateTopPadding())
                .then(if (overscroll != null) Modifier.overscroll(overscroll) else Modifier)
                // The gap under the header: empty at rest, where content scrolling up fades out
                .topScrollFade(scheme.background, height = HeaderGap)
                .listSheet(
                    top = { listState.sheetTop(SHEET_TOP_KEY, SHEET_TOP_INDEX, leadPx, cornerPx) },
                    color = scheme.surfaceContainerHigh
                ),
            contentPadding = PaddingValues(bottom = inner.calculateBottomPadding() + 24.dp)
        ) {
            if (storedAutoEnabled == null) return@LazyColumn
            item(key = "masthead") {
                val (firstLane, secondLane) = when {
                    // Lite: two ways to catch every copy, Shizuku and device logs
                    lite && needsSystemSignal -> liteShizukuLane(shizuku, cleaning) to liteLogsLane(facts)
                    // Lite below Android 10: the clipboard listener catches every copy
                    lite -> copyButtonsLane(true) to selectedTextLane(method)
                    // With Shizuku cleaning, copy buttons are caught without the service too
                    else -> copyButtonsLane(serviceEnabled || cleaning) to selectedTextLane(method)
                }
                SetupMasthead(
                    status = state.toProtection(),
                    first = firstLane,
                    second = secondLane,
                    autoEnabled = autoEnabled,
                    onToggle = { on ->
                        scope.launch {
                            app.preferences.setAutoSanitize(on)
                            context.performClickHapticIfEnabled()
                        }
                    },
                    onLane = { lane ->
                        when {
                            lite && needsSystemSignal -> {
                                // Each lane opens its own path
                                picked = if (lane == 0) AutoCopyPath.SHIZUKU else AutoCopyPath.ADB
                                showStep(KEY_HEAD_COPY)
                            }
                            lite -> showStep("head-run")
                            else -> showStep(if (lane == 1 && needsSystemSignal) KEY_HEAD_COPY else KEY_A11Y)
                        }
                    },
                    modifier = Modifier
                        .padding(horizontal = gutter)
                        .padding(top = HeaderGap, bottom = 20.dp)
                )
            }
            item(key = SHEET_TOP_KEY) {
                // The sheet's top edge; the list paints the sheet itself
                Spacer(Modifier.fillMaxWidth().height(ListSheetLead))
            }
            if (!lite) item(key = KEY_A11Y) {
                val (line, plain) = row(AutoStep.ACCESSIBILITY)
                Box(Modifier.padding(horizontal = gutter)) {
                    AutoStepRow(
                        index = 0,
                        count = 1,
                        state = facts.stateOf(AutoStep.ACCESSIBILITY, path),
                        icon = R.drawable.ic_settings,
                        title = "Accessibility service",
                        subline = line,
                        sublinePlain = plain,
                        compact = compact,
                        action = AutoStepAction(
                            label = if (serviceEnabled) "Manage" else "Open settings",
                            icon = R.drawable.ic_open_in_new,
                            onClick = { openAccessibilitySettings(context) }
                        ),
                        extra = {
                            AutoStepExtra(
                                visible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !serviceEnabled && fromFile
                            ) { GreyedOutWell() }
                        }
                    )
                }
            }
            if (needsSystemSignal) {
                item(key = KEY_HEAD_COPY) {
                    AutoSectionHead(
                        title = "Catch every copy",
                        // Lite has no other way to notice copies; both together keep cleaning when Shizuku stops
                        subline = if (lite) "Pick one · both is best" else "Optional · pick one",
                        spoken = if (lite) "Catch every copy, pick one, both is best" else "Catch every copy, optional, pick one",
                        gutter = gutter
                    )
                }
                item(key = "paths") {
                    FlowRow(
                        modifier = Modifier
                            .padding(horizontal = gutter)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterPill(
                            label = "Shizuku",
                            count = null,
                            selected = path == AutoCopyPath.SHIZUKU,
                            onClick = { pickPath(AutoCopyPath.SHIZUKU) },
                            spoken = "Shizuku" + if (facts.shizukuLive) ", connected" else "",
                            done = facts.shizukuLive,
                            unselectedContainer = scheme.surfaceBright
                        )
                        val adbLabel = if (lite) "Device logs" else "ADB"
                        FilterPill(
                            label = adbLabel,
                            count = null,
                            selected = path == AutoCopyPath.ADB,
                            onClick = { pickPath(AutoCopyPath.ADB) },
                            // Checked with its last step, once Android has confirmed log access
                            spoken = adbLabel + if (facts.adbConfirmed) ", granted" else "",
                            done = facts.adbConfirmed,
                            unselectedContainer = scheme.surfaceBright
                        )
                    }
                }
                item(key = "path") {
                    AnimatedContent(
                        targetState = path,
                        transitionSpec = { motion.fadeThrough(reducedMotion) },
                        label = "copyPath"
                    ) { p ->
                        Column(
                            modifier = Modifier.padding(horizontal = gutter),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            val steps = facts.pathSteps(p)
                            steps.forEachIndexed { i, step ->
                                PathStepRow(step, i, steps.size, facts, p, sublines.getValue(step), compact)
                            }
                        }
                    }
                }
            }
            item(key = "head-run") {
                AutoSectionHead(
                    title = "Stay running",
                    subline = "Optional",
                    spoken = "Stay running, optional",
                    gutter = gutter
                )
            }
            item(key = "battery") {
                val (line, plain) = row(AutoStep.BATTERY)
                Box(Modifier.padding(horizontal = gutter)) {
                    AutoStepRow(
                        index = 0,
                        count = 1,
                        state = facts.stateOf(AutoStep.BATTERY, path),
                        icon = R.drawable.ic_battery,
                        title = "Ignore battery optimization",
                        subline = line,
                        sublinePlain = plain,
                        compact = compact,
                        action = AutoStepAction(
                            label = if (exempt) "Manage" else "Allow",
                            icon = R.drawable.ic_open_in_new,
                            onClick = { openBatteryOptimizationSettings(context, exempt) }
                        ),
                        footer = { BrandLink() }
                    )
                }
            }
            item(key = "footer") {
                DeviceOnlyFooter(gutter, lite)
            }
        }
    }
}

/** One step of the picked copy path, with its button and what sits under its line. */
@Composable
private fun PathStepRow(
    step: AutoStep,
    index: Int,
    count: Int,
    facts: AutoSetupFacts,
    path: AutoCopyPath,
    subline: Pair<AnnotatedString, String>,
    compact: Boolean
) {
    val context = LocalContext.current
    val state = facts.stateOf(step, path)
    val openShizuku = {
        val intent = ShizukuManager.launchIntent(context)
        if (intent != null) context.startActivity(intent) else ShizukuManager.refresh()
    }
    // Lite, Android 13+: lets SaneLink say when Android wants device logs allowed again
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        LiteGrantsState.refresh(context)
        if (!granted) openNotificationSettings(context)
    }
    val (icon, title) = when (step) {
        AutoStep.SHIZUKU_INSTALL -> R.drawable.ic_download to "Install Shizuku"
        AutoStep.SHIZUKU_START -> R.drawable.ic_refresh to "Start Shizuku"
        AutoStep.SHIZUKU_ALLOW -> R.drawable.ic_shield to "Allow SaneLink"
        AutoStep.ADB_COMMAND -> R.drawable.ic_code to if (facts.lite) "Give access" else "Run one command"
        AutoStep.ADB_PROMPT -> R.drawable.ic_text_fields to "Allow device logs"
        AutoStep.NOTIFY -> R.drawable.ic_notifications to "Allow notifications"
        AutoStep.ACCESSIBILITY, AutoStep.BATTERY -> return
    }
    val action = when (step) {
        AutoStep.SHIZUKU_INSTALL ->
            if (state == AutoStepState.DONE) null
            else AutoStepAction("Get Shizuku", R.drawable.ic_open_in_new) { openShizukuDownload(context) }
        AutoStep.SHIZUKU_START ->
            if (state == AutoStepState.DONE) null
            else AutoStepAction("Open Shizuku", R.drawable.ic_open_in_new, openShizuku)
        AutoStep.SHIZUKU_ALLOW -> when {
            state == AutoStepState.DONE -> AutoStepAction("Open Shizuku", R.drawable.ic_open_in_new, openShizuku)
            facts.shizuku == ShizukuManager.State.PERMISSION_REQUIRED ->
                AutoStepAction("Allow", R.drawable.ic_check) { ShizukuManager.requestPermission() }
            else -> null
        }
        AutoStep.ADB_COMMAND -> when {
            !facts.lite || state == AutoStepState.DONE -> null
            // Shizuku sets both, so device logs keep cleaning once it stops
            facts.shizukuLive -> AutoStepAction("Grant with Shizuku", R.drawable.ic_check) { grantLogModeWithShizuku(context) }
            facts.status.logAccessGranted -> AutoStepAction("Open settings", R.drawable.ic_open_in_new) { openOverlaySettings(context) }
            else -> null
        }
        AutoStep.ADB_PROMPT -> when {
            facts.status.logAccessGranted && facts.status.logAccessDenied ->
                AutoStepAction("Ask again", R.drawable.ic_refresh) { ClipboardMonitor.retryLogAccess() }
            // Lite: the phone's own pop-up setting lives in App info
            facts.lite && facts.adbLive && facts.status.readerBlocked ->
                AutoStepAction("Open App info", R.drawable.ic_open_in_new) { openAppInfo(context) }
            // Lite: start the log reader again and check it hears other apps
            facts.lite && facts.adbLive && facts.status.logsSilent ->
                AutoStepAction("Check again", R.drawable.ic_refresh) { ClipboardMonitor.retryLogAccess() }
            else -> null
        }
        AutoStep.NOTIFY ->
            if (state == AutoStepState.DONE || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) null
            else AutoStepAction("Allow", R.drawable.ic_check) { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) }
        else -> null
    }
    val extra: (@Composable () -> Unit)? = when (step) {
        AutoStep.SHIZUKU_ALLOW -> {
            {
                AutoStepExtra(visible = facts.shizukuLive) {
                    StepNote(
                        if (facts.lite) "Removing SaneLink in Shizuku stops cleaning through it."
                        else "Removing SaneLink in Shizuku also switches off Accessibility above."
                    )
                }
            }
        }
        AutoStep.ADB_COMMAND -> {
            {
                // Lite with Shizuku connected: its button does it, no computer needed
                AutoStepExtra(visible = !facts.status.logAccessGranted && !(facts.lite && facts.shizukuLive)) {
                    CommandWell(packageName = context.packageName, compact = compact, lite = facts.lite)
                }
            }
        }
        AutoStep.ADB_PROMPT -> {
            {
                val note = when {
                    facts.lite && facts.adbLive && facts.status.readerBlocked ->
                        "Your phone stopped SaneLink from reading a copy in the background. In App info, allow pop-ups or windows in the background (OnePlus and OPPO: Display pop-up windows while running in background)."
                    facts.lite && facts.adbLive && facts.status.logsSilent ->
                        "Some phones stop sharing device logs when Developer options is turned off. Keep it on, or let Shizuku clean copies."
                    else -> "Android asks again after a reboot or force stop. Open SaneLink once to answer."
                }
                AutoStepExtra(visible = state != AutoStepState.LATER) { StepNote(note) }
            }
        }
        else -> null
    }
    AutoStepRow(
        index = index,
        count = count,
        state = state,
        icon = icon,
        title = title,
        subline = subline.first,
        sublinePlain = subline.second,
        compact = compact,
        action = action,
        extra = extra
    )
}

/**
 * The masthead: the dashboard hero's anatomy (status shape, switch, headline) with two lanes
 * that say which copies are caught right now instead of a paragraph. Only the switch toggles.
 */
@Composable
private fun SetupMasthead(
    status: ProtectionStatus,
    first: AutoLaneModel,
    second: AutoLaneModel,
    autoEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onLane: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val colors = rememberAutoMastheadColors(status)
    val paused = status == ProtectionStatus.PAUSED
    val largeText = LocalDensity.current.fontScale > 1.3f

    Surface(
        shape = RoundedCornerShape(36.dp),
        color = colors.container,
        contentColor = colors.content,
        border = if (paused) BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.35f)) else null,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(start = 22.dp, end = 18.dp, top = 22.dp, bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                AutoStatusShape(status = status, shapeColor = colors.shape, faceColor = colors.face)
                Spacer(Modifier.weight(1f))
                ExpressiveSwitch(
                    checked = autoEnabled,
                    onCheckedChange = onToggle,
                    filledContainer = if (!paused) colors.container to colors.content else null,
                    modifier = Modifier.semantics { contentDescription = "Auto-Sanitize" }
                )
            }

            Spacer(Modifier.height(20.dp))

            // Keyed on the words, so FULL and PARTIAL (same headline) don't blink it out and back
            val headline = when (status) {
                ProtectionStatus.FULL, ProtectionStatus.PARTIAL -> "Sane links on"
                ProtectionStatus.NEEDS_SETUP -> "Almost sane"
                ProtectionStatus.PAUSED -> "Insane links on"
            }
            AnimatedContent(
                targetState = headline,
                transitionSpec = { motion.fadeThrough(reducedMotion) },
                label = "mastheadHeadline"
            ) { text ->
                Text(
                    text = text,
                    style = TextStyle(
                        fontFamily = DisplayFont,
                        fontWeight = FontWeight(900),
                        lineHeight = 36.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    // Large text: a second line instead of cutting the status off
                    maxLines = if (largeText) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 34.sp),
                    color = colors.content,
                    modifier = Modifier.semantics { heading() }
                )
            }

            AnimatedContent(
                targetState = paused,
                transitionSpec = { motion.fadeThrough(reducedMotion) },
                label = "mastheadBody"
            ) { isPaused ->
                if (isPaused) {
                    Column {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Copied links keep their trackers.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.content.copy(alpha = 0.82f),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                } else {
                    Column {
                        Spacer(Modifier.height(18.dp))
                        AutoCoverageLanes(
                            first = first,
                            second = second,
                            colors = colors,
                            onLane = onLane
                        )
                    }
                }
            }
        }
    }
}

private fun copyButtonsLane(serviceEnabled: Boolean) = AutoLaneModel(
    label = "Copy buttons",
    caption = if (serviceEnabled) "Caught" else "Not yet",
    caught = serviceEnabled,
    spoken = if (serviceEnabled) "Copy buttons, caught" else "Copy buttons, not caught yet"
)

private fun selectedTextLane(method: DetectionMethod): AutoLaneModel {
    val caption = when (method) {
        DetectionMethod.DIRECT -> "Caught"
        DetectionMethod.SHIZUKU -> "Through Shizuku"
        DetectionMethod.ADB -> "Through device logs"
        DetectionMethod.COPY_BUTTONS, DetectionMethod.NONE -> "Not yet"
    }
    val caught = method == DetectionMethod.DIRECT || method == DetectionMethod.SHIZUKU || method == DetectionMethod.ADB
    return AutoLaneModel(
        label = "Selected text",
        caption = caption,
        caught = caught,
        spoken = if (caught) "Selected text, ${caption.lowercase()}" else "Selected text, not caught yet"
    )
}

/** Lite: whether Shizuku is cleaning every copy, or what it's waiting for. */
private fun liteShizukuLane(shizuku: ShizukuManager.State, cleaning: Boolean): AutoLaneModel {
    val caption = if (cleaning) "Cleaning" else when (shizuku) {
        ShizukuManager.State.NOT_INSTALLED -> "Not set up"
        ShizukuManager.State.NOT_RUNNING -> "Not running"
        ShizukuManager.State.PERMISSION_REQUIRED -> "Waiting for your OK"
        ShizukuManager.State.READY, ShizukuManager.State.ACTIVE -> "Connecting…"
        ShizukuManager.State.UNAVAILABLE -> "Couldn't connect"
    }
    return AutoLaneModel(label = "Shizuku", caption = caption, caught = cleaning, spoken = "Shizuku, ${caption.lowercase()}")
}

/** Lite: device logs cleaning every copy, standing by behind Shizuku, or what they still need. */
private fun liteLogsLane(facts: AutoSetupFacts): AutoLaneModel {
    val status = facts.status
    val caption = when {
        status.logAccessDenied -> "Declined"
        !facts.adbLive -> "Not set up"
        status.readerBlocked -> "Blocked by phone"
        status.logsSilent -> "No logs coming"
        facts.shizukuCleaning -> "Standing by"
        status.logStreamVerified && status.logStreamRunning -> "Cleaning"
        status.logStreamRunning -> "Choose Allow"
        else -> "Starting…"
    }
    return AutoLaneModel(
        label = "Device logs",
        caption = caption,
        caught = facts.adbLive && !facts.liteLogsBroken,
        spoken = "Device logs, ${caption.lowercase()}"
    )
}

// ---- Sublines -----------------------------------------------------------------------------

/** One part of a step's line: the done word, an emphasised word, or the rest. */
private enum class Tone { DONE, EMPHASIS, REST }

/**
 * A step's two-tone line, its parts joined with " · " (the plain words joined with ", " for
 * TalkBack): the done word in primary, words that need a look in onSurface, the rest quiet.
 */
private fun line(scheme: ColorScheme, vararg parts: Pair<Tone, String>): Pair<AnnotatedString, String> {
    val text = buildAnnotatedString {
        parts.forEachIndexed { i, (tone, words) ->
            if (i > 0) append(" · ")
            val style = when (tone) {
                Tone.DONE -> SpanStyle(color = scheme.primary, fontWeight = FontWeight.SemiBold)
                Tone.EMPHASIS -> SpanStyle(color = scheme.onSurface, fontWeight = FontWeight.SemiBold)
                Tone.REST -> SpanStyle(color = scheme.onSurfaceVariant)
            }
            withStyle(style) { append(words) }
        }
    }
    return text to parts.joinToString(", ") { it.second }
}

private fun sublineFor(step: AutoStep, facts: AutoSetupFacts, scheme: ColorScheme): Pair<AnnotatedString, String> {
    val done = facts.isDone(step)
    val ready = facts.isReady(step)
    val status = facts.status
    return when (step) {
        AutoStep.ACCESSIBILITY -> when {
            done -> line(scheme, Tone.DONE to "On")
            facts.shizukuCleaning -> line(scheme, Tone.DONE to "Not needed", Tone.REST to "Shizuku cleans every copy")
            else -> line(scheme, Tone.EMPHASIS to "Required", Tone.REST to "Settings › Accessibility › SaneLink")
        }
        AutoStep.SHIZUKU_INSTALL ->
            if (done) line(scheme, Tone.DONE to "Installed") else line(scheme, Tone.REST to "No computer needed")
        AutoStep.SHIZUKU_START -> when {
            done -> line(scheme, Tone.DONE to "Running")
            !ready -> line(scheme, Tone.REST to "After it's installed")
            facts.shizuku == ShizukuManager.State.UNAVAILABLE ->
                line(scheme, Tone.EMPHASIS to "Couldn't connect", Tone.REST to "update Shizuku and start it again")
            else -> line(scheme, Tone.REST to "Start it in Shizuku", Tone.REST to "again after each reboot unless rooted")
        }
        AutoStep.SHIZUKU_ALLOW -> when {
            facts.shizukuLive ->
                if (status.logStreamVerified) line(scheme, Tone.DONE to "Connected", Tone.REST to "verified")
                else line(scheme, Tone.DONE to "Connected")
            done && !facts.serviceEnabled && !facts.lite -> line(scheme, Tone.DONE to "Allowed", Tone.REST to "starts once Accessibility is on")
            done -> line(scheme, Tone.DONE to "Allowed", Tone.REST to "connecting…")
            !ready -> line(scheme, Tone.REST to "After Shizuku starts")
            else -> line(scheme, Tone.REST to "Shizuku is waiting for your OK")
        }
        AutoStep.ADB_COMMAND -> when {
            // Lite: Shizuku can grant both, or the last one is a switch in Settings
            !done && facts.lite && facts.shizukuLive -> line(scheme, Tone.EMPHASIS to "Shizuku can grant this", Tone.REST to "so cleaning goes on when it stops")
            !done && facts.lite && status.logAccessGranted ->
                line(scheme, Tone.DONE to "Device logs granted", Tone.EMPHASIS to "now allow display over other apps")
            !done && facts.lite -> line(scheme, Tone.REST to "USB debugging on, from a computer:")
            !done -> line(scheme, Tone.REST to "USB debugging on, from a computer:")
            facts.shizukuLive -> line(scheme, Tone.DONE to "Granted", Tone.REST to "backup if Shizuku stops")
            // No prompt step below Android 13, so this row says what the log reader is doing
            !facts.asksForLogs -> logStreamDetail(status, facts.lite)
                ?.let { line(scheme, Tone.DONE to "Granted", Tone.REST to it) }
                ?: line(scheme, Tone.DONE to "Granted")
            else -> line(scheme, Tone.DONE to "Granted")
        }
        AutoStep.ADB_PROMPT -> adbPromptSubline(facts, scheme)
        AutoStep.NOTIFY -> when {
            done -> line(scheme, Tone.DONE to "Allowed")
            !ready -> line(scheme, Tone.REST to "After access is granted")
            else -> line(scheme, Tone.REST to "So SaneLink can tell you when Android asks again")
        }
        AutoStep.BATTERY ->
            if (done) line(scheme, Tone.DONE to "Allowed")
            else line(scheme, Tone.REST to "Some phones close SaneLink", Tone.REST to "it uses no battery while waiting")
    }
}

/**
 * Android 13+'s "access all device logs" prompt, after the command: what the log reader is doing.
 * "Allowed" only once Android has confirmed it; until then the prompt may still be open.
 */
private fun adbPromptSubline(facts: AutoSetupFacts, scheme: ColorScheme): Pair<AnnotatedString, String> {
    val status = facts.status
    val detail = logStreamDetail(status, facts.lite)
    return when {
        !status.logAccessGranted -> line(scheme, Tone.REST to "Android asks after the command")
        // Lite: the watcher starts once "Display over other apps" is allowed too
        facts.lite && !facts.overlayGranted -> line(scheme, Tone.REST to "Android asks once access is granted")
        status.logAccessDenied -> line(scheme, Tone.EMPHASIS to "Declined", Tone.REST to "choose Allow this time")
        // Lite: granted and allowed, but this phone keeps it from working
        facts.lite && facts.adbLive && status.readerBlocked ->
            line(scheme, Tone.EMPHASIS to "Blocked by your phone", Tone.REST to "allow background pop-ups")
        facts.lite && facts.adbLive && status.logsSilent ->
            line(scheme, Tone.EMPHASIS to "No logs coming in", Tone.REST to "your phone stopped sharing them")
        facts.adbConfirmed ->
            if (detail != null) line(scheme, Tone.DONE to "Allowed", Tone.REST to detail)
            else line(scheme, Tone.DONE to "Allowed")
        // Shizuku replaces the log reader, so Android hasn't asked yet
        facts.shizukuLive -> line(scheme, Tone.REST to "Android asks if Shizuku stops")
        status.logStreamRunning -> line(scheme, Tone.EMPHASIS to "Choose Allow", Tone.REST to "waiting for Android to confirm…")
        detail != null -> line(scheme, Tone.REST to detail)
        else -> line(scheme, Tone.REST to "Android asks after the command")
    }
}

// ---- Step contents ------------------------------------------------------------------------

/** A quiet note under a step's line. */
@Composable
private fun StepNote(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * Android 13+ blocks the accessibility switch for apps installed from a file until restricted
 * settings are allowed in App info.
 */
@Composable
private fun GreyedOutWell() {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    Surface(shape = RoundedCornerShape(20.dp), color = scheme.surfaceContainerHighest, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Greyed out?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = scheme.onSurface)
            Text(
                "Android blocks this switch for apps installed from a file. Open App info, tap ⋮, then Allow restricted settings.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
            PressableSurface(
                onClick = {
                    scope.launch { context.performClickHapticIfEnabled() }
                    openAppInfo(context)
                },
                color = scheme.surfaceBright,
                contentColor = scheme.onSurface,
                restingCorner = 24,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { role = Role.Button }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Text(
                        "Open App info",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(painterResource(R.drawable.ic_open_in_new), contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * The one ADB command, with the package name in primary (it's yours) and the dots as break
 * points, so it wraps cleanly at any width. Copying gives the plain command.
 */
@Composable
private fun CommandWell(packageName: String, compact: Boolean, lite: Boolean = false) {
    val context = LocalContext.current
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val permission = "android.permission.READ_LOGS"
    // Lite also needs "Display over other apps"; quoted, so one line works in any shell
    val command = if (lite) {
        "adb shell \"pm grant $packageName $permission; appops set $packageName SYSTEM_ALERT_WINDOW allow\""
    } else {
        "adb shell pm grant $packageName $permission"
    }
    val shown = remember(packageName, scheme, lite) {
        buildAnnotatedString {
            val quiet = SpanStyle(color = scheme.onSurfaceVariant)
            val name = SpanStyle(color = scheme.primary, fontWeight = FontWeight.SemiBold)
            val loud = SpanStyle(color = scheme.onSurface)
            withStyle(quiet) { append(if (lite) "adb shell \"pm grant " else "adb shell pm grant ") }
            withStyle(name) { append(packageName.withDotBreaks()) }
            withStyle(loud) { append(" " + permission.withDotBreaks()) }
            if (lite) {
                withStyle(quiet) { append("; appops set ") }
                withStyle(name) { append(packageName.withDotBreaks()) }
                withStyle(loud) { append(" SYSTEM_ALERT_WINDOW allow") }
                withStyle(quiet) { append("\"") }
            }
        }
    }
    var copiedAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(copiedAt) {
        if (copiedAt > 0L) {
            delay(1600)
            copiedAt = 0L
        }
    }
    val copied = copiedAt > 0L

    val text = @Composable { modifier: Modifier ->
        Text(
            text = shown,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = GoogleSansCode),
            modifier = modifier
                .padding(vertical = 8.dp)
                .clearAndSetSemantics { contentDescription = command }
        )
    }
    val key = @Composable { modifier: Modifier ->
        PressableSurface(
            onClick = {
                if (ClipboardCleaner.writeOwnClip(context, command)) copiedAt = System.currentTimeMillis()
                scope.launch { context.performClickHapticIfEnabled() }
            },
            color = scheme.surfaceBright,
            contentColor = scheme.onSurface,
            restingCorner = 16,
            modifier = modifier
                .size(48.dp)
                .semantics {
                    role = Role.Button
                    contentDescription = "Copy command"
                    if (copied) stateDescription = "Copied"
                    liveRegion = LiveRegionMode.Polite
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(copied, transitionSpec = { motion.fadeThrough(reducedMotion) }, label = "copyCommand") { done ->
                    Icon(
                        painter = painterResource(if (done) R.drawable.ic_check else R.drawable.ic_content_copy),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }

    Surface(shape = RoundedCornerShape(16.dp), color = scheme.surfaceContainerHighest, modifier = Modifier.fillMaxWidth()) {
        if (compact) {
            Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
                text(Modifier.fillMaxWidth().padding(end = 8.dp))
                key(Modifier.align(Alignment.End))
            }
        } else {
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
                text(Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                key(Modifier)
            }
        }
    }
}

/** Display only: a zero-width space after each dot, so long names break there. */
private fun String.withDotBreaks(): String = replace(".", ".​")

/** A quiet link to dontkillmyapp.com, for phones whose own battery manager closes SaneLink. */
@Composable
private fun BrandLink() {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button) {
                scope.launch { context.performClickHapticIfEnabled() }
                try {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://dontkillmyapp.com/")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {
                    // No browser
                }
            }
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp)
    ) {
        Text(
            "Steps for your phone's brand",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = scheme.secondary,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(6.dp))
        Icon(painterResource(R.drawable.ic_open_in_new), contentDescription = null, tint = scheme.secondary, modifier = Modifier.size(16.dp))
    }
}

/** What SaneLink does with the access it's given, kept in view under the steps. */
@Composable
private fun DeviceOnlyFooter(gutter: Dp, lite: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = gutter + 8.dp, end = gutter + 4.dp, top = 28.dp)
            .semantics(mergeDescendants = true) { }
    ) {
        Icon(
            painterResource(R.drawable.ic_shield),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text("On this phone only", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(
                if (lite) {
                    "SaneLink watches only for copies. Through Shizuku, its helper cleans them right there. With device logs, it opens an invisible window for a moment, since Android lets only the app on screen read the clipboard."
                } else {
                    "SaneLink watches only for copies. To read one, it opens an invisible window for a moment, since Android lets only the app on screen read the clipboard."
                },
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
    }
}

// ---- Intents ------------------------------------------------------------------------------

/**
 * Lite: Shizuku allows "Display over other apps" (and device logs, if still needed), then the
 * watcher starts. If Shizuku can't, the system switch is the way.
 */
private fun grantLogModeWithShizuku(context: Context) {
    ShizukuManager.grantLogMode { overlay ->
        LiteGrantsState.refresh(context)
        if (overlay && LogModeAccess.overlayGranted(context)) {
            EditionHost.sync(context)
            ClipboardMonitor.onAppForeground(context)
        } else {
            openOverlaySettings(context)
        }
    }
}

/** Lite: the system's "Display over other apps" switch for SaneLink. */
private fun openOverlaySettings(context: Context) {
    val own = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
    for (intent in listOf(own, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: Exception) {
            // Some OEM builds lack the per-app screen; try the list
        }
    }
}

/** Where notifications can be turned on after the permission dialog was declined for good. */
private fun openNotificationSettings(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
        openAppInfo(context)
    }
}

private fun openAccessibilitySettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        // Some OEM builds lack the screen
    }
}

/**
 * Not yet exempt: shows Android's "Allow app to always run in background?" dialog.
 * Already exempt: opens the system list where the exemption can be turned off again.
 */
@SuppressLint("BatteryLife") // Deliberate, user-initiated, and only offered as an option
private fun openBatteryOptimizationSettings(context: Context, exempt: Boolean) {
    val request = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
    val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    for (intent in if (exempt) listOf(list) else listOf(request, list)) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: Exception) {
            // Some OEM builds lack one of these screens; try the next
        }
    }
}

private fun openShizukuDownload(context: Context) {
    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${ShizukuManager.SHIZUKU_PACKAGE}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(market)
    } catch (_: Exception) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** Where "Allow restricted settings" lives on Android 13+. */
private fun openAppInfo(context: Context) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
        // No App info screen
    }
}

/**
 * Android 13+ restricts accessibility for apps installed from a file (not a store). adb and
 * Android Studio installs report no source and aren't restricted. Unknown: assume restricted.
 */
private fun installedFromFile(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    return try {
        val source = context.packageManager.getInstallSourceInfo(context.packageName).packageSource
        source == PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE || source == PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE
    } catch (_: Exception) {
        true
    }
}
