package io.github.zenqingtao.nearfold.viewmodel

import io.github.zenqingtao.nearfold.data.motion.MotionController
import java.util.Locale
import androidx.lifecycle.viewModelScope
import io.github.zenqingtao.nearfold.ui.R
import io.github.zenqingtao.nearfold.data.model.AppState
import io.github.zenqingtao.nearfold.data.model.RoutePoint
import io.github.zenqingtao.nearfold.data.model.RoutePlanStage
import io.github.zenqingtao.nearfold.data.model.RouteRunMode
import io.github.zenqingtao.nearfold.data.model.SavedLocation
import io.github.zenqingtao.nearfold.data.model.SimMode
import io.github.zenqingtao.nearfold.data.state.SpoofingState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

// MainViewModel 的路线规划、收藏位置/路线与自动巡航相关扩展函数

internal fun MainViewModel.enterRoutePlanning() {
    _uiState.update {
        it.copy(
            routePlanStage = RoutePlanStage.SELECTING,
            selectedCollectionRouteId = null,
            routePoints = emptyList()
        )
    }
}

/** 地图中心确认添加路点 */

internal fun MainViewModel.addRoutePoint(lat: Double, lng: Double) {
    _uiState.update { it.copy(routePoints = it.routePoints + RoutePoint(lat, lng)) }
}

/** 撤销最后一个路点 */

internal fun MainViewModel.undoLastRoutePoint() {
    _uiState.update { state ->
        if (state.routePoints.isEmpty()) state
        else state.copy(routePoints = state.routePoints.dropLast(1))
    }
}

/** 结束选点 → READY */

internal fun MainViewModel.finishSelectingPoints() {
    if (_uiState.value.routePoints.size < 2) return
    _uiState.update { it.copy(routePlanStage = RoutePlanStage.READY) }
}

/**
 * 回到选点界面，但**保留已有路点**。
 *
 * 与 [restartSelectingPoints] 的区别：
 * - restartSelectingPoints()：清空所有路点，从零开始（真正的“重选”）；
 * - backToSelectingPoints()：路点原样保留，仅把状态从 READY 退回 SELECTING，
 *   用户可以继续加点、撤销最后一点，或再次“结束选点”。
 *
 * 这是 3.2.3 对“重选”按钮的语义修正：用户点它通常是想改一两个点，
 * 而不是把辛苦点出来的整条路线全部丢掉。
 */
internal fun MainViewModel.backToSelectingPoints() {
    _uiState.update { state ->
        if (state.routePoints.isEmpty()) {
            // 没有路点时退回 SELECTING 没有意义，保持原状
            state
        } else {
            state.copy(routePlanStage = RoutePlanStage.SELECTING)
        }
    }
}
/** 重新选点：清空路点，回到 SELECTING */

internal fun MainViewModel.restartSelectingPoints() {
    _uiState.update {
        it.copy(
            routePoints = emptyList(),
            routePlanStage = RoutePlanStage.SELECTING,
            selectedCollectionRouteId = null
        )
    }
}

/** 设置路线运行模式（同时写盘，下次打开沿用，见 issue #4） */

internal fun MainViewModel.setRouteRunMode(mode: RouteRunMode) {
    settingsRepository.routeRunMode = mode.name
    _uiState.update { it.copy(routeRunMode = mode) }
}

internal fun MainViewModel.saveRoute(name: String, points: List<RoutePoint>) {
    viewModelScope.launch(Dispatchers.IO) {
        locationRepository.insertSavedRoute(name, points)
    }
}

internal fun MainViewModel.deleteSavedRoute(route: io.github.zenqingtao.nearfold.data.model.SavedRoute) {
    viewModelScope.launch(Dispatchers.IO) {
        // 我们通过寻找匹配名称的实体进行删除
        // （有点取巧，但目前有效，或者我们可以在 DAO 中添加按名称删除的功能）
        val routes = locationRepository.getSavedRoutes().first()
        val entity = routes.find { it.name == route.name }
        if (entity != null) {
            locationRepository.deleteSavedRoute(entity)
        }
    }
}

/** 设置循环模式速度（同时写盘，下次打开沿用，见 issue #4） */

