package io.github.zenqingtao.nearfold.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 首帧视野决策的单元测试。
 *
 * 这些用例覆盖的是 3.3.0 初始化优化里最容易回归的两类场景：
 * 脏坐标（空 / 0,0 / NaN / 越界）与脏层级（null / 0 / 22）。
 */
class InitialViewportTest {

    // ---------------- 正常路径 ----------------

    @Test
    fun `有合法历史位置时原样采用`() {
        val camera = InitialViewport.decide(
            savedLat = "22.817000",
            savedLng = "108.366000",
            savedZoom = 16.5f
        )
        assertEquals(22.817, camera.lat, 1e-9)
        assertEquals(108.366, camera.lng, 1e-9)
        assertEquals(16.5f, camera.zoom, 1e-6f)
        assertTrue(camera.hasPosition)
    }

    @Test
    fun `记住的层级优先于默认层级`() {
        val camera = InitialViewport.decide("22.8170", "108.3660", 17.5f)
        assertEquals(17.5f, camera.zoom, 1e-6f)
    }

    // ---------------- 层级兜底 ----------------

    @Test
    fun `第一次安装时层级回落到 13`() {
        val camera = InitialViewport.decide("22.8170", "108.3660", null)
        assertEquals(InitialViewport.FALLBACK_ZOOM, camera.zoom, 1e-6f)
    }

    @Test
    fun `层级 0 属于脏数据`() {
        assertNull(InitialViewport.sanitizeZoom(0f))
        assertEquals(InitialViewport.FALLBACK_ZOOM, InitialViewport.decide("22.8", "108.3", 0f).zoom, 1e-6f)
    }

    @Test
    fun `层级 22 超出可用范围`() {
        assertNull(InitialViewport.sanitizeZoom(22f))
    }

    @Test
    fun `层级 NaN 与 Infinity 被拒绝`() {
        assertNull(InitialViewport.sanitizeZoom(Float.NaN))
        assertNull(InitialViewport.sanitizeZoom(Float.POSITIVE_INFINITY))
        assertNull(InitialViewport.sanitizeZoom(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun `边界层级 3 与 20 可用`() {
        assertEquals(3f, InitialViewport.sanitizeZoom(3f))
        assertEquals(20f, InitialViewport.sanitizeZoom(20f))
    }

    // ---------------- 坐标兜底 ----------------

    @Test
    fun `空坐标走兜底并标记 hasPosition=false`() {
        val camera = InitialViewport.decide("", "", 15f)
        assertFalse(camera.hasPosition)
        assertEquals(39.9042, camera.lat, 1e-9)
        assertEquals(116.4074, camera.lng, 1e-9)
    }

    @Test
    fun `null 坐标走兜底`() {
        val camera = InitialViewport.decide(null, null, null)
        assertFalse(camera.hasPosition)
        assertEquals(InitialViewport.FALLBACK_ZOOM, camera.zoom, 1e-6f)
    }

    @Test
    fun `非数字字符串走兜底`() {
        val camera = InitialViewport.decide("abc", "def", 15f)
        assertFalse(camera.hasPosition)
    }

    @Test
    fun `0,0 视为定位未完成的占位值`() {
        assertFalse(InitialViewport.isValidCoordinate(0.0, 0.0))
        val camera = InitialViewport.decide("0", "0", 15f)
        assertFalse(camera.hasPosition)
    }

    @Test
    fun `纬度越界被拒绝`() {
        assertFalse(InitialViewport.isValidCoordinate(86.0, 108.0))
        assertFalse(InitialViewport.isValidCoordinate(-86.0, 108.0))
    }

    @Test
    fun `经度越界被拒绝`() {
        assertFalse(InitialViewport.isValidCoordinate(22.0, 181.0))
        assertFalse(InitialViewport.isValidCoordinate(22.0, -181.0))
    }

    @Test
    fun `NaN 坐标被拒绝`() {
        assertFalse(InitialViewport.isValidCoordinate(Double.NaN, 108.0))
        assertFalse(InitialViewport.isValidCoordinate(22.0, Double.NaN))
    }

    @Test
    fun `太平洋上的合法坐标应当被采信`() {
        // 用户上一轮设备里存的就是这个值，它在合法性上没问题，
        // 只是和用户实际所在区域相距很远。这个用例锁定「不做区域判断」的设计：
        // 是否要丢弃这种「远在天边」的值属于产品决策，不该由几何校验悄悄代劳。
        assertTrue(InitialViewport.isValidCoordinate(-0.776732, 155.998471))
        val camera = InitialViewport.decide("-0.776732", "155.998471", 15f)
        assertTrue(camera.hasPosition)
    }

    @Test
    fun `南半球与西经坐标可用`() {
        assertTrue(InitialViewport.isValidCoordinate(-33.8688, 151.2093))
        assertTrue(InitialViewport.isValidCoordinate(40.7128, -74.0060))
    }

    // ---------------- 兜底值的自洽性 ----------------

    @Test
    fun `兜底经度会被归一化到 -180 到 180`() {
        val camera = InitialViewport.decide("", "", 13f, fallbackLng = 200.0)
        assertTrue(camera.lng >= -180.0 && camera.lng <= 180.0)
    }

    @Test
    fun `兜底纬度非法时退到 0`() {
        val camera = InitialViewport.decide("", "", 13f, fallbackLat = 100.0)
        assertEquals(0.0, camera.lat, 1e-9)
    }
}