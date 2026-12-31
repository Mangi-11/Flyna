package io.github.mangi.flyna.ui.navigation

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.mangi.flyna.R
import io.github.mangi.flyna.apps.SelectableEntry
import io.github.mangi.flyna.apps.SidebarCatalogState
import io.github.mangi.flyna.config.ModulePreferences
import io.github.mangi.flyna.config.OutsideTapCloseMode
import io.github.mangi.flyna.config.PinnedTarget
import io.github.mangi.flyna.framework.FrameworkConnectionState
import io.github.mangi.flyna.platform.DisplayCornerGeometry
import io.github.mangi.flyna.ui.component.CornerTriggerPreview
import io.github.mangi.flyna.ui.component.CornerTriggerPreviewState
import io.github.mangi.flyna.ui.component.LocalTopAppBarCenterObstructionStart
import io.github.mangi.flyna.ui.component.LocalTopAppBarTitleAlpha
import io.github.mangi.flyna.ui.component.LocalTopBarStartInset
import io.github.mangi.flyna.ui.component.LocalTopLayer
import io.github.mangi.flyna.ui.component.PageBackdropBox
import io.github.mangi.flyna.ui.component.TopLayerHost
import io.github.mangi.flyna.ui.component.TopLayerState
import io.github.mangi.flyna.ui.component.captureBackdrop
import io.github.mangi.flyna.ui.component.isInMultiWindowMode
import io.github.mangi.flyna.ui.component.rememberBlurBackdrop
import io.github.mangi.flyna.ui.component.rememberIsWideScreen
import io.github.mangi.flyna.ui.screen.home.HomeScreen
import io.github.mangi.flyna.ui.screen.pinned.PinnedAppsScreen
import io.github.mangi.flyna.ui.screen.settings.AboutScreen
import io.github.mangi.flyna.ui.screen.settings.SettingsScreen
import io.github.mangi.flyna.ui.screen.settings.ThemeSettingsScreen
import io.github.mangi.flyna.ui.theme.ThemeConfig
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.glass.All
import top.yukonga.miuix.kmp.icon.glass.HomeFill
import top.yukonga.miuix.kmp.icon.glass.SettingsFill
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Composable
internal fun FlynaNavigation(
    state: FrameworkConnectionState,
    themeConfig: ThemeConfig,
    navRailExpanded: Boolean,
    apps: List<SelectableEntry>,
    sidebarCatalog: SidebarCatalogState,
    onNavRailExpandedChange: (Boolean) -> Unit,
    onThemeConfigChange: (ThemeConfig) -> Unit,
    onRefreshCatalog: (Boolean) -> Unit,
    onCancelCatalog: () -> Unit,
    onModuleEnabledChange: (Boolean) -> Unit,
    onCornerSidesChange: (Boolean, Boolean) -> Unit,
    onCornerArcLengthChange: (Int) -> Unit,
    onCornerArcWidthChange: (Int) -> Unit,
    onOutsideTapCloseModeChange: (OutsideTapCloseMode) -> Unit,
    onHandleSwipeUpToMiniEnabledChange: (Boolean) -> Unit,
    onKeepDockedResumedChange: (Boolean) -> Unit,
    onKeepDockedWhenLockedChange: (Boolean) -> Unit,
    onPauseInLandscapeChange: (Boolean) -> Unit,
    onPauseInGameModeChange: (Boolean) -> Unit,
    onRequestScopes: () -> Unit,
    onPinnedTargetsChange: (List<PinnedTarget>) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val backStack = rememberNavBackStack<AppRoute>(AppRoute.Main)
    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val useNavigationRail = rememberIsWideScreen()
    val railState = if (useNavigationRail) {
        rememberGlassNavigationRailState(initialExpanded = navRailExpanded)
    } else {
        null
    }
    val mainPagerState = rememberMainPagerState(
        pagerState = pagerState,
        animatePageChanges = railState == null || !railState.expanded,
    )

    LaunchedEffect(mainPagerState.pagerState.currentPage) {
        mainPagerState.syncPage()
    }
    if (railState != null) {
        LaunchedEffect(railState.expanded) {
            onNavRailExpandedChange(railState.expanded)
        }
    }

    val swipeBackDirection = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
        NavSwipeDirection.RightToLeft
    } else {
        NavSwipeDirection.LeftToRight
    }
    val popBackStack = remember(backStack) {
        {
            if (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
            Unit
        }
    }
    val pushRoute = remember(backStack) {
        { route: AppRoute ->
            if (backStack.lastOrNull() != route) {
                backStack.add(route)
            }
        }
    }

    var suppressNavTransition by remember { mutableStateOf(false) }
    LaunchedEffect(backStack.size, backStack.lastOrNull()) {
        if (suppressNavTransition) {
            delay(50.milliseconds)
            suppressNavTransition = false
        }
    }
    val navTransition = if (suppressNavTransition) InstantNavTransition else NavTransitions.MiuixDefault

    MainScreenBackHandler(mainPagerState, backStack)

    val topLayer = remember { TopLayerState() }
    val sidebarBackdrop = if (useNavigationRail) rememberBlurBackdrop(themeConfig.blurEnabled) else null

    val homeLabel = stringResource(R.string.nav_home)
    val pinnedLabel = stringResource(R.string.nav_pinned)
    val settingsLabel = stringResource(R.string.nav_settings)
    val glassNavItems = remember(homeLabel, pinnedLabel, settingsLabel) {
        listOf(
            GlassNavigationItem(icon = MiuixIcons.Glass.HomeFill, label = homeLabel, contentDescription = homeLabel),
            GlassNavigationItem(icon = MiuixIcons.Glass.All, label = pinnedLabel, contentDescription = pinnedLabel),
            GlassNavigationItem(icon = MiuixIcons.Glass.SettingsFill, label = settingsLabel, contentDescription = settingsLabel),
        )
    }

    // 根 Scaffold 承担全屏弹层宿主，位于 PageBackdropBox 之外以防止自采样。
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
    ) {
        CompositionLocalProvider(LocalTopLayer provides topLayer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (useNavigationRail) Modifier.background(MiuixTheme.colorScheme.surface) else Modifier)
                    .then(if (useNavigationRail) Modifier.clipToBounds() else Modifier),
            ) {
                PageBackdropBox(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .captureBackdrop(sidebarBackdrop),
                    ) {
                        val topAppBarTitleAlpha = remember(railState) {
                            if (railState != null) {
                                { railState.progress }
                            } else {
                                DefaultTopAppBarTitleAlpha
                            }
                        }
                        val topBarStartInset = remember(railState) {
                            if (railState != null) {
                                { (GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) * railState.progress }
                            } else {
                                DefaultTopBarStartInset
                            }
                        }
                        val centerObstructionStart =
                            if (railState != null && !railState.expanded && railState.collapsedWidth > 0.dp) {
                                railState.collapsedStart
                            } else {
                                Dp.Unspecified
                            }
                        CompositionLocalProvider(
                            LocalTopAppBarTitleAlpha provides topAppBarTitleAlpha,
                            LocalTopAppBarCenterObstructionStart provides centerObstructionStart,
                            LocalTopBarStartInset provides topBarStartInset,
                        ) {
                            val navCornerRadius = if (isInMultiWindowMode()) 0.dp else rememberNavSystemCornerRadius()
                            NavDisplay(
                                backStack = backStack,
                                modifier = Modifier.fillMaxSize(),
                                onBack = popBackStack,
                                transition = navTransition,
                                effects = NavDisplayEffects(
                                    cornerClipRadius = navCornerRadius,
                                    backdropColor = MiuixTheme.colorScheme.surface,
                                ),
                            ) {
                                entry<AppRoute.Main>(swipeDismiss = swipeBackDirection) {
                                    CompositionLocalProvider(
                                        LocalTopAppBarCenterObstructionStart provides Dp.Unspecified,
                                    ) {
                                        MainTabHost(
                                            state = state,
                                            themeConfig = themeConfig,
                                            apps = apps,
                                            sidebarCatalog = sidebarCatalog,
                                            mainPagerState = mainPagerState,
                                            useNavigationRail = useNavigationRail,
                                            glassNavItems = glassNavItems,
                                            onRefreshCatalog = onRefreshCatalog,
                                            onCancelCatalog = onCancelCatalog,
                                            onModuleEnabledChange = onModuleEnabledChange,
                                            onCornerSidesChange = onCornerSidesChange,
                                            onCornerArcLengthChange = onCornerArcLengthChange,
                                            onCornerArcWidthChange = onCornerArcWidthChange,
                                            onOutsideTapCloseModeChange = onOutsideTapCloseModeChange,
                                            onHandleSwipeUpToMiniEnabledChange = onHandleSwipeUpToMiniEnabledChange,
                                            onKeepDockedResumedChange = onKeepDockedResumedChange,
                                            onKeepDockedWhenLockedChange = onKeepDockedWhenLockedChange,
                                            onPauseInLandscapeChange = onPauseInLandscapeChange,
                                            onPauseInGameModeChange = onPauseInGameModeChange,
                                            onRequestScopes = onRequestScopes,
                                            onPinnedTargetsChange = onPinnedTargetsChange,
                                            onNavigateTheme = { pushRoute(AppRoute.ThemeSettings) },
                                            onExportBackup = onExportBackup,
                                            onImportBackup = onImportBackup,
                                            onNavigateAbout = { pushRoute(AppRoute.About) },
                                        )
                                    }
                                }
                                entry<AppRoute.ThemeSettings>(swipeDismiss = swipeBackDirection) {
                                    ThemeSettingsScreen(
                                        themeConfig = themeConfig,
                                        onThemeConfigChange = onThemeConfigChange,
                                        onBack = popBackStack,
                                    )
                                }
                                entry<AppRoute.About>(swipeDismiss = swipeBackDirection) {
                                    AboutScreen(onBack = popBackStack)
                                }
                            }
                        }
                    }
                    if (railState != null) {
                        val currentRoute = backStack.lastOrNull()
                        GlassNavigationRail(
                            items = glassNavItems,
                            selectedIndex = if (currentRoute is AppRoute.Main) mainPagerState.selectedPage else -1,
                            onSelect = { index ->
                                if (currentRoute !is AppRoute.Main) {
                                    suppressNavTransition = true
                                    while (backStack.size > 1) {
                                        backStack.removeLastOrNull()
                                    }
                                }
                                mainPagerState.animateToPage(index)
                            },
                            backdrop = sidebarBackdrop,
                            state = railState,
                        )
                    }
                }
                TopLayerHost(topLayer)
            }
        }
    }
}

@Composable
private fun MainTabHost(
    state: FrameworkConnectionState,
    themeConfig: ThemeConfig,
    apps: List<SelectableEntry>,
    sidebarCatalog: SidebarCatalogState,
    mainPagerState: MainPagerState,
    useNavigationRail: Boolean,
    glassNavItems: List<GlassNavigationItem>,
    onRefreshCatalog: (Boolean) -> Unit,
    onCancelCatalog: () -> Unit,
    onModuleEnabledChange: (Boolean) -> Unit,
    onCornerSidesChange: (Boolean, Boolean) -> Unit,
    onCornerArcLengthChange: (Int) -> Unit,
    onCornerArcWidthChange: (Int) -> Unit,
    onOutsideTapCloseModeChange: (OutsideTapCloseMode) -> Unit,
    onHandleSwipeUpToMiniEnabledChange: (Boolean) -> Unit,
    onKeepDockedResumedChange: (Boolean) -> Unit,
    onKeepDockedWhenLockedChange: (Boolean) -> Unit,
    onPauseInLandscapeChange: (Boolean) -> Unit,
    onPauseInGameModeChange: (Boolean) -> Unit,
    onRequestScopes: () -> Unit,
    onPinnedTargetsChange: (List<PinnedTarget>) -> Unit,
    onNavigateTheme: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onNavigateAbout: () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val cornerGeometry = remember(context, configuration) {
        DisplayCornerGeometry.read(
            context,
            ModulePreferences.DEFAULT_CORNER_ARC_LENGTH_DP,
            ModulePreferences.DEFAULT_CORNER_ARC_WIDTH_DP,
        )
    }
    val pixelsPerDp =
        cornerGeometry?.let { it.thickness / ModulePreferences.DEFAULT_CORNER_ARC_WIDTH_DP }
            ?: LocalDensity.current.density
    val arcLengthRange = remember(cornerGeometry, pixelsPerDp) {
        val maxDp = cornerGeometry?.maxArcLengthDp(pixelsPerDp) ?: ModulePreferences.MAX_CORNER_ARC_LENGTH_DP
        ModulePreferences.MIN_CORNER_ARC_LENGTH_DP..maxDp
    }
    val previewState = remember {
        CornerTriggerPreviewState(
            initialLengthDp = state.settings.cornerArcLengthDp.coerceIn(arcLengthRange),
            initialWidthDp = state.settings.cornerArcWidthDp,
        )
    }
    previewState.syncConfirmed(
        confirmedLengthDp = state.settings.cornerArcLengthDp.coerceIn(arcLengthRange),
        confirmedWidthDp = state.settings.cornerArcWidthDp,
    )
    val featuresEnabled = state.canChangeSettings && state.settings.enabled
    LaunchedEffect(mainPagerState.selectedPage, featuresEnabled) {
        if (mainPagerState.selectedPage != PAGE_SETTINGS || !featuresEnabled) {
            previewState.dismiss()
        }
    }

    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = mainPagerState.pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
    val pagerContent: @Composable (Modifier, Dp) -> Unit = { pagerModifier, bottomPadding ->
        HorizontalPager(
            state = mainPagerState.pagerState,
            modifier = pagerModifier.pagerGestureOverride(
                pagerState = mainPagerState.pagerState,
                flingBehavior = pagerFlingBehavior,
                mode = PagerInterceptionMode.CrossAxis,
            ),
            userScrollEnabled = false,
            pageNestedScrollConnection = PagerGestureNestedScrollConnection,
            verticalAlignment = Alignment.Top,
            flingBehavior = pagerFlingBehavior,
            overscrollEffect = null,
        ) { page ->
            when (page) {
                PAGE_HOME -> HomeScreen(
                    state = state,
                    apps = apps,
                    sidebarEntries = sidebarCatalog.entries,
                    bottomPadding = bottomPadding,
                    onToggleModule = onModuleEnabledChange,
                    onRequestScopes = onRequestScopes,
                    onCornerSidesChange = onCornerSidesChange,
                    onOutsideTapCloseModeChange = onOutsideTapCloseModeChange,
                    onOpenPinnedApps = { mainPagerState.animateToPage(PAGE_PINNED) },
                    onOpenGestureSettings = { mainPagerState.animateToPage(PAGE_SETTINGS) },
                )
                PAGE_PINNED -> PinnedAppsScreen(
                    state = state,
                    apps = apps,
                    sidebarCatalog = sidebarCatalog,
                    bottomPadding = bottomPadding,
                    onRefreshCatalog = onRefreshCatalog,
                    onCancelCatalog = onCancelCatalog,
                    onPinnedTargetsChange = onPinnedTargetsChange,
                )
                else -> SettingsScreen(
                    state = state,
                    themeConfig = themeConfig,
                    previewState = previewState,
                    arcLengthRange = arcLengthRange,
                    bottomPadding = bottomPadding,
                    onCornerSidesChange = onCornerSidesChange,
                    onCornerArcLengthChange = onCornerArcLengthChange,
                    onCornerArcWidthChange = onCornerArcWidthChange,
                    onOutsideTapCloseModeChange = onOutsideTapCloseModeChange,
                    onHandleSwipeUpToMiniEnabledChange = onHandleSwipeUpToMiniEnabledChange,
                    onKeepDockedResumedChange = onKeepDockedResumedChange,
                    onKeepDockedWhenLockedChange = onKeepDockedWhenLockedChange,
                    onPauseInLandscapeChange = onPauseInLandscapeChange,
                    onPauseInGameModeChange = onPauseInGameModeChange,
                    onNavigateTheme = onNavigateTheme,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onNavigateAbout = onNavigateAbout,
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (useNavigationRail) {
            val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            pagerContent(Modifier.fillMaxSize(), bottomInset)
        } else {
            val bottomBarBackdrop = rememberBlurBackdrop(themeConfig.blurEnabled)
            val navBarAlphaState = animateFloatAsState(
                targetValue = if (previewState.isActive) 0.15f else 1f,
                animationSpec = folmeSpring(damping = 1f, response = 0.25f),
                label = "navBarPreviewAlpha",
            )
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                popupHost = {},
                bottomBar = {
                    GlassNavigationBar(
                        items = glassNavItems,
                        selectedIndex = mainPagerState.selectedPage,
                        onSelect = { mainPagerState.animateToPage(it) },
                        backdrop = bottomBarBackdrop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .graphicsLayer { alpha = navBarAlphaState.value },
                    )
                },
            ) { padding ->
                pagerContent(
                    Modifier
                        .fillMaxSize()
                        .captureBackdrop(bottomBarBackdrop),
                    padding.calculateBottomPadding(),
                )
            }
        }
        CornerTriggerPreview(
            state = previewState,
            geometry = cornerGeometry,
            leftEnabled = state.settings.leftCornerEnabled,
            rightEnabled = state.settings.rightCornerEnabled,
        )
    }
}

@Stable
private class MainPagerState(
    val pagerState: PagerState,
    private val coroutineScope: CoroutineScope,
    private val animatePageChanges: Boolean,
) {
    var selectedPage by mutableIntStateOf(pagerState.currentPage)
        private set

    var isNavigating by mutableStateOf(false)
        private set

    private var navJob: Job? = null

    fun animateToPage(targetIndex: Int) {
        if (targetIndex == selectedPage) return
        navJob?.cancel()
        selectedPage = targetIndex
        isNavigating = true
        navJob = coroutineScope.launch {
            val myJob = coroutineContext.job
            try {
                if (animatePageChanges) {
                    pagerState.springAnimateToPage(targetIndex)
                } else {
                    pagerState.scrollToPage(targetIndex)
                }
            } finally {
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != targetIndex) {
                        selectedPage = pagerState.currentPage
                    }
                }
            }
        }
    }

    fun syncPage() {
        if (!isNavigating && selectedPage != pagerState.currentPage) {
            selectedPage = pagerState.currentPage
        }
    }
}