internal fun MainViewModel.setRouteSimMode(mode: SimMode) {
    settingsRepository.routeSimMode = mode.name
    _uiState.update { it.copy(routeSimMode = mode) }
}

/** 设置自定义速度 (m/s)（同时写盘，下次打开沿用，见 issue #4） */

internal fun MainViewModel.setCustomSpeedMs(speed: Double) {
    val value = speed.coerceIn(0.1, 100.0)
    // 允许 0.1 级别的小数，Float 精度足够，只在写盘时转换
    settingsRepository.routeCustomSpeedMs = value.toFloat()
    _uiState.update { it.copy(customSpeedMs = value) }
}

/** 获取实际生效的速度 (m/s) */

private fun MainViewModel.getEffectiveSpeedMs(): Double {
    val state = _uiState.value
    return if (state.routeSimMode == SimMode.CUSTOM) state.customSpeedMs
    else state.routeSimMode.speedMs
}

/** 摇杆推满时的速度；自定义速度未填或为 0 时回退到步行速度，避免摇杆推不动 */
internal fun MainViewModel.joystickMaxSpeedMs(): Float =
    getEffectiveSpeedMs().takeIf { it > 0.0 }?.toFloat() ?: SimMode.WALKING.speedMs.toFloat()

/** 首页地图确认选点 */

internal fun MainViewModel.confirmMapPoint(lat: Double, lng: Double, isDragging: Boolean = false) {
    _uiState.update {
        it.copy(
            latitudeInput = String.format("%.6f", lat),
            longitudeInput = String.format("%.6f", lng),
            mapConfirmedPoint = Pair(lat, lng),
            showCoordinateError = false
        )
    }
    evaluateMockCapabilities()
    val state = _uiState.value
    if (state.isSpoofingActive) {
        settingsRepository.lastSpoofedLat = lat.toString()
        settingsRepository.lastSpoofedLng = lng.toString()
        viewModelScope.launch {
            if (state.mockWifi && !hasLocalWifiWithin50m(lat, lng) && !isDragging) {
                fetchWifiFromWigleSync(lat, lng)
            }
            if (state.mockCell && !hasLocalCellsWithin50m(lat, lng) && !isDragging) {
                fetchCellFromOpenCellIdSync(lat, lng)
            }
            evaluateMockCapabilitiesSuspend(lat, lng)
            val updatedState = _uiState.value
            locationRepository.updateConfig(
                lat = lat,
                lng = lng,
                simMode = "STILL",
                simBearing = 0f,
                startTime = SpoofingState.startTimestamp,
                routePoints = emptyList(),
                isRouteMode = false,
                appCoordinateSystems = updatedState.appCoordinateSystems,
                wifiJson = updatedState.collectedWifiJson,
                cellJson = updatedState.collectedCellJson,
                bluetoothJson = updatedState.collectedBluetoothJson,
                mockWifi = updatedState.mockWifi && updatedState.canMockWifi,
                mockCell = updatedState.mockCell,
                mockBluetooth = updatedState.mockBluetooth && updatedState.canMockBluetooth,
                enableJitter = updatedState.enableJitter
            )
            motionController.onStaticStarted(lat, lng)
        }
    }
}

/** 清除地图选点状态 */

internal fun MainViewModel.setUseRealRoute(use: Boolean) {
    _uiState.update { it.copy(useRealRoute = use) }
}

internal fun MainViewModel.setStopAtDestination(stop: Boolean) {
    _uiState.update { it.copy(stopAtDestination = stop) }
}

internal fun MainViewModel.setEnableStepSimulation(enable: Boolean) {
    _uiState.update { it.copy(enableStepSimulation = enable) }
}

internal fun MainViewModel.setStepCadenceSpm(spm: Int) {
    _uiState.update { it.copy(stepCadenceSpm = spm) }
}

internal fun MainViewModel.setIsAutoCadence(auto: Boolean) {
    _uiState.update { it.copy(isAutoCadence = auto) }
}

/**
 * 开始路线模拟。
 * - 手动模式：路线以暂停状态开始并自动打开悬浮摇杆，摇杆自由移动，点"开始"后沿路线前进。
 * - 循环模式：启动 spoofing，自动沿路线点按速度移动，到终点后反向循环。
 */

