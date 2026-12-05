package io.github.zenqingtao.nearfold.data.repository

import io.github.zenqingtao.nearfold.data.model.SavedLocation
import io.github.zenqingtao.nearfold.data.model.SavedRoute
import io.github.zenqingtao.nearfold.data.model.MapPickMode
import io.github.zenqingtao.nearfold.utils.SettingsManager

class SettingsRepository(private val settingsManager: SettingsManager) {

    fun getSavedLocations(): List<SavedLocation> = settingsManager.getSavedLocations()

    fun setSavedLocations(locations: List<SavedLocation>) = settingsManager.saveLocationList(locations)

    fun addSavedLocation(location: SavedLocation) = settingsManager.addSavedLocation(location)

    fun removeSavedLocation(location: SavedLocation) = settingsManager.removeSavedLocation(location)

    fun getSavedRoutes(): List<SavedRoute> = settingsManager.getSavedRoutes()

    fun addSavedRoute(route: SavedRoute) = settingsManager.addSavedRoute(route)

    fun removeSavedRoute(route: SavedRoute) = settingsManager.removeSavedRoute(route)

    fun isLanguageSet(): Boolean = settingsManager.isLanguageSet

    fun setLanguageSet(value: Boolean) {
        settingsManager.isLanguageSet = value
    }

    fun getThemeMode(): String = settingsManager.themeMode

    fun setThemeMode(value: String) {
        settingsManager.themeMode = value
    }

    fun getLanguage(): String = settingsManager.language

    fun setLanguage(value: String) {
        settingsManager.language = value
    }

    fun getAmapApiKey(): String = settingsManager.amapApiKey

    fun setAmapApiKey(value: String) {
        settingsManager.amapApiKey = value
    }

    fun getBaiduApiKey(): String = settingsManager.baiduApiKey

    fun setBaiduApiKey(value: String) {
        settingsManager.baiduApiKey = value
    }

    fun getGoogleApiKey(): String = settingsManager.googleApiKey

    fun setGoogleApiKey(value: String) {
        settingsManager.googleApiKey = value
    }

    fun getCustomTileUrl(): String = settingsManager.customTileUrl

    fun setCustomTileUrl(value: String) {
        settingsManager.customTileUrl = value
    }

    fun getCustomSearchUrl(): String = settingsManager.customSearchUrl

    fun setCustomSearchUrl(value: String) {
        settingsManager.customSearchUrl = value
    }

    fun getWigleApiToken(): String = settingsManager.wigleApiToken

    fun setWigleApiToken(value: String) {
        settingsManager.wigleApiToken = value
    }

    fun getOpencellidApiToken(): String = settingsManager.opencellidApiToken

    fun setOpencellidApiToken(value: String) {
        settingsManager.opencellidApiToken = value
    }

    fun getMapType(): String = settingsManager.mapType

    fun setMapType(value: String) {
        settingsManager.mapType = value
    }

    fun getMapEngine(): String = settingsManager.mapEngine

    fun setMapEngine(value: String) {
        settingsManager.mapEngine = value
    }

    fun getRootSolution(): String = settingsManager.rootSolution

    fun setRootSolution(value: String) {
        settingsManager.rootSolution = value
    }

    fun getVendorOverride(): String = settingsManager.vendorOverride

    fun setVendorOverride(value: String) {
        settingsManager.vendorOverride = value
    }

    var debugDumpSystemServices: Boolean
        get() = settingsManager.debugDumpSystemServices
        set(value) {
            settingsManager.debugDumpSystemServices = value
        }

    fun getIgnoredVersion(): String = settingsManager.ignoredVersion

    fun setIgnoredVersion(value: String) {
        settingsManager.ignoredVersion = value
    }

    fun getAppCoordinateSystems(): Map<String, String> = settingsManager.getAppCoordinateSystems()

    fun setAppCoordinateSystems(map: Map<String, String>) =
        settingsManager.setAppCoordinateSystems(map)

    fun getSystemHookPackages(): Set<String> = settingsManager.getSystemHookPackages()

    fun setSystemHookPackages(packages: Set<String>) =
        settingsManager.setSystemHookPackages(packages)

    var isSystemHookGlobalMode: Boolean
        get() = settingsManager.isSystemHookGlobalMode
        set(value) {
            settingsManager.isSystemHookGlobalMode = value
        }

    var forceLocationEnabled: Boolean
        get() = settingsManager.forceLocationEnabled
        set(value) { settingsManager.forceLocationEnabled = value }

    var isSpoofingActive: Boolean
        get() = settingsManager.isSpoofingActive
        set(value) {
            settingsManager.isSpoofingActive = value
        }

    var lastSpoofedLat: String
        get() = settingsManager.lastSpoofedLat
        set(value) {
            settingsManager.lastSpoofedLat = value
        }

    var lastSpoofedLng: String
        get() = settingsManager.lastSpoofedLng
        set(value) {
            settingsManager.lastSpoofedLng = value
        }

    var mockWifi: Boolean
        get() = settingsManager.mockWifi
        set(value) {
            settingsManager.mockWifi = value
        }

    var mockCell: Boolean
        get() = settingsManager.mockCell
        set(value) {
            settingsManager.mockCell = value
        }

    var mockBluetooth: Boolean
        get() = settingsManager.mockBluetooth
        set(value) {
            settingsManager.mockBluetooth = value
        }