@Composable
private fun rememberMainPagerState(
    pagerState: PagerState,
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
    animatePageChanges: Boolean = true,
): MainPagerState = remember(pagerState, coroutineScope, animatePageChanges) {
    MainPagerState(pagerState, coroutineScope, animatePageChanges)
}

@Composable
private fun MainScreenBackHandler(
    mainState: MainPagerState,
    backStack: NavBackStack,
) {
    val backEnabled by remember(backStack) {
        computedStateOf {
            backStack.lastOrNull() is AppRoute.Main &&
                backStack.size == 1 &&
                mainState.selectedPage != PAGE_HOME
        }
    }
    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = backEnabled,
        onBackCompleted = { mainState.animateToPage(PAGE_HOME) },
    )
}

private val InstantNavTransition: NavTransition = navGraphicsTransition(
    opaqueDepth = 1f,
    dismissDirection = NavSwipeDirection.None,
    motion = NavMotion(
        programmatic = NavSettleSpec.Tween(durationMillis = 0, easing = LinearEasing),
    ),
) {}

private val DefaultTopAppBarTitleAlpha: () -> Float = { 1f }
private val DefaultTopBarStartInset: () -> Dp = { 0.dp }

private const val PAGE_HOME = 0
private const val PAGE_PINNED = 1
private const val PAGE_SETTINGS = 2
private const val PAGE_COUNT = 3