internal fun MainViewModel.startRoutePlanning() {
    val state = _uiState.value
    if (state.isContinuousScanning || state.isStoppingCollection) {
        android.widget.Toast.makeText(
            context,
            context.getString(io.github.zenqingtao.nearfold.ui.R.string.disable_continuous_scan_route_first),
            android.widget.Toast.LENGTH_SHORT
        ).show()
        return
    }
    if (state.routePoints.size < 2) return
    // 手动模式完全靠悬浮摇杆操作，没有悬浮窗权限就不启动，免得路线停在起点无法控制
    if (state.routeRunMode == RouteRunMode.MANUAL && !ensureOverlayPermission()) return

    if (state.useRealRoute) {
        _uiState.update { it.copy(isFetchingRoute = true) }
        fetchRealRouteAndStart(state.routePoints, state)
    } else {
        startSimulationWithPoints(state.routePoints, state)
    }
}

private fun MainViewModel.fetchRealRouteAndStart(points: List<RoutePoint>, state: AppState) {
    viewModelScope.launch(Dispatchers.IO) {
        try {
            com.amap.api.services.core.ServiceSettings.updatePrivacyShow(context, true, true)
            com.amap.api.services.core.ServiceSettings.updatePrivacyAgree(context, true)

            val routeSearch = com.amap.api.services.route.RouteSearch(context)
            val allRealPoints = mutableListOf<RoutePoint>()
            var hasError = false

            for (i in 0 until points.size - 1) {
                // 从起点到终点，中间点作为途经点
                val start = com.amap.api.services.core.LatLonPoint(points[i].lat, points[i].lng)
                val end =
                    com.amap.api.services.core.LatLonPoint(points[i + 1].lat, points[i + 1].lng)
                val fromAndTo = com.amap.api.services.route.RouteSearch.FromAndTo(start, end)

                // 创建驾车路线查询 (0: 速度优先，不考虑路况)
                val query = com.amap.api.services.route.RouteSearch.DriveRouteQuery(
                    fromAndTo,
                    com.amap.api.services.route.RouteSearch.DrivingDefault,
                    null,
                    null,
                    ""
                )

                val result = routeSearch.calculateDriveRoute(query)
                if (result != null && result.paths.isNotEmpty()) {
                    val path = result.paths[0]
                    val segmentPoints = mutableListOf<RoutePoint>()
                    for (step in path.steps) {
                        for (polyline in step.polyline) {
                            segmentPoints.add(
                                RoutePoint(
                                    polyline.latitude,
                                    polyline.longitude
                                )
                            )
                        }
                    }
                    // 3.3.0：移除了此处基于 path.totalTrafficlights 的「路口等待」写入。
                    // 原逻辑给随机路段打上 waitSec = 15.0，但配速推进完全由 PaceProfile
                    // 按里程驱动，没有任何环节读取该字段，实际不产生等待效果。
                    // 真要模拟路口等待，需在 PaceProfile 时间轴上插入零速度区间。
                    allRealPoints.addAll(segmentPoints)
                } else {
                    hasError = true
                    break
                }
            }

            if (!hasError && allRealPoints.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isFetchingRoute = false) }
                    startSimulationWithPoints(allRealPoints, state)
                }
            } else {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(isFetchingRoute = false) }
                    android.widget.Toast.makeText(
                        context,
                        context.getString(R.string.route_plan_failed_fallback_straight),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    startSimulationWithPoints(points, state)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(isFetchingRoute = false) }
                var msg = context.getString(R.string.route_request_exception, e.message ?: "")
                if (e is com.amap.api.services.core.AMapException) {
                    val errCode = e.errorCode
                    val errMsg = e.errorMessage ?: ""
                    msg = context.getString(R.string.amap_api_exception_format, errCode, errMsg)
                    if (errCode == 10003 || errCode == 10012 || errCode == 10013 || errCode == 1800 || errCode == 18000 ||
                        errMsg.contains("额度") || errMsg.contains("limit", ignoreCase = true)
                    ) {
                        msg = context.getString(R.string.amap_quota_exhausted_fallback_format, errMsg)
                    }
                }
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG)
                    .show()
                startSimulationWithPoints(points, state)
            }
        }
    }
}

