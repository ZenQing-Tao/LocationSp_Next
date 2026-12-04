package io.github.zenqingtao.groundfold.utils

import io.github.zenqingtao.groundfold.utils.CoordinateUtils.LatLng
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object GeoMath {
    const val EARTH_RADIUS_M = 6378137.0

    fun distance(a: LatLng, b: LatLng): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS_M * atan2(sqrt(h), sqrt(1 - h))
    }

    /** 从 from 指向 to 的方位角（度，正北为 0，顺时针） */
    fun bearing(from: LatLng, to: LatLng): Float {
        val lat1 = Math.toRadians(from.lat)
        val lat2 = Math.toRadians(to.lat)
        val dLng = Math.toRadians(to.lng - from.lng)
        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return ((Math.toDegrees(atan2(y, x)) + 360.0) % 360.0).toFloat()
    }

    /** 从 start 沿 bearing 方向前进 meters 米后的位置 */
    fun destination(start: LatLng, bearingDeg: Double, meters: Double): LatLng {
        val angular = meters / EARTH_RADIUS_M
        val bearingRad = Math.toRadians(bearingDeg)
        val lat1 = Math.toRadians(start.lat)
        val lng1 = Math.toRadians(start.lng)
        val lat2 = asin(sin(lat1) * cos(angular) + cos(lat1) * sin(angular) * cos(bearingRad))
        val lng2 = lng1 + atan2(sin(bearingRad) * sin(angular) * cos(lat1), cos(angular) - sin(lat1) * sin(lat2))
        return LatLng(Math.toDegrees(lat2), Math.toDegrees(lng2))
    }
}

/**
 * 一条路线上"已行进距离 → 位置"的映射，App 和 Xposed 两端共用，保证两边对同一距离算出同一位置。
 *
 * 规则：首尾相距 5 米以内视为闭环，走到终点后从起点继续；否则走到终点后原路折返，来回往复。
 * stopAtDestination 为真时走到终点就停下。
 */
class RoutePath(val points: List<LatLng>) {
    data class Position(val lat: Double, val lng: Double, val bearing: Float, val arrived: Boolean)

    private val cumulative: DoubleArray = DoubleArray(points.size).also { cum ->
        for (i in 1 until points.size) cum[i] = cum[i - 1] + GeoMath.distance(points[i - 1], points[i])
    }

    /**
     * 闭环路线的接缝长度：首尾两点之间的距离。
     *
     * 旧实现把首尾距 5 米以内视为闭环，但 `traveled % totalDistance` 走完一圈时
     * 位置会从最后一点直接跳回起点，产生一个 0~5 米的瞬移。3.2.3 起把这段接缝
     * 补成一条真实线段，使闭环的累计距离真正首尾相接。
     */
    private val loopGapDistance: Double =
        if (points.size >= 2) GeoMath.distance(points.first(), points.last()) else 0.0

    val totalDistance: Double = if (points.isEmpty()) 0.0 else cumulative.last()

    /** 首尾距 [CLOSED_LOOP_GAP_M] 以内视为闭环，此时周长要把接缝算进去。 */
    val isClosedLoop: Boolean = points.size >= 2 && loopGapDistance <= CLOSED_LOOP_GAP_M

    /**
     * 闭环时的有效周长：含首尾接缝，因此走完一圈回到起点是连续的。
     * 非闭环时等于 [totalDistance]。
     */
    val loopLength: Double = if (isClosedLoop) totalDistance + loopGapDistance else totalDistance

    val isValid: Boolean get() = points.size >= 2 && totalDistance > 0.0

    /**
     * @param currentSpeedMps 当前位置的瞬时速度（米/秒），用于按速度自适应折返平滑窗口。
     *   传 null 时退回参考速度 [REFERENCE_SPEED_MPS]。
     *   App 与 Hook 两端传入同一个速度值，因此结果仍逐位一致。
     */
    fun positionAt(
        distanceTraveled: Double,
        stopAtDestination: Boolean,
        currentSpeedMps: Double? = null
    ): Position {
        require(isValid) { "route needs at least two distinct points" }
        val traveled = distanceTraveled.coerceAtLeast(0.0)
        if (stopAtDestination && traveled >= totalDistance) {
            val last = points.last()
            return Position(last.lat, last.lng, GeoMath.bearing(points[points.size - 2], last), arrived = true)
        }

        val forward: Boolean
        val along: Double
        if (isClosedLoop) {
            forward = true
            // 用含接缝的周长取模，使最后一圈回到起点处连续，不再瞬移
            along = traveled % loopLength
        } else {
            val cycle = totalDistance * 2
            val inCycle = traveled % cycle
            forward = inCycle <= totalDistance
            along = if (forward) inCycle else cycle - inCycle
        }

        // 闭环且落在接缝段上：从最后一点走向起点
        if (isClosedLoop && along > totalDistance) {
            val last = points.last()
            val first = points.first()
            val gapLen = loopGapDistance.coerceAtLeast(0.0001)
            val gapRatio = ((along - totalDistance) / gapLen).coerceIn(0.0, 1.0)
            return Position(
                last.lat + (first.lat - last.lat) * gapRatio,
                last.lng + (first.lng - last.lng) * gapRatio,
                GeoMath.bearing(last, first),
                arrived = false
            )
        }

        var seg = 0
        while (seg < points.size - 2 && cumulative[seg + 1] < along) seg++
        val from = points[seg]
        val to = points[seg + 1]
        val segLen = (cumulative[seg + 1] - cumulative[seg]).coerceAtLeast(0.0001)
        val ratio = ((along - cumulative[seg]) / segLen).coerceIn(0.0, 1.0)

        val rawBearing = if (forward) GeoMath.bearing(from, to) else GeoMath.bearing(to, from)
        // 3.2.3：折返点附近的朝向突变改为平滑过渡，详见 [smoothBearing]
        val bearing = smoothBearing(rawBearing, traveled, currentSpeedMps)

        return Position(
            from.lat + (to.lat - from.lat) * ratio,
            from.lng + (to.lng - from.lng) * ratio,
            bearing,
            arrived = false
        )
    }

