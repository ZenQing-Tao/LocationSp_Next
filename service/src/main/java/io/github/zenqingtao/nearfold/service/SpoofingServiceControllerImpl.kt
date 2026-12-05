package io.github.zenqingtao.nearfold.service

import android.content.Context
import android.content.Intent
import io.github.zenqingtao.nearfold.data.repository.SpoofingServiceController

class SpoofingServiceControllerImpl : SpoofingServiceController {
    override val isRunning: Boolean
        get() = SpoofingService.isRunning

    override fun startForeground(context: Context, lat: Double, lng: Double) {
        context.startForegroundService(
            Intent(context, SpoofingService::class.java).apply {
                action = SpoofingService.ACTION_START
                putExtra(SpoofingService.EXTRA_LAT, lat)
                putExtra(SpoofingService.EXTRA_LNG, lng)
            }
        )
    }

    override fun stop(context: Context) {
        try {
            context.stopService(Intent(context, SpoofingService::class.java))
        } catch (e: Throwable) {
        }
        try {
            context.startService(Intent(context, SpoofingService::class.java).apply {
                action = SpoofingService.ACTION_STOP
            })
        } catch (e: Throwable) {
        }
    }

    override val isFloatingJoystickShowing: Boolean
        get() = FloatingJoystickService.isShowing

    override fun setFloatingJoystickVisible(context: Context, visible: Boolean) {
        val intent = Intent(context, FloatingJoystickService::class.java)
        if (visible) context.startService(intent) else context.stopService(intent)
    }

    override fun updateContent(
        context: Context,
        lat: Double,
        lng: Double,
        speedMs: Double,
        routeMode: Boolean,
        paused: Boolean
    ) {
        // 服务没在跑就没通知可刷；这里用 startService 而不是 startForegroundService，
        // 因为服务已处于前台状态，再走 startForegroundService 会触发系统对
        // 「启动前台服务却未及时 setForeground」的检查。
        if (!SpoofingService.isRunning) return
        try {
            context.startService(
                Intent(context, SpoofingService::class.java).apply {
                    action = SpoofingService.ACTION_UPDATE
                    putExtra(SpoofingService.EXTRA_LAT, lat)
                    putExtra(SpoofingService.EXTRA_LNG, lng)
                    putExtra(SpoofingService.EXTRA_SPEED, speedMs)
                    putExtra(SpoofingService.EXTRA_ROUTE_MODE, routeMode)
                    putExtra(SpoofingService.EXTRA_PAUSED, paused)
                }
            )
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }
}
