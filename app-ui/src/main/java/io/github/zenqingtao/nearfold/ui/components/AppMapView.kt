package io.github.zenqingtao.nearfold.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import io.github.zenqingtao.nearfold.data.model.AppMapType
import io.github.zenqingtao.nearfold.data.model.MapEngine
import io.github.zenqingtao.nearfold.ui.components.map.AMapViewContainer
import io.github.zenqingtao.nearfold.ui.components.map.BaiduMapViewContainer
import io.github.zenqingtao.nearfold.ui.components.map.GoogleMapViewContainer
import io.github.zenqingtao.nearfold.ui.components.map.OsmMapViewContainer

interface AppMapMarker {
    fun setPosition(lat: Double, lng: Double)
}

enum class MarkerType { GREEN, RED, ORANGE, DEFAULT }

interface AppMapController {
    fun clear()
    fun addPolyline(points: List<Pair<Double, Double>>, colorInt: Int, width: Float)
    fun addCircle(
        lat: Double,
        lng: Double,
        radius: Double,
        fillColorInt: Int,
        strokeColorInt: Int,
        strokeWidth: Float
    )

    fun addMarker(lat: Double, lng: Double, title: String, type: MarkerType): AppMapMarker
    fun animateCamera(lat: Double, lng: Double, zoom: Float? = null)
    fun fitBounds(points: List<Pair<Double, Double>>, padding: Int)
    fun fitBounds(
        points: List<Pair<Double, Double>>,
        paddingLeft: Int,
        paddingTop: Int,
        paddingRight: Int,
        paddingBottom: Int
    ) {
        fitBounds(points, maxOf(paddingLeft, paddingRight, paddingTop, paddingBottom))
    }

    fun moveCamera(lat: Double, lng: Double, zoom: Float? = null)

    /**
     * 当前地图的缩放级别（Web 墨卡托口径，数值越大越放大）。
     *
     * 用途：把「要在屏幕上占多少像素」换算成「地面上要画多少米」，
     * 从而让叠加物（尤其是录制页的朝向箭头）大小恒定，不随地图缩放忽大忽小。
     *
     * 引擎暂时拿不到时返回 null，调用方需有兜底分支。
     */
    val cameraZoom: Double?

    val cameraTargetLat: Double?
    val cameraTargetLng: Double?
    fun setOnCameraChangeListener(onFinish: (lat: Double, lng: Double) -> Unit)
    fun setOnCameraMoveListener(onMove: (lat: Double, lng: Double) -> Unit)

    /**
     * 注册「点击地图」回调，坐标为 GCJ-02。
     *
     * 只在点击选点模式下由界面派发选点；视觉中心模式下此回调仍然会被调用，
     * 但界面层会忽略它——是否拦截由调用方按模式决定，引擎不做判断。
     */
    fun setOnMapClickListener(onClick: (lat: Double, lng: Double) -> Unit)

    /**
     * 设置/清除「点击选点」的位置标记。
     *
     * 传 `null` 表示只清除本方法此前打的那一个标记，**不影响**其它叠加物
     * （路线折线、圆、起终点 marker 等）。
     *
     * 刻意不提供「清空全部」语义：地图上另有 [clear]，它会连路线一起抹掉，
     * 在切换选点模式时调用会把路线页的成果一并销毁。
     */
    fun setPickMarker(lat: Double?, lng: Double?)
    fun disableUiControls()
    fun setMapType(type: AppMapType)
    fun setDarkMode(isDark: Boolean, context: android.content.Context)
}

// Re-export implementations for backwards compatibility if needed
typealias AMapControllerImpl = io.github.zenqingtao.nearfold.ui.components.map.AMapControllerImpl
typealias BaiduMapControllerImpl = io.github.zenqingtao.nearfold.ui.components.map.BaiduMapControllerImpl
typealias GMapControllerImpl = io.github.zenqingtao.nearfold.ui.components.map.GMapControllerImpl
typealias GaodeMarkerHelper = io.github.zenqingtao.nearfold.ui.components.map.GaodeMarkerHelper

@Composable
fun AppMapView(
    mapEngine: MapEngine,
    isDomestic: Boolean,
    modifier: Modifier = Modifier,
    onMapReady: (AppMapController) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = isSystemInDarkTheme()
    var mapController by remember { mutableStateOf<AppMapController?>(null) }

    LaunchedEffect(isDark, mapController) {
        mapController?.setDarkMode(isDark, context)
    }

    // AUTO：用户自备了高德 Key 就沿用高德（保留原有体验），否则回退到无需 Key 的 OSM。
    // 这样全新安装、无任何 Key 时也能直接出图。
    val activeEngine = when {
        mapEngine != MapEngine.AUTO -> mapEngine
        amapKeyAvailable(context) -> MapEngine.AMAP
        else -> MapEngine.OSM
    }

    when (activeEngine) {
        MapEngine.OSM -> {
            OsmMapViewContainer(
                context = context,
                lifecycleOwner = lifecycleOwner,
                isDark = isDark,
                modifier = modifier,
                onMapReady = onMapReady,
                onControllerCreated = { mapController = it }
            )
        }

        MapEngine.BAIDU -> {
            BaiduMapViewContainer(
                context = context,
                lifecycleOwner = lifecycleOwner,
                isDark = isDark,
                modifier = modifier,
                onMapReady = onMapReady,
                onControllerCreated = { mapController = it }
            )
        }

        MapEngine.GOOGLE -> {
            GoogleMapViewContainer(
                context = context,
                lifecycleOwner = lifecycleOwner,
                isDark = isDark,
                modifier = modifier,
                onMapReady = onMapReady,
                onControllerCreated = { mapController = it }
            )
        }

        else -> {
            AMapViewContainer(
                context = context,
                lifecycleOwner = lifecycleOwner,
                isDark = isDark,
                modifier = modifier,
                onMapReady = onMapReady,
                onControllerCreated = { mapController = it }
            )
        }
    }
}

/**
 * 是否具备可用的高德 Key。
 *
 * 两个来源任一非空即视为可用：
 * 1. manifest 中的 `com.amap.api.v2.apikey`（构建期由 local.yml / 环境变量注入的占位符最终值）；
 * 2. App 内设置页写入的 `app_settings` → `amap_api_key`（运行时覆盖）。
 *
 * app-ui 是 library 模块，拿不到 :app 的 BuildConfig，因此直接读 meta-data 最稳。
 */
private fun amapKeyAvailable(context: android.content.Context): Boolean {
    val fromManifest = runCatching {
        val appInfo = context.packageManager.getApplicationInfo(
            context.packageName,
            android.content.pm.PackageManager.GET_META_DATA
        )
        appInfo.metaData?.getString("com.amap.api.v2.apikey")?.trim()
    }.getOrNull()
    if (!fromManifest.isNullOrEmpty()) return true

    val fromPrefs = runCatching {
        context.getSharedPreferences("app_settings", android.content.Context.MODE_PRIVATE)
            .getString("amap_api_key", "")?.trim()
    }.getOrNull()
    return !fromPrefs.isNullOrEmpty()
}
