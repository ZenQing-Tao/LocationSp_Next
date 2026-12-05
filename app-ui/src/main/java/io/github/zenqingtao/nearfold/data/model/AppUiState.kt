package io.github.zenqingtao.nearfold.data.model

import androidx.annotation.StringRes
import io.github.zenqingtao.nearfold.ui.R
import io.github.zenqingtao.nearfold.utils.GaitTemplate
import io.github.zenqingtao.nearfold.utils.AltitudeModel
import io.github.zenqingtao.nearfold.vendor.VendorScheme
import io.github.zenqingtao.nearfold.utils.MotionRealism

enum class WifiLoadStatus { IDLE, LOADING, DONE }

enum class SimMode(@StringRes val labelResId: Int, val speedMs: Double) {
    STILL(R.string.still, 0.0),
    WALKING(R.string.walking, 1.4),
    RUNNING(R.string.running, 3.0),
    CYCLING(R.string.cycling, 5.5),
    DRIVING(R.string.driving, 15.0),
    CUSTOM(R.string.custom, 0.0)
}

enum class SearchMode {
    NETWORK,
    LOCAL
}

/** 路线规划阶段 */
enum class RoutePlanStage {
    /** 未开始，默认状态 */
    IDLE,

    /** 正在点击地图添加路点 */
    SELECTING,

    /** 已结束选点，等待配置并启动 */
    READY,

    /** 路线模拟运行中 */
    RUNNING
}

/** 路线运行模式 */
enum class RouteRunMode {
    /** 手动模式：摇杆控制移动方向和速度 */
    MANUAL,

    /** 循环模式：按路线自动来回移动 */
    LOOP
}

sealed interface GaitRecordingState {
    data object Idle : GaitRecordingState
    data class Countdown(val secondsLeft: Int) : GaitRecordingState
    data class Recording(val progress: Float) : GaitRecordingState
    data object Processing : GaitRecordingState
    data class Failed(val reason: GaitTemplate.Reason) : GaitRecordingState
}

enum class AppMapType {
    NORMAL,
    SATELLITE,
    MAP_3D
}

data class AppState(
    val mapType: AppMapType = AppMapType.NORMAL,
    val mapEngine: MapEngine = MapEngine.AUTO,
    val isInitializing: Boolean = true,
    val isLanguageSet: Boolean = true, // 默认为 true，以避免在不需要时发生闪烁
    val currentLanguage: String = "",
    /** 深色模式偏好：system / light / dark，默认跟随系统 */
    val themeMode: String = io.github.zenqingtao.nearfold.utils.AppThemeMode.SYSTEM,
    /** 桌面图标样式：light（白底黑线，默认）/ dark（黑底白线） */
    val appIconStyle: String = io.github.zenqingtao.nearfold.utils.AppIconStyle.LIGHT,
    val hasRootAccess: Boolean = false,
    val rootSolution: RootSolution = RootSolution.AUTO,
    val vendorScheme: VendorScheme = VendorScheme.AUTO,
    val debugDumpSystemServices: Boolean = false,
    val realismLevel: Int = MotionRealism.DEFAULT_LEVEL_ID,
    val speedFluctuationPct: Int = MotionRealism.DEFAULT_SPEED_FLUCTUATION_PCT,
    /** 3.2.0 配速曲线：每公里配速浮动（秒），0 = 严格匀速 */
    val paceVariationSec: Int = 0,
    /** 3.2.0 配速曲线：体力衰减 0 关 / 1 弱 / 2 强 */
    val fatigueLevel: Int = 0,
    /** 3.2.0 配速曲线：首公里偏快（秒，负数=更快） */
    val firstKmBiasSec: Int = 0,
    /** 3.2.0 配速曲线：开始掉速的里程（公里，一位小数字符串） */
    val fatigueStartKm: String = "2.0",
    /** 录制轨迹时自动闭合起终点 */
    val autoCloseTrajectoryLoop: Boolean = true,

    /** 是否正在录制轨迹（真实 GPS） */
    val isTrajectoryRecording: Boolean = false,
    /** 正在等待 GPS 定位到精确原点（尚未开始记录路径） */
    val awaitingTrajectoryOrigin: Boolean = false,
    /** 录制中的实时统计 */
    val trajectoryStats: TrajectoryStats = TrajectoryStats(),
    /**
     * 当前已录制的轨迹是否已可闭环（终点距起点在阈值内）。
     *
     * 仅用于在录制界面给出实时提示，不参与任何保存逻辑；
     * 真正的闭环判定仍由 [TrajectoryGeometry.closeLoopIfNear] 在保存时执行。
     */
    val trajectoryLoopReady: Boolean = false,
    /** 已保存的轨迹列表 */
    val savedTrajectories: List<TrajectoryListItem> = emptyList(),
    /** 录制结束、等待命名保存的轨迹点（非空即弹出命名框） */
    val pendingTrajectoryPoints: List<io.github.zenqingtao.nearfold.utils.TrajectoryPoint> = emptyList(),
    /**
     * 递增计数：轨迹保存成功后 +1。
     * 路线页监听它并自动打开路线库弹窗——用计数而不是布尔值，保证连续保存多条时每次都能触发。
     */
    val trajectorySavedCounter: Int = 0,
    /** 已录制步态模板的步频（步/分钟），null 表示尚未录制 */
    val gaitTemplateCadence: Int? = null,
    val gaitTemplateStrides: Int = 0,
    val useGaitTemplate: Boolean = false,
    val gaitRecording: GaitRecordingState = GaitRecordingState.Idle,
    val keepLastMapPosition: Boolean = true,

    /**
     * 地图选点方式。默认 [MapPickMode.CENTER]（视觉中心），
     * 与 3.3.0 之前的行为一致，升级用户无感知。
     */
    val mapPickMode: MapPickMode = MapPickMode.CENTER,
    val isTestingRootSetup: Boolean = false,
    val rootSetupTestResult: RootSetupTestResult? = null,
    val isRestartingHookedApps: Boolean = false,
    /** 非空即触发"确认重启应用"弹窗；内容来自 lsposedManager.getHookedApps() */
    val hookedAppsToRestart: List<AppInfoItem>? = null,
    val isLSPosedActive: Boolean = false,
    /**
     * 框架连接检测是否仍在宽限期内。
     *
     * `isLSPosedActive` 由 `XposedServiceHelper.registerListener` 的回调异步置位
     * （`LocationApp` 在子线程注册），而 `isInitializing` 由 IO 块结束时置位，
     * 两者赛跑。若初始化先完成、回调后到，`MainScreen` 会先命中「!isLSPosedActive」
     * 分支闪一下「模块未激活」阻断页，再被动切换回主界面。新装用户第一次打开
     * 就遇到这个，很容易误判成「装坏了」。
     *
     * 宽限期内先不判定为「未激活」，继续显示初始化页等回调落地。
     */
    val isFrameworkCheckPending: Boolean = true,
    val longitudeInput: String = "",
    val latitudeInput: String = "",
    val showCoordinateError: Boolean = false,
    val isSavingConfig: Boolean = false,
    val isSpoofingActive: Boolean = false,
    val wifiLoadStatus: WifiLoadStatus = WifiLoadStatus.IDLE,
    val wifiApCount: Int = 0,
    val savedLocations: List<SavedLocation> = emptyList(),
    val searchKeyword: String = "",
    val searchMode: SearchMode = SearchMode.NETWORK,
    val searchResults: List<SavedLocation> = emptyList(),
    val simBearing: Float = 0f,
    val savedRoutes: List<SavedRoute> = emptyList(),
    // 路线规划
    val routePoints: List<RoutePoint> = emptyList(),
    val routePlanStage: RoutePlanStage = RoutePlanStage.IDLE,
    /** 路线运行模式（手动 / 循环） */
    val routeRunMode: RouteRunMode = RouteRunMode.LOOP,
    /** 循环模式使用的速度 */
    val routeSimMode: SimMode = SimMode.WALKING,
    /** 自定义速度 (m/s)，仅当 routeSimMode == CUSTOM 时使用 */
    val customSpeedMs: Double = 3.0,
    /** 是否开启步频模拟 */
    val enableStepSimulation: Boolean = true,
    /** 步频设定 (SPM, 步/分钟) */
    val stepCadenceSpm: Int = 165,
    /** 是否根据速度自动计算最佳步频 */
    val isAutoCadence: Boolean = true,
    /** 是否使用真实路线规划 */
    val useRealRoute: Boolean = false,
    /** 到达终点后是否停下 */
    val stopAtDestination: Boolean = false,
    /** 是否正在向地图API请求真实路线 */
    val isFetchingRoute: Boolean = false,
    /** 首页地图已确认的选点（点击地图后出现确认按钮，确认后填充坐标） */
    val mapConfirmedPoint: Pair<Double, Double>? = null,
    val amapApiKey: String = "",
    val baiduApiKey: String = "",
    val googleApiKey: String = "",
    val wigleToken: String = "",
    val opencellidToken: String = "",
    val customTileUrl: String = "",
    val customSearchUrl: String = "",
    val appSha1: String = "",
    val appCoordinateSystems: Map<String, String> = emptyMap(),
    val isContinuousScanning: Boolean = false,
    val isStoppingCollection: Boolean = false,
    val pendingCollectionLocations: List<io.github.zenqingtao.nearfold.data.db.LocationRecord> = emptyList(),
    val isSavingCollectionInfo: Boolean = false,
    val isRouteCollection: Boolean = false,
    val isDrawingCollectionRoute: Boolean = false,
    val collectionRoutePoints: List<RoutePoint> = emptyList(),
    val pendingCollectionRoute: io.github.zenqingtao.nearfold.data.db.CollectionRouteRecord? = null,
    val selectedCollectionRouteId: Long? = null,
    val environmentRecordCount: Int = 0,
    val scannedWifiCount: Int = 0,
    val scannedCellCount: Int = 0,
    val scannedBluetoothCount: Int = 0,
    val hookedApps: List<AppInfoItem> = emptyList(),
    /** system_server 级定位 Hook 勾选生效的目标 App 包名集合 */
    val systemHookPackages: Set<String> = emptySet(),
    /** 是否开启全局模拟模式（除自身与系统核心组件外对全设备所有应用生效） */
    val isSystemHookGlobalMode: Boolean = false,
    val forceLocationEnabled: Boolean = false,
    /** "系统级模拟应用"选择页展示的全量已安装 App 列表，进入该页时按需加载 */
    val installedAppsForSystemHook: List<AppInfoItem> = emptyList(),
    val isLoadingInstalledApps: Boolean = false,
    // 采集到的本地环境数据
    val collectedWifiJson: String = "[]",
    val collectedCellJson: String = "[]",
    val collectedBluetoothJson: String = "[]",
    // 模拟开关
    val mockWifi: Boolean = true,
    val mockCell: Boolean = true,
    val mockBluetooth: Boolean = true,
    val enableJitter: Boolean = true,
    val restartAppsOnSpoof: Boolean = true,
    val altitudeInput: String = "0.0",
    val altitudeVariationM: Int = AltitudeModel.DEFAULT_VARIATION_M,
    val satelliteCountInput: String = "20",
    val canMockWifi: Boolean = false,
    val canMockCell: Boolean = false,
    val canMockBluetooth: Boolean = false,

    // 锁定选中的本地采集点位
    val pinnedCollectedLocationId: Long? = null,
    val pinnedLocationName: String? = null,

    // 是否接收测试版更新 (Beta 通道)
    val checkBetaUpdates: Boolean = false
)

/** 录制中的轨迹实时统计 */
data class TrajectoryStats(
    val pointCount: Int = 0,
    val distanceM: Double = 0.0,
    val durationSec: Double = 0.0
)

/** 轨迹列表项（列表只需要展示用得到的字段） */
data class TrajectoryListItem(
    val id: Long,
    val name: String,
    val pointCount: Int,
    val distanceM: Double,
    val durationSec: Double
)
