package com.sanelink.app.ui.screens

import com.sanelink.app.ui.components.rememberSharedTextSize
import com.sanelink.app.ui.components.SharedFitText
import com.sanelink.app.ui.components.SharedTextSize
import com.sanelink.app.edition.Edition
import kotlin.math.min
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.Build
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.withoutVisualEffect
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import com.sanelink.app.R
import com.sanelink.app.SaneLinkApp
import com.sanelink.app.core.history.RecentLinks
import com.sanelink.app.service.ClipboardMonitor
import com.sanelink.app.shizuku.ShizukuManager
import com.sanelink.app.ui.components.AutoFitTitleText
import com.sanelink.app.ui.components.HeaderBar
import com.sanelink.app.ui.components.topScrollFade
import com.sanelink.app.ui.components.ExpressiveSwitch
import com.sanelink.app.ui.components.FilterPill
import com.sanelink.app.ui.components.ListSheetCorner
import com.sanelink.app.ui.components.ListSheetLead
import com.sanelink.app.ui.components.LocalBottomBarHeight
import com.sanelink.app.ui.components.LocalHazeState
import com.sanelink.app.ui.components.MorphingShape
import com.sanelink.app.ui.components.NotOff
import com.sanelink.app.ui.components.PageOriginKeys
import com.sanelink.app.ui.components.PressableSurface
import com.sanelink.app.ui.components.RuleOuterCorner
import com.sanelink.app.ui.components.RuleRowShell
import com.sanelink.app.ui.components.ShapeBadge
import com.sanelink.app.ui.components.SheetDialog
import com.sanelink.app.ui.components.SheetOptionRow
import com.sanelink.app.ui.components.SheetSectionHead
import com.sanelink.app.ui.components.expressiveSegmentShape
import com.sanelink.app.ui.components.listSheet
import com.sanelink.app.ui.components.pageOrigin
import com.sanelink.app.ui.components.rememberOff
import com.sanelink.app.ui.components.sheetTop
import com.sanelink.app.ui.theme.DisplayFont
import com.sanelink.app.ui.theme.GoogleSansCode
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.collapseOut
import com.sanelink.app.ui.theme.expandIn
import com.sanelink.app.ui.theme.fadeThrough
import com.sanelink.app.ui.theme.rememberReducedMotion
import com.sanelink.app.util.performClickHaptic
import com.sanelink.app.util.performClickHapticIfEnabled
import com.sanelink.app.util.performConfirmHapticIfEnabled
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The space between the header and the first row, where scrolled rows fade out. */
private val HeaderGap = 4.dp + HeaderBar.Shift

/** The item that marks the raised sheet's top edge, and its position (after "auto" and "feel"). */
private const val SHEET_TOP_KEY = "sheet-top"
private const val SHEET_TOP_INDEX = 2

private const val SOURCE_URL = "https://github.com/GamerJagdish/sanelink"
private const val DONATE_URL = "https://gamerjagdish.com/donate"

