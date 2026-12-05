package io.github.zenqingtao.nearfold.data.model

import kotlinx.serialization.Serializable

/**
 * 路线上的一个点。
 *
 * 3.3.0 移除了历史遗留的 `waitSec`（原用于模拟路口等待）：
 * - 唯一读取方是已删除的 `TrajectorySimulator`，主流程从不读取；
 * - 高德路线导入时虽会写入 15.0，但所有实际持久化路径
 *   (`routePointsToJson` / `SavedRoute` / Room `pointsJson`) 都只写 lat+lng，
 *   该字段从未真正落盘，因此删除不会影响任何已有数据。
 *
 * 若要真正实现「路口等待」，需要在 `PaceProfile` 的时间轴上按里程插入
 * 零速度区间，涉及 App/Hook 两端协议，另作专门设计。
 */
@Serializable
data class RoutePoint(val lat: Double, val lng: Double)
