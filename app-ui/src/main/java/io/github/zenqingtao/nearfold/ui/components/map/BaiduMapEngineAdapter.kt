package io.github.zenqingtao.nearfold.ui.components.map

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.baidu.mapapi.map.BaiduMap
import com.baidu.mapapi.map.Stroke
import com.baidu.mapapi.map.TextureMapView
import com.baidu.mapapi.model.LatLng
import io.github.zenqingtao.nearfold.data.model.AppMapType
import io.github.zenqingtao.nearfold.ui.components.AppMapController
import io.github.zenqingtao.nearfold.ui.components.AppMapMarker
import io.github.zenqingtao.nearfold.ui.components.MarkerType

class BaiduMapControllerImpl(
    private val map: BaiduMap,
    private val mapView: TextureMapView,
    private val context: Context
) : AppMapController {
    private var isDarkMode: Boolean = false
    private var currentMapType: AppMapType = AppMapType.NORMAL

    override fun setDarkMode(isDark: Boolean, context: Context) {
        isDarkMode = isDark
        val customStyleOptions = com.baidu.mapapi.map.MapCustomStyleOptions()
        // 百度个性化地图样式 ID 绑定在具体开发者账号下，仓库不内置他人的样式 ID。
        // 需要深色自定义样式时，自行在百度地图控制台创建样式并写入 app_settings 的
        // baidu_custom_style_id，留空则直接使用百度默认底图。
        val customStyleId = context
            .getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .getString("baidu_custom_style_id", "")?.trim().orEmpty()
        if (isDark && customStyleId.isNotEmpty()) {
            customStyleOptions.customStyleId(customStyleId)
            mapView.setMapCustomStyle(
                customStyleOptions,
                object : com.baidu.mapapi.map.CustomMapStyleCallBack {
                    override fun onPreLoadLastCustomMapStyle(p0: String?): Boolean = false
                    override fun onCustomMapStyleLoadSuccess(p0: Boolean, p1: String?): Boolean =
                        true

                    override fun onCustomMapStyleLoadFailed(
                        p0: Int,
                        p1: String?,
                        p2: String?
                    ): Boolean = false
                })
            mapView.setMapCustomStyleEnable(true)
        } else {
            mapView.setMapCustomStyleEnable(false)
        }
        setMapType(currentMapType)
    }

    override fun clear() {
        map.clear()
    }

    override fun addPolyline(points: List<Pair<Double, Double>>, colorInt: Int, width: Float) {
        if (points.size < 2) return
        val latLngList = points.map {
            LatLng(it.first, it.second)
        }
        map.addOverlay(
            com.baidu.mapapi.map.PolylineOptions()
                .color(colorInt)
                .width(width.toInt())
                .points(latLngList)
        )
    }

    override fun addCircle(
        lat: Double,
        lng: Double,
        radius: Double,
        fillColorInt: Int,
        strokeColorInt: Int,
        strokeWidth: Float
    ) {
        map.addOverlay(
            com.baidu.mapapi.map.CircleOptions()
                .center(LatLng(lat, lng))
                .radius(radius.toInt())
                .fillColor(fillColorInt)
                .stroke(Stroke(strokeWidth.toInt(), strokeColorInt))
        )
    }

    override fun addMarker(
        lat: Double,
        lng: Double,
        title: String,
        type: MarkerType
    ): AppMapMarker {
        val bitmap = GaodeMarkerHelper.getMarkerBitmap(context, title, type)
        val descriptor = com.baidu.mapapi.map.BitmapDescriptorFactory.fromBitmap(bitmap)
        val marker = map.addOverlay(
            com.baidu.mapapi.map.MarkerOptions()
                .position(LatLng(lat, lng))
                .title(title)
                .icon(descriptor)
                .anchor(0.5f, 0.9f)
        ) as? com.baidu.mapapi.map.Marker
        return object : AppMapMarker {
            override fun setPosition(lat: Double, lng: Double) {
                marker?.position = LatLng(lat, lng)
            }
        }
    }

    override fun animateCamera(lat: Double, lng: Double, zoom: Float?) {
        val update = if (zoom != null) com.baidu.mapapi.map.MapStatusUpdateFactory.newLatLngZoom(
            LatLng(lat, lng), zoom
        )
        else com.baidu.mapapi.map.MapStatusUpdateFactory.newLatLng(
            LatLng(lat, lng)
        )
        map.animateMapStatus(update)
    }

    override fun fitBounds(points: List<Pair<Double, Double>>, padding: Int) {
        fitBounds(points, padding, padding, padding, padding)
    }

    override fun fitBounds(
        points: List<Pair<Double, Double>>,
        paddingLeft: Int,
        paddingTop: Int,
        paddingRight: Int,
        paddingBottom: Int
    ) {
        if (points.isEmpty()) return
        try {
            var minLat = 90.0
            var maxLat = -90.0
            var minLng = 180.0
            var maxLng = -180.0
            points.forEach {
                if (it.first < minLat) minLat = it.first
                if (it.first > maxLat) maxLat = it.first
                if (it.second < minLng) minLng = it.second
                if (it.second > maxLng) maxLng = it.second
            }
            val verticalDiff = maxLat - minLat
            val centerLat =
                (minLat + maxLat) / 2 - (if (paddingBottom > paddingTop) verticalDiff * 0.15 else 0.0)
            val centerLng = (minLng + maxLng) / 2

            val results = FloatArray(1)
            android.location.Location.distanceBetween(minLat, minLng, maxLat, maxLng, results)
            val distance = results[0]

            val zoom = when {
                distance < 80 -> 18.5f
                distance < 250 -> 17.5f
                distance < 600 -> 16.5f
                distance < 1500 -> 15.5f
                distance < 3500 -> 14.5f
                distance < 8000 -> 13.5f
                distance < 18000 -> 12.5f
                distance < 45000 -> 11.5f
                distance < 100000 -> 10.5f
                distance < 250000 -> 9.5f
                else -> 8.5f
            }

            val update = com.baidu.mapapi.map.MapStatusUpdateFactory.newLatLngZoom(
                LatLng(centerLat, centerLng), zoom
            )
            map.animateMapStatus(update)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun moveCamera(lat: Double, lng: Double, zoom: Float?) {
        val update = if (zoom != null) com.baidu.mapapi.map.MapStatusUpdateFactory.newLatLngZoom(
            LatLng(lat, lng), zoom
        )
        else com.baidu.mapapi.map.MapStatusUpdateFactory.newLatLng(
            LatLng(lat, lng)
        )
        map.setMapStatus(update)
    }

    // 百度 zoom 口径（3~19 级，每级距离减半），与 Web 墨卡托近似可比。
    override val cameraZoom: Double? get() = map.mapStatus?.zoom?.toDouble()
    override val cameraTargetLat: Double?
        get() = map.mapStatus?.target?.latitude
    override val cameraTargetLng: Double?
        get() = map.mapStatus?.target?.longitude

    private var cameraFinishListener: ((Double, Double) -> Unit)? = null
    private var cameraMoveListener: ((Double, Double) -> Unit)? = null
    private var mapClickListener: ((Double, Double) -> Unit)? = null

    /** 「点击选点」位置标记，独立于路线叠加物。 */
    private var pickMarker: com.baidu.mapapi.map.Marker? = null
    private var pickMarkerLat: Double? = null
    private var pickMarkerLng: Double? = null

    init {
        // 百度 SDK 7.6.4 的 OnMapClickListener 是双方法接口（onMapClick + onMapPoiClick），
        // 不是 SAM，因此不能用 lambda 直接传，必须显式实现匿名对象。
        // 签名依据（javap 查 SDK aar 确认）：
        //   onMapClick(Lcom/baidu/mapapi/model/LatLng;)V      —— 返回 void
        //   onMapPoiClick(Lcom/baidu/mapapi/map/MapPoi;)V     —— 返回 void，MapPoi 在 map 包下
        map.setOnMapClickListener(object : BaiduMap.OnMapClickListener {
            override fun onMapClick(latLng: LatLng?) {
                // 与该文件 camera 回调保持同一口径（本引擎两条路径都是直接透传，不做坐标系转换）。
                // 注意：百度 SDK 原生是 BD-09LL，直接塞 GCJ-02 理论上会有偏移，
                // 但这是本文件既有的全局约定，此处刻意不单独修正——
                // 单独修正会让「点击选点」与「视觉中心选点」落到不同位置，比统一偏移更难排查。
                latLng?.let { mapClickListener?.invoke(it.latitude, it.longitude) }
            }

            // POI 点击不作为选点触发，避免误把兴趣点当成用户选的位置。
            override fun onMapPoiClick(p0: com.baidu.mapapi.map.MapPoi?) {}
        })
        map.setOnMapStatusChangeListener(object :
            BaiduMap.OnMapStatusChangeListener {
            private var lastReason: Int = 0
            override fun onMapStatusChangeStart(p0: com.baidu.mapapi.map.MapStatus?) {}
            override fun onMapStatusChangeStart(p0: com.baidu.mapapi.map.MapStatus?, p1: Int) {
                lastReason = p1
            }

            override fun onMapStatusChange(p0: com.baidu.mapapi.map.MapStatus?) {
                if (lastReason == BaiduMap.OnMapStatusChangeListener.REASON_GESTURE) {
                    p0?.target?.let {
                        cameraMoveListener?.invoke(it.latitude, it.longitude)
                    }
                }
            }

            override fun onMapStatusChangeFinish(p0: com.baidu.mapapi.map.MapStatus?) {
                if (lastReason == BaiduMap.OnMapStatusChangeListener.REASON_GESTURE) {
                    p0?.target?.let {
                        cameraFinishListener?.invoke(it.latitude, it.longitude)
                    }
                }
            }
        })
    }

    override fun setOnCameraChangeListener(onFinish: (lat: Double, lng: Double) -> Unit) {
        cameraFinishListener = onFinish
    }

    override fun setOnCameraMoveListener(onMove: (lat: Double, lng: Double) -> Unit) {
        cameraMoveListener = onMove
    }

    override fun setOnMapClickListener(onClick: (lat: Double, lng: Double) -> Unit) {
        mapClickListener = onClick
    }

    override fun setPickMarker(lat: Double?, lng: Double?) {
        runCatching { pickMarker?.remove() }
        pickMarker = null
        pickMarkerLat = null
        pickMarkerLng = null
        if (lat == null || lng == null) return
        // 与 addMarker 相同：直接使用传入坐标，不做转换（本文件全局约定）
        runCatching {
            val bitmap = GaodeMarkerHelper.getMarkerBitmap(context, "", MarkerType.DEFAULT)
            val descriptor = com.baidu.mapapi.map.BitmapDescriptorFactory.fromBitmap(bitmap)
            pickMarker = map.addOverlay(
                com.baidu.mapapi.map.MarkerOptions()
                    .position(LatLng(lat, lng))
                    .icon(descriptor)
                    .anchor(0.5f, 0.9f)
            ) as? com.baidu.mapapi.map.Marker
            if (pickMarker != null) {
                pickMarkerLat = lat
                pickMarkerLng = lng
            }
        }
    }

    override fun disableUiControls() {
        map.uiSettings.isZoomGesturesEnabled = true
        map.uiSettings.isScrollGesturesEnabled = true
        map.uiSettings.isOverlookingGesturesEnabled = true
        map.uiSettings.isRotateGesturesEnabled = true
    }

    override fun setMapType(type: AppMapType) {
        currentMapType = type
        when (type) {
            AppMapType.NORMAL -> {
                map.mapType = BaiduMap.MAP_TYPE_NORMAL
            }

            AppMapType.SATELLITE -> {
                map.mapType = BaiduMap.MAP_TYPE_SATELLITE
            }

            AppMapType.MAP_3D -> {
                map.mapType = BaiduMap.MAP_TYPE_NORMAL
            }
        }
    }
}

/**
 * 百度 SDK 的初始化解锁成懒加载。
 *
 * `SDKInitializer.initialize()` 会加载 so 库、注册定位与网络组件、读取授权配置，
 * 这部分开销放在 `Application.onCreate` 里是纯阻塞首帧的。而默认底图是
 * OpenFreeMap，绝大多数用户整个生命周期都不会切到百度底图，因此这笔钱不该在启动时付。
 *
 * 调用点在 [BaiduMapViewContainer] 创建 `TextureMapView` 之前 —— 这是百度 SDK
 * 在代码里唯一的真实使用点，比它更早初始化没有意义。
 *
 * 隐私同意与坐标类型（GCJ02）已在 `LocationApp.onCreate` 里先行设置好：
 * 那两步只是写配置、无副作用，留在启动期可以确保无论谁先初始化都不会漏掉合规前置。
 */
private fun ensureBaiduInitialized(context: Context) {
    if (baiduInitialized) return
    synchronized(baiduInitLock) {
        if (baiduInitialized) return
        try {
            com.baidu.mapapi.SDKInitializer.initialize(context.applicationContext)
        } catch (e: Throwable) {
            // 初始化失败不阻断 UI：TextureMapView 会自行报错，至少不会白屏崩掉整个页面。
            e.printStackTrace()
        }
        baiduInitialized = true
    }
}

private val baiduInitLock = Any()

@Volatile
private var baiduInitialized = false

@Composable
fun BaiduMapViewContainer(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    isDark: Boolean,
    modifier: Modifier,
    onMapReady: (AppMapController) -> Unit,
    onControllerCreated: (AppMapController) -> Unit,
    onMapLoaded: () -> Unit = {}
) {
    val baiduMapView = remember {
        ensureBaiduInitialized(context)
        TextureMapView(context)
    }

    DisposableEffect(lifecycleOwner.lifecycle, baiduMapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> baiduMapView.onResume()
                Lifecycle.Event.ON_PAUSE -> baiduMapView.onPause()
                Lifecycle.Event.ON_DESTROY -> baiduMapView.onDestroy()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            baiduMapView.onResume()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            baiduMapView.onPause()
            baiduMapView.onDestroy()
        }
    }

    AndroidView(
        factory = {
            baiduMapView.apply {
                setOnTouchListener { v, _ -> v.parent?.requestDisallowInterceptTouchEvent(true); false }
                map.setOnMapLoadedCallback {
                    val controller = BaiduMapControllerImpl(map, this, context)
                    onControllerCreated(controller)
                    controller.setDarkMode(isDark, context)
                    onMapReady(controller)
                    // 百度这个回调同样是「底图绘制完成」，直接转发。
                    onMapLoaded()
                }
            }
        },
        modifier = modifier
    )
}