    var enableJitter: Boolean
        get() = settingsManager.enableJitter
        set(value) {
            settingsManager.enableJitter = value
        }

    var restartAppsOnSpoof: Boolean
        get() = settingsManager.restartAppsOnSpoof
        set(value) {
            settingsManager.restartAppsOnSpoof = value
        }

    var altitude: String
        get() = settingsManager.altitude
        set(value) {
            settingsManager.altitude = value
        }

    var altitudeVariationM: Int
        get() = settingsManager.altitudeVariationM
        set(value) {
            settingsManager.altitudeVariationM = value
        }

    var realismLevel: Int
        get() = settingsManager.realismLevel
        set(value) {
            settingsManager.realismLevel = value
        }

    var speedFluctuationPct: Int
        get() = settingsManager.speedFluctuationPct
        set(value) {
            settingsManager.speedFluctuationPct = value
        }

    /** 3.2.0 配速曲线：每公里配速浮动（秒），0 = 严格匀速 */
    var paceVariationSec: Int
        get() = settingsManager.paceVariationSec
        set(value) {
            settingsManager.paceVariationSec = value
        }

    /** 3.2.0 配速曲线：体力衰减 0 关 / 1 弱 / 2 强 */
    var fatigueLevel: Int
        get() = settingsManager.fatigueLevel
        set(value) {
            settingsManager.fatigueLevel = value
        }

    /** 3.2.0 配速曲线：首公里偏快（秒，负数=更快） */
    var firstKmBiasSec: Int
        get() = settingsManager.firstKmBiasSec
        set(value) {
            settingsManager.firstKmBiasSec = value
        }

    /** 录制轨迹时自动闭合起终点（起终点相近时） */
    var autoCloseTrajectoryLoop: Boolean
        get() = settingsManager.autoCloseTrajectoryLoop
        set(value) {
            settingsManager.autoCloseTrajectoryLoop = value
        }

    /** 3.2.0 配速曲线：开始掉速的里程（公里，一位小数字符串） */
    var fatigueStartKm: String
        get() = settingsManager.fatigueStartKm
        set(value) {
            settingsManager.fatigueStartKm = value
        }

    var gaitTemplate: String
        get() = settingsManager.gaitTemplate
        set(value) {
            settingsManager.gaitTemplate = value
        }

    var useGaitTemplate: Boolean
        get() = settingsManager.useGaitTemplate
        set(value) {
            settingsManager.useGaitTemplate = value
        }

    var keepLastMapPosition: Boolean
        get() = settingsManager.keepLastMapPosition
        set(value) {
            settingsManager.keepLastMapPosition = value
        }

    /**
     * 地图选点方式：视觉中心（拖动地图取中心点）或点击（点哪里取哪里）。
     *
     * 默认 [MapPickMode.CENTER]，与 3.3.0 之前完全一致；
     * 存储值是枚举的 `name`，未知历史值由 [MapPickMode.fromName] 回落。
     */
    /** 自定义瓦片源地址；空串表示使用内置样式 */
    var customTileUrl: String
        get() = settingsManager.customTileUrl
        set(value) {
            settingsManager.customTileUrl = value
        }

    /** 自定义搜索服务地址 */
    var customSearchUrl: String
        get() = settingsManager.customSearchUrl
        set(value) {
            settingsManager.customSearchUrl = value
        }

    var mapPickMode: MapPickMode
        get() = MapPickMode.fromName(settingsManager.mapPickMode)
        set(value) {
            settingsManager.mapPickMode = value.name
        }

    /**
     * 路线模拟：记住上一次选择的运行模式 / 巡航速度档位 / 自定义速度。
     * 只做持久化，不影响任何算法；默认值与旧硬编码默认值保持一致，升级后行为不变。
     */
    var routeRunMode: String
        get() = settingsManager.routeRunMode
        set(value) {
            settingsManager.routeRunMode = value
        }

    var routeSimMode: String
        get() = settingsManager.routeSimMode
        set(value) {
            settingsManager.routeSimMode = value
        }

    var routeCustomSpeedMs: Float
        get() = settingsManager.routeCustomSpeedMs
        set(value) {
            settingsManager.routeCustomSpeedMs = value
        }

    /** 最后一次选定的地图位置（GCJ-02），未保存过时返回 null */
    fun getLastMapPosition(): Pair<String, String>? {
        val lat = settingsManager.lastMapLat
        val lng = settingsManager.lastMapLng
        return if (lat.isNotBlank() && lng.isNotBlank()) lat to lng else null
    }

    fun setLastMapPosition(lat: String, lng: String) {
        settingsManager.lastMapLat = lat
        settingsManager.lastMapLng = lng
    }

    /** 上次退出时的地图层级；未记录过时返回 null */
    fun getLastMapZoom(): Float? = settingsManager.lastMapZoom.takeIf { it > 0f }

    fun setLastMapZoom(zoom: Float) {
        if (zoom > 0f) settingsManager.lastMapZoom = zoom
    }

    var satelliteCount: String
        get() = settingsManager.satelliteCount
        set(value) {
            settingsManager.satelliteCount = value
        }

    var checkBetaUpdates: Boolean
        get() = settingsManager.checkBetaUpdates
        set(value) {
            settingsManager.checkBetaUpdates = value
        }
}
