package com.sanelink.app

import kotlinx.coroutines.flow.merge
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import com.sanelink.app.ui.components.HeaderBar
import com.sanelink.app.ui.components.LocalBottomBarHeight
import com.sanelink.app.ui.components.BottomBarCorner
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.LaunchedEffect
import com.sanelink.app.ui.screens.OnboardingScreen
import com.sanelink.app.ui.screens.RecentLinksScreen
import com.sanelink.app.ui.theme.pageTransition
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import com.sanelink.app.ui.theme.titleSwapTransition
import com.sanelink.app.ui.screens.PatchPrefillSaver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import com.sanelink.app.util.OrientationPolicy
import com.sanelink.app.util.performClickHaptic
import android.content.res.Configuration
import android.os.Build
import android.view.View
import android.window.SplashScreenView
import androidx.annotation.RequiresApi
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import com.sanelink.app.core.model.CustomRule
import com.sanelink.app.ui.components.LocalPageOrigins
import com.sanelink.app.ui.components.PageHost
import com.sanelink.app.ui.components.PageOriginKeys
import com.sanelink.app.ui.components.PageOrigins
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.blur.material3.Material3
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.foundation.lazy.rememberLazyListState
import com.sanelink.app.ui.components.AutoFitTitleText
import com.sanelink.app.ui.components.LocalHazeState
import com.sanelink.app.ui.components.PortalSplash
import com.sanelink.app.ui.components.SplashHandoff
import com.sanelink.app.ui.screens.AddEditCustomRuleScreen
import com.sanelink.app.ui.screens.AutoSanitizeScreen
import com.sanelink.app.ui.screens.BuiltInRuleDetailScreen
import com.sanelink.app.ui.screens.PatchPrefill
import com.sanelink.app.ui.screens.HomeScreen
import com.sanelink.app.ui.screens.RulesScreen
import com.sanelink.app.ui.screens.SettingsScreen
import com.sanelink.app.ui.theme.ExpressiveShapeTokens
import com.sanelink.app.ui.theme.LocalMotionScheme
import com.sanelink.app.ui.theme.SaneLinkTheme
import com.sanelink.app.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

private enum class ActiveScreen {
    MAIN,
    CUSTOM_RULE,
    BUILT_IN_DETAIL,
    AUTO_SANITIZE,
    RECENT_LINKS,
    ONBOARDING
}

private const val KEY_PORTAL_SPLASH_DONE = "portal_splash_done"
private const val MAIN_PAGE_COUNT = 3
private const val RULES_PAGE_COUNT = 2

/** Arguments of the open page, kept while it animates closed. */
private class HeldPageArgs {
    var editingCustomRule: CustomRule? = null
    var providerId: String = ""
    var startPatchMode: Boolean = false
    var patchPrefill: PatchPrefill? = null
}

class MainActivity : ComponentActivity() {

