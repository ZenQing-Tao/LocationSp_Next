package io.github.zenqingtao.nearfold.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.zenqingtao.nearfold.ui.BuildConfig
import io.github.zenqingtao.nearfold.ui.R
import io.github.zenqingtao.nearfold.data.model.AppState
import io.github.zenqingtao.nearfold.data.model.MapPickMode
import io.github.zenqingtao.nearfold.ui.components.AppMapController
import io.github.zenqingtao.nearfold.ui.components.AppMapView
import io.github.zenqingtao.nearfold.ui.liquid.AndroidFloatingBottomBar
import io.github.zenqingtao.nearfold.ui.liquid.FloatingBottomBarItem
import io.github.zenqingtao.nearfold.ui.screen.spoofing.SpoofingIntent
import io.github.zenqingtao.nearfold.ui.theme.AccentBlue
import io.github.zenqingtao.nearfold.utils.InitialViewport
import io.github.zenqingtao.nearfold.viewmodel.MainViewModel
import io.github.zenqingtao.nearfold.viewmodel.UpdateViewModel
import io.github.zenqingtao.nearfold.viewmodel.getIgnoredVersion
import io.github.zenqingtao.nearfold.viewmodel.getLastMapZoom
import io.github.zenqingtao.nearfold.viewmodel.handleSpoofingIntent
import io.github.zenqingtao.nearfold.viewmodel.isDomesticEnvironment
import io.github.zenqingtao.nearfold.viewmodel.setIgnoredVersion
import io.github.zenqingtao.nearfold.viewmodel.setLastMapZoom
import kotlinx.coroutines.delay
import org.koin.androidx.compose.koinViewModel
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

/**
 * 进入主界面后多久才去检查更新。
 *
 * 更新检查要和地图首屏抢带宽，而首屏只需要几秒，让它先跑完更划算；
 * 这个延迟同时也保证冷启动时不会因为一次网络请求影响首帧流畅度。
 */
private const val STARTUP_UPDATE_CHECK_DELAY_MS = 6_000L

enum class BottomTab(val icon: ImageVector) {
    Location(Icons.Rounded.MyLocation),
    Route(Icons.Rounded.Route),
    Features(Icons.Rounded.Extension),
    Info(Icons.Rounded.Settings);

    @Composable
    fun getLabel(): String {
        return when (this) {
            Location -> stringResource(R.string.tab_location)
            Route -> stringResource(R.string.tab_route)
            Features -> stringResource(R.string.tab_features)
            Info -> stringResource(R.string.tab_info)
        }
    }
}

enum class MainSubScreen {
    None,
    CoordinateConfig,
    ScannerMap,
    ManageData,
    Update,
    LanguageSettings,
    ThemeSettings,
    MapEngineSettings,
    SignatureAuth,
    RootDiagnostics,
    VendorScheme,
    MotionRealism,
    BackgroundKeepAlive,
    EnvTokens,
    SystemHookApps,
    TrajectoryRecord
}

