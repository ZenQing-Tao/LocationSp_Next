package io.github.zenqingtao.nearfold.utils

/**
 * 首帧视野决策。
 *
 * 放在 core-geo 而不是 UI 层，是因为这段逻辑决定「打开 App 第一眼看到哪」，
 * 出错的代价是白拉一整屏瓦片或者干脆看不到任何地名，必须有单测兜底，
 * 而 core-geo 是纯 JVM 模块，不需要 Android 环境就能测。
 *
 * 背景（3.3.0 底图初始化优化）：
 *
 * 1. 原实现是 `moveCamera(initLat, initLng, 15f)`，层级写死 z15。
 *    z15 一屏连同预取层要几十块瓦片，冷缓存下每块 1~2 秒（跨境 CDN），
 *    首屏就卡在这里；z12~13 只要几块、几十 KB。
 *
 * 2. `initLat/initLng` 取的是 `uiState.latitudeInput`，定位尚未回来时是空字符串，
 *    兜底值写死成天安门（39.9042, 116.4074）。于是首帧在北京拉一轮瓦片，
 *    而定位回调**并不会移动相机**（见 `applyNativeLocation`，它只改坐标输入框），
 *    结果就是「人不在北京，屏幕上却是北京」，用户看到的是一片与自身无关的地图。
 *
 * 3. 层级不记忆。上次在 z17 看细节，下次回来又被打回 z15。
 *
 * 这个对象的职责就是把上面三件事收敛成一个纯函数，输出「首帧该把相机放哪」。
 */
object InitialViewport {

    /** 没有可用的历史位置时使用的兜底层级。z13 一屏约 4~6 块瓦片，足够看清省市轮廓。 */
    const val FALLBACK_ZOOM: Float = 13f

    /** 记住的上次层级超出这个范围就当脏数据丢弃，避免 0 或 22 之类的异常值把地图拉飞。 */
    const val MIN_SANE_ZOOM: Float = 3f
    const val MAX_SANE_ZOOM: Float = 20f

    /** 纬度绝对值上限（墨卡托投影在 ±85.05° 之外会失稳）。 */
    const val MAX_ABS_LATITUDE: Double = 85.0

    /**
     * 首帧视野的决定结果。
     *
     * @param lat 相机纬度
     * @param lng 相机经度
     * @param zoom 相机层级
     * @param hasPosition 是否采信了一个真实的历史位置。
     *   `false` 表示位置是兜底值，调用方不应把它当成「用户的真实位置」写回配置，
     *   也不该据此触发选点确认。
     */
    data class Camera(
        val lat: Double,
        val lng: Double,
        val zoom: Float,
        val hasPosition: Boolean
    )

    /**
     * 计算首帧视野。
     *
     * @param savedLat 上次保存的纬度字符串（可能为空 / 非法）
     * @param savedLng 上次保存的经度字符串（可能为空 / 非法）
     * @param savedZoom 上次保存的层级（可能为 null / 非法）
     * @param fallbackLat 无历史位置时使用的兜底纬度
     * @param fallbackLng 无历史位置时使用的兜底经度
     */
    fun decide(
        savedLat: String?,
        savedLng: String?,
        savedZoom: Float?,
        fallbackLat: Double = 39.9042,
        fallbackLng: Double = 116.4074
    ): Camera {
        val zoom = sanitizeZoom(savedZoom) ?: FALLBACK_ZOOM
        val lat = savedLat?.trim()?.toDoubleOrNull()
        val lng = savedLng?.trim()?.toDoubleOrNull()

        if (lat != null && lng != null && isValidCoordinate(lat, lng)) {
            return Camera(lat, lng, zoom, hasPosition = true)
        }
        // 没有可信的历史位置：仍要给相机一个落脚点，但标记 hasPosition=false，
        // 让调用方知道这只是兜底值，不能反写配置、也不能当成用户选中的点。
        val safeFallbackLat = if (fallbackLat.isFinite() && kotlin.math.abs(fallbackLat) <= MAX_ABS_LATITUDE) {
            fallbackLat
        } else {
            0.0
        }
        val safeFallbackLng = if (fallbackLng.isFinite()) {
            ((fallbackLng + 540.0) % 360.0) - 180.0
        } else {
            0.0
        }
        return Camera(safeFallbackLat, safeFallbackLng, zoom, hasPosition = false)
    }

    /**
     * 层级是否可用。非法值（NaN / Infinity / 越界）返回 null，交给调用方回落到默认值。
     */
    fun sanitizeZoom(zoom: Float?): Float? {
        if (zoom == null) return null
        if (!zoom.isFinite()) return null
        if (zoom < MIN_SANE_ZOOM || zoom > MAX_SANE_ZOOM) return null
        return zoom
    }

    /**
     * 经纬度是否落在合法范围内。
     *
     * 注意这里**不做「是否在常用区域」的判断**：用户可能真的要去南半球或太平洋上的岛。
     * 只拦真正非法的值——NaN、越界、以及 (0,0) 这种典型的「定位初始化未完成」产物。
     */
    fun isValidCoordinate(lat: Double, lng: Double): Boolean {
        if (!lat.isFinite() || !lng.isFinite()) return false
        if (kotlin.math.abs(lat) > MAX_ABS_LATITUDE) return false
        if (lng < -180.0 || lng > 180.0) return false
        // (0,0) 在几内亚湾，是绝大多数定位 SDK 初始化失败时的占位值，
        // 保留它只会让首帧落在海上，因此视为无效。
        if (lat == 0.0 && lng == 0.0) return false
        return true
    }
}