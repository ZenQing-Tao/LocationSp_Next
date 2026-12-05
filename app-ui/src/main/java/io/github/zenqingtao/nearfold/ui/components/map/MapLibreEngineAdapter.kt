@file:Suppress("DEPRECATION")

package io.github.zenqingtao.nearfold.ui.components.map

import android.content.Context
import io.github.zenqingtao.nearfold.ui.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import io.github.zenqingtao.nearfold.data.model.AppMapType
import io.github.zenqingtao.nearfold.ui.components.AppMapController
import io.github.zenqingtao.nearfold.ui.components.AppMapMarker
import io.github.zenqingtao.nearfold.ui.components.MarkerType
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

/**
 * OSM（MapLibre）地图引擎 —— 无需任何 Key / 账号 / 计费，是本项目的默认底图。
 *
 * 坐标系：上层统一存 GCJ-02，OSM 瓦片是 WGS-84，
 * 因此进入 SDK 前 gcj02 → WGS-84，cameraTarget* / 相机回调返回时 WGS-84 → GCJ-02。
 *
 * 深色模式不改 style（setStyle 会清空全部图层与标注），
 * 而是改写 raster 图层的 paint 属性实现变暗。
 *
 * 地图类型（NORMAL / SATELLITE）切换需要换数据源，
 * 因此记录所有叠加物快照，setStyle 完成后原样重建，避免标注丢失。
 *
 * MapLibre API 约定（容易写错的地方）：
 *  - Style.addSource / addLayer 都是单参数，id 写在构造里；
 *  - 图层属性统一用 `withProperties(PropertyFactory.xxx(...))`，没有 Kotlin setter；
 *  - map.style 与 cameraPosition.target 都是可空类型，必须先判空；
 *  - setStyle 是异步的，叠加物必须在回调里重建。
 */
class MapLibreControllerImpl(
    private val map: MapLibreMap,
    private val context: Context,
    /**
     * 首帧的明暗状态。
     *
     * 冷启动时 `setMapType(NORMAL)` 会应用一次样式，紧接着 `setDarkMode(isDark)`
     * 若发现传入值与初始 `false` 不同，又会 `applyStyle()` 一次。深色主题下这就是
     * 「同一份 `map_style_dark_ofm.json` 被 setStyle 两遍」——第二次会把刚拉到的
     * 样式与瓦片整份丢弃重建，白白拉长首帧时间。
     *
     * 把初始值提前传进来后，`setMapType` 那一次就直接应用正确的深色样式，
     * 后续 `setDarkMode` 命中「值相同」的短路分支，只补一次 `applyDarkPaint()`（栅格才需要）。
     *
     * 默认 `false` 保持既有调用点的行为不变。
     */
    initialDark: Boolean = false
) : AppMapController {

    private var isDarkMode: Boolean = initialDark
    private var currentMapType: AppMapType = AppMapType.NORMAL
    private var styleApplied: Boolean = false

    // MapLibre 没有全局 clear()，自行持有图层/源 id 与 marker 以便逐个移除。
    private val overlayIds = mutableSetOf<String>()
    private val markerList = mutableListOf<Marker>()
    private var idSeed = 0L

    /** 已绘制内容的快照，用于 setStyle 之后原样重建。 */
    private val polylines = mutableListOf<PolylineSpec>()
    private val circles = mutableListOf<CircleSpec>()
    private val markerSpecs = mutableListOf<MarkerSpec>()

    private data class PolylineSpec(
        val points: List<Pair<Double, Double>>,
        val color: Int,
        val width: Float
    )

    private data class CircleSpec(
        val lat: Double,
        val lng: Double,
        val radius: Double,
        val fill: Int,
        val stroke: Int,
        val strokeWidth: Float
    )

    private data class MarkerSpec(
        val lat: Double,
        val lng: Double,
        val title: String,
        val type: MarkerType
    )

    private var cameraFinishListener: ((Double, Double) -> Unit)? = null
    private var cameraMoveListener: ((Double, Double) -> Unit)? = null
    private var mapClickListener: ((Double, Double) -> Unit)? = null

    /**
     * 「点击选点」位置标记，与 [markerSpecs] 分开管理。
     *
     * 单独持有而不进 [markerSpecs] 的原因：那个列表是「用户成果」（起终点、路线点），
     * 会随 setStyle 重建；而点击标记是临时指示，切回视觉中心模式就该消失。
     * 两者混在一起的话，清点击标记时容易连用户成果一起误删。
     */
    private var pickMarker: Marker? = null
    private var pickMarkerLat: Double? = null
    private var pickMarkerLng: Double? = null

    init {
        map.addOnCameraMoveListener {
            val target = map.cameraPosition.target ?: return@addOnCameraMoveListener
            val gcj = wgs84ToGcj02(target.latitude, target.longitude)
            cameraMoveListener?.invoke(gcj.first, gcj.second)
        }
        map.addOnCameraIdleListener {
            val target = map.cameraPosition.target ?: return@addOnCameraIdleListener
            val gcj = wgs84ToGcj02(target.latitude, target.longitude)
            cameraFinishListener?.invoke(gcj.first, gcj.second)
        }
        // 地图坐标系是 WGS-84，对上统一用 GCJ-02，与 camera 回调保持同一口径，
        // 这样「点击选点」和「视觉中心选点」在屏幕上落到同一点时坐标完全相等。
        map.addOnMapClickListener { latLng ->
            val gcj = wgs84ToGcj02(latLng.latitude, latLng.longitude)
            mapClickListener?.invoke(gcj.first, gcj.second)
            // 返回 true 表示事件已消费，避免后续其它监听重复处理
            true
        }
    }

    // ---------------- 叠加物 ----------------

    override fun clear() {
        markerList.forEach { runCatching { it.remove() } }
        markerList.clear()
        markerSpecs.clear()
        overlayIds.toList().forEach { removeOverlay(it) }
        overlayIds.clear()
        polylines.clear()
        circles.clear()
    }

    // MapLibre 的 zoom 就是 Web 墨卡托口径，可直接使用。
    override val cameraZoom: Double? get() = map.cameraPosition.zoom

    override fun addPolyline(points: List<Pair<Double, Double>>, colorInt: Int, width: Float) {
        if (points.size < 2) return
        val spec = PolylineSpec(points, colorInt, width)
        polylines.add(spec)
        drawPolyline(spec)
    }

    private fun drawPolyline(spec: PolylineSpec) {
        val style = map.style ?: return
        val id = nextId("line")
        val pts = spec.points.map { p ->
            val wgs = gcj02ToWgs84(p.first, p.second)
            Point.fromLngLat(wgs.second, wgs.first)
        }
        val fc = FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(pts)))
        style.addSource(GeoJsonSource(id, fc))
        style.addLayer(
            LineLayer(layerIdOf(id), id).withProperties(
                PropertyFactory.lineColor(spec.color),
                PropertyFactory.lineWidth(spec.width),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
        overlayIds.add(id)
    }

    override fun addCircle(
        lat: Double,
        lng: Double,
        radius: Double,
        fillColorInt: Int,
        strokeColorInt: Int,
        strokeWidth: Float
    ) {
        val spec = CircleSpec(lat, lng, radius, fillColorInt, strokeColorInt, strokeWidth)
        circles.add(spec)
        drawCircle(spec)
    }

    private fun drawCircle(spec: CircleSpec) {
        val style = map.style ?: return
        val id = nextId("circle")
        val wgs = gcj02ToWgs84(spec.lat, spec.lng)
        val ring = circleRing(wgs.first, wgs.second, spec.radius)
            .map { Point.fromLngLat(it[0], it[1]) }
        val fc = FeatureCollection.fromFeature(
            Feature.fromGeometry(Polygon.fromLngLats(listOf(ring)))
        )
        style.addSource(GeoJsonSource(id, fc))
        style.addLayer(
            FillLayer(layerIdOf(id), id).withProperties(
                PropertyFactory.fillColor(spec.fill),
                PropertyFactory.fillOutlineColor(spec.stroke)
            )
        )
        overlayIds.add(id)
    }

    /** 以 (lat,lng) 为中心生成近似圆形多边形顶点（WGS-84，radiusMeters 为半径）。 */
    private fun circleRing(
        centerLat: Double,
        centerLng: Double,
        radiusMeters: Double
    ): List<List<Double>> {
        val segments = 64
        val metersPerDegLat = 111_320.0
        val cosLat = kotlin.math.cos(Math.toRadians(centerLat))
        // 高纬度处经度跨度会变得极大，做下限保护避免除零/数值爆炸
        val safeCos = if (kotlin.math.abs(cosLat) < 0.01) 0.01 else cosLat
        val metersPerDegLng = metersPerDegLat * safeCos

        val ring = ArrayList<List<Double>>(segments + 1)
        for (i in 0..segments) {
            val angle = 2.0 * Math.PI * i / segments
            val lat = centerLat + (radiusMeters / metersPerDegLat) * kotlin.math.cos(angle)
            val lng = centerLng + (radiusMeters / metersPerDegLng) * kotlin.math.sin(angle)
            ring.add(listOf(lng, lat))
        }
        // 显式闭合，确保首尾点一致
        ring.add(ring.first())
        return ring
    }

    override fun addMarker(
        lat: Double,
        lng: Double,
        title: String,
        type: MarkerType
    ): AppMapMarker {
        val spec = MarkerSpec(lat, lng, title, type)
        markerSpecs.add(spec)
        // 地图 style 尚未就绪时 addMarker 可能抛异常，此时先记录快照，
        // 待 setStyle 回调里的 rebuildOverlays 统一补画。
        val marker = runCatching { drawMarker(spec) }.getOrNull()
        if (marker != null) markerList.add(marker)
        return object : AppMapMarker {
            override fun setPosition(lat: Double, lng: Double) {
                val p = gcj02ToWgs84(lat, lng)
                runCatching { marker?.position = LatLng(p.first, p.second) }
                val idx = markerSpecs.indexOf(spec)
                if (idx >= 0) markerSpecs[idx] = spec.copy(lat = lat, lng = lng)
            }
        }
    }

    private fun drawMarker(spec: MarkerSpec): Marker {
        val wgs = gcj02ToWgs84(spec.lat, spec.lng)
        val bitmap = GaodeMarkerHelper.getMarkerBitmap(context, spec.title, spec.type)
        return map.addMarker(
            MarkerOptions()
                .position(LatLng(wgs.first, wgs.second))
                .icon(IconFactory.getInstance(context).fromBitmap(bitmap))
                .title(spec.title)
        )
    }

    private fun layerIdOf(sourceId: String): String = "$sourceId-layer"

    private fun removeOverlay(id: String) {
        val style = map.style ?: return
        runCatching { style.removeLayer(layerIdOf(id)) }
        runCatching { style.removeSource(id) }
    }

    private fun nextId(prefix: String): String = "$prefix-${++idSeed}"

    // ---------------- 相机 ----------------

    override fun animateCamera(lat: Double, lng: Double, zoom: Float?) {
        val wgs = gcj02ToWgs84(lat, lng)
        val target = LatLng(wgs.first, wgs.second)
        if (zoom != null) {
            // MapLibre 的 newLatLngZoom 第二参数是 double，而 AppMapController 用 Float，必须显式转换
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(target, zoom.toDouble()))
        } else {
            map.animateCamera(CameraUpdateFactory.newLatLng(target))
        }
    }

    override fun moveCamera(lat: Double, lng: Double, zoom: Float?) {
        val wgs = gcj02ToWgs84(lat, lng)
        val target = LatLng(wgs.first, wgs.second)
        if (zoom != null) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(target, zoom.toDouble()))
        } else {
            map.moveCamera(CameraUpdateFactory.newLatLng(target))
        }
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
        val builder = LatLngBounds.Builder()
        points.forEach {
            val wgs = gcj02ToWgs84(it.first, it.second)
            builder.include(LatLng(wgs.first, wgs.second))
        }
        runCatching {
            map.setPadding(paddingLeft, paddingTop, paddingRight, paddingBottom)
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 50), 400)
        }.onFailure {
            runCatching { map.animateCamera(CameraUpdateFactory.newLatLng(builder.build().center)) }
        }
    }

    override val cameraTargetLat: Double?
        get() {
            val target = map.cameraPosition.target ?: return null
            return wgs84ToGcj02(target.latitude, target.longitude).first
        }

    override val cameraTargetLng: Double?
        get() {
            val target = map.cameraPosition.target ?: return null
            return wgs84ToGcj02(target.latitude, target.longitude).second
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
        // 先移除旧标记。用 runCatching 包住：style 重建过的 marker 再 remove 会抛异常，
        // 但那种情况下它本来就不在屏幕上了，忽略即可。
        runCatching { pickMarker?.remove() }
        pickMarker = null
        pickMarkerLat = null
        pickMarkerLng = null
        if (lat == null || lng == null) return
        // 与 drawMarker 同一套坐标转换，保证标记落在与点击处一致的位置
        val wgs = gcj02ToWgs84(lat, lng)
        runCatching {
            val bitmap = GaodeMarkerHelper.getMarkerBitmap(context, "", MarkerType.DEFAULT)
            pickMarker = map.addMarker(
                MarkerOptions()
                    .position(LatLng(wgs.first, wgs.second))
                    .icon(IconFactory.getInstance(context).fromBitmap(bitmap))
            )
            pickMarkerLat = lat
            pickMarkerLng = lng
        }
    }

    override fun disableUiControls() {
        runCatching {
            map.uiSettings.apply {
                isRotateGesturesEnabled = false
                isTiltGesturesEnabled = false
                isCompassEnabled = false
                // 保留 attribution / logo：OSM 使用条款要求署名可见
                setAllGesturesEnabled(true)
            }
        }
    }

    // ---------------- 样式 ----------------

    override fun setMapType(type: AppMapType) {
        if (type == currentMapType && styleApplied) return
        currentMapType = type
        styleApplied = true
        applyStyle()
    }

    override fun setDarkMode(isDark: Boolean, context: Context) {
        if (isDarkMode == isDark && styleApplied) {
            applyDarkPaint()
            return
        }
        isDarkMode = isDark
        if (currentMapType == AppMapType.NORMAL) {
            // 矢量底图有独立的深色样式，直接换样式（rebuildOverlays 会重建标注）
            applyStyle()
        } else {
            // 卫星图是栅格，不换样式，只压暗 png
            applyDarkPaint()
        }
    }

    /** 按当前地图类型 + 明暗主题应用样式。setStyle 是异步的，叠加物在回调里重建。 */
    private fun applyStyle() {
        val custom = customTileUrl()
        val builder = when {
            currentMapType == AppMapType.SATELLITE ->
                Style.Builder().fromJson(buildSatelliteStyleJson())

            // 用户自定义：以 .json 结尾视为样式地址，其余视为栅格瓦片模板
            custom.endsWith(".json", ignoreCase = true) ->
                Style.Builder().fromUri(custom)

            custom.isNotEmpty() ->
                Style.Builder().fromJson(buildRasterStyleJson(custom))

            // 深色底图用仓库内置的定制样式，不再直连 OpenFreeMap 官方 dark：
            // 官方 dark 只有 47 个图层，相较 liberty（111 层）**整组缺少 poi / park /
            // aerodrome_label 三类图层**——这就是深色下操场、公交站、跑步小人图标
            // 整体消失的原因（不是图标太暗，而是根本没有这些图层）。
            // 同时官方 dark 的 highway_minor 是 #181818、背景 rgb(12,12,12)，几乎同色，
            // 道路名 rgba(80,78,78) 也偏暗，因此一并提亮道路与文字配色。
            // 定制样式补回了 park / poi_r20 / poi_r7 / poi_r1 / poi_transit 共 6 层，
            // 并整体重调深色配色，sprite 与 glyphs 仍指向 OpenFreeMap 官方资源。
            isDarkMode ->
                Style.Builder().fromJson(darkVectorStyleJson())
            else ->
                Style.Builder().fromUri(VECTOR_LIGHT_STYLE_URL)
        }
        map.setStyle(builder) { style ->
            rebuildOverlays(style)
        }
    }

    /**
     * 读取内置的深色矢量样式 JSON。
     *
     * 放在 res/raw 而不是直连官方 dark 样式，是为了修正官方样式在深色下的两个问题：
     * 1. 缺少 poi / park / aerodrome_label 图层，导致操场、公交站、跑步小人等图标
     *    在深色底图上完全不显示；
     * 2. 道路与文字配色过暗（highway_minor #181818 对背景 rgb(12,12,12)），
     *    导致路网和路名几乎看不清。
     *
     * 读取失败时回退到官方在线样式，保证底图在任何情况下都能出来。
     */
    private fun darkVectorStyleJson(): String = runCatching {
        context.resources.openRawResource(R.raw.map_style_dark_ofm)
            .bufferedReader()
            .use { it.readText() }
    }.getOrElse { VECTOR_DARK_STYLE_URL }

    /** 读取用户自定义瓦片地址；留空表示使用内置 OpenFreeMap 矢量样式。 */
    private fun customTileUrl(): String = context
        .getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        .getString("custom_tile_url", "")
        ?.trim()
        .orEmpty()

    /** 深色：只改 raster paint 属性，不动 style，因此标注不会丢失。 */
    private fun applyDarkPaint() {
        val style = map.style ?: return
        val layer = (runCatching { style.getLayer(CUSTOM_LAYER_ID) }.getOrNull()
            ?: runCatching { style.getLayer(RASTER_LAYER_ID) }.getOrNull()) as? RasterLayer
            ?: return
        runCatching {
            if (isDarkMode) {
                layer.setProperties(
                    PropertyFactory.rasterBrightnessMax(0.45f),
                    PropertyFactory.rasterBrightnessMin(0.0f),
                    PropertyFactory.rasterSaturation(-0.6f),
                    PropertyFactory.rasterContrast(0.15f)
                )
            } else {
                layer.setProperties(
                    PropertyFactory.rasterBrightnessMax(1.0f),
                    PropertyFactory.rasterBrightnessMin(0.0f),
                    PropertyFactory.rasterSaturation(0f),
                    PropertyFactory.rasterContrast(0f)
                )
            }
        }
    }

    /** setStyle 之后，把之前的叠加物与标注全部画回来。 */
    private fun rebuildOverlays(style: Style) {
        overlayIds.toList().forEach { id ->
            runCatching { style.removeLayer(layerIdOf(id)) }
            runCatching { style.removeSource(id) }
        }
        overlayIds.clear()
        idSeed = 0L

        // 这里不能复用 addPolyline/addCircle，否则会把快照再追加一遍
        polylines.forEach { drawPolyline(it) }
        circles.forEach { drawCircle(it) }

        markerList.forEach { runCatching { it.remove() } }
        markerList.clear()
        markerSpecs.forEach { markerList.add(drawMarker(it)) }

        applyDarkPaint()
    }

    companion object {
        private const val SATELLITE_SOURCE_ID = "satellite-raster-source"
        private const val RASTER_LAYER_ID = "satellite-raster-layer"
        private const val CUSTOM_LAYER_ID = "custom-raster-layer"
        private const val CUSTOM_ATTRIBUTION = "Tiles © their respective providers"

        // 普通底图：OpenFreeMap 矢量样式。免 Key、免注册、无调用配额，由 Cloudflare 承载。
        // 实测（2026-10）：style JSON 与 .pbf 瓦片在国内网络均可直连。
        // 可选样式：liberty / bright / positron / dark。
        private const val VECTOR_LIGHT_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
        private const val VECTOR_DARK_STYLE_URL = "https://tiles.openfreemap.org/styles/dark"

        // 卫星影像：Esri World Imagery（栅格，按其条款需署名）
        private const val SATELLITE_TILES =
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
        private const val SATELLITE_ATTRIBUTION =
            "Tiles &copy; <a href=\"https://www.esri.com/\">Esri</a>"

        /** 自定义栅格瓦片源的 style JSON。 */
        private fun buildRasterStyleJson(tilesUrl: String): String = """
            {
              "version": 8,
              "sources": {
                "custom-raster-source": {
                  "type": "raster",
                  "tiles": ["$tilesUrl"],
                  "tileSize": 256,
                  "maxzoom": 22,
                  "attribution": "$CUSTOM_ATTRIBUTION"
                }
              },
              "layers": [
                {
                  "id": "$CUSTOM_LAYER_ID",
                  "type": "raster",
                  "source": "custom-raster-source"
                }
              ]
            }
        """.trimIndent()

        private fun buildSatelliteStyleJson(): String = """
            {
              "version": 8,
              "sources": {
                "$SATELLITE_SOURCE_ID": {
                  "type": "raster",
                  "tiles": ["$SATELLITE_TILES"],
                  "tileSize": 256,
                  "maxzoom": 19,
                  "attribution": "$SATELLITE_ATTRIBUTION"
                }
              },
              "layers": [
                {
                  "id": "$RASTER_LAYER_ID",
                  "type": "raster",
                  "source": "$SATELLITE_SOURCE_ID"
                }
              ]
            }
        """.trimIndent()
    }
}