/**
 * Settings: a status capsule for Auto-Sanitize and a pair of feel tiles on the background,
 * then a raised sheet of rows for your data (recent links, backup) and the app itself.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    onOpenAutoSanitize: () -> Unit,
    onOpenRecentLinks: () -> Unit,
    onOpenOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = SaneLinkApp.instance
    val scope = rememberCoroutineScope()
    val hazeState = LocalHazeState.current
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val gutter = if (configuration.screenWidthDp < 340) 16.dp else 20.dp
    val compact = configuration.screenWidthDp < 360 || density.fontScale > 1.3f
    val bottomBar = LocalBottomBarHeight.current

    // All null until loaded: no stamp morph or badge turn on the first value, no false "None saved yet"
    val hapticEnabled by app.preferences.hapticFeedbackEnabled.collectAsState(initial = null)
    val toastEnabled by app.preferences.showToastEnabled.collectAsState(initial = null)
    val limit by app.preferences.historyLimit.collectAsState(initial = null)
    val savedFlow = remember(app) { app.preferences.recentLinks.map { it.size } }
    val saved by savedFlow.collectAsState(initial = null)
    val summary = rememberAutoSanitizeSummary()

    var showAbout by rememberSaveable { mutableStateOf(false) }
    // A lower limit that would delete saved links, waiting for a yes
    var pendingLimit by remember { mutableStateOf<Int?>(null) }

    val versionName = remember(context) {
        try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            packageInfo.versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    val onHaptic: (Boolean) -> Unit = { enabled ->
        scope.launch { app.preferences.setHapticFeedback(enabled) }
        // Straight away: the stored preference still says off, so the IfEnabled helper would stay silent
        if (enabled) context.performClickHaptic()
    }
    val onToast: (Boolean) -> Unit = { enabled ->
        scope.launch {
            app.preferences.setShowToast(enabled)
            context.performClickHapticIfEnabled()
        }
        // A real one, so turning it on shows what it does
        if (enabled) Toast.makeText(context, "Toasts on", Toast.LENGTH_SHORT).show()
    }
    val onPickLimit: (Int) -> Unit = pick@{ new ->
        val current = limit ?: RecentLinks.DEFAULT_LIMIT
        // Until the log has loaded there's no telling what a lower limit would delete
        val count = saved ?: return@pick
        if (new == current) return@pick
        if (linksLost(new, count) > 0) {
            pendingLimit = new
        } else {
            scope.launch {
                app.preferences.setHistoryLimit(new)
                context.performClickHapticIfEnabled()
            }
        }
    }

    val listState = rememberLazyListState()
    val leadPx = with(density) { ListSheetLead.toPx() }
    val cornerPx = with(density) { ListSheetCorner.toPx() }
    val sheetTop: () -> Float? = remember(listState, leadPx, cornerPx) {
        { listState.sheetTop(SHEET_TOP_KEY, SHEET_TOP_INDEX, leadPx, cornerPx) }
    }

    Box(
        modifier
            .fillMaxSize()
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
    ) {
        val overscroll = rememberOverscrollEffect()
        LazyColumn(
            state = listState,
            // The stretch moves the painted sheet with the rows, so its curve never steps
            overscrollEffect = overscroll?.withoutVisualEffect(),
            contentPadding = PaddingValues(bottom = bottomBar + 24.dp),
            modifier = Modifier
                .fillMaxSize()
                .then(if (overscroll != null) Modifier.overscroll(overscroll) else Modifier)
                // The gap under the header: empty at rest, where rows scrolling up fade out
                .topScrollFade(scheme.background, height = HeaderGap)
                .listSheet(top = sheetTop, color = scheme.surfaceContainerHigh)
        ) {
            item(key = "auto", contentType = "auto") {
                // Appears in its real state once known, instead of morphing out of a guess
                key(summary != null) {
                    AutoSanitizeCapsule(
                        summary = summary ?: AutoSanitizeSummary(AutoSanitizeState.FULL, Detection.DIRECT, false),
                        compact = compact,
                        onOpen = onOpenAutoSanitize,
                        modifier = Modifier
                            .padding(horizontal = gutter)
                            .padding(top = HeaderGap)
                    )
                }
            }
            item(key = "feel", contentType = "feel") {
                // Shows the stored values as they are once loaded (both default to on until then)
                key(hapticEnabled != null && toastEnabled != null) {
                    FeelPair(
                        haptic = hapticEnabled ?: true,
                        toast = toastEnabled ?: true,
                        onHaptic = onHaptic,
                        onToast = onToast,
                        modifier = Modifier.padding(start = gutter, end = gutter, top = 12.dp, bottom = 20.dp)
                    )
                }
            }
            item(key = SHEET_TOP_KEY, contentType = "sheet-top") {
                // The sheet's top edge; the list paints the sheet itself
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .height(ListSheetLead)
                )
            }
            item(key = "head-data", contentType = "head") {
                SheetSectionHead("Your data", first = true, gutter = gutter)
            }
            item(key = "recent", contentType = "recent") {
                RecentLinksRow(
                    limit = limit,
                    saved = saved,
                    compact = compact,
                    onOpen = onOpenRecentLinks,
                    onPick = onPickLimit,
                    modifier = Modifier
                        .padding(horizontal = gutter)
                        .padding(bottom = 3.dp)
                )
            }
            item(key = "backup", contentType = "backup") {
                BackupSettingRow(index = 1, count = 2, compact = compact, modifier = Modifier.padding(horizontal = gutter))
            }
            item(key = "head-about", contentType = "head") {
                SheetSectionHead("About", first = false, gutter = gutter)
            }
            item(key = "guide", contentType = "nav") {
                NavRow(
                    index = 0,
                    count = 2,
                    polygon = MaterialShapes.VerySunny,
                    badge = scheme.secondaryContainer,
                    onBadge = scheme.onSecondaryContainer,
                    icon = R.drawable.ic_auto_fix_high,
                    title = "Welcome guide",
                    subline = null,
                    compact = compact,
                    onClickLabel = "Open guide",
                    onClick = onOpenOnboarding,
                    modifier = Modifier
                        .padding(horizontal = gutter)
                        .padding(bottom = 3.dp)
                        // The guide grows out of the row (container transform)
                        .pageOrigin(PageOriginKeys.SETTINGS_ONBOARDING, cornerRadius = RuleOuterCorner, color = scheme.surfaceBright)
                )
            }
            item(key = "about", contentType = "nav") {
                NavRow(
                    index = 1,
                    count = 2,
                    polygon = MaterialShapes.Cookie12Sided,
                    badge = scheme.primaryContainer,
                    onBadge = scheme.onPrimaryContainer,
                    icon = R.drawable.ic_sentiment_calm,
                    title = "About SaneLink",
                    subline = "v$versionName",
                    compact = compact,
                    onClickLabel = "Show details",
                    onClick = { showAbout = true },
                    modifier = Modifier.padding(horizontal = gutter)
                )
            }
        }
    }

    pendingLimit?.let { newLimit ->
        KeepGuardDialog(
            newLimit = newLimit,
            saved = saved ?: 0,
            onConfirm = {
                pendingLimit = null
                scope.launch {
                    app.preferences.setHistoryLimit(newLimit)
                    context.performConfirmHapticIfEnabled()
                }
            },
            onDismiss = { pendingLimit = null }
        )
    }

    if (showAbout) {
        AboutSaneLinkDialog(onDismiss = { showAbout = false })
    }
}

/** How many saved links going to [limit] would delete, out of [saved]. */
private fun linksLost(limit: Int, saved: Int): Int = when (limit) {
    RecentLinks.OFF -> saved
    RecentLinks.UNLIMITED -> 0
    else -> (saved - limit).coerceAtLeast(0)
}

// ---- Auto-Sanitize capsule ----------------------------------------------------------------

