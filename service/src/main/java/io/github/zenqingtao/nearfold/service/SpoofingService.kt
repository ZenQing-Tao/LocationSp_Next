package io.github.zenqingtao.nearfold.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class SpoofingService : Service() {

    private lateinit var locationManager: LocationManager
    private var wakeLock: PowerManager.WakeLock? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        /** 模拟运行中刷新通知内容（位置 / 速度变化时由 UI 侧触发） */
        const val ACTION_UPDATE = "ACTION_UPDATE"
        const val EXTRA_LAT = "EXTRA_LAT"
        const val EXTRA_LNG = "EXTRA_LNG"
        /** 当前模拟速度（m/s），路线模式下用于通知正文 */
        const val EXTRA_SPEED = "EXTRA_SPEED"
        /** 是否处于路线模式，决定通知正文用「运动」还是「点位」 */
        const val EXTRA_ROUTE_MODE = "EXTRA_ROUTE_MODE"
        /** 是否已暂停；为真时通知退化为静态的「已停止模拟」 */
        const val EXTRA_PAUSED = "EXTRA_PAUSED"
        /**
         * 通知内容刷新的最小间隔。
         *
         * 速度每帧都在变，但重建通知要走 binder 并触发系统栏重绘。
         * 500ms 足够——人眼在通知栏上分辨不出更细的速度变化，
         * 却能省下大量无谓的跨进程调用。
         */
        private const val NOTIFY_THROTTLE_MS = 500L
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "SpoofingServiceChannel"

        var isRunning = false
            private set
    }

    /** 上一次用于渲染通知的坐标，ACTION_UPDATE 未带坐标时沿用它 */
    private var lastLat = 0.0
    private var lastLng = 0.0

    /** 上次刷新通知的时间戳，用于节流 */
    private var lastNotifyAt = 0L

    /** 上一次通知的暂停状态，用于让「运行 ↔ 暂停」切换绕过节流立即生效 */
    private var lastPaused = false

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val lat = intent.getDoubleExtra(EXTRA_LAT, 0.0)
                val lng = intent.getDoubleExtra(EXTRA_LNG, 0.0)
                startSpoofing(lat, lng)
            }

            ACTION_UPDATE -> {
                val lat = intent.getDoubleExtra(EXTRA_LAT, lastLat)
                val lng = intent.getDoubleExtra(EXTRA_LNG, lastLng)
                val speed = intent.getDoubleExtra(EXTRA_SPEED, 0.0)
                val routeMode = intent.getBooleanExtra(EXTRA_ROUTE_MODE, false)
                val paused = intent.getBooleanExtra(EXTRA_PAUSED, false)
                updateNotification(lat, lng, speed, routeMode, paused)
            }

            ACTION_STOP -> stopSpoofing()
        }
        return START_STICKY
    }

    @SuppressLint("WakelockTimeout")
    private fun startSpoofing(lat: Double, lng: Double) {
        acquireWakeLock()

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: Intent()
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent.apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        lastLat = lat
        lastLng = lng
        // 刚启动时还不知道是定点还是路线，先用定点模式渲染；
        // 若实际是路线模拟，UI 侧会很快发 ACTION_UPDATE 把正文换成速度。
        val notification = buildNotification(
            lat = lat,
            lng = lng,
            speedMs = 0.0,
            routeMode = false,
            contentIntent = pendingIntent
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        isRunning = true
    }

    /**
     * 按当前模式构建前台通知。
     *
     * 两种正文形态：
     *   路线模式 → 「正在模拟运动: 3.0 m/s (10.8 km/h)」
     *   定点模式 → 「正在模拟点位: 23.177931, 108.251778」
     *
     * 速度同时给出 m/s 与 km/h：界面里本来就是成对显示的（见图1 的自定义速度），
     * 通知只给一种还得让人自己换算，两处对照反而费事。
     */
    private fun buildNotification(
        lat: Double,
        lng: Double,
        speedMs: Double,
        routeMode: Boolean,
        paused: Boolean = false,
        contentIntent: PendingIntent? = null
    ): Notification {
        val intent = contentIntent ?: PendingIntent.getActivity(
            this,
            0,
            (packageManager.getLaunchIntentForPackage(packageName) ?: Intent()).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (paused) {
            // 暂停时优先于一切：速度恒为 0，继续显示「正在模拟运动: 0.0 m/s」
            // 只会在通知栏里制造噪音。点位与路线统一走这条分支。
            getString(R.string.spoofing_service_content_paused)
        } else if (routeMode) {
            // 保留一位小数即可，通知栏宽度有限
            val kmh = speedMs * 3.6
            getString(
                R.string.spoofing_service_content_route,
                String.format(java.util.Locale.US, "%.1f m/s (%.1f km/h)", speedMs, kmh)
            )
        } else {
            getString(
                R.string.spoofing_service_content,
                String.format(java.util.Locale.US, "%.6f", lat),
                String.format(java.util.Locale.US, "%.6f", lng)
            )
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.spoofing_service_title))
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentIntent(intent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            // 速度变化时不要每次响铃/震动
            .setOnlyAlertOnce(true)
            .build()
    }

    /**
     * 运行中刷新通知内容。
     *
     * 节流 [NOTIFY_THROTTLE_MS]：速度逐帧变化，但重建通知要跨进程并触发系统栏重绘，
     * 高频刷新只会白白耗电。位置跳变时（如摇杆瞬移）不节流，保证坐标显示及时。
     */
    private fun updateNotification(
        lat: Double,
        lng: Double,
        speedMs: Double,
        routeMode: Boolean,
        paused: Boolean
    ) {
        // 暂停态与运行态的「切换」必须立即生效，不能被节流吞掉，
        // 否则用户按暂停后通知还停在「正在模拟运动」上，看起来像没响应。
        if (paused != lastPaused) {
            lastPaused = paused
            lastLat = lat
            lastLng = lng
            lastNotifyAt = System.currentTimeMillis()
            notifyNow(lat, lng, speedMs, routeMode, paused)
            return
        }

        // 暂停期间是静态通知，没有刷新必要。
        // 前台服务必须常驻通知，所以不能删，只是不再重建。
        if (paused) return

        val now = System.currentTimeMillis()
        val positionChanged = lat != lastLat || lng != lastLng
        if (!positionChanged && now - lastNotifyAt < NOTIFY_THROTTLE_MS) return

        lastLat = lat
        lastLng = lng
        lastNotifyAt = now
        notifyNow(lat, lng, speedMs, routeMode, paused)
    }

    private fun notifyNow(
        lat: Double,
        lng: Double,
        speedMs: Double,
        routeMode: Boolean,
        paused: Boolean
    ) {
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(
                NOTIFICATION_ID,
                buildNotification(lat, lng, speedMs, routeMode, paused)
            )
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock == null) {
                val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "Nearfold:BackgroundSpoofingWakeLock"
                ).apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(24 * 60 * 60 * 1000L) // 保持 24 小时唤醒，防止后台系统冻结
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Throwable) {
        }
        wakeLock = null
    }

    private fun stopSpoofing() {
        isRunning = false
        releaseWakeLock()
        cleanupLegacyTestProviders()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanupLegacyTestProviders() {
        val providers =
            mutableListOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            providers.add(LocationManager.FUSED_PROVIDER)
        }
        for (provider in providers) {
            try {
                locationManager.setTestProviderEnabled(provider, false)
            } catch (_: Throwable) {
            }
            try {
                locationManager.removeTestProvider(provider)
            } catch (_: Throwable) {
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.spoofing_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.spoofing_bg_notification_title)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // 用户在多任务卡片划掉 Activity 时，如果正在模拟，继续在后台保持运行
        if (isRunning) {
            acquireWakeLock()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        releaseWakeLock()
        serviceScope.cancel()
        cleanupLegacyTestProviders()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