/** MapLibre 需要在创建 MapView 之前完成一次全局初始化（无需 token）。 */
private fun ensureMapLibreInitialized(context: Context) {
    runCatching { org.maplibre.android.MapLibre.getInstance(context.applicationContext) }
}

/**
 * MapView 在样式解析完成之前的画布底色。
 *
 * 深色取 `map_style_dark_ofm.json` 里 background 层的同值（#0a0a0b），
 * 这样样式加载完成后接上去看不出接缝；浅色沿用主题背景，避免浅色下反而变黑。
 */
private val DARK_CANVAS_COLOR = 0xFF0A0A0B.toInt()
private val LIGHT_CANVAS_COLOR = 0xFFF6F8FA.toInt()

/**
 * 交给系统字体渲染的表意文字（汉字/日文/韩文）字体族。
 *
 * 为什么这么做：样式里的标注是双语叠排（name:latin 与 name:nonlatin 用 \n 拼接），
 * 凡出现一个新汉字就要去 CDN 拉一次对应的 glyph range.pbf。实测单个 CJK range
 * 76 KB / 3.97 s，而首屏地名一次就能触发多个 range —— 这是冷启动第二大的等待来源
 * （仅次于瓦片本身）。
 *
 * 开启本地表意字体后，MapLibre 不再请求 CJK 字形，汉字直接由 Android 的
 * `sans-serif` 渲染（系统字体链里 zh-Hans 落到 NotoSansCJK）。拉丁标注不受影响，
 * 仍走样式自带的 glyph。
 *
 * 注意：这个开关**不是** Style.Builder 的参数。MapLibre 13.6.1 里
 * `Style.Builder` 没有 `withLocalIdeographFontFamily`（早前的分析文档里那条 1 行改法
 * 是错的，已实测 javap 确认）；正确入口是 `MapLibreMapOptions.localIdeographFontFamily(String)`，
 * 且必须在构造 MapView 时通过第二个构造参数传入。
 */
