package com.sanelink.app

import kotlinx.coroutines.flow.first
import androidx.compose.runtime.LaunchedEffect
import com.sanelink.app.ui.screens.OnboardingScreen
import com.sanelink.app.ui.screens.RecentLinksScreen
import com.sanelink.app.ui.theme.tabSwitchTransition
import com.sanelink.app.ui.theme.titleSwapTransition
import com.sanelink.app.ui.screens.PatchPrefillSaver
import androidx.compose.runtime.getValue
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
import androidx.activity.compose.BackHandler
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
     * The system splash plays the first half of the portal animation (`avd_splash_logo`) while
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
                var selectedTab by rememberSaveable { mutableIntStateOf(0) }
                var rulesSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: Built-in, 1: Custom

                // Hoist lazy list states so scrolling in RulesScreen is strictly preserved across screen navigations
                val builtInListState = rememberLazyListState()
                val customListState = rememberLazyListState()

                // Full-screen page navigation states
                var isAddingCustomRule by rememberSaveable { mutableStateOf(false) }
                // Saved by id so an edit survives rotation; the rule itself comes from the repository
                var editingCustomRuleId by rememberSaveable { mutableStateOf<String?>(null) }
                val savedCustomRules by SaneLinkApp.instance.repository.customRules.collectAsState()
                val editingCustomRule = editingCustomRuleId?.let { id -> savedCustomRules.firstOrNull { it.id == id } }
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

                // Material 3 Expressive forward/backward shared axis container transition
                AnimatedContent(
                    targetState = activeScreen,
                    transitionSpec = {
                        val isNavigatingBack = targetState == ActiveScreen.MAIN
                        if (isReducedMotion) {
                            fadeIn(animationSpec = motionScheme.fastEffects)
                                .togetherWith(fadeOut(animationSpec = motionScheme.fastEffects))
                        } else if (!isNavigatingBack) {
                            // Forward hierarchical navigation into sub-screen (M3 Shared Axis scale + slide)
                            (slideInHorizontally(
                                animationSpec = motionScheme.defaultSpatialSpec(),
                                initialOffsetX = { fullWidth -> fullWidth / 4 }
                            ) + scaleIn(
                                animationSpec = motionScheme.defaultSpatialSpec(),
                                initialScale = 0.92f
                            ) + fadeIn(
                                animationSpec = motionScheme.fastEffects
                            )).togetherWith(
                                slideOutHorizontally(
                                    animationSpec = motionScheme.defaultSpatialSpec(),
                                    targetOffsetX = { fullWidth -> -fullWidth / 6 }
                                ) + scaleOut(
                                    animationSpec = motionScheme.defaultSpatialSpec(),
                                    targetScale = 0.95f
                                ) + fadeOut(
                                    animationSpec = motionScheme.fastEffects
                                )
                            )
                        } else {
                            // Backward navigation returning to main screen
                            (slideInHorizontally(
                                animationSpec = motionScheme.defaultSpatialSpec(),
                                initialOffsetX = { fullWidth -> -fullWidth / 6 }
                            ) + scaleIn(
                                animationSpec = motionScheme.defaultSpatialSpec(),
                                initialScale = 0.95f
                            ) + fadeIn(
                                animationSpec = motionScheme.fastEffects
                            )).togetherWith(
                                slideOutHorizontally(
                                    animationSpec = motionScheme.defaultSpatialSpec(),
                                    targetOffsetX = { fullWidth -> fullWidth / 4 }
                                ) + scaleOut(
                                    animationSpec = motionScheme.defaultSpatialSpec(),
                                    targetScale = 0.92f
                                ) + fadeOut(
                                    animationSpec = motionScheme.fastEffects
                                )
                            )
                        }
                    },
                    label = "screenTransition"
                ) { currentScreen ->
                    when (currentScreen) {
                        ActiveScreen.CUSTOM_RULE -> {
                            BackHandler {
                                isAddingCustomRule = false
                                editingCustomRuleId = null
                            }

                            AddEditCustomRuleScreen(
                                ruleToEdit = editingCustomRule,
                                onBack = {
                                    isAddingCustomRule = false
                                    editingCustomRuleId = null
                                },
                                onSave = { rule ->
                                    scope.launch {
                                        SaneLinkApp.instance.repository.saveCustomRule(rule)
                                        rulesSubTab = 1 // Immediately return to the Custom tab to see the saved/updated rule
                                        isAddingCustomRule = false
                                        editingCustomRuleId = null
                                    }
                                },
                                onPatchBuiltIn = { providerId, prefill ->
                                    builtInPatchPrefill = prefill
                                    isAddingCustomRule = false
                                    editingCustomRuleId = null
                                    viewingBuiltInProviderId = providerId
                                    builtInStartPatchMode = true
                                }
                            )
                        }
                        ActiveScreen.BUILT_IN_DETAIL -> {
                            val currentProviderId = viewingBuiltInProviderId ?: ""
                            BuiltInRuleDetailScreen(
                                providerId = currentProviderId,
                                initialPatchMode = builtInStartPatchMode,
                                prefill = builtInPatchPrefill,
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
                                    if (setUpAutoClean) viewingAutoSanitize = true
                                }
                            )
                        }
                        ActiveScreen.RECENT_LINKS -> {
                            BackHandler { viewingRecentLinks = false }
                            RecentLinksScreen(onBack = { viewingRecentLinks = false })
                        }
                        ActiveScreen.AUTO_SANITIZE -> {
                            BackHandler { viewingAutoSanitize = false }
                            AutoSanitizeScreen(onBack = { viewingAutoSanitize = false })
                        }
                        ActiveScreen.MAIN -> {
                            Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            topBar = {
                                CenterAlignedTopAppBar(
                                    title = {
                                        AnimatedContent(
                                            targetState = when (selectedTab) {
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
                                    )
                                )
                            }
                        ) { innerPadding ->
                            val hazeState = rememberHazeState()
                            val density = LocalDensity.current
                            val focusManager = LocalFocusManager.current
                            val keyboardController = LocalSoftwareKeyboardController.current
                            val isHapticEnabled by SaneLinkApp.instance.preferences.hapticFeedbackEnabled.collectAsState(initial = true)

                            val triggerAppHaptic = {
                                if (isHapticEnabled) {
                                    performClickHaptic()
                                }
                            }

                            val onSwipeForward = {
                                when {
                                    selectedTab == 0 -> {
                                        selectedTab = 1
                                        rulesSubTab = 0
                                        triggerAppHaptic()
                                    }
                                    selectedTab == 1 && rulesSubTab == 0 -> {
                                        rulesSubTab = 1
                                        triggerAppHaptic()
                                    }
                                    selectedTab == 1 && rulesSubTab == 1 -> {
                                        selectedTab = 2
                                        triggerAppHaptic()
                                    }
                                }
                            }

                            val onSwipeBackward = {
                                when {
                                    selectedTab == 2 -> {
                                        selectedTab = 1
                                        rulesSubTab = 1
                                        triggerAppHaptic()
                                    }
                                    selectedTab == 1 && rulesSubTab == 1 -> {
                                        rulesSubTab = 0
                                        triggerAppHaptic()
                                    }
                                    selectedTab == 1 && rulesSubTab == 0 -> {
                                        selectedTab = 0
                                        triggerAppHaptic()
                                    }
                                }
                            }

                            val swipeModifier = Modifier.pointerInput(selectedTab, rulesSubTab) {
                                var totalDragX = 0f
                                val velocityTracker = VelocityTracker()
                                val dragThreshold = with(density) { 48.dp.toPx() }
                                val minFlingVelocity = with(density) { 350.dp.toPx() }

                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        totalDragX = 0f
                                        velocityTracker.resetTracking()
                                    },
                                    onDragEnd = {
                                        val velocityX = velocityTracker.calculateVelocity().x
                                        val isSwipeForward = velocityX < -minFlingVelocity || (totalDragX < -dragThreshold && velocityX < 100f)
                                        val isSwipeBackward = velocityX > minFlingVelocity || (totalDragX > dragThreshold && velocityX > -100f)

                                        if (isSwipeForward) {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            onSwipeForward()
                                        } else if (isSwipeBackward) {
                                            focusManager.clearFocus()
                                            keyboardController?.hide()
                                            onSwipeBackward()
                                        }
                                        totalDragX = 0f
                                    },
                                    onDragCancel = {
                                        totalDragX = 0f
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        totalDragX += dragAmount
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    }
                                )
                            }

                            CompositionLocalProvider(LocalHazeState provides hazeState) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    // Edge-to-edge screen content with spring-driven directional tab transition
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(top = innerPadding.calculateTopPadding())
                                            .then(swipeModifier)
                                    ) {
                                        AnimatedContent(
                                            targetState = selectedTab,
                                            transitionSpec = { motionScheme.tabSwitchTransition(if (targetState > initialState) 1 else -1, isReducedMotion) },
                                            label = "tabContentTransition"
                                        ) { tab ->
                                            when (tab) {
                                                0 -> HomeScreen(onOpenRecentLinks = { viewingRecentLinks = true })
                                                1 -> RulesScreen(
                                                    selectedSubTab = rulesSubTab,
                                                    onSubTabChanged = { rulesSubTab = it },
                                                    onAddCustomRule = { isAddingCustomRule = true },
                                                    onEditCustomRule = { rule -> editingCustomRuleId = rule.id },
                                                    onSelectBuiltInRule = { providerId ->
                                                        viewingBuiltInProviderId = providerId
                                                        builtInStartPatchMode = false
                                                        builtInPatchPrefill = null
                                                    },
                                                    builtInListState = builtInListState,
                                                    customListState = customListState
                                                )
                                                2 -> SettingsScreen(
                                                    onOpenAutoSanitize = { viewingAutoSanitize = true },
                                                    onOpenRecentLinks = { viewingRecentLinks = true },
                                                    onOpenOnboarding = { viewingOnboarding = true }
                                                )
                                            }
                                        }
                                    }

                                // Floating Expressive Frosted Blur Navigation Bar
                                val navBarShape = ExpressiveShapeTokens.ShapeExtraLargeIncreased
                                val blurStyle = HazeBlurStyle.Material3()

                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 20.dp)
                                        .navigationBarsPadding()
                                        .padding(bottom = 12.dp)
                                        .clip(navBarShape)
                                        .hazeBlur(
                                            input = HazeInput.Sources(hazeState),
                                            style = blurStyle,
                                            performanceMode = HazePerformanceMode.Performance
                                        ),
                                    shape = navBarShape,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.75f),
                                    tonalElevation = 0.dp,
                                    shadowElevation = 0.dp
                                ) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    tonalElevation = 0.dp,
                                    modifier = Modifier.height(64.dp)
                                ) {
                                    val navItems = listOf(
                                        Triple("Dashboard", R.drawable.ic_cleaning_services, 0),
                                        Triple("Rules", R.drawable.ic_shield, 1),
                                        Triple("Settings", R.drawable.ic_settings, 2)
                                    )

                                    navItems.forEach { (title, iconRes, index) ->
                                        val isSelected = selectedTab == index
                                        val iconScale by animateFloatAsState(
                                            targetValue = if (isSelected) 1.15f else 1.0f,
                                            animationSpec = motionScheme.fastSpatial,
                                            label = "navIconScale_$index"
                                        )

                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = {
                                                // Same feel as swiping: drop focus, hide the keyboard, tick
                                                if (selectedTab != index) {
                                                    focusManager.clearFocus()
                                                    keyboardController?.hide()
                                                    triggerAppHaptic()
                                                    selectedTab = index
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
}
