package io.github.zenqingtao.nearfold.utils

import android.content.Context
import android.content.SharedPreferences
import io.github.zenqingtao.nearfold.data.BuildConfig
import io.github.zenqingtao.nearfold.data.model.RoutePoint
import io.github.zenqingtao.nearfold.data.model.SavedLocation
import io.github.zenqingtao.nearfold.data.model.SavedRoute
import org.json.JSONArray
import org.json.JSONObject

class SettingsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)

    init {
        // 自动升级迁移：
        // 修复之前版本将 mockWifi / mockCell / mockBluetooth 错误绑定导致旧配置中被意外写入 false 的历史遗留问题。
        // 在系统级 Hook 架构下，Wi-Fi、基站与蓝牙均由系统服务自动实时合成高拟真环境数据，
        // 必须默认保持开启以彻底杜绝高德/阿里/抖音等通过物理 Wi-Fi BSSID 与基站反查真实位置。
        // 同时确保系统级全局模拟模式（is_system_hook_global_mode）默认开启。
        // 仅全局方案执行：非全局方案不改动用户已有的开关设置。
        if (BuildConfig.GLOBAL_SCHEME && !prefs.getBoolean("mock_switches_migrated_v3", false)) {
            prefs.edit()
                .putBoolean("mock_wifi", true)
                .putBoolean("mock_cell", true)
                .putBoolean("mock_bluetooth", true)
                .putBoolean("is_system_hook_global_mode", true)
                .putBoolean("mock_switches_migrated_v3", true)
                .apply()
        }
    }

    var isDarkMode: Boolean
        get() = prefs.getBoolean("is_dark_mode", true)
        set(value) = prefs.edit().putBoolean("is_dark_mode", value).apply()

    var language: String
        get() = prefs.getString("language", "") ?: ""
        set(value) = prefs.edit().putString("language", value).apply()

    /**
     * 深色模式偏好，三档字符串（见 `AppThemeMode`）：
     * - `system` 跟随系统（默认，保持 3.2.2 之前的行为）
     * - `light`  强制浅色
     * - `dark`   强制深色
     *
     * 读取时做一次容错：历史版本里可能残留未知值，统一回落 `system`。
     */
    var themeMode: String
        get() = prefs.getString("theme_mode", AppThemeMode.SYSTEM).let { raw ->
            AppThemeMode.all().firstOrNull { it == raw } ?: AppThemeMode.SYSTEM
        }
        set(value) = prefs.edit().putString("theme_mode", value).apply()
    /**
     * 桌面图标样式偏好：`light`（白底黑线，默认）/ `dark`（黑底白线）。
     *
     * 读取时做容错：历史版本没有这个键，返回默认值；出现未知值时同样
     * 回落默认，避免 manifest 里两个别名都对不上导致桌面没有图标。
     */
    var appIconStyle: String
        get() = AppIconStyle.normalize(prefs.getString("app_icon_style", null))
        set(value) = prefs.edit().putString("app_icon_style", AppIconStyle.normalize(value)).apply()

    var isLanguageSet: Boolean
        get() = prefs.getBoolean("is_language_set", false)
        set(value) = prefs.edit().putBoolean("is_language_set", value).apply()

    var amapApiKey: String
        get() = prefs.getString("amap_api_key", "") ?: ""
        set(value) = prefs.edit().putString("amap_api_key", value).apply()

    var baiduApiKey: String
        get() = prefs.getString("baidu_api_key", "") ?: ""
        set(value) = prefs.edit().putString("baidu_api_key", value).apply()

    var googleApiKey: String
        get() = prefs.getString("google_api_key", "") ?: ""
        set(value) = prefs.edit().putString("google_api_key", value).apply()

    /** 自定义底图瓦片地址。留空 = 使用内置 OpenFreeMap 矢量样式。 */
    var customTileUrl: String
        get() = prefs.getString("custom_tile_url", "") ?: ""
        set(value) = prefs.edit().putString("custom_tile_url", value).apply()

    /** 自定义地点搜索服务地址（Nominatim 兼容）。留空 = 内置 Photon → Nominatim。 */
    var customSearchUrl: String
        get() = prefs.getString("custom_search_url", "") ?: ""
        set(value) = prefs.edit().putString("custom_search_url", value).apply()

    var wigleApiToken: String
        get() = prefs.getString("wigle_api_token", "") ?: ""
        set(value) = prefs.edit().putString("wigle_api_token", value).apply()

    var opencellidApiToken: String
        get() = prefs.getString("opencellid_api_token", "") ?: ""
        set(value) = prefs.edit().putString("opencellid_api_token", value).apply()

    var mapType: String
        get() = prefs.getString("map_type", "NORMAL") ?: "NORMAL"
        set(value) = prefs.edit().putString("map_type", value).apply()

    var mapEngine: String
        get() = prefs.getString("map_engine", "AUTO") ?: "AUTO"
        set(value) = prefs.edit().putString("map_engine", value).apply()

    var rootSolution: String
        get() = prefs.getString("root_solution", "AUTO") ?: "AUTO"
        set(value) = prefs.edit().putString("root_solution", value).apply()

    /** 用户在"厂商适配方案"设置页手动选中的 [io.github.zenqingtao.nearfold.vendor.VendorScheme.id]；"auto" 表示走自动识别。 */
    var vendorOverride: String
        get() = prefs.getString("vendor_override", "auto") ?: "auto"
        set(value) = prefs.edit().putString("vendor_override", value).apply()

    /** 适配新系统用：开机时把各系统服务候选类的方法 / 字段列表写进 Xposed 日志（全局方案，需重启生效） */
    var debugDumpSystemServices: Boolean
        get() = prefs.getBoolean("debug_dump_system_services", false)
        set(value) = prefs.edit().putBoolean("debug_dump_system_services", value).apply()

    var ignoredVersion: String
        get() = prefs.getString("ignored_version", "") ?: ""
        set(value) = prefs.edit().putString("ignored_version", value).apply()

    var checkBetaUpdates: Boolean
        get() = prefs.getBoolean("check_beta_updates", false)
        set(value) = prefs.edit().putBoolean("check_beta_updates", value).apply()

    var isSpoofingActive: Boolean
        get() = prefs.getBoolean("is_spoofing_active", false)
        set(value) = prefs.edit().putBoolean("is_spoofing_active", value).apply()

    var lastSpoofedLat: String
        get() = prefs.getString("last_spoofed_lat", "0") ?: "0"
        set(value) = prefs.edit().putString("last_spoofed_lat", value).apply()

    var lastSpoofedLng: String
        get() = prefs.getString("last_spoofed_lng", "0") ?: "0"
        set(value) = prefs.edit().putString("last_spoofed_lng", value).apply()

    var mockWifi: Boolean
        get() = prefs.getBoolean("mock_wifi", true)
        set(value) = prefs.edit().putBoolean("mock_wifi", value).apply()

    var mockCell: Boolean
        get() = prefs.getBoolean("mock_cell", true)
        set(value) = prefs.edit().putBoolean("mock_cell", value).apply()

    var mockBluetooth: Boolean
        get() = prefs.getBoolean("mock_bluetooth", true)
        set(value) = prefs.edit().putBoolean("mock_bluetooth", value).apply()

    var enableJitter: Boolean
        get() = prefs.getBoolean("enable_jitter", true)
        set(value) = prefs.edit().putBoolean("enable_jitter", value).apply()

    /** 开始模拟时是否强制重启已勾选作用域的目标 App，让它们加载当前模块并订阅框架配置 */
    var restartAppsOnSpoof: Boolean
        get() = prefs.getBoolean("restart_apps_on_spoof", true)
        set(value) = prefs.edit().putBoolean("restart_apps_on_spoof", value).apply()

    var altitude: String
        get() = prefs.getString("altitude", "0.0") ?: "0.0"
        set(value) = prefs.edit().putString("altitude", value).apply()

    /** 海拔相对基准值的最大起伏（±米），0 表示固定海拔 */
    var altitudeVariationM: Int
        get() = prefs.getInt("altitude_variation_m", AltitudeModel.DEFAULT_VARIATION_M)
        set(value) = prefs.edit().putInt("altitude_variation_m", value).apply()

    /** 运动真实度随机强度，取值见 MotionRealism.Level.id */
    var realismLevel: Int
        get() = prefs.getInt("realism_level", MotionRealism.DEFAULT_LEVEL_ID)
        set(value) = prefs.edit().putInt("realism_level", value).apply()

    /** 路线模拟速度浮动范围（±百分比） */
    var speedFluctuationPct: Int
        get() = prefs.getInt("speed_fluctuation_pct", MotionRealism.DEFAULT_SPEED_FLUCTUATION_PCT)
        set(value) = prefs.edit().putInt("speed_fluctuation_pct", value).apply()

    /** 3.2.0 配速曲线：每公里配速浮动幅度（秒），0 表示严格匀速 */
    var paceVariationSec: Int
        get() = prefs.getInt("pace_variation_sec", 0)
        set(value) = prefs.edit().putInt("pace_variation_sec", value.coerceIn(0, 30)).apply()

    /** 3.2.0 配速曲线：体力衰减档位，0 关 / 1 弱 / 2 强 */
    var fatigueLevel: Int
        get() = prefs.getInt("fatigue_level", 0)
        set(value) = prefs.edit().putInt("fatigue_level", value.coerceIn(0, 2)).apply()

    /** 3.2.0 配速曲线：首公里偏快（秒，负数=更快），0 表示不偏 */
    var firstKmBiasSec: Int
        get() = prefs.getInt("first_km_bias_sec", 0)
        set(value) = prefs.edit().putInt("first_km_bias_sec", value.coerceIn(-30, 0)).apply()

    /**
     * 录制轨迹时：起终点相近时自动把终点连回起点，形成闭环。
     * 真人绕一圈回到起点附近时，直接折返会在“终点 → 起点”之间拉出一条
     * 横穿地图的直线，看起来很假；闭合后就是自然的循环。
     */
    var autoCloseTrajectoryLoop: Boolean
        get() = prefs.getBoolean("auto_close_trajectory_loop", true)
        set(value) = prefs.edit().putBoolean("auto_close_trajectory_loop", value).apply()

    /**
     * 3.2.0 配速曲线：开始掉速的里程（公里，保留一位小数，默认 "2.0"）。
     * 用字符串存是为了让输入框能保留用户正在编辑的半截内容（如 "2."）。
     */
    var fatigueStartKm: String
        get() = prefs.getString("fatigue_start_km", "2.0") ?: "2.0"
        set(value) = prefs.edit().putString("fatigue_start_km", value).apply()

    /** 录制的个人步态模板（GaitTemplate.encode() 的结果），空串表示未录制 */
    var gaitTemplate: String
        get() = prefs.getString("gait_template", "") ?: ""
        set(value) = prefs.edit().putString("gait_template", value).apply()

    var useGaitTemplate: Boolean
        get() = prefs.getBoolean("use_gait_template", false)
        set(value) = prefs.edit().putBoolean("use_gait_template", value).apply()

    /**
     * 路线模拟：上一次选择的运行模式（LOOP / MANUAL）。
     * 目的是让下次打开「路线模拟设置」时停在用户上次的选项上，不用每次重新点一遍。
     */
    var routeRunMode: String
        get() = prefs.getString("route_run_mode", "LOOP") ?: "LOOP"
        set(value) = prefs.edit().putString("route_run_mode", value).apply()

    /** 路线模拟：上一次选择的巡航速度档位（SimMode 名称，默认 WALKING） */
    var routeSimMode: String
        get() = prefs.getString("route_sim_mode", "WALKING") ?: "WALKING"
        set(value) = prefs.edit().putString("route_sim_mode", value).apply()

    /** 路线模拟：自定义速度 (m/s)，默认 3.0 */
    var routeCustomSpeedMs: Float
        get() = prefs.getFloat("route_custom_speed_ms", 3.0f)
        set(value) = prefs.edit().putFloat("route_custom_speed_ms", value.coerceIn(0.1f, 100.0f)).apply()

    /** 打开 App 时地图停留在上次选定的位置，而不是自动跳到真实位置 */
    var keepLastMapPosition: Boolean
        get() = prefs.getBoolean("keep_last_map_position", true)
        set(value) = prefs.edit().putBoolean("keep_last_map_position", value).apply()

    /**
     * 地图选点方式（`MapPickMode.name`）。
     *
     * 默认 `CENTER`（视觉中心选点），与 3.3.0 之前的行为完全一致。
     * 读取时对未知历史值容错回落 `CENTER`，避免损坏的存储让选点功能失效。
     */
    var mapPickMode: String
        get() = prefs.getString("map_pick_mode", "CENTER")?.let { raw ->
            if (raw == "CENTER" || raw == "TAP") raw else "CENTER"
        } ?: "CENTER"
        set(value) = prefs.edit().putString("map_pick_mode", value).apply()

    var lastMapLat: String
        get() = prefs.getString("last_map_lat", "") ?: ""
        set(value) = prefs.edit().putString("last_map_lat", value).apply()

    var lastMapLng: String
        get() = prefs.getString("last_map_lng", "") ?: ""
        set(value) = prefs.edit().putString("last_map_lng", value).apply()

    /** 上次退出时地图的缩放层级；0 表示从未记录过。 */
    var lastMapZoom: Float
        get() = prefs.getFloat("last_map_zoom", 0f)
        set(value) = prefs.edit().putFloat("last_map_zoom", value).apply()

    var satelliteCount: String
        get() = prefs.getString("satellite_count", "10") ?: "10"
        set(value) = prefs.edit().putString("satellite_count", value).apply()

    fun getSavedLocations(): List<SavedLocation> {
        val jsonString = prefs.getString("saved_locations", "[]") ?: "[]"
        val list = mutableListOf<SavedLocation>()
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    SavedLocation(
                        name = obj.optString("name", ""),
                        lat = obj.optDouble("lat", 0.0),
                        lng = obj.optDouble("lng", 0.0),
                        wifiJson = obj.optString("wifiJson", "[]"),
                        cellJson = obj.optString("cellJson", "[]"),
                        bluetoothJson = obj.optString("bluetoothJson", "[]"),
                        // 老版本写入的收藏没有这个 key，has() 为 false 时保持 null
                        sourceLocationId = if (obj.has("sourceLocationId")) obj.optLong("sourceLocationId") else null
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    /**
     * 两条收藏是否视为"同一条"：都来自同一条采集记录（sourceLocationId 相同且非空）时按
     * 来源关联判断——这样编辑过采集点坐标也认得出来；否则退回按 name+lat+lng 精确匹配
     * （手动收藏、或老版本写入的没有来源 id 的收藏）。不能只按坐标匹配，那样会把同一坐标
     * 下其他名字/其他来源的收藏一并命中。
     */
    private fun isSameSavedLocation(a: SavedLocation, b: SavedLocation): Boolean {
        if (a.sourceLocationId != null && b.sourceLocationId != null) {
            return a.sourceLocationId == b.sourceLocationId
        }
        return a.name == b.name && a.lat == b.lat && a.lng == b.lng
    }

    fun addSavedLocation(location: SavedLocation) {
        val list = getSavedLocations().toMutableList()
        list.removeAll { isSameSavedLocation(it, location) }
        list.add(location)
        saveLocationList(list)
    }

    fun removeSavedLocation(location: SavedLocation) {
        val list = getSavedLocations().toMutableList()
        list.removeAll { isSameSavedLocation(it, location) }
        saveLocationList(list)
    }

    fun saveLocationList(list: List<SavedLocation>) {
        val jsonArray = JSONArray()
        list.forEach {
            val obj = JSONObject()
            obj.put("name", it.name)
            obj.put("lat", it.lat)
            obj.put("lng", it.lng)
            obj.put("wifiJson", it.wifiJson)
            obj.put("cellJson", it.cellJson)
            obj.put("bluetoothJson", it.bluetoothJson)
            if (it.sourceLocationId != null) {
                obj.put("sourceLocationId", it.sourceLocationId)
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString("saved_locations", jsonArray.toString()).apply()
    }

    fun getSavedRoutes(): List<SavedRoute> {
        val jsonString = prefs.getString("saved_routes", "[]") ?: "[]"
        val list = mutableListOf<SavedRoute>()
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val pointsArray = obj.getJSONArray("points")
                val points = (0 until pointsArray.length()).map { j ->
                    val p = pointsArray.getJSONObject(j)
                    RoutePoint(p.getDouble("lat"), p.getDouble("lng"))
                }
                list.add(SavedRoute(obj.getString("name"), points))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun addSavedRoute(route: SavedRoute) {
        val list = getSavedRoutes().toMutableList()
        list.add(route)
        saveRouteList(list)
    }

    fun removeSavedRoute(route: SavedRoute) {
        val list = getSavedRoutes().toMutableList()
        list.removeAll { it.name == route.name }
        saveRouteList(list)
    }

    private fun saveRouteList(list: List<SavedRoute>) {
        val jsonArray = JSONArray()
        list.forEach { route ->
            val obj = JSONObject()
            obj.put("name", route.name)
            val pointsArray = JSONArray()
            route.points.forEach { p ->
                val pObj = JSONObject()
                pObj.put("lat", p.lat)
                pObj.put("lng", p.lng)
                pointsArray.put(pObj)
            }
            obj.put("points", pointsArray)
            jsonArray.put(obj)
        }
        prefs.edit().putString("saved_routes", jsonArray.toString()).apply()
    }

    fun getAppCoordinateSystems(): Map<String, String> {
        val jsonString = prefs.getString("app_coordinate_systems", "{}") ?: "{}"
        val map = mutableMapOf<String, String>()
        try {
            val jsonObj = JSONObject(jsonString)
            for (key in jsonObj.keys()) {
                map[key] = jsonObj.getString(key)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return map
    }

    fun setAppCoordinateSystems(map: Map<String, String>) {
        val jsonObj = JSONObject()
        map.forEach { (k, v) -> jsonObj.put(k, v) }
        prefs.edit().putString("app_coordinate_systems", jsonObj.toString()).apply()
    }

    /** system_server 级定位 Hook（实验性）里被勾选生效的目标 App 包名集合 */
    fun getSystemHookPackages(): Set<String> {
        val jsonString = prefs.getString("system_hook_packages", "[]") ?: "[]"
        val set = mutableSetOf<String>()
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                set.add(jsonArray.getString(i))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return set
    }

    fun setSystemHookPackages(packages: Set<String>) {
        val jsonArray = JSONArray()
        packages.forEach { jsonArray.put(it) }
        prefs.edit().putString("system_hook_packages", jsonArray.toString()).apply()
    }

    /** 是否开启全局模拟模式（除本应用与系统基础核心外对所有应用生效） */
    var isSystemHookGlobalMode: Boolean
        get() = prefs.getBoolean("is_system_hook_global_mode", true)
        set(value) = prefs.edit().putBoolean("is_system_hook_global_mode", value).apply()
    var forceLocationEnabled: Boolean
        get() = prefs.getBoolean("force_location_enabled", false)
        set(value) = prefs.edit().putBoolean("force_location_enabled", value).apply()
}