private fun MainViewModel.startSimulationWithPoints(pointsToRun: List<RoutePoint>, state: AppState) {
    val startPoint = pointsToRun.first()

    _uiState.update {
        it.copy(
            latitudeInput = String.format("%.6f", startPoint.lat),
            longitudeInput = String.format("%.6f", startPoint.lng),
            routePlanStage = RoutePlanStage.RUNNING,
            routePoints = pointsToRun
        )
    }

    val isLoop = _uiState.value.routeRunMode == RouteRunMode.LOOP
    val now = System.currentTimeMillis()
    val speed = getEffectiveSpeedMs()

    SpoofingState.startTimestamp = now
    SpoofingState.latitude = startPoint.lat
    SpoofingState.longitude = startPoint.lng
    SpoofingState.simBearing = 0f

    viewModelScope.launch {
        // 配置必须来自路线起点，避免将此前地图位置的环境数据带入模拟。
        val records = environmentRecordsAt(startPoint.lat, startPoint.lng)
        val (wifi, cell, bluetooth) = locationToJson(records, startPoint.lat, startPoint.lng)
        _uiState.update { it.copy(collectedWifiJson = wifi, collectedCellJson = cell, collectedBluetoothJson = bluetooth) }
        locationRepository.startSpoofing(
            context,
            startPoint.lat,
            startPoint.lng,
            if (isLoop) _uiState.value.routeSimMode.name else "STILL",
            0f,
            now,
            pointsToRun,
            isLoop,
            _uiState.value.appCoordinateSystems,
            _uiState.value.collectedWifiJson,
            _uiState.value.collectedCellJson,
            _uiState.value.collectedBluetoothJson,
            _uiState.value.mockWifi,
            _uiState.value.mockCell,
            _uiState.value.mockBluetooth,
            _uiState.value.enableJitter,
            speedMs = speed,
            stopAtDestination = _uiState.value.stopAtDestination,
            enableStepSimulation = _uiState.value.enableStepSimulation,
            stepCadenceSpm = _uiState.value.stepCadenceSpm,
            isAutoCadence = _uiState.value.isAutoCadence
        )
        // 3.2.0 配速曲线：把四项设置带进本次会话（掉速起点是绝对里程，与路线长度无关）
        val preset = MotionController.SpeedPreset(
            name = _uiState.value.routeSimMode.name,
            speedMs = joystickMaxSpeedMs().toDouble(),
            paceVariationSec = _uiState.value.paceVariationSec.toDouble(),
            fatigueLevel = _uiState.value.fatigueLevel,
            firstKmBiasSec = _uiState.value.firstKmBiasSec.toDouble(),
            fatigueStartKm = _uiState.value.fatigueStartKm.toDoubleOrNull() ?: 2.0
        )
        // 手动模式同样加载路线，只是以暂停状态开始、由悬浮摇杆控制，点"开始"后沿路线前进
        motionController.onRouteStarted(pointsToRun, preset, _uiState.value.stopAtDestination, now, startPaused = !isLoop)
        // 悬浮摇杆只在手动模式下出现；停止模拟后它会随 MotionController 结束会话自行关闭
        if (!isLoop) locationRepository.setFloatingJoystickVisible(context, true)
        _uiState.update {
            it.copy(isSpoofingActive = true)
        }
    }
}

/** 停止路线模拟，重置所有状态 */
internal fun MainViewModel.cancelRoutePlanning() {
    // 注意：不重置 routeRunMode / routeSimMode / customSpeedMs。
    // 这三项是用户的偏好（issue #4），停止模拟后仍应保留，下次开始沿用。
    _uiState.update {
        it.copy(
            routePlanStage = RoutePlanStage.IDLE,
            routePoints = emptyList()
        )
    }
}

internal fun MainViewModel.stopRoutePlanning() {
    settingsRepository.isSpoofingActive = false
    locationSyncJob?.cancel()
    locationSyncJob = null
    motionController.onStopped()
    environmentUpdateJob?.cancel()
    viewModelScope.launch {
        locationRepository.stopSpoofing(context)
        // 同上：运行模式 / 速度档位 / 自定义速度都属于持久化偏好，这里不重置。
        _uiState.update {
            it.copy(
                isSpoofingActive = false,
                routePlanStage = RoutePlanStage.IDLE,
                routePoints = emptyList()
            )
        }
    }
}