    // Rotation and size changes recreate this activity (no configChanges in the manifest), so
    // onCreate re-applies the policy; entering or leaving multi-window is reported here too.
    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        applyOrientationPolicy(newConfig, isInMultiWindowMode)
    }

    private fun applyOrientationPolicy(
        config: Configuration,
        inMultiWindow: Boolean = isInMultiWindowMode
    ) {
        val target = OrientationPolicy.requestedOrientationFor(
            smallestScreenWidthDp = config.smallestScreenWidthDp,
            isInMultiWindowMode = inMultiWindow
        )
        if (requestedOrientation != target) {
            requestedOrientation = target
        }
    }

    // X-style portal launch animation (cold start only)
    private var showPortalSplash by mutableStateOf(false)

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Launching while the phone is sideways restarts the activity in portrait before the
        // animation can finish; only an animation that already played counts as done.
        outState.putBoolean(KEY_PORTAL_SPLASH_DONE, !showPortalSplash)
    }
    private var splashHandoff by mutableStateOf<SplashHandoff?>(null)
    // Set as soon as the system splash reports in, even if the hand-off itself waits a little.
    private var systemSplashSeen = false

    /**
     * Hands the screen from the system splash to PortalSplash without the default fade.
     *
     * The system splash plays the first beat of the portal animation (`avd_splash_logo`) while
     * the app starts. If the app is ready before that finishes, the hand-off waits for its last
     * frame, then PortalSplash continues from exactly there, lined up with where the platform
     * drew the icon.
     */
    @RequiresApi(Build.VERSION_CODES.S)
    private fun handOffSplash(splashView: SplashScreenView) {
        systemSplashSeen = true
        if (!showPortalSplash || splashHandoff != null) {
            dismissSplash(splashView)
            return
        }
        val icon = splashView.iconView?.takeIf { it.width > 0 }
        val bounds = icon?.let {
            val loc = IntArray(2)
            it.getLocationInWindow(loc)
            Rect(
                loc[0].toFloat(),
                loc[1].toFloat(),
                (loc[0] + it.width).toFloat(),
                (loc[1] + it.height).toFloat()
            )
        }
        val animStart = splashView.iconAnimationStart
        val animDuration = splashView.iconAnimationDuration
        val introPlayed = icon != null && animStart != null && animDuration != null
        val remainingMs = if (introPlayed) {
            animStart!!.toEpochMilli() + animDuration!!.toMillis() - System.currentTimeMillis()
        } else {
            0L
        }
        val handOff = Runnable {
            splashHandoff = SplashHandoff(bounds, introPlayed, reveal = { dismissSplash(splashView) })
        }
        if (remainingMs > 0) splashView.postDelayed(handOff, remainingMs) else handOff.run()
    }

    /**
     * remove() tears the animated icon's surface down before the app's next frame is on screen,
     * which flashes a frame with no logo at all. Hiding the splash first takes it away in step
     * with that frame; the removal follows once the frame is committed.
     */
    @RequiresApi(Build.VERSION_CODES.S)
    private fun dismissSplash(splashView: SplashScreenView) {
        splashView.visibility = View.INVISIBLE
        splashView.viewTreeObserver.registerFrameCommitCallback { splashView.remove() }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyOrientationPolicy(resources.configuration)
        showPortalSplash = savedInstanceState?.getBoolean(KEY_PORTAL_SPLASH_DONE) != true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener(::handOffSplash)
        } else {
            // No system splash icon before Android 12: PortalSplash plays everything itself.
            splashHandoff = SplashHandoff(iconBounds = null, introPlayed = false)
        }
        
        // True edge-to-edge with transparent bars and zero OS contrast scrim
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            @Suppress("DEPRECATION")
            window.isStatusBarContrastEnforced = false
        }

        setContent {
            SaneLinkTheme {
                PortalSplash(
                    visible = showPortalSplash,
                    handoff = splashHandoff,
                    onSplashMissing = {
                        if (!systemSplashSeen) {
                            splashHandoff = SplashHandoff(iconBounds = null, introPlayed = false)
                        }
                    },
                    onFinished = { showPortalSplash = false }
                ) {
                val scope = rememberCoroutineScope()
                // Main screens: Dashboard, Rules (Built-in | Custom), Settings. Hoisted so the page
                // (and the blur behind the nav bar) survive opening and closing sub-pages.
                val mainPagerState = rememberPagerState { MAIN_PAGE_COUNT }
                val rulesPagerState = rememberPagerState { RULES_PAGE_COUNT } // 0: Built-in, 1: Custom
                val hazeState = rememberHazeState()

                // Hoist lazy list states so scrolling in RulesScreen is strictly preserved across screen navigations
                val builtInListState = rememberLazyListState()
                val customListState = rememberLazyListState()

                // Full-screen page navigation states
                var isAddingCustomRule by rememberSaveable { mutableStateOf(false) }
                // Saved by id so an edit survives rotation; the rule itself comes from the repository
                var editingCustomRuleId by rememberSaveable { mutableStateOf<String?>(null) }
                val savedCustomRules by SaneLinkApp.instance.repository.customRules.collectAsState()
                val editingCustomRule = editingCustomRuleId?.let { id -> savedCustomRules.firstOrNull { it.id == id } }
                // Each opening of the custom rule editor starts fresh, even one made while it's still closing
                var customRuleSession by rememberSaveable { mutableIntStateOf(0) }
                var viewingBuiltInProviderId by rememberSaveable { mutableStateOf<String?>(null) }
                var builtInStartPatchMode by rememberSaveable { mutableStateOf(false) }
                var builtInPatchPrefill by rememberSaveable(stateSaver = PatchPrefillSaver) { mutableStateOf<PatchPrefill?>(null) }
                var viewingAutoSanitize by rememberSaveable { mutableStateOf(false) }
                var viewingRecentLinks by rememberSaveable { mutableStateOf(false) }
                var viewingOnboarding by rememberSaveable { mutableStateOf(false) }
                var onboardingChecked by rememberSaveable { mutableStateOf(false) }
                // First launch: open the welcome guide (decided while the splash is still showing).
                // Guarded with rememberSaveable so an orientation recreation on launch never drops it.
                LaunchedEffect(Unit) {
                    if (!onboardingChecked) {
                        val needed = SaneLinkApp.instance.preferences.onboardingNeeded.first()
                        onboardingChecked = true
                        if (needed) viewingOnboarding = true
                    }
                }

                val activeScreen = when {
                    viewingOnboarding -> ActiveScreen.ONBOARDING
                    isAddingCustomRule || editingCustomRule != null -> ActiveScreen.CUSTOM_RULE
                    viewingBuiltInProviderId != null -> ActiveScreen.BUILT_IN_DETAIL
                    viewingAutoSanitize -> ActiveScreen.AUTO_SANITIZE
                    viewingRecentLinks -> ActiveScreen.RECENT_LINKS
                    else -> ActiveScreen.MAIN
                }

                val motionScheme = LocalMotionScheme.current
                val isReducedMotion = rememberReducedMotion()

                val pageOrigins = remember { PageOrigins() }
                // The element the open page grew out of, so it can shrink back into it
                var pageOriginKey by rememberSaveable { mutableStateOf<String?>(null) }
                val pageFocusManager = LocalFocusManager.current
                val pageKeyboard = LocalSoftwareKeyboardController.current
                fun openPage(originKey: String?, open: () -> Unit) {
                    // A page opening over the screens takes the keyboard with it (say, a rule
                    // tapped while the Rules search was focused)
                    pageFocusManager.clearFocus()
                    pageKeyboard?.hide()
                    pageOriginKey = originKey
                    open()
                }

                // A closing page keeps showing what it was opened with, even once the state
                // behind it is cleared (otherwise it would empty out while animating away)
                val held = remember { HeldPageArgs() }
                when (activeScreen) {
                    ActiveScreen.CUSTOM_RULE -> held.editingCustomRule = editingCustomRule
                    ActiveScreen.BUILT_IN_DETAIL -> {
                        held.providerId = viewingBuiltInProviderId ?: held.providerId
                        held.startPatchMode = builtInStartPatchMode
                        held.patchPrefill = builtInPatchPrefill
                    }
                    else -> Unit
                }

                val closeActiveScreen: () -> Unit = {
                    when (activeScreen) {
                        ActiveScreen.CUSTOM_RULE -> {
                            isAddingCustomRule = false
                            editingCustomRuleId = null
                        }
                        ActiveScreen.BUILT_IN_DETAIL -> {
                            viewingBuiltInProviderId = null
                            builtInStartPatchMode = false
                            builtInPatchPrefill = null
                        }
                        ActiveScreen.ONBOARDING -> {
                            // Backing out of the guide counts as done, like Skip
                            scope.launch { SaneLinkApp.instance.preferences.setOnboardingDone() }
                            viewingOnboarding = false
                        }
                        ActiveScreen.RECENT_LINKS -> viewingRecentLinks = false
                        ActiveScreen.AUTO_SANITIZE -> viewingAutoSanitize = false
                        ActiveScreen.MAIN -> Unit
                    }
                }

                CompositionLocalProvider(LocalPageOrigins provides pageOrigins) {
                PageHost(
                    page = activeScreen.takeIf { it != ActiveScreen.MAIN },
                    originOf = { pageOriginKey?.let(pageOrigins::resolve) },
                    onBack = closeActiveScreen,
                    main = {
                            Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            topBar = {
                                CenterAlignedTopAppBar(
                                    title = {
                                        AnimatedContent(
                                            targetState = when (mainPagerState.currentPage) {
                                                0 -> "SaneLink"
                                                1 -> "Sanitization Rules"
                                                else -> "Settings"
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            transitionSpec = { motionScheme.titleSwapTransition(isReducedMotion) },
                                            label = "topBarTitleTransition"
                                        ) { titleText ->
                                            AutoFitTitleText(
                                                text = titleText,
                                                modifier = Modifier.padding(horizontal = 8.dp)
                                            )
                                        }
                                    },
                                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.background
                                    ),
                                    // The space under the title is each page's, where it fades scrolled content
                                    windowInsets = HeaderBar.windowInsets,
                                    expandedHeight = HeaderBar.Height
                                )
                            }
                        ) { innerPadding ->
                            val focusManager = LocalFocusManager.current
                            val keyboardController = LocalSoftwareKeyboardController.current
                            val isHapticEnabled by SaneLinkApp.instance.preferences.hapticFeedbackEnabled.collectAsState(initial = true)
                            val hapticEnabled by rememberUpdatedState(isHapticEnabled)

                            // Landing on another screen (swipe or nav bar): drop the keyboard
                            LaunchedEffect(mainPagerState, rulesPagerState) {
                                snapshotFlow { mainPagerState.settledPage to rulesPagerState.settledPage }
                                    .drop(1)
                                    .collect {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                            }
                            // The tick: a tap ticks in its own click; a swipe ticks the moment its
                            // destination is decided (on release, or as the drag passes halfway),
                            // not when the slide has finished settling
                            LaunchedEffect(mainPagerState, rulesPagerState) {
                                var swiping = false
                                launch {
                                    merge(
                                        mainPagerState.interactionSource.interactions,
                                        rulesPagerState.interactionSource.interactions
                                    ).collect { if (it is DragInteraction.Start) swiping = true }
                                }
                                launch {
                                    snapshotFlow { mainPagerState.isScrollInProgress || rulesPagerState.isScrollInProgress }
                                        .collect { moving -> if (!moving) swiping = false }
                                }
                                snapshotFlow { mainPagerState.targetPage to rulesPagerState.targetPage }
                                    .drop(1)
                                    .collect { if (swiping && hapticEnabled) performClickHaptic() }
                            }

                            var bottomBarHeightPx by remember { mutableIntStateOf(0) }
                            val bottomBarHeight = with(LocalDensity.current) { bottomBarHeightPx.toDp() }
                            CompositionLocalProvider(
                                LocalHazeState provides hazeState,
                                LocalBottomBarHeight provides bottomBarHeight
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    // Lateral: the main screens are peers, so they slide in unison under the
                                    // finger. Rules nests its own Built-in | Custom pager; a swipe past either
                                    // end of it carries on here. All screens stay composed, so a swipe never
                                    // has to build the next screen mid-animation.
                                    HorizontalPager(
                                        state = mainPagerState,
                                        beyondViewportPageCount = MAIN_PAGE_COUNT - 1,
                                        flingBehavior = PagerDefaults.flingBehavior(
                                            state = mainPagerState,
                                            snapAnimationSpec = motionScheme.defaultPageSpec()
                                        ),
                                        key = { it },
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(top = innerPadding.calculateTopPadding())
                                    ) { page ->
                                        when (page) {
                                            0 -> HomeScreen(
                                                onOpenRecentLinks = { openPage(PageOriginKeys.HOME_RECENT_LINKS) { viewingRecentLinks = true } },
                                                onOpenAutoSanitize = { openPage(PageOriginKeys.HOME_AUTO_SANITIZE) { viewingAutoSanitize = true } }
                                            )
                                            1 -> RulesScreen(
                                                subTabPagerState = rulesPagerState,
                                                parentPagerState = mainPagerState,
                                                onAddCustomRule = {
                                                    openPage(PageOriginKeys.ADD_CUSTOM_RULE) {
                                                        customRuleSession++
                                                        isAddingCustomRule = true
                                                    }
                                                },
                                                onEditCustomRule = { rule ->
                                                    openPage(PageOriginKeys.customRule(rule.id)) {
                                                        customRuleSession++
                                                        editingCustomRuleId = rule.id
                                                    }
                                                },
                                                onSelectBuiltInRule = { providerId ->
                                                    openPage(PageOriginKeys.builtInRule(providerId)) {
                                                        viewingBuiltInProviderId = providerId
                                                        builtInStartPatchMode = false
                                                        builtInPatchPrefill = null
                                                    }
                                                },
                                                builtInListState = builtInListState,
                                                customListState = customListState,
                                                openedOriginKey = pageOriginKey.takeIf {
                                                    activeScreen == ActiveScreen.BUILT_IN_DETAIL || activeScreen == ActiveScreen.CUSTOM_RULE
                                                }
                                            )
                                            else -> SettingsScreen(
                                                onOpenAutoSanitize = { openPage(PageOriginKeys.AUTO_SANITIZE) { viewingAutoSanitize = true } },
                                                onOpenRecentLinks = { openPage(PageOriginKeys.SETTINGS_RECENT_LINKS) { viewingRecentLinks = true } },
                                                onOpenOnboarding = { openPage(PageOriginKeys.SETTINGS_ONBOARDING) { viewingOnboarding = true } }
                                            )
                                        }
                                    }

                                // Docked frosted navigation bar: full width at the bottom, its top corners
                                // curved like the dashboard's Recent sheet, the screens blurred beneath it
                                val navBarShape = RoundedCornerShape(topStart = BottomBarCorner, topEnd = BottomBarCorner)
                                val blurStyle = HazeBlurStyle.Material3()

                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .onSizeChanged { bottomBarHeightPx = it.height }
                                        .clip(navBarShape)
                                        .hazeBlur(
                                            input = HazeInput.Sources(hazeState),
                                            style = blurStyle,
                                            performanceMode = HazePerformanceMode.Performance
                                        ),
                                    shape = navBarShape,
                                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f),
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp
                                ) {
                                Column(Modifier.padding(top = 6.dp)) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp,
                                    // The gesture area is added below the items instead
                                    windowInsets = WindowInsets(0, 0, 0, 0),
                                    modifier = Modifier.height(64.dp)
                                ) {
                                    val navItems = listOf(
                                        Triple("Dashboard", R.drawable.ic_cleaning_services, 0),
                                        Triple("Rules", R.drawable.ic_shield, 1),
                                        Triple("Settings", R.drawable.ic_settings, 2)
                                    )

                                    navItems.forEach { (title, iconRes, index) ->
                                        val isSelected = mainPagerState.currentPage == index
                                        val iconScale by animateFloatAsState(
                                            targetValue = if (isSelected) 1.15f else 1.0f,
                                            animationSpec = motionScheme.fastSpatial,
                                            label = "navIconScale_$index"
                                        )

                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = {
                                                // Ticks at once, then slides across like a swipe
                                                if (mainPagerState.currentPage != index) {
                                                    if (hapticEnabled) performClickHaptic()
                                                    scope.launch {
                                                        if (isReducedMotion) {
                                                            mainPagerState.scrollToPage(index)
                                                        } else {
                                                            mainPagerState.animateScrollToPage(index, animationSpec = motionScheme.defaultPageSpec())
                                                        }
                                                    }
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    painter = painterResource(iconRes),
                                                    contentDescription = title,
                                                    modifier = Modifier.graphicsLayer {
                                                        scaleX = iconScale
                                                        scaleY = iconScale
                                                    }
                                                )
                                            },
                                            label = { Text(title, fontWeight = FontWeight.SemiBold) },
                                            colors = NavigationBarItemDefaults.colors(
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        )
                                    }
                                }
                                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                                }
                            }
                        }
                    }
                }
            },
                    pageContent = { currentScreen ->
                    when (currentScreen) {
                        ActiveScreen.CUSTOM_RULE -> key(customRuleSession) {
                            AddEditCustomRuleScreen(
                                ruleToEdit = held.editingCustomRule,
                                onBack = {
                                    isAddingCustomRule = false
                                    editingCustomRuleId = null
                                },
                                onSave = { rule ->
                                    scope.launch {
                                        SaneLinkApp.instance.repository.saveCustomRule(rule)
                                        rulesPagerState.scrollToPage(1) // Back on the Custom tab, to see the saved rule
                                        isAddingCustomRule = false
                                        editingCustomRuleId = null
                                    }
                                },
                                onPatchBuiltIn = { providerId, prefill ->
                                    pageOriginKey = null
                                    builtInPatchPrefill = prefill
                                    isAddingCustomRule = false
                                    editingCustomRuleId = null
                                    viewingBuiltInProviderId = providerId
                                    builtInStartPatchMode = true
                                }
                            )
                        }
                        ActiveScreen.BUILT_IN_DETAIL -> {
                            val currentProviderId = held.providerId
                            BuiltInRuleDetailScreen(
                                providerId = currentProviderId,
                                initialPatchMode = held.startPatchMode,
                                prefill = held.patchPrefill,
                                onClose = {
                                    viewingBuiltInProviderId = null
                                    builtInStartPatchMode = false
                                    builtInPatchPrefill = null
                                },
                                onSavePatch = { patch ->
                                    scope.launch {
                                        SaneLinkApp.instance.repository.saveUserPatch(patch)
                                    }
                                },
                                onResetPatch = {
                                    scope.launch {
                                        SaneLinkApp.instance.repository.resetUserPatch(currentProviderId)
                                    }
                                }
                            )
                        }
                        ActiveScreen.ONBOARDING -> {
                            OnboardingScreen(
                                onFinish = { setUpAutoClean ->
                                    scope.launch { SaneLinkApp.instance.preferences.setOnboardingDone() }
                                    viewingOnboarding = false
                                    if (setUpAutoClean) {
                                        pageOriginKey = null
                                        viewingAutoSanitize = true
                                    }
                                }
                            )
                        }
                        ActiveScreen.RECENT_LINKS -> {
                            RecentLinksScreen(onBack = { viewingRecentLinks = false })
                        }
                        ActiveScreen.AUTO_SANITIZE -> {
                            AutoSanitizeScreen(onBack = { viewingAutoSanitize = false })
                        }
                        ActiveScreen.MAIN -> Unit
                    }
                    }
                )
                }
}
            }
}
    }
}