    /**
     * 在折返点附近把朝向做平滑过渡，消除 180 度瞬时翻向。
     *
     * 背景：旧实现走到终点再往回走时，bearing 从 A 到 B 直接变成 B 到 A，
     * 是 180 度的瞬间跳变。真人折返会减速、转身、再加速，罗盘读数在 1~2 秒内
     * 连续转过去，不会一帧翻面。目标 App 若对航向做连续性校验，这种突跳很容易被识别。
     *
     * 关键设计（踩过两个坑，记录在此避免回退）：
     * 1. 不能用 `along`（沿路线的位置）做缓动变量——非闭环路线折返后 `along` 是**递减**的，
     *    任何基于它的单调缓动都会在折返点本身产生 180 度跳变。必须用**单调递增的 `traveled`**。
     * 2. 不能让折返点两侧各自以"当前原始方向"为基准插值——折返点前把朝向推向反向、
     *    折返点后又推回来，两者在折返点处正好差 180 度。
     *
     * 现在的做法：以 `traveled / totalDistance` 的整数部分 k 定位第 k 个折返点，
     * 该点处的朝向恰为 `base + 180 × k`。窗口内用 cos 曲线从 `base + 180×(k-1)` 过渡到
     * `base + 180×k`，全程单调、一阶连续。
     *
     * 只改朝向，**不改位置**，因此轨迹几何完全不变。
     * 全程不使用时间或随机量，App 与 Hook 两端对同一 `traveled` 必得同一结果。
     */
    private fun smoothBearing(
        rawBearing: Float,
        traveled: Double,
        currentSpeedMps: Double?
    ): Float {
        // 闭环路线是"绕圈"语义，没有折返点
        if (isClosedLoop) return rawBearing

        val window = turnSmoothWindow(currentSpeedMps)
        if (window <= 0.0) return rawBearing
        val half = window / 2.0

        // 第 k 个折返点位于 traveled = k * totalDistance
        val k = kotlin.math.round(traveled / totalDistance)
        val signed = traveled - k * totalDistance

        // 窗口外：朝向完全由经过的折返次数决定（正向/反向交替）
        if (kotlin.math.abs(signed) >= half) return rawBearing

        val baseBearing = GeoMath.bearing(points[0], points[1]).toDouble()
        // t: 0（窗口入口）→ 0.5（折返点）→ 1（窗口出口）
        val t = (signed + half) / window
        // cos 缓动：两端导数为 0，中点最陡但幅度可控（窗口越长越平缓）
        val eased = (1.0 - kotlin.math.cos(t * kotlin.math.PI)) / 2.0

        // 从第 (k-1) 段的朝向过渡到第 k 段（即反向）
        val blended = baseBearing + 180.0 * (k - 1) + 180.0 * eased
        return (((blended % 360.0) + 360.0) % 360.0).toFloat()
    }

    /**
     * 折返平滑窗口长度（米），按速度自适应（方案 A）。
     *
     * 真人折返的转弯半径与速度正相关：走路约 0.5 米，跑步约 2~3 米。
     * 这里用「以当前速度走 [TURN_SMOOTH_SEC] 秒所得距离」近似转弯半径，
     * 并以 [MIN_TURN_SMOOTH_M] 为下限、[MAX_TURN_SPEED_MPS] 夹住速度上限，
     * 避免静止时窗口退化为 0、或高速时窗口过长把真实转弯抹平。
     *
     * 参考量级：走路 1.4 m/s → 4.2 m；跑步 2.78 m/s → 8.3 m；快骑 8 m/s → 24 m。
     */
    private fun turnSmoothWindow(currentSpeedMps: Double?): Double {
        val speed = (currentSpeedMps ?: REFERENCE_SPEED_MPS)
            .coerceIn(MIN_TURN_SPEED_MPS, MAX_TURN_SPEED_MPS)
        return maxOf(MIN_TURN_SMOOTH_M, speed * TURN_SMOOTH_SEC)
    }

    companion object {
        /** 首尾距该值以内视为闭环（米）。 */
        const val CLOSED_LOOP_GAP_M = 5.0

        /** 折返平滑窗口下限（米）。 */
        const val MIN_TURN_SMOOTH_M = 3.0

        /** 参考速度（米/秒）：约 10 km/h。 */
        const val REFERENCE_SPEED_MPS = 2.78

        /** 以当前速度走这么多秒的距离作为平滑窗口（秒）：约 3 秒的转身过程。 */
        const val TURN_SMOOTH_SEC = 3.0

        /** 计算窗口时的速度下限（米/秒）：慢走，避免静止时窗口退化。 */
        const val MIN_TURN_SPEED_MPS = 0.5

        /** 计算窗口时的速度上限（米/秒）：8 ≈ 快骑。
         * 不取更高值是因为窗口 3 秒 × 高速会拉到几十米，反而把真实转弯抹平；
         * 跑步（2.78）窗口约 8.3 米，与真人折返半径同一量级。 */
        const val MAX_TURN_SPEED_MPS = 8.0

    }
}