// 保存位置
internal fun MainViewModel.saveCurrentLocation(name: String) {
    val lng = _uiState.value.longitudeInput.toDoubleOrNull() ?: return
    val lat = _uiState.value.latitudeInput.toDoubleOrNull() ?: return
    val state = _uiState.value
    settingsRepository.addSavedLocation(
        SavedLocation(
            name,
            lat,
            lng,
            state.collectedWifiJson,
            state.collectedCellJson,
            // 此前漏了这一段，导致从定位页保存的收藏点丢失蓝牙指纹
            state.collectedBluetoothJson
        )
    )
    _uiState.update { it.copy(savedLocations = settingsRepository.getSavedLocations()) }
}

/** 与卡片标题（LocalDataItem.primaryTitle）保持一致的取名优先级：地名优先，其次备注——
 *  否则收藏成功的 Toast 报的名字会和用户在列表上看到的标题对不上。 */

private fun MainViewModel.resolveFavoriteName(record: io.github.zenqingtao.nearfold.data.db.CompleteLocation): String {
    val lat = record.location.lat
    val lng = record.location.lng
    return when {
        record.location.placeName.isNotBlank() -> record.location.placeName
        record.location.remark.isNotBlank() -> record.location.remark
        else -> String.format(Locale.US, "(%.5f, %.5f)", lat, lng)
    }
}

/** 串行化收藏切换：避免短时间内两次点击的"判断是否已收藏"互相在对方写入落盘前读取，
 *  导致本该互相抵消的两次操作都走进同一个分支。 */

/**
 * 收藏/取消收藏一条采集记录。"本地采集数据源"弹窗和"管理采集数据"页共用同一个入口，
 * 避免两处各自维护一份几乎相同的逻辑而互相漂移。
 */
internal fun MainViewModel.toggleCollectedLocationFavorite(
    locationId: Long,
    onResult: (FavoriteToggleResult) -> Unit
) {
    viewModelScope.launch {
        favoriteToggleMutex.withLock {
            val record = withContext(Dispatchers.IO) {
                environmentDao.getCompleteLocationById(locationId)
            }
            if (record == null) {
                onResult(FavoriteToggleResult.Failed)
                return@withLock
            }

            val lat = record.location.lat
            val lng = record.location.lng
            // 优先按来源 id 关联：这样即便之后编辑了这条采集点的坐标，依然认得出
            // "这是同一条"，不会静默失联。只有老版本写入、没有 sourceLocationId 的
            // 收藏才退回按坐标匹配。删除时会精确匹配 sourceLocationId 或
            // name+lat+lng（见 SettingsManager.isSameSavedLocation），不会波及
            // 同坐标下其他名字/其他来源的收藏。
            val existing = settingsRepository.getSavedLocations().firstOrNull {
                it.sourceLocationId == locationId ||
                    (it.sourceLocationId == null && it.lat == lat && it.lng == lng)
            }

            if (existing != null) {
                settingsRepository.removeSavedLocation(existing)
                _uiState.update { it.copy(savedLocations = settingsRepository.getSavedLocations()) }
                onResult(FavoriteToggleResult.Removed(existing.name))
            } else {
                val name = resolveFavoriteName(record)
                val (wifiJson, cellJson, btJson) = locationToJson(listOf(record), lat, lng)
                settingsRepository.addSavedLocation(
                    SavedLocation(name, lat, lng, wifiJson, cellJson, btJson, sourceLocationId = locationId)
                )
                _uiState.update { it.copy(savedLocations = settingsRepository.getSavedLocations()) }
                onResult(FavoriteToggleResult.Added(name))
            }
        }
    }
}

/**
 * 编辑采集点坐标后，同步更新它对应的收藏记录坐标（按 sourceLocationId 关联），
 * 避免收藏因为坐标变了而找不到关联、变成孤儿数据。老版本收藏（没有 sourceLocationId）
 * 本来就是按坐标关联的独立快照，不受这次编辑影响，这里也不会去动它们。
 */