@Composable
fun MainScaffoldScreen(
    viewModel: MainViewModel,
    uiState: AppState
) {
    val pageCount = BottomTab.values().size
    var selectedTab by remember { mutableIntStateOf(BottomTab.Location.ordinal) }
    var currentSubScreen by remember { mutableStateOf(MainSubScreen.None) }
    var activeSubScreen by remember { mutableStateOf(MainSubScreen.None) }
    var mapController by remember { mutableStateOf<AppMapController?>(null) }
    val currentSelectedTab by rememberUpdatedState(selectedTab)
    // 选点模式会在弹窗里随时切换，而三个地图监听器是长期存活的闭包，
    // 直接读 uiState.mapPickMode 会拿到注册那一刻的旧值，必须走 rememberUpdatedState。
    val currentPickMode by rememberUpdatedState(uiState.mapPickMode)

    // 路线页在「点击选点」模式下暂存用户刚点的位置，等按「添加第 N 点」时才落成路点，
    // 与视觉中心模式「先瞄准、后确认」的节奏保持一致。
    // 视觉中心模式下恒为 null，RouteTab 不会读它。
    var routeTapPick by remember { mutableStateOf<Pair<Double, Double>?>(null) }

    // 离开路线页后残留的待确认点已无意义，顺手清掉，免得下次进来看到旧标记。
    LaunchedEffect(selectedTab) {
        if (selectedTab != BottomTab.Route.ordinal) routeTapPick = null
    }

    // 切回视觉中心模式时，点击暂存的点不该留着——
    // 两种模式对「选点」的语义不同，混着残留会让人以为模式没生效。
    LaunchedEffect(uiState.mapPickMode) {
        if (uiState.mapPickMode != MapPickMode.TAP) routeTapPick = null
    }

    // 首帧 moveCamera 会触发一次相机停稳，视觉中心模式会把那次「中心点」当成用户选点。
    // 这个计数器记录还要跳过几次停稳回调，避免刚算好的初始坐标又被写回输入框。
    var suppressCameraConfirmCount by remember { mutableIntStateOf(0) }

    val isDark = isSystemInDarkTheme()
    val updateViewModel: UpdateViewModel = koinViewModel()

    val backdrop = rememberLayerBackdrop()

    val updateUiState by updateViewModel.uiState.collectAsState()
    var hasAutoCheckedUpdates by remember { mutableStateOf(false) }
    var showStartupUpdateDialog by remember { mutableStateOf(false) }
    val targetReleases = remember(updateUiState.releases, uiState.checkBetaUpdates) {
        if (uiState.checkBetaUpdates) updateUiState.releases else updateUiState.releases.filter { !it.isPrerelease }
    }
    val latestRelease = targetReleases.firstOrNull()

    // 启动时不在首帧就去敲网络：
    // 这个检查要发 HTTPS 请求 + 解析 JSON，和地图瓦片、字体加载抢同样的带宽与 CPU，
    // 而用户此刻最关心的是「地图出来没有」，不是「有没有新版本」。
    // 挪到进入主界面一段时间之后，把首屏资源优先让出去。
    LaunchedEffect(Unit) {
        delay(STARTUP_UPDATE_CHECK_DELAY_MS)
        updateViewModel.fetchReleases()
    }

    // 检测到未被忽略的新版本时弹出启动更新提示框
    LaunchedEffect(targetReleases, updateUiState.isLoading) {
        if (!hasAutoCheckedUpdates && !updateUiState.isLoading && targetReleases.isNotEmpty()) {
            if (latestRelease != null) {
                val latestVersion = latestRelease.versionName
                val currentVersion = BuildConfig.VERSION_NAME
                val ignoredVersion = viewModel.getIgnoredVersion()
                if (isNewerVersion(
                        latestVersion,
                        currentVersion
                    ) && latestVersion != ignoredVersion
                ) {
                    showStartupUpdateDialog = true
                }
            }
            hasAutoCheckedUpdates = true
        }
    }

    LaunchedEffect(currentSubScreen) {
        if (currentSubScreen != MainSubScreen.None) {
            activeSubScreen = currentSubScreen
        }
    }

    // 针对非首页 Tab（路线/功能/信息）的系统返回拦截：返回到定位首页
    BackHandler(enabled = currentSubScreen == MainSubScreen.None && selectedTab != BottomTab.Location.ordinal) {
        selectedTab = BottomTab.Location.ordinal
    }

    LaunchedEffect(selectedTab, mapController, uiState.mapType) {
        if (selectedTab == 0) {
            mapController?.clear()
            mapController?.setMapType(uiState.mapType)
        }
    }

    val selectPage: (Int) -> Unit = { index ->
        selectedTab = index.coerceIn(0, pageCount - 1)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                AnimatedVisibility(
                    visible = currentSubScreen == MainSubScreen.None,
                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 14.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        AndroidFloatingBottomBar(
                            selectedIndex = { selectedTab },
                            onSelected = selectPage,
                            backdrop = backdrop,
                            tabsCount = pageCount
                        ) {
                            BottomTab.values().forEachIndexed { index, tab ->
                                val isSelected = selectedTab == index
                                FloatingBottomBarItem(
                                    modifier = Modifier.defaultMinSize(minWidth = 76.dp),
                                    onClick = { selectPage(index) }
                                ) {
                                    val label = tab.getLabel()
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = label,
                                        tint = if (isSelected) AccentBlue else MaterialTheme.colorScheme.onSurface.copy(
                                            alpha = if (isDark) 0.65f else 0.70f
                                        ),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) AccentBlue else MaterialTheme.colorScheme.onSurface.copy(
                                            alpha = if (isDark) 0.65f else 0.70f
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
            ) {
                // 底层地图层（定位与路线 Tab 共享）
                Box(modifier = Modifier.fillMaxSize()) {
                    AppMapView(
                        modifier = Modifier.fillMaxSize(),
                        mapEngine = uiState.mapEngine,
                        isDomestic = viewModel.isDomesticEnvironment(),
                        onMapReady = { controller ->
                            mapController = controller
                            controller.disableUiControls()
                            controller.setMapType(uiState.mapType)

                            // 首帧视野：层级用上次记住的（没记过就 z13），坐标做合法性校验。
                            //
                            // 原实现是写死 z15 加天安门兜底，有两处代价：
                            //   1. z15 一屏连预取要几十块瓦片，冷缓存下每块 1~2 秒（跨境 CDN），
                            //      首屏就卡在等瓦片上；z13 只要几块。
                            //   2. 定位未回来时坐标为空，兜底天安门会让首帧在北京拉一轮瓦片，
                            //      而定位回调只改坐标输入框、**不移动相机**（见 applyNativeLocation），
                            //      结果就是「人不在北京，屏幕上却是北京」。
                            //
                            // 注意只在首次 onMapReady 设置：后续切引擎/切样式会重建 controller，
                            // 若每次都重置相机，用户切图回来的视野会被无故拉回去。
                            val initialCamera = InitialViewport.decide(
                                savedLat = uiState.latitudeInput,
                                savedLng = uiState.longitudeInput,
                                savedZoom = viewModel.getLastMapZoom()
                            )
                            controller.moveCamera(
                                initialCamera.lat,
                                initialCamera.lng,
                                initialCamera.zoom
                            )

                            // 首帧这次 moveCamera 会让相机停稳，进而触发 OnCameraIdle。
                            // 视觉中心模式下那个回调会把「相机中心」确认为选点，于是刚算好的
                            // 兜底坐标又被写回坐标输入框——修复等于白修。这里记下「要跳过几次停稳」。
                            //
                            // 采信了真实历史位置时跳过一次：那个坐标本来就是用户的，无需再确认。
                            // 走的是兜底坐标时不跳，让用户拖动后仍能正常选点（此时相机已被用户接管）。
                            suppressCameraConfirmCount =
                                if (initialCamera.hasPosition) 1 else 0

                            controller.setOnCameraChangeListener { lat, lng ->
                                // 相机停稳时顺手记住当前层级，下次打开直接回到这里。
                                // 用停稳回调而不是移动回调：拖动过程中会高频触发，没必要每次都写盘。
                                mapController?.cameraZoom?.toFloat()?.let { zoom ->
                                    viewModel.setLastMapZoom(zoom)
                                }

                                // 首帧定位产生的这一次停稳不当作选点，见上面的说明。
                                if (suppressCameraConfirmCount > 0) {
                                    suppressCameraConfirmCount--
                                    return@setOnCameraChangeListener
                                }
                                // 只有「视觉中心选点」模式才由相机停稳来确认选点。
                                // 点击模式下拖动/缩放只改变视野，不该改动已选坐标。
                                if (currentSelectedTab == BottomTab.Location.ordinal &&
                                    currentPickMode == MapPickMode.CENTER
                                ) {
                                    viewModel.handleSpoofingIntent(
                                        SpoofingIntent.ConfirmMapPoint(
                                            lat,
                                            lng
                                        )
                                    )
                                }
                            }
                            controller.setOnCameraMoveListener { lat, lng ->
                                // 同上：拖动过程中的高频选点更新只属于视觉中心模式
                                if (currentSelectedTab == BottomTab.Location.ordinal &&
                                    currentPickMode == MapPickMode.CENTER
                                ) {
                                    viewModel.handleSpoofingIntent(
                                        SpoofingIntent.MapPointMoved(
                                            lat,
                                            lng
                                        )
                                    )
                                }
                            }
                            controller.setOnMapClickListener { lat, lng ->
                                // 点击选点：点哪里选哪里。
                                //
                                // 定位页 → 直接确认模拟坐标；
                                // 路线页 → 只暂存「待添加的点」，由「添加第 N 点」按钮决定是否落成路点。
                                //   这样和视觉中心模式「先瞄准、后确认」的节奏一致，
                                //   也避免在路线页点地图时把首页的目标坐标改掉。
                                // 其它 Tab（功能/关于）不动。
                                when {
                                    currentSelectedTab == BottomTab.Location.ordinal &&
                                        currentPickMode == MapPickMode.TAP -> {
                                        viewModel.handleSpoofingIntent(
                                            SpoofingIntent.ConfirmMapPoint(
                                                lat,
                                                lng
                                            )
                                        )
                                    }

                                    currentSelectedTab == BottomTab.Route.ordinal &&
                                        currentPickMode == MapPickMode.TAP -> {
                                        routeTapPick = lat to lng
                                    }
                                }
                            }
                        }
                    )

                    // 定位选点十字准心（仅在定位 Tab 且视觉中心模式显示）
                    // 点击模式下选点靠用户手指位置，准心反而会误导「中心就是选点」，
                    // 所以这里随模式一起隐藏。
                    AnimatedVisibility(
                        visible = selectedTab == 0 && uiState.mapPickMode == MapPickMode.CENTER,
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Icon(
                            Icons.Rounded.AddLocationAlt,
                            contentDescription = null,
                            tint = AccentBlue,
                            modifier = Modifier
                                .size(36.dp)
                                .padding(bottom = 16.dp)
                        )
                    }
                }

                // 点击选点标记的同步。
                //
                // 只在「点击模式 + 定位页 + 已有确认点」时显示标记；
                // 其余情况（切回视觉中心、切到其它 Tab、从未选点）一律清除。
                //
                // 注意这里调的是 setPickMarker 而不是 clear()：
                // clear() 会连路线页的折线/圆一起抹掉，那是用户成果。
                LaunchedEffect(
                    uiState.mapPickMode,
                    uiState.mapConfirmedPoint,
                    selectedTab,
                    mapController
                ) {
                    val controller = mapController ?: return@LaunchedEffect
                    val point = uiState.mapConfirmedPoint
                    val shouldShow = uiState.mapPickMode == MapPickMode.TAP &&
                            selectedTab == BottomTab.Location.ordinal &&
                            point != null
                    if (shouldShow) {
                        controller.setPickMarker(point!!.first, point!!.second)
                    } else {
                        controller.setPickMarker(null, null)
                    }
                }

                // 底部 Tab 内容切换（纯左右完整切换，无渐变）
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val isForward = targetState > initialState
                        if (isForward) {
                            slideInHorizontally(
                                animationSpec = tween(
                                    300,
                                    easing = FastOutSlowInEasing
                                )
                            ) { width -> width }
                                .togetherWith(
                                    slideOutHorizontally(
                                        animationSpec = tween(
                                            300,
                                            easing = FastOutSlowInEasing
                                        )
                                    ) { width -> -width })
                        } else {
                            slideInHorizontally(
                                animationSpec = tween(
                                    300,
                                    easing = FastOutSlowInEasing
                                )
                            ) { width -> -width }
                                .togetherWith(
                                    slideOutHorizontally(
                                        animationSpec = tween(
                                            300,
                                            easing = FastOutSlowInEasing
                                        )
                                    ) { width -> width })
                        }
                    },
                    label = "main_tabs_transition"
                ) { targetTab ->
                    when (targetTab) {
                        BottomTab.Location.ordinal -> io.github.zenqingtao.nearfold.ui.screen.tabs.LocationTab(
                            viewModel = viewModel,
                            uiState = uiState,
                            mapController = mapController,
                            onCollectionRouteSelected = { selectedTab = BottomTab.Route.ordinal },
                            tabBarHeight = paddingValues.calculateBottomPadding()
                        )

                        BottomTab.Route.ordinal -> io.github.zenqingtao.nearfold.ui.screen.tabs.RouteTab(
                            viewModel = viewModel,
                            uiState = uiState,
                            mapController = mapController,
                            isActive = true,
                            bottomBarHeight = paddingValues.calculateBottomPadding(),
                            // 点击选点模式下「已点、但还没按添加」的暂存坐标。
                            // 视觉中心模式下恒为 null，路线页行为与 3.3.0 之前完全一致。
                            pendingTapPick = if (uiState.mapPickMode == MapPickMode.TAP) routeTapPick else null,
                            onClearPendingTapPick = { routeTapPick = null }
                        )

                        BottomTab.Features.ordinal -> io.github.zenqingtao.nearfold.ui.screen.tabs.FeaturesTab(
                            viewModel = viewModel,
                            uiState = uiState,
                            tabBarHeight = paddingValues.calculateBottomPadding(),
                            onNavigateToCoordinate = {
                                currentSubScreen = MainSubScreen.CoordinateConfig
                            },
                            onNavigateToScanner = { currentSubScreen = MainSubScreen.ScannerMap },
                            onNavigateToManageData = { currentSubScreen = MainSubScreen.ManageData },
                            onNavigateToSystemHookApps = { currentSubScreen = MainSubScreen.SystemHookApps },
                            onNavigateToTrajectory = { currentSubScreen = MainSubScreen.TrajectoryRecord }
                        )

                        BottomTab.Info.ordinal -> io.github.zenqingtao.nearfold.ui.screen.tabs.InfoTab(
                            viewModel = viewModel,
                            uiState = uiState,
                            updateUiState = updateUiState,
                            tabBarHeight = paddingValues.calculateBottomPadding(),
                            onNavigateToUpdate = { currentSubScreen = MainSubScreen.Update },
                            onNavigateToLanguage = { currentSubScreen = MainSubScreen.LanguageSettings },
                            onNavigateToTheme = { currentSubScreen = MainSubScreen.ThemeSettings },
                            onNavigateToMapEngine = { currentSubScreen = MainSubScreen.MapEngineSettings },
                            onNavigateToSignatureAuth = { currentSubScreen = MainSubScreen.SignatureAuth },
                            onNavigateToRootDiagnostics = { currentSubScreen = MainSubScreen.RootDiagnostics },
                            onNavigateToVendorScheme = { currentSubScreen = MainSubScreen.VendorScheme },
                            onNavigateToMotionRealism = { currentSubScreen = MainSubScreen.MotionRealism },
                            onNavigateToBackgroundKeepAlive = { currentSubScreen = MainSubScreen.BackgroundKeepAlive },
                            onNavigateToEnvTokens = { currentSubScreen = MainSubScreen.EnvTokens }
                        )
                    }
                }
            }
        }

        // 全屏子页面覆盖层（纯左右完整滑入与退出，无内部冲突动画）
        AnimatedVisibility(
            visible = currentSubScreen != MainSubScreen.None,
            enter = slideInHorizontally(
                tween(
                    300,
                    easing = FastOutSlowInEasing
                )
            ) { width -> width },
            exit = slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { width -> width }
        ) {
            val subScreenToRender =
                if (currentSubScreen != MainSubScreen.None) currentSubScreen else activeSubScreen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                when (subScreenToRender) {
                    MainSubScreen.CoordinateConfig -> AppCoordinateScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        onBack = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.ScannerMap -> ScannerMapScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.ManageData -> ManageDataScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.Update -> UpdateScreen(
                        updateViewModel = updateViewModel,
                        viewModel = viewModel,
                        isDark = isDark,
                        onBack = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.LanguageSettings -> io.github.zenqingtao.nearfold.ui.screen.settings.LanguageSettingsScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )
                    MainSubScreen.ThemeSettings -> io.github.zenqingtao.nearfold.ui.screen.settings.ThemeSettingsScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.MapEngineSettings -> io.github.zenqingtao.nearfold.ui.screen.settings.MapEngineSettingsScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.SignatureAuth -> io.github.zenqingtao.nearfold.ui.screen.settings.SignatureAuthScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.RootDiagnostics -> io.github.zenqingtao.nearfold.ui.screen.settings.RootDiagnosticsScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.MotionRealism -> io.github.zenqingtao.nearfold.ui.screen.settings.MotionRealismScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.VendorScheme -> io.github.zenqingtao.nearfold.ui.screen.settings.VendorSchemeScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.BackgroundKeepAlive -> io.github.zenqingtao.nearfold.ui.screen.settings.BackgroundKeepAliveScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.EnvTokens -> io.github.zenqingtao.nearfold.ui.screen.settings.EnvTokensScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.TrajectoryRecord -> io.github.zenqingtao.nearfold.ui.screen.TrajectoryRecordScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        isDark = isDark,
                        onClose = { currentSubScreen = MainSubScreen.None },
                        onGoToRouteLibrary = {
                            // 回到路线页；路线库弹窗由 trajectorySavedCounter 触发自动打开
                            currentSubScreen = MainSubScreen.None
                            selectedTab = BottomTab.Route.ordinal
                        }
                    )
                    MainSubScreen.SystemHookApps -> SystemHookAppsScreen(
                        viewModel = viewModel,
                        uiState = uiState,
                        onBack = { currentSubScreen = MainSubScreen.None }
                    )

                    MainSubScreen.None -> Unit
                }
            }
        }

        // 启动时若检测到新版本，弹出更新弹窗（支持忽略此版本、前往更新）
        if (showStartupUpdateDialog && latestRelease != null) {
            StartupUpdateDialog(
                latestRelease = latestRelease,
                onDismiss = { showStartupUpdateDialog = false },
                onNavigateToUpdate = {
                    showStartupUpdateDialog = false
                    currentSubScreen = MainSubScreen.Update
                },
                onIgnore = { version ->
                    viewModel.setIgnoredVersion(version)
                    showStartupUpdateDialog = false
                }
            )
        }
    }
}