private const val LOCAL_IDEOGRAPH_FONT_FAMILY = "sans-serif"

/** 构造带本地表意字体的 MapView 选项。 */
private fun mapLibreOptions(): MapLibreMapOptions = MapLibreMapOptions()
    .localIdeographFontFamily(LOCAL_IDEOGRAPH_FONT_FAMILY)
    // 必须用 TextureView 渲染，不能用默认的 GLSurfaceView。
    //
    // 原因：GLSurfaceView 的内容走的是独立 Surface，**不在 Compose 的绘制记录里**。
    // 而底栏的液态玻璃（miuix 的 drawBackdrop）原理是先把下层内容录进一个 layer，
    // 再在底栏位置重绘并做模糊/折射。抓不到 GLSurfaceView 的地图内容，
    // 就只能模糊到 Compose 自己的背景色 —— 于是玻璃板看上去是一块死板的半透明色块，
    // 与地图毫无关系。这正是 issue #7「液态玻璃底栏渲染错误」的成因。
    //
    // TextureView 的内容参与正常的 View 绘制与合成，drawBackdrop 才能录到地图。
    // 代价是 TextureView 比 GLSurfaceView 多一次显存拷贝，在中低端机上开销略高；
    // 但地图是本应用的主界面，玻璃板能不能透出地图是可见性更强的体验点。
    //
    // 参考：百度的 TextureMapView 与这里同理，是为了解决 SurfaceView 叠加时的
    // 穿透/黑屏问题。
    .textureMode(true)

