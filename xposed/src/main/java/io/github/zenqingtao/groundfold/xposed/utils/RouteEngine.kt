package io.github.zenqingtao.groundfold.xposed.utils

import io.github.zenqingtao.groundfold.utils.AltitudeModel
import io.github.zenqingtao.groundfold.utils.CoordinateUtils.LatLng
import io.github.zenqingtao.groundfold.utils.GeoMath
import io.github.zenqingtao.groundfold.utils.MotionRealism
import io.github.zenqingtao.groundfold.utils.PaceProfile
import io.github.zenqingtao.groundfold.utils.RoutePath
import org.json.JSONArray
import org.json.JSONObject

data class SpoofedMotion(
    val lat: Double,
    val lng: Double,
    val bearing: Float,
    val speed: Float
)

/**
 * 根据配置和当前时间推导模拟位置：路线模式沿路线插值，摇杆模式按方向和速度推算，其余返回配置里的固定坐标。
 * 路线几何与 App 端共用 [RoutePath]，保证两端对同一时刻算出同一位置。
 */
object RouteEngine {

    /**
     * 摇杆模式：App 约每秒写一次"当前位置 + 方向 + 速度"，两次写入之间在这里按方向和速度往前推算，
     * 让被 Hook 的 App 看到连续移动而不是每秒跳一下。推算时长有上限，防止 App 被杀后位置一直漂走。
     */
    private const val JOYSTICK_MAX_EXTRAPOLATION_MS = 3000L

    // 配置 JSON 只在文件变化时才重新解析，同一个 JSONArray 实例对应同一条路线，按实例缓存即可
    @Volatile private var cachedRouteArray: JSONArray? = null
    @Volatile private var cachedPath: RoutePath? = null

    private fun routePath(routeArray: JSONArray): RoutePath {
        val cached = cachedPath
        if (routeArray === cachedRouteArray && cached != null) return cached
        val points = ArrayList<LatLng>(routeArray.length())
        for (i in 0 until routeArray.length()) {
            val obj = routeArray.optJSONObject(i) ?: continue
            points += LatLng(obj.optDouble("lat", 0.0), obj.optDouble("lng", 0.0))
        }
        return RoutePath(points).also {
            cachedPath = it
            cachedRouteArray = routeArray
        }
    }

    private fun extrapolateJoystick(config: JSONObject, now: Long, base: LatLng, bearing: Float): SpoofedMotion {
        val speed = config.optDouble("speed_m_s", 0.0)
        val startTime = config.optLong("start_timestamp", 0L)
        if (speed <= 0.0 || startTime <= 0L) return SpoofedMotion(base.lat, base.lng, bearing, 0f)

        val elapsedSec = (now - startTime).coerceIn(0L, JOYSTICK_MAX_EXTRAPOLATION_MS) / 1000.0
        val pos = GeoMath.destination(base, bearing.toDouble(), speed * elapsedSec)
        return SpoofedMotion(pos.lat, pos.lng, bearing, speed.toFloat())
    }

    fun calculateCurrentPosition(config: JSONObject, now: Long = System.currentTimeMillis()): SpoofedMotion {
        val base = LatLng(config.optDouble("lat", 0.0), config.optDouble("lng", 0.0))
        val baseBearing = config.optDouble("sim_bearing", 0.0).toFloat()
        val routeArray = config.optJSONArray("route_points")

        if (!config.optBoolean("is_route_mode", false) || routeArray == null || routeArray.length() < 2) {
            if (config.optString("sim_mode") == "JOYSTICK") {
                return extrapolateJoystick(config, now, base, baseBearing)
            }
            return SpoofedMotion(base.lat, base.lng, baseBearing, 0f)
        }

        val path = routePath(routeArray)
        if (!path.isValid) return SpoofedMotion(base.lat, base.lng, baseBearing, 0f)

        val speed = config.optDouble("speed_m_s", 3.0).coerceAtLeast(0.1)
        val rawStartTime = config.optLong("start_timestamp", 0L)
        val startTime = if (rawStartTime > 0L) rawStartTime else now
        val elapsedSec = (now - startTime).coerceAtLeast(0L) / 1000.0
        // 距离是权威量：与 App 端 MotionController 用同一份 PaceProfile 参数、同一个 seed（路线开始时刻），
        // 两端对同一时刻给出同一位置与同一速度，不再把随机噪声积分进距离。
        val profile = paceProfile(config, speed, startTime)
        // 暂停后继续时，路线从暂停处的累计距离接着走（start_timestamp 重置为继续的时刻）
        val offset = config.optDouble("route_distance_offset", 0.0).coerceAtLeast(0.0)
        val traveled = profile.distanceAfter(offset, elapsedSec)

        val stopAtDest = config.optBoolean("stop_at_destination", false)
        // 速度必须先算：positionAt 的折返平滑窗口按速度自适应；
        // App 端 tick() 用同一公式算 speed，因此两端传入值一致、结果逐位相同。
        val speedAtPoint = profile.speedAt(profile.elapsedAt(traveled))
        val pos = path.positionAt(traveled, stopAtDest, speedAtPoint)
        val currentSpeed = if (pos.arrived) 0f else speedAtPoint.toFloat()
        return SpoofedMotion(pos.lat, pos.lng, pos.bearing, currentSpeed)
    }

    /**
     * 路线模式下“已行进距离”（米）：与 [calculateCurrentPosition] 同一公式，只算距离不插值坐标，
     * 供步数换算使用。非路线模式返回 0。
     */
    fun traveledDistance(config: JSONObject, now: Long = System.currentTimeMillis()): Double {
        if (!config.optBoolean("is_route_mode", false)) return 0.0
        val routeArray = config.optJSONArray("route_points") ?: return 0.0
        if (routeArray.length() < 2) return 0.0
        val speed = config.optDouble("speed_m_s", 3.0).coerceAtLeast(0.1)
        val rawStartTime = config.optLong("start_timestamp", 0L)
        val startTime = if (rawStartTime > 0L) rawStartTime else now
        val elapsedSec = (now - startTime).coerceAtLeast(0L) / 1000.0
        val offset = config.optDouble("route_distance_offset", 0.0).coerceAtLeast(0.0)
        return paceProfile(config, speed, startTime).distanceAfter(offset, elapsedSec)
    }

    /**
     * 路线模式：自上次调用以来新增的步数（>= 0）。
     *
     * 步数由 [PaceProfile.stepsAt] 从累计距离换算（步数 × 步幅 = 距离），
     * 因此换档位、暂停继续、开启力竭后都不会出现“步数涨得比里程快”。
     * 里程归零（新的路线会话）时只重建基准、不返回负值，保证对外单调递增。
     */
    @Synchronized
    fun routeStepDelta(config: JSONObject, now: Long = System.currentTimeMillis()): Double {
        if (!config.optBoolean("is_route_mode", false)) return 0.0
        val routeArray = config.optJSONArray("route_points") ?: return 0.0
        if (routeArray.length() < 2) return 0.0
        val speed = config.optDouble("speed_m_s", 3.0).coerceAtLeast(0.1)
        val rawStartTime = config.optLong("start_timestamp", 0L)
        val startTime = if (rawStartTime > 0L) rawStartTime else now
        var distance = traveledDistance(config, now)
        if (config.optBoolean("stop_at_destination", false)) {
            // 到达终点后位置停住：里程必须一起停住，否则步数会一直涨而人不动
            val total = routePath(routeArray).totalDistance
            if (total > 0.0) distance = distance.coerceAtMost(total)
        }
        val profile = paceProfile(config, speed, startTime)
        val raw = profile.stepsAt(distance)
        // 本进程首次调用：stepRawMark 还是初始值 0，若直接走下面的 raw - stepRawMark，
        // 会把"从出发到现在的全部步数"当成一次增量返回（Hook 进程重启后一次性暴涨数千步）。
        // 这里先把基准对齐到当前里程，返回 0，让后续调用只累加真实增量。
        if (stepRawMark <= 0.0) {
            stepDistanceMark = distance
            stepRawMark = raw
            return 0.0
        }
        val delta = if (distance < stepDistanceMark) 0.0 else (raw - stepRawMark).coerceAtLeast(0.0)
        stepDistanceMark = distance
        stepRawMark = raw
        return delta
    }

    /**
     * 当前位置的海拔：基准海拔 ± 变化范围内随地形起伏，叠加随机强度对应的缓慢漂移（见 [AltitudeModel]），
     * 各进程对同一时刻给出一致的值。旧版配置没有变化范围字段时，按随机强度的漂移幅度处理。
     */
    fun realisticAltitude(config: JSONObject, now: Long = System.currentTimeMillis()): Double {
        val base = config.optDouble("altitude", 25.0)
        val drift = MotionRealism.Level.fromId(config.optInt("realism_level", MotionRealism.Level.OFF.id)).altitudeAmplitudeM
        val variation = config.optDouble("altitude_variation_m", drift)
        if (variation <= 0.0) return base
        val pos = calculateCurrentPosition(config, now)
        return AltitudeModel.altitude(base, variation, drift, pos.lat, pos.lng, now)
    }

    // 3.2.0 配速曲线：同一份配置只构造一次，参数或开始时刻变化时才重建（避免每个定位请求都新建对象）
    @Volatile private var cachedProfile: PaceProfile? = null
    @Volatile private var cachedProfileKey: String? = null

    // 步数换算的上一采样点（里程 + 对应步数），仅本进程内维护
    @Volatile private var stepDistanceMark = 0.0
    @Volatile private var stepRawMark = 0.0

    private fun paceProfile(config: JSONObject, speed: Double, startTime: Long): PaceProfile {
        val variation = config.optDouble("pace_variation_sec", 0.0)
        val fatigue = config.optInt("fatigue_level", 0)
        val firstBias = config.optDouble("first_km_bias_sec", 0.0)
        val fatigueStart = config.optDouble("fatigue_start_km", PaceProfile.DEFAULT_FATIGUE_START_KM)
        val key = "$speed|$variation|$fatigue|$firstBias|$fatigueStart|$startTime"
        cachedProfile?.let { if (cachedProfileKey == key) return it }
        val built = PaceProfile.fromConfig(
            baseSpeedMps = speed.coerceAtLeast(0.1),
            paceVariationSec = variation,
            fatigueLevel = fatigue,
            firstKmBiasSec = firstBias,
            fatigueStartKm = fatigueStart,
            seed = startTime
        )
        cachedProfile = built
        cachedProfileKey = key
        return built
    }

    /** 配置里缺少真实度字段（旧版 App 写的配置）时按"关闭 + 不浮动"处理，行为与旧版一致 */
    fun realismSession(config: JSONObject, startTimestamp: Long = config.optLong("start_timestamp", 0L)): MotionRealism.Session =
        MotionRealism.session(
            startTimestamp,
            config.optInt("realism_level", MotionRealism.Level.OFF.id),
            config.optInt("speed_fluctuation_pct", 0)
        )
}