internal fun MainViewModel.syncFavoriteCoordinateIfExists(locationId: Long, newLat: Double, newLng: Double) {
    val existing = settingsRepository.getSavedLocations()
        .firstOrNull { it.sourceLocationId == locationId } ?: return
    if (existing.lat == newLat && existing.lng == newLng) return
    settingsRepository.removeSavedLocation(existing)
    settingsRepository.addSavedLocation(existing.copy(lat = newLat, lng = newLng))
    _uiState.update { it.copy(savedLocations = settingsRepository.getSavedLocations()) }
}

internal fun MainViewModel.parseWifiCount(wifiJson: String?): Int {
    if (wifiJson.isNullOrBlank()) return 0
    return try {
        val obj = org.json.JSONObject(wifiJson)
        val nearbyCount = obj.optJSONArray("nearbyWifi")?.length() ?: 0
        val connectedCount = if (obj.optBoolean("isConnected", false) && !obj.isNull("connectedWifi")) 1 else 0
        nearbyCount + connectedCount
    } catch (e: Exception) {
        try {
            org.json.JSONArray(wifiJson).length()
        } catch (e2: Exception) {
            0
        }
    }
}

internal fun MainViewModel.loadSavedLocation(loc: SavedLocation) {
    val wifiCount = parseWifiCount(loc.wifiJson)
    _uiState.update {
        it.copy(
            latitudeInput = String.format(java.util.Locale.US, "%.6f", loc.lat),
            longitudeInput = String.format(java.util.Locale.US, "%.6f", loc.lng),
            collectedWifiJson = loc.wifiJson,
            collectedCellJson = loc.cellJson,
            wifiApCount = wifiCount,
            wifiLoadStatus = if (wifiCount > 0) io.github.zenqingtao.nearfold.data.model.WifiLoadStatus.DONE else io.github.zenqingtao.nearfold.data.model.WifiLoadStatus.IDLE
        )
    }
}

internal fun MainViewModel.removeSavedLocation(location: SavedLocation) {
    settingsRepository.removeSavedLocation(location)
    _uiState.update { it.copy(savedLocations = settingsRepository.getSavedLocations()) }
}

internal fun MainViewModel.addSavedRoute(name: String) {
    val points = _uiState.value.routePoints
    if (points.size >= 2) {
        settingsRepository.addSavedRoute(
            io.github.zenqingtao.nearfold.data.model.SavedRoute(
                name,
                points
            )
        )
        _uiState.update { it.copy(savedRoutes = settingsRepository.getSavedRoutes()) }
    }
}

internal fun MainViewModel.removeSavedRoute(route: io.github.zenqingtao.nearfold.data.model.SavedRoute) {
    settingsRepository.removeSavedRoute(route)
    _uiState.update { it.copy(savedRoutes = settingsRepository.getSavedRoutes()) }
}

internal fun MainViewModel.loadSavedRoute(route: io.github.zenqingtao.nearfold.data.model.SavedRoute) {
    _uiState.update {
        it.copy(
            routePoints = route.points,
            routePlanStage = io.github.zenqingtao.nearfold.data.model.RoutePlanStage.READY
        )
    }
}

// 搜索


// 内部工具

/**
 * 路线播放、摇杆（包括悬浮窗摇杆）移动时由进程级 MotionController 推进位置，
 * 这里把位置同步到界面，并按移动距离刷新周边环境数据；悬浮窗切换的速度档位也同步回界面。
 */
internal fun MainViewModel.observeMotionController() {
    viewModelScope.launch {
        motionController.state.collect { st ->
            if (!st.active) return@collect
            if (st.mode == MotionController.Mode.ROUTE || st.mode == MotionController.Mode.MANUAL) {
                updatePosition(st.lat, st.lng, st.bearing)
            }
            val simMode = SimMode.entries.firstOrNull { it.name == st.preset.name }
            if (simMode != null && simMode != _uiState.value.routeSimMode) {
                // 悬浮窗切档位等同于用户主动选速度，同样写盘，保证下次打开沿用（issue #4）
                settingsRepository.routeSimMode = simMode.name
                _uiState.update { it.copy(routeSimMode = simMode) }
            }

            // 把运行状态推给前台通知，让它显示「正在模拟运动: 3.0 m/s」而不是固定坐标。
            //
            // 为什么选在这里：这是「位置 / 速度 / 模式」唯一的汇合点，
            // 路线播放与悬浮窗摇杆都经过这条流，接在这里两种操作方式都能覆盖。
            //
            // routeMode 只在 ROUTE 下为真：MANUAL 是摇杆微调，
            // 仍属于「在某个点附近动」，正文显示坐标比显示速度更符合直觉。
            val routeMode = st.mode == MotionController.Mode.ROUTE
            SpoofingState.simSpeedMs = st.speedMs
            SpoofingState.isRouteMode = routeMode
            locationRepository.updateSpoofingNotification(
                context = context,
                lat = st.lat,
                lng = st.lng,
                speedMs = st.speedMs,
                routeMode = routeMode,
                // 暂停时通知退化为静态「已停止模拟」，点位与路线统一处理：
                // 暂停下速度恒为 0，显示「正在模拟运动: 0.0 m/s」只是噪音。
                paused = st.paused
            )
        }
    }
}

/** 更新当前模拟位置到 UI 和 SpoofingState */
private fun MainViewModel.updatePosition(lat: Double, lng: Double, bearing: Float) {
    _uiState.update {
        it.copy(
            latitudeInput = String.format("%.6f", lat),
            longitudeInput = String.format("%.6f", lng),
            simBearing = bearing,
            showCoordinateError = false
        )
    }
    SpoofingState.latitude = lat
    SpoofingState.longitude = lng
    SpoofingState.simBearing = bearing

    // 检查是否需要查询数据库（例如：自上次查询以来移动了超过 20 米）
    val dLat = Math.toRadians(lat - lastDbQueryLat)
    val dLng = Math.toRadians(lng - lastDbQueryLng)
    val a = kotlin.math.sin(dLat / 2).let { it * it } + kotlin.math.cos(
        Math.toRadians(lastDbQueryLat)
    ) * kotlin.math.cos(Math.toRadians(lat)) * kotlin.math.sin(dLng / 2).let { it * it }
    val distance =
        2 * 6378137.0 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))

    val coveredRouteId = io.github.zenqingtao.nearfold.data.model.CollectionRouteMatcher.routeAt(
        collectionRoutes.value,
        io.github.zenqingtao.nearfold.utils.CoordinateUtils.LatLng(lat, lng),
        _uiState.value.selectedCollectionRouteId
    )?.route?.id
    // 跨越路线边界立即切换环境；沿途仍按 20 米刷新附近样本。
    if (distance > 20.0 || coveredRouteId != lastEnvironmentRouteId) {
        lastEnvironmentRouteId = coveredRouteId
        lastDbQueryLat = lat
        lastDbQueryLng = lng

        environmentUpdateJob?.cancel()
        environmentUpdateJob = viewModelScope.launch {
            val records = environmentRecordsAt(lat, lng)
            val jsons = locationToJson(records, lat, lng)
            locationRepository.updateEnvironment(jsons.first, jsons.second, jsons.third)
        }
    }
}

private fun MainViewModel.haversineMeters(a: RoutePoint, b: RoutePoint): Double {
    val R = 6378137.0
    val lat1 = Math.toRadians(a.lat);
    val lat2 = Math.toRadians(b.lat)
    val dLat = Math.toRadians(b.lat - a.lat);
    val dLng = Math.toRadians(b.lng - a.lng)
    val h = kotlin.math.sin(dLat / 2).let { it * it } +
            kotlin.math.cos(lat1) * kotlin.math.cos(lat2) * kotlin.math.sin(dLng / 2)
        .let { it * it }
    return 2 * R * kotlin.math.atan2(kotlin.math.sqrt(h), kotlin.math.sqrt(1 - h))
}

private fun MainViewModel.bearingBetween(from: RoutePoint, to: RoutePoint): Double {
    val lat1 = Math.toRadians(from.lat)
    val lat2 = Math.toRadians(to.lat)
    val dLng = Math.toRadians(to.lng - from.lng)
    val x = kotlin.math.sin(dLng) * kotlin.math.cos(lat2)
    val y = kotlin.math.cos(lat1) * kotlin.math.sin(lat2) -
            kotlin.math.sin(lat1) * kotlin.math.cos(lat2) * kotlin.math.cos(dLng)
    return (Math.toDegrees(kotlin.math.atan2(x, y)) + 360) % 360
}