@Composable
fun OsmMapViewContainer(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onMapReady: (AppMapController) -> Unit,
    onControllerCreated: (AppMapController) -> Unit,
    onMapLoaded: () -> Unit = {}
) {
    val mapView = remember {
        ensureMapLibreInitialized(context)
        MapView(context, mapLibreOptions()).apply {
            // MapView 自己没设背景色时，底层用的是视图默认的浅色。
            // 而深色样式的 background 层（#0a0a0b）要等 setStyle 的异步解析完成才会画上去，
            // 于是深色主题下开屏会先露出一块浅色底再被深色覆盖——观感上就是「闪一下」。
            // 这里按当前主题先给 MapView 铺一个同色系底色，遮住样式加载的空窗期。
            setBackgroundColor(if (isDark) DARK_CANVAS_COLOR else LIGHT_CANVAS_COLOR)
            onCreate(null)
        }
    }

    // remember 只执行一次，运行时切换深浅色不会重建 MapView，
    // 所以底色要跟着 isDark 单独同步，否则切主题后空窗期会露出上一个主题的颜色。
    LaunchedEffect(isDark) {
        mapView.setBackgroundColor(if (isDark) DARK_CANVAS_COLOR else LIGHT_CANVAS_COLOR)
    }

    DisposableEffect(lifecycleOwner.lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            mapView.onStart()
            mapView.onResume()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    AndroidView(
        factory = {
            mapView.apply {
                getMapAsync { map ->
                    // 把 isDark 提前交给构造函数，让 setMapType 那一次就应用正确的样式；
                    // 否则深色下会连续 setStyle 两遍（同一个 JSON 重建两次），白拉长首帧。
                    val controller = MapLibreControllerImpl(
                        map = map,
                        context = context,
                        initialDark = isDark
                    )
                    controller.setMapType(AppMapType.NORMAL)
                    controller.setDarkMode(isDark, context)

                    // 上面两行会走到 setStyle（异步解析样式），监听器挂在其后：
                    // 此刻样式尚未加载完成，OnDidFinishLoadingStyleListener 必能收到，不会漏事件。
                    //
                    // 「底图可见」的判定只能放在容器里：这些 add/remove 方法定义在 MapView 上，
                    // 而 controller 只持有 MapLibreMap，拿不到它们。
                    //
                    // 判定策略是多层兜底，谁先满足用谁（见下方 notifyLoaded）：
                    //   1. 样式已加载 + 任意一帧渲染完成 —— 画布已有内容就算可见；
                    //   2. 硬超时 —— 宁可露出可能仍在渐显的地图，也不长期盖着提示；
                    //   3. 加载失败 —— 立即收提示，不把 UI 卡在 loading 态。
                    //
                    // 早期版本要求 fully=true 才收提示，实测不可取：fully 只在「整张图完整渲染」
                    // 时才为真，深色样式 55 层首次编译 shader 较慢、瓦片又在持续加载，
                    // 该条件可能长时间不满足，底图早已画出来却被提示一直盖住，
                    // 观感就是「深色模式底图永远加载不出来」。
                    var notified = false
                    var styleLoaded = false

                    val notifyLoaded = {
                        if (!notified) {
                            notified = true
                            onMapLoaded()
                        }
                    }

                    val styleListener = MapView.OnDidFinishLoadingStyleListener {
                        styleLoaded = true
                    }
                    mapView.addOnDidFinishLoadingStyleListener(styleListener)

                    // 第一帧渲染完成即认为底图可见。
                    //
                    // 用 OnDidFinishRenderingFrameListener 而不是 OnDidFinishRenderingMapListener：
                    // 前者每帧都会回调，第一帧就意味着画布已经出图；后者要等「整图渲染完」，
                    // 而瓦片是渐进加载的，那个时机可能很晚甚至迟迟不到。
                    //
                    // 仍要求 styleLoaded，避免空样式阶段渲染出的空白帧提前收掉提示。
                    // 注意这里不看 fully 参数：fully=false 也可能是「已画出一部分图」的正常中间帧。
                    var frameListener: MapView.OnDidFinishRenderingFrameListener? = null
                    frameListener = MapView.OnDidFinishRenderingFrameListener { _, _, _ ->
                        if (styleLoaded) {
                            frameListener?.let { mapView.removeOnDidFinishRenderingFrameListener(it) }
                            notifyLoaded()
                        }
                    }
                    frameListener?.let { mapView.addOnDidFinishRenderingFrameListener(it) }

                    // 失败兜底：加载出错时立即收提示，避免 UI 永久停在 loading。
                    val failListener = MapView.OnDidFailLoadingMapListener {
                        notifyLoaded()
                    }
                    mapView.addOnDidFailLoadingMapListener(failListener)

                    // 硬超时兜底。
                    //
                    // 2.5 秒取自冷启动实测：样式解析 + 首帧通常在 1 秒内完成，
                    // 慢网下也基本能出图。真到这一步说明地图状态不确定，
                    // 与其继续盖着让用户以为卡死，不如露出来——至少能操作、能自行判断。
                    mapView.postDelayed({ notifyLoaded() }, 2500L)
                    onControllerCreated(controller)
                    onMapReady(controller)
                }
            }
        },
        modifier = modifier
    )
}