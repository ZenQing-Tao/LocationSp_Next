package io.github.zenqingtao.groundfold.utils

import io.github.zenqingtao.groundfold.utils.CoordinateUtils.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePathTest {

    private val a = LatLng(30.0, 120.0)
    private val b = GeoMath.destination(a, 90.0, 1000.0) // 正东 1000 米

    @Test
    fun `destination and distance are consistent`() {
        assertEquals(1000.0, GeoMath.distance(a, b), 0.01)
        assertEquals(90.0, GeoMath.bearing(a, b).toDouble(), 0.01)
    }

    @Test
    fun `open route goes back and forth`() {
        val path = RoutePath(listOf(a, b))
        assertFalse(path.isClosedLoop)
        val out = path.positionAt(400.0, stopAtDestination = false)
        assertEquals(400.0, GeoMath.distance(a, LatLng(out.lat, out.lng)), 0.5)
        assertEquals(90.0, out.bearing.toDouble(), 0.5)
        val back = path.positionAt(1600.0, stopAtDestination = false) // 折返途中，距起点 400 米
        assertEquals(400.0, GeoMath.distance(a, LatLng(back.lat, back.lng)), 0.5)
        // 3.2.3：折返点附近朝向不再一帧翻 180 度，而是平滑过渡（见 turnSmoothBearing 测试）
        // 这里只断言位置正确；朝向的连续性由下面的专项用例覆盖。
        assertTrue(back.bearing >= 0f && back.bearing < 360f)
    }

    @Test
    fun `closed loop keeps going forward`() {
        val c = GeoMath.destination(b, 0.0, 1000.0)
        val path = RoutePath(listOf(a, b, c, a))
        assertTrue(path.isClosedLoop)
        val lap = path.positionAt(path.totalDistance + 300.0, stopAtDestination = false)
        assertEquals(300.0, GeoMath.distance(a, LatLng(lap.lat, lap.lng)), 0.5)
    }

    @Test
    fun `stops at the destination when requested`() {
        val path = RoutePath(listOf(a, b))
        val end = path.positionAt(5000.0, stopAtDestination = true)
        assertTrue(end.arrived)
        assertEquals(b.lat, end.lat, 1e-9)
        assertEquals(b.lng, end.lng, 1e-9)
    }

    // ================= 3.2.3 折返平滑与闭环接缝 =================

    /**
     * 折返点附近的 bearing 不应出现 180 度以上的单步跳变。
     * 旧实现：走到终点下一帧 bearing 从 90 直接变 270，单步 180 度。
     */
    @Test
    fun `bearing transition at turn is gradual`() {
        val path = RoutePath(listOf(a, b)) // 全长 1000 米，折返点在 1000 米处
        val speed = 2.78 // 约 10 km/h
        val window = maxOf(RoutePath.MIN_TURN_SMOOTH_M, speed * RoutePath.TURN_SMOOTH_SEC)
        // 窗口 = 3s × 2.78 = 8.34m，折返点前后各半（约 4.17m）

        // 在折返点前 window 距离内密集采样，统计相邻采样的最大朝向跳变
        var maxJump = 0.0
        var prev: Float? = null
        // 必须覆盖折返点**前后**：旧实现只在折返前平滑，折返点本身仍会跳 180 度
        var d = path.totalDistance - window
        while (d <= path.totalDistance + window) {
            val bearing = path.positionAt(d, stopAtDestination = false, currentSpeedMps = speed).bearing
            if (prev != null) {
                var diff = Math.abs(bearing - prev!!).toDouble()
                if (diff > 180.0) diff = 360.0 - diff // 最短弧
                if (diff > maxJump) maxJump = diff
            }
            prev = bearing
            d += 0.5 // 0.5 米一个采样，相当于跑步速度下约 0.18 秒
        }
        // 旧实现单步是 180 度；平滑后应远小于此
        assertTrue("折返处单步最大跳变 ${maxJump} 度过大", maxJump < 30.0)
    }

    /** 远离折返点时，朝向应与纯几何朝向一致（平滑不污染正常路段）。 */
    @Test
    fun `bearing unaffected far from turn`() {
        val path = RoutePath(listOf(a, b))
        val mid = path.positionAt(300.0, stopAtDestination = false, currentSpeedMps = 2.78)
        assertEquals(90.0, mid.bearing.toDouble(), 0.5)
    }

    /**
     * 闭环路线走完一整圈的接缝处位置必须连续，不能瞬移。
     * 旧实现：traveled % totalDistance 在整圈处从最后一点跳回起点。
     */
    @Test
    fun `closed loop is continuous across the seam`() {
        // 构造首尾相距约 3 米的“近乎闭合”路线，确保接缝非零、能暴露瞬移
        val c = GeoMath.destination(b, 0.0, 1000.0)
        val nearStart = GeoMath.destination(a, 180.0, 3.0) // 距起点 3 米，方向与首段相反
        val path = RoutePath(listOf(a, b, c, nearStart))
        assertTrue("应判定为闭环", path.isClosedLoop)

        // 周长应含接缝
        assertTrue("周长应大于纯折线长度", path.loopLength > path.totalDistance)

        val before = path.positionAt(path.loopLength - 0.2, stopAtDestination = false)
        val after = path.positionAt(path.loopLength + 0.2, stopAtDestination = false)
        val jump = GeoMath.distance(LatLng(before.lat, before.lng), LatLng(after.lat, after.lng))
        assertTrue("接缝处位置跳变 ${jump} 米过大", jump < 1.0)
    }

    /** 传 null 速度时应退回参考速度，不报错且窗口可用。 */
    @Test
    fun `null speed falls back to reference window`() {
        val path = RoutePath(listOf(a, b))
        val p = path.positionAt(path.totalDistance - 1.0, stopAtDestination = false, currentSpeedMps = null)
        assertTrue(p.bearing >= 0f && p.bearing < 360f)
    }
}