/** How copies are detected right now, as far as the Settings line tells it. */
private enum class Detection { DIRECT, SHIZUKU, ADB, COPY_BUTTONS }

private data class AutoSanitizeSummary(val state: AutoSanitizeState, val method: Detection, val verified: Boolean)

/**
 * The live auto-sanitize state with how copies are detected; null until the toggle has loaded.
 * The method only shows while cleaning works, so it follows the Auto-Sanitize page's order:
 * direct below Android 10, then Shizuku, then the log access grant.
 */
@Composable
private fun rememberAutoSanitizeSummary(): AutoSanitizeSummary? {
    val state = rememberAutoSanitizeState()
    val status by ClipboardMonitor.status.collectAsState()
    val shizuku by ShizukuManager.state.collectAsState()
    if (state == null) return null
    val method = when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q -> Detection.DIRECT
        status.shizukuActive || shizuku == ShizukuManager.State.ACTIVE -> Detection.SHIZUKU
        status.logAccessGranted && !status.logAccessDenied -> Detection.ADB
        else -> Detection.COPY_BUTTONS
    }
    return AutoSanitizeSummary(state, method, status.logStreamVerified)
}

/** The words of the capsule's line: what only Settings tells, never the dashboard's sentences. */
private fun capsuleWords(summary: AutoSanitizeSummary): List<String> = when (summary.state) {
    AutoSanitizeState.FULL -> buildList {
        add("Every copy")
        when (summary.method) {
            Detection.SHIZUKU -> add("Shizuku")
            Detection.ADB -> add("log access")
            Detection.DIRECT, Detection.COPY_BUTTONS -> Unit
        }
        if (summary.verified && (summary.method == Detection.SHIZUKU || summary.method == Detection.ADB)) add("verified")
    }
    AutoSanitizeState.PARTIAL -> listOf("Copy buttons only")
    AutoSanitizeState.NEEDS_SETUP -> listOf(if (Edition.lite) "Needs Shizuku or device logs" else "Accessibility service off")
    AutoSanitizeState.PAUSED -> listOf("Paused")
}

/** Container, content, shape and icon colors per state: filled while on, inverse when a step is needed, grey when paused. */
private class CapsulePalette(val container: Color, val content: Color, val shape: Color, val icon: Color)

@Composable
private fun capsulePalette(state: AutoSanitizeState): CapsulePalette {
    val scheme = MaterialTheme.colorScheme
    return when (state) {
        AutoSanitizeState.FULL, AutoSanitizeState.PARTIAL ->
            CapsulePalette(scheme.primary, scheme.onPrimary, scheme.primaryContainer, scheme.onPrimaryContainer)
        AutoSanitizeState.NEEDS_SETUP ->
            CapsulePalette(scheme.inverseSurface, scheme.inverseOnSurface, scheme.inversePrimary, scheme.inverseSurface)
        AutoSanitizeState.PAUSED ->
            CapsulePalette(scheme.surfaceContainerHigh, scheme.onSurface, scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
    }
}

/** The dashboard hero's four status shapes, so both places read as one status. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun statusShape(state: AutoSanitizeState): RoundedPolygon = when (state) {
    AutoSanitizeState.FULL -> MaterialShapes.Cookie12Sided
    AutoSanitizeState.PARTIAL -> MaterialShapes.Cookie9Sided
    AutoSanitizeState.NEEDS_SETUP -> MaterialShapes.Sunny
    AutoSanitizeState.PAUSED -> MaterialShapes.Boom
}

/**
 * Auto-Sanitize as a status capsule: the hero's morphing status shape, the name and how copies
 * are detected. Tap opens its page, which grows out of the capsule. No switch: the dashboard
 * hero owns turning it on and off.
 */
@Composable
private fun AutoSanitizeCapsule(summary: AutoSanitizeSummary, compact: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    val state = summary.state
    val palette = capsulePalette(state)
    val container = animateColorAsState(palette.container, motion.defaultColorEffects, label = "capsuleContainer")
    val content = animateColorAsState(palette.content, motion.defaultColorEffects, label = "capsuleContent")
    val shapeColor = animateColorAsState(palette.shape, motion.defaultColorEffects, label = "capsuleShape")
    val iconColor = animateColorAsState(palette.icon, motion.defaultColorEffects, label = "capsuleIcon")

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner = animateDpAsState(if (pressed) 24.dp else 32.dp, motion.fastSpatialSpec(), label = "capsuleCorner")
    val scale = animateFloatAsState(if (pressed) 0.98f else 1f, motion.fastSpatial, label = "capsuleScale")
    val words = remember(summary) { capsuleWords(summary) }
    val spoken = words.joinToString(", ")
    val needsSetup = state == AutoSanitizeState.NEEDS_SETUP
    val paused = state == AutoSanitizeState.PAUSED
    val outlineColor = scheme.outlineVariant.copy(alpha = 0.35f)

    // The corners, fill and edge are all read while drawing, so a press or a state change
    // repaints the capsule without recomposing it every frame
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            // Its page grows out of the capsule (container transform). It takes the target color,
            // so the crossing tones don't recompose the capsule
            .pageOrigin(PageOriginKeys.AUTO_SANITIZE, cornerRadius = 32.dp, color = palette.container)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                shape = RoundedCornerShape(corner.value)
                clip = true
            }
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = "Auto-Sanitize"
                stateDescription = spoken
                onClick(label = "Open setup") { onOpen(); true }
            }
            .drawBehind {
                drawRect(container.value)
                if (paused) {
                    // A hairline while paused, so the grey capsule keeps an edge: the clip keeps
                    // the inner half of a 2dp stroke
                    drawOutline(
                        outline = RoundedCornerShape(corner.value).createOutline(size, layoutDirection, this),
                        color = outlineColor,
                        style = Stroke(2.dp.toPx())
                    )
                }
            }
            .clickable(interactionSource = interaction, indication = ripple(), onClick = onOpen)
    ) {
        val titleCap = min(fontScale, 1.3f) / fontScale
        // The title: one line, capped at 1.3x, stepping down rather than breaking mid-word
        val capsuleTitle: @Composable () -> Unit = {
            BasicText(
                text = "Auto-Sanitize",
                style = TextStyle(
                    fontFamily = DisplayFont,
                    fontWeight = FontWeight(900),
                    fontSize = (22f * titleCap).sp,
                    lineHeight = (26f / 22f).em,
                    letterSpacing = (-0.5).sp
                ),
                color = { content.value },
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = (22f * titleCap).sp)
            )
        }
        // Swaps only when the words do; each line keeps its own state's color while it fades
        val capsuleStatus: @Composable () -> Unit = {
            AnimatedContent(
                targetState = state to words,
                transitionSpec = { motion.fadeThrough(reducedMotion) },
                label = "capsuleLine"
            ) { (lineState, lineWords) ->
                val lineColor = capsulePalette(lineState).content
                val line = remember(lineWords, lineColor) { capsuleLine(lineWords, lineColor) }
                Text(text = line, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (fontScale > 1.3f) {
            // Large text: the shape and the way in share the top row; the words get the full width
            Column(Modifier.padding(start = 16.dp, end = 14.dp, top = 16.dp, bottom = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MorphingShape(
                        shape = statusShape(state),
                        color = { shapeColor.value },
                        modifier = Modifier.size(48.dp),
                        turnDegrees = 60f
                    ) {
                        DrawnIcon(
                            painter = painterResource(R.drawable.ic_shield),
                            tint = { iconColor.value },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .size(40.dp)
                            .drawBehind { drawCircle(content.value.copy(alpha = 0.12f)) },
                        contentAlignment = Alignment.Center
                    ) {
                        DrawnIcon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            tint = { content.value },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                capsuleTitle()
                Spacer(Modifier.height(2.dp))
                capsuleStatus()
                AnimatedVisibility(
                    visible = needsSetup,
                    enter = motion.expandIn(reducedMotion),
                    exit = motion.collapseOut(reducedMotion)
                ) {
                    SetUpPill(container = container, content = content, modifier = Modifier.padding(top = 12.dp))
                }
            }
        } else Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 14.dp, top = 16.dp, bottom = 16.dp)
        ) {
            MorphingShape(
                shape = statusShape(state),
                color = { shapeColor.value },
                modifier = Modifier.size(if (compact) 48.dp else 56.dp),
                turnDegrees = 60f
            ) {
                DrawnIcon(
                    painter = painterResource(R.drawable.ic_shield),
                    tint = { iconColor.value },
                    modifier = Modifier.size(if (compact) 22.dp else 26.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                capsuleTitle()
                Spacer(Modifier.height(2.dp))
                capsuleStatus()
                if (compact) {
                    // Large text: the step moves under the line, where it has the width
                    AnimatedVisibility(
                        visible = needsSetup,
                        enter = motion.expandIn(reducedMotion),
                        exit = motion.collapseOut(reducedMotion)
                    ) {
                        SetUpPill(container = container, content = content, modifier = Modifier.padding(top = 12.dp))
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            AnimatedContent(
                targetState = needsSetup && !compact,
                transitionSpec = { motion.fadeThrough(reducedMotion) },
                contentAlignment = Alignment.Center,
                label = "capsuleTrailing"
            ) { pill ->
                if (pill) {
                    SetUpPill(container = container, content = content)
                } else {
                    Box(
                        Modifier
                            .size(40.dp)
                            .drawBehind { drawCircle(content.value.copy(alpha = 0.12f)) },
                        contentAlignment = Alignment.Center
                    ) {
                        DrawnIcon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            tint = { content.value },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/** The capsule's line: the first word strong, the rest a shade quieter. */
private fun capsuleLine(words: List<String>, color: Color): AnnotatedString = buildAnnotatedString {
    words.forEachIndexed { i, word ->
        if (i == 0) {
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) { append(word) }
        } else {
            withStyle(SpanStyle(color = color.copy(alpha = 0.8f))) { append(" · $word") }
        }
    }
}

/**
 * "Set up", in the capsule's colors swapped. Not a target of its own: the capsule takes the tap.
 * Both colors are read while drawing, so the capsule's crossing tones don't recompose it.
 */
@Composable
private fun SetUpPill(container: State<Color>, content: State<Color>, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 40.dp)
            .drawBehind {
                val radius = 20.dp.toPx().coerceAtMost(size.minDimension / 2)
                drawRoundRect(content.value, cornerRadius = CornerRadius(radius))
            }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        BasicText("Set up", style = style, color = { container.value })
    }
}

/**
 * An icon tinted while drawing rather than while composing, for icons whose tint animates: the
 * painter is drawn through a tint filter built from [tint] on each frame.
 */
@Composable
private fun DrawnIcon(painter: Painter, tint: () -> Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clearAndSetSemantics { }
            .drawBehind { with(painter) { draw(size, colorFilter = ColorFilter.tint(tint())) } }
    )
}

// ---- Feel pair ----------------------------------------------------------------------------

/** Which corners of a feel tile face outward (32dp) rather than the seam (10dp). */
private class TileCorners(val topStart: Boolean, val topEnd: Boolean, val bottomEnd: Boolean, val bottomStart: Boolean)

/**
 * A feel tile's title as it's set: one word per line ("Toast notification" becomes
 * "Toast\nnotification"), so a long word shrinks to fit rather than breaking mid-word.
 */
internal fun feelTitleLines(title: String): String =
    title.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString("\n")

/**
 * Haptic feedback | Toast notification as a joined pair of toggle tiles, built like the
 * dashboard totals: a shape stamp bleeds off each outer corner, takes the setting's own shape
 * when on and sinks to a grey circle when off. Narrow screens and large text stack them.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FeelPair(
    haptic: Boolean,
    toast: Boolean,
    onHaptic: (Boolean) -> Unit,
    onToast: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    // Both titles share one size: if "notification" has to shrink to fit, "feedback" follows
    val titleCap = min(fontScale, 1.3f) / fontScale
    val titleSize = rememberSharedTextSize(min = 12.sp, max = (22f * titleCap).sp)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fullWidth = maxWidth
        val tileWidth = (fullWidth - 6.dp) / 2
        val stacked = tileWidth < 140.dp || fontScale >= 1.5f
        val hapticTile: @Composable (Modifier, TileCorners, Dp) -> Unit = { m, corners, width ->
            FeelTile(
                title = "Haptic feedback",
                icon = R.drawable.ic_vibration,
                on = haptic,
                onShape = MaterialShapes.SoftBoom,
                container = scheme.primaryContainer,
                onContainer = scheme.onPrimaryContainer,
                stamp = scheme.primary,
                onStamp = scheme.onPrimary,
                corners = corners,
                stampAtStart = true,
                stacked = stacked,
                tileWidth = width,
                wiggle = true,
                titleSize = titleSize,
                onToggle = onHaptic,
                modifier = m
            )
        }
        val toastTile: @Composable (Modifier, TileCorners, Dp) -> Unit = { m, corners, width ->
            FeelTile(
                title = "Toast notification",
                icon = R.drawable.ic_notifications,
                on = toast,
                onShape = MaterialShapes.Bun,
                container = scheme.secondaryContainer,
                onContainer = scheme.onSecondaryContainer,
                stamp = scheme.secondary,
                onStamp = scheme.onSecondary,
                corners = corners,
                stampAtStart = stacked,
                stacked = stacked,
                tileWidth = width,
                wiggle = false,
                titleSize = titleSize,
                onToggle = onToast,
                modifier = m
            )
        }
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                hapticTile(Modifier.fillMaxWidth(), TileCorners(true, true, false, false), fullWidth)
                toastTile(Modifier.fillMaxWidth(), TileCorners(false, false, true, true), fullWidth)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                hapticTile(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    TileCorners(topStart = true, topEnd = false, bottomEnd = false, bottomStart = true),
                    tileWidth
                )
                toastTile(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    TileCorners(topStart = false, topEnd = true, bottomEnd = true, bottomStart = false),
                    tileWidth
                )
            }
        }
    }
}

/**
 * One feel tile: the whole tile is the switch. On, it fills with its color and the stamp takes
 * [onShape]; off, it sinks to the surface and the stamp morphs back to a circle. All the tones
 * are read while drawing, so a toggle doesn't recompose the text every frame.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FeelTile(
    title: String,
    @DrawableRes icon: Int,
    on: Boolean,
    onShape: RoundedPolygon,
    container: Color,
    onContainer: Color,
    stamp: Color,
    onStamp: Color,
    corners: TileCorners,
    stampAtStart: Boolean,
    stacked: Boolean,
    tileWidth: Dp,
    wiggle: Boolean,
    titleSize: SharedTextSize,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    val off = animateFloatAsState(if (on) 0f else 1f, motion.defaultEffects, label = "feelOff")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.97f else 1f, motion.fastSpatial, label = "feelScale")
    val outer = animateDpAsState(if (pressed) 26.dp else 32.dp, motion.fastSpatialSpec(), label = "feelOuter")
    val inner = animateDpAsState(if (pressed) 16.dp else 10.dp, motion.fastSpatialSpec(), label = "feelInner")
    val stampColor = animateColorAsState(if (on) stamp else scheme.surfaceContainerHighest, motion.defaultColorEffects, label = "feelStamp")
    val stampIcon = animateColorAsState(if (on) onStamp else scheme.onSurfaceVariant, motion.defaultColorEffects, label = "feelStampIcon")
    val offContainer = scheme.surfaceContainerHigh
    val outlineColor = scheme.outlineVariant
    val offTitle = scheme.onSurface

    // The buzz shows: a quick wiggle as it turns on (never on first show)
    val wiggleTurn = remember { Animatable(0f) }
    var firstRun by remember { mutableStateOf(true) }
    LaunchedEffect(on) {
        if (firstRun) {
            firstRun = false
            return@LaunchedEffect
        }
        if (!wiggle || !on || reducedMotion) return@LaunchedEffect
        wiggleTurn.animateTo(12f, motion.fastSpatial)
        wiggleTurn.animateTo(-8f, motion.fastSpatial)
        wiggleTurn.animateTo(0f, motion.fastSpatial)
    }

    fun shapeNow(): RoundedCornerShape {
        fun c(isOuter: Boolean) = if (isOuter) outer.value else inner.value
        return RoundedCornerShape(c(corners.topStart), c(corners.topEnd), c(corners.bottomEnd), c(corners.bottomStart))
    }

    val stampSize = if (stacked) 72.dp else (tileWidth * 0.5f).coerceIn(72.dp, 88.dp)
    val bleed = if (stacked) 16.dp else stampSize * 0.22f

    Box(
        modifier = modifier
            .heightIn(min = if (stacked) 88.dp else 132.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                shape = shapeNow()
                clip = true
            }
            .drawBehind {
                drawRect(lerp(container, offContainer, off.value))
                if (off.value > 0f) {
                    // A hairline while off, so the grey tile keeps an edge on the background: the
                    // clip keeps the inner half of a 2dp stroke
                    drawOutline(
                        outline = shapeNow().createOutline(size, layoutDirection, this),
                        color = outlineColor.copy(alpha = 0.35f * off.value),
                        style = Stroke(2.dp.toPx())
                    )
                }
            }
            .toggleable(value = on, interactionSource = interaction, indication = ripple(), role = Role.Switch, onValueChange = onToggle)
            .semantics { contentDescription = title }
    ) {
        Box(
            Modifier
                .align(if (stampAtStart) Alignment.TopStart else Alignment.TopEnd)
                .offset(x = if (stampAtStart) -bleed else bleed, y = -bleed)
                .size(stampSize)
                .graphicsLayer { rotationZ = wiggleTurn.value }
        ) {
            MorphingShape(
                shape = if (on) onShape else MaterialShapes.Circle,
                color = { stampColor.value },
                modifier = Modifier.matchParentSize(),
                turnDegrees = 45f
            ) {
                DrawnIcon(
                    painter = painterResource(icon),
                    tint = { stampIcon.value },
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        val switch: @Composable (Modifier) -> Unit = { m ->
            ExpressiveSwitch(
                checked = on,
                onCheckedChange = null,
                filledContainer = if (on) container to onContainer else null,
                modifier = m.clearAndSetSemantics { }
            )
        }

        // Capped at 1.3x like the other display heads, so large text grows it without crowding
        val titleCap = min(fontScale, 1.3f) / fontScale
        val titleStyle = TextStyle(
            fontFamily = DisplayFont,
            fontWeight = FontWeight(900),
            fontSize = (22f * titleCap).sp,
            // In em so the lines tighten with the text when autoSize steps it down
            lineHeight = (26f / 22f).em,
            letterSpacing = (-0.5).sp
        )
        // One word per line and no soft wrapping: a word too wide for the tile shrinks the size
        // instead of the line breaker splitting it mid-word. Both tiles' titles share that size,
        // so when "notification" has to shrink, "feedback" shrinks with it
        val shownTitle = remember(title) { feelTitleLines(title) }
        val titleText: @Composable (Modifier) -> Unit = { m ->
            SharedFitText(
                text = shownTitle,
                style = titleStyle,
                group = titleSize,
                key = title,
                color = { lerp(onContainer, offTitle, off.value) },
                maxLines = 2,
                modifier = m.clearAndSetSemantics { }
            )
        }
        if (stacked && fontScale > 1.3f) {
            // Large text: the switch rides the stamp's row and the title takes the tile's whole
            // width below them, so no word is squeezed beside the stamp
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 16.dp)
            ) {
                Row {
                    Spacer(Modifier.weight(1f))
                    switch(Modifier)
                }
                Spacer(Modifier.height(16.dp))
                titleText(Modifier.fillMaxWidth())
            }
        } else if (stacked) {
            // The switch sits in line after the title, so the title takes all the width the
            // stamp and switch leave
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .padding(start = 68.dp, end = 14.dp, top = 16.dp, bottom = 16.dp)
            ) {
                titleText(Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                switch(Modifier)
            }
        } else {
            switch(
                Modifier
                    .align(if (stampAtStart) Alignment.TopEnd else Alignment.TopStart)
                    .padding(14.dp)
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                // The title starts below the stamp's visible edge and sits at the bottom
                Spacer(Modifier.height(stampSize * 0.78f + 6.dp))
                Spacer(Modifier.weight(1f))
                titleText(Modifier)
            }
        }
    }
}

// ---- Recent links -------------------------------------------------------------------------

/**
 * Recent links: a header that opens the log, and under it (siblings, not inside the header's
 * target) the Keep pills. Off, the row sinks toward the sheet and its badge greys; the badge
 * turns a leaf forward when the limit goes up and back when it goes down.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun RecentLinksRow(
    limit: Int?,
    saved: Int?,
    compact: Boolean,
    onOpen: () -> Unit,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale
    val shown = limit ?: RecentLinks.DEFAULT_LIMIT
    val isOff = shown == RecentLinks.OFF
    val off = rememberOff(!isOff)
    val interaction = remember { MutableInteractionSource() }

    val turn = remember { Animatable(0f) }
    var lastLimit by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(limit) {
        val previous = lastLimit
        lastLimit = limit
        if (previous == null || limit == null || previous == limit || reducedMotion) return@LaunchedEffect
        fun rank(v: Int) = if (v == RecentLinks.UNLIMITED) Int.MAX_VALUE else v
        val step = if (rank(limit) > rank(previous)) 90f else -90f
        turn.animateTo(turn.targetValue + step, motion.defaultSpatial)
    }

    val showCount = saved != null && !isOff
    val spoken = when {
        isOff -> "Recent links, off"
        saved == null -> "Recent links"
        saved == 0 -> "Recent links, none saved yet"
        else -> "Recent links, $saved saved"
    }
    val side = if (compact) 12.dp else 16.dp

    RuleRowShell(
        index = 0,
        count = 2,
        off = off,
        interaction = interaction,
        action = Modifier,
        // The log grows out of the whole row (container transform)
        modifier = modifier.pageOrigin(PageOriginKeys.SETTINGS_RECENT_LINKS, cornerRadius = RuleOuterCorner, color = scheme.surfaceBright)
    ) {
        Column(Modifier.weight(1f)) {
            // Shares the shell's interaction, so the whole row squashes while it's pressed
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(interaction, ripple(), role = Role.Button, onClickLabel = "Open recent links", onClick = onOpen)
                    .semantics { contentDescription = spoken }
                    .padding(start = side, end = 12.dp, top = if (compact) 12.dp else 14.dp, bottom = 8.dp)
            ) {
                ShapeBadge(
                    polygon = MaterialShapes.Clover4Leaf,
                    container = scheme.secondaryContainer,
                    content = scheme.onSecondaryContainer,
                    icon = R.drawable.ic_history,
                    size = if (compact) 40.dp else 48.dp,
                    turn = { turn.value },
                    muted = { off.value }
                )
                Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
                Column(
                    Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = 1f - 0.4f * off.value }
                        .clearAndSetSemantics { }
                ) {
                    Text(
                        text = "Recent links",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = if (compact) 2 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (showCount) {
                        val n = saved
                        Text(
                            text = if (n == 0) "None saved yet" else "$n saved",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (n == 0) FontWeight.Normal else FontWeight.SemiBold,
                            color = if (n == 0) scheme.onSurfaceVariant else scheme.secondary
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "Keep",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = side, bottom = 6.dp)
                    .clearAndSetSemantics { }
            )
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .padding(start = side, end = side, bottom = if (compact) 12.dp else 14.dp)
            ) {
                val equal = (maxWidth - 24.dp) / 5 >= 44.dp && fontScale <= 1.3f
                val pill: @Composable (Int, Modifier) -> Unit = { choice, m ->
                    FilterPill(
                        label = keepLabel(choice),
                        count = null,
                        selected = choice == shown,
                        onClick = { onPick(choice) },
                        spoken = keepSpoken(choice),
                        modifier = m,
                        equalWidth = equal
                    )
                }
                if (equal) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup()
                    ) {
                        RecentLinks.LIMIT_CHOICES.forEach { choice -> pill(choice, Modifier.weight(1f)) }
                    }
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.selectableGroup()
                    ) {
                        RecentLinks.LIMIT_CHOICES.forEach { choice -> pill(choice, Modifier) }
                    }
                }
            }
        }
    }
}

private fun keepLabel(choice: Int): String = when (choice) {
    RecentLinks.OFF -> "Off"
    RecentLinks.UNLIMITED -> "All"
    else -> choice.toString()
}

private fun keepSpoken(choice: Int): String = when (choice) {
    RecentLinks.OFF -> "Keep none"
    RecentLinks.UNLIMITED -> "Keep all"
    else -> "Keep the last $choice"
}

/** Asks before a lower limit (or Off) deletes saved links; Cancel keeps the old limit. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KeepGuardDialog(newLimit: Int, saved: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val stopping = newLimit == RecentLinks.OFF
    val lost = linksLost(newLimit, saved)
    SheetDialog(
        title = if (stopping) "Stop saving links?" else "Keep only the last $newLimit?",
        onDismiss = onDismiss,
        body = when {
            stopping && saved == 1 -> "The saved link will be deleted."
            stopping -> "All $saved saved links will be deleted."
            lost == 1 -> "1 older link will be deleted."
            else -> "$lost older links will be deleted."
        },
        footer = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        SheetOptionRow(
            index = 0,
            count = 1,
            polygon = MaterialShapes.Slanted,
            badge = scheme.errorContainer,
            onBadge = scheme.onErrorContainer,
            icon = R.drawable.ic_delete,
            title = if (stopping) "Delete and stop saving" else "Delete older links",
            line = null,
            titleColor = scheme.error,
            onClick = onConfirm
        )
    }
}

// ---- Rows that open something -------------------------------------------------------------

/** A sheet row that opens a page or a dialog: badge, title, optional line and a chevron. */
@Composable
private fun NavRow(
    index: Int,
    count: Int,
    polygon: RoundedPolygon,
    badge: Color,
    onBadge: Color,
    @DrawableRes icon: Int,
    title: String,
    subline: String?,
    compact: Boolean,
    onClickLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    RuleRowShell(
        index = index,
        count = count,
        off = NotOff,
        interaction = interaction,
        action = Modifier
            .clickable(interaction, ripple(), role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 12.dp else 14.dp),
        modifier = modifier
    ) {
        ShapeBadge(polygon, badge, onBadge, icon, if (compact) 40.dp else 48.dp)
        Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = if (compact) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subline != null) {
                Text(
                    text = subline,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = GoogleSansCode),
                    color = scheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

// ---- About --------------------------------------------------------------------------------

/**
 * About SaneLink as a sheet dialog: a mark that morphs from an upset Boom to a calm cookie
 * ("insane to sane", tap to see it again) and keeps turning, the wordmark, three facts, and two
 * asks: donate, and star the repo on GitHub.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun AboutSaneLinkDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val motion = LocalMotionScheme.current
    val reducedMotion = rememberReducedMotion()
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale

    var sane by remember { mutableStateOf(reducedMotion) }
    // Lets the dialog window settle before the morph runs
    LaunchedEffect(Unit) {
        if (!sane) {
            delay(180)
            sane = true
        }
    }
    var replay by remember { mutableStateOf<Job?>(null) }
    val markColor by animateColorAsState(
        if (sane) scheme.primaryContainer else scheme.surfaceContainerHighest, motion.defaultColorEffects, label = "aboutMark"
    )

    val openSource: () -> Unit = {
        scope.launch { context.performClickHapticIfEnabled() }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, SOURCE_URL.toUri()))
        } catch (_: ActivityNotFoundException) {
            // No browser: nothing to open it with
        }
    }
    val openDonate: () -> Unit = {
        scope.launch { context.performClickHapticIfEnabled() }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, DONATE_URL.toUri()))
        } catch (_: ActivityNotFoundException) {
            // No browser: nothing to open it with
        }
    }

    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(ListSheetCorner), color = scheme.surfaceContainerHigh) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                MorphingShape(
                    shape = if (sane) MaterialShapes.Cookie12Sided else MaterialShapes.Boom,
                    color = { markColor },
                    turnDegrees = 60f,
                    spin = rememberSlowSpin(active = sane && !reducedMotion),
                    modifier = Modifier
                        .size(if (fontScale > 1.3f) 80.dp else 96.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            scope.launch { context.performClickHapticIfEnabled() }
                            replay?.cancel()
                            replay = scope.launch {
                                sane = false
                                delay(1_000)
                                sane = true
                            }
                        }
                        .clearAndSetSemantics { }
                ) {
                    AnimatedContent(
                        targetState = sane,
                        transitionSpec = { motion.fadeThrough(reducedMotion) },
                        label = "aboutFace"
                    ) { calm ->
                        Icon(
                            painter = painterResource(if (calm) R.drawable.ic_sentiment_calm else R.drawable.ic_sentiment_extremely_dissatisfied),
                            contentDescription = null,
                            tint = if (calm) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                AutoFitTitleText(
                    text = "SaneLink",
                    targetFontSize = 34.sp,
                    minFontSize = 20.sp,
                    color = scheme.onSurface,
                    autoScroll = false,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Cleans trackers out of links, on your phone, without internet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                val facts = listOf("Made by" to "GamerJagdish", "License" to "MIT", "Rules from" to "ClearURLs")
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    facts.forEachIndexed { i, (label, value) ->
                        Surface(
                            shape = expressiveSegmentShape(i, facts.size, 6.dp, RuleOuterCorner),
                            color = scheme.surfaceBright,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clearAndSetSemantics { contentDescription = "$label $value" }
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                // Centers the text in the row's minimum height
                                verticalArrangement = Arrangement.Center,
                                itemVerticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.onSurface
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    AboutLinkCard(
                        polygon = MaterialShapes.Cookie9Sided,
                        icon = R.drawable.ic_favorite,
                        title = "Support SaneLink",
                        line = "Donate to keep it going",
                        index = 0,
                        count = 2,
                        onClick = openDonate
                    )
                    AboutLinkCard(
                        polygon = MaterialShapes.Sunny,
                        icon = R.drawable.ic_star,
                        title = "Give it a star",
                        line = "It's free and open source",
                        index = 1,
                        count = 2,
                        onClick = openSource
                    )
                }
                Spacer(Modifier.height(20.dp))
                PressableSurface(
                    onClick = onDismiss,
                    color = scheme.primary,
                    contentColor = scheme.onPrimary,
                    restingCorner = 28,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text("Done", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** Degrees for a shape that keeps turning, slowly and evenly. Holds its angle while not [active]. */
@Composable
private fun rememberSlowSpin(active: Boolean): () -> Float {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(active) {
        // A full circle per repeat, so starting over can't be seen
        if (active) angle.animateTo(angle.value + 360f, infiniteRepeatable(tween(28_000, easing = LinearEasing)))
    }
    return { angle.value }
}

/**
 * A friendly ask in About (donate, star): an icon on an expressive shape, a title and a line,
 * in the facts' row color so it reads as part of the sheet. [index]/[count] group several cards
 * like the facts; a press squishes it and softens the outer corners.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AboutLinkCard(
    polygon: RoundedPolygon,
    @DrawableRes icon: Int,
    title: String,
    line: String,
    index: Int,
    count: Int,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionScheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, motion.fastSpatial, label = "aboutCardScale")
    val outer by animateDpAsState(if (pressed) 16.dp else RuleOuterCorner, motion.fastSpatialSpec(), label = "aboutCardCorner")
    Surface(
        onClick = onClick,
        shape = expressiveSegmentShape(index, count, 6.dp, outer),
        color = scheme.surfaceBright,
        contentColor = scheme.onSurface,
        interactionSource = interaction,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = "$title. $line"
                onClick(label = "Open in browser") { onClick(); true }
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            ShapeBadge(
                polygon = polygon,
                container = scheme.primaryContainer,
                content = scheme.onPrimaryContainer,
                icon = icon,
                size = 44.dp
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(painterResource(R.drawable.ic_open_in_new), contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}
