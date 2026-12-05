package io.github.zenqingtao.nearfold

import android.app.Application
import com.amap.api.location.AMapLocationClient
import com.amap.api.maps.MapsInitializer
import com.amap.api.services.core.ServiceSettings
import io.github.zenqingtao.nearfold.di.appModules
import io.github.zenqingtao.nearfold.utils.XposedModuleStatus
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

class LocationApp : Application(), XposedServiceHelper.OnServiceListener {

    override fun onCreate() {
        super.onCreate()

        val prefs = getSharedPreferences("app_settings", MODE_PRIVATE)
        MapsInitializer.updatePrivacyShow(this, true, true)
        MapsInitializer.updatePrivacyAgree(this, true)
        ServiceSettings.updatePrivacyShow(this, true, true)
        ServiceSettings.updatePrivacyAgree(this, true)
        AMapLocationClient.updatePrivacyShow(this, true, true)
        AMapLocationClient.updatePrivacyAgree(this, true)

        val customApiKey = prefs.getString("amap_api_key", "")
        if (!customApiKey.isNullOrEmpty()) {
            MapsInitializer.setApiKey(customApiKey)
            AMapLocationClient.setApiKey(customApiKey)
            ServiceSettings.getInstance().setApiKey(customApiKey)
        }

        // ---------------------------------------------------------------
        // 百度 SDK 的 initialize() 挪到首次真正用到百度地图时（见
        // BaiduMapEngineAdapter.ensureBaiduInitialized）。原因：
        // 1. SDKInitializer.initialize() 会加载 so 库、起定位/网络线程、读配置，
        //    在 Application.onCreate 这个阻塞首帧的路径上做这些事，冷启动必然变慢；
        // 2. 绝大多数用户从不用百度底图（默认走 OpenFreeMap），这份开销纯属白付。
        // 隐私同意与坐标类型是纯配置写入，没有副作用，仍留在启动期完成，
        // 避免懒初始化时漏设导致合规风险和坐标偏移。
        // ---------------------------------------------------------------
        prefs.getString("baidu_api_key", "")?.takeIf { it.isNotEmpty() }?.let { key ->
            com.baidu.mapapi.SDKInitializer.setApiKey(key)
        }
        com.baidu.mapapi.SDKInitializer.setAgreePrivacy(this, true)
        com.baidu.mapapi.SDKInitializer.setCoordType(com.baidu.mapapi.CoordType.GCJ02)

        // Google Places 同理：SpoofingSearchBar 在真正用到时会自己 initialize，
        // 这里不再抢先初始化（无 API Key 时它本来就是空转）。

        startKoin {
            androidLogger()
            androidContext(this@LocationApp)
            modules(appModules)
        }

        // Create the config publisher before registering; it observes the current service and rebinds.
        org.koin.java.KoinJavaComponent.get<io.github.zenqingtao.nearfold.utils.ConfigManager>(
            io.github.zenqingtao.nearfold.utils.ConfigManager::class.java
        )
        Thread {
            try {
                XposedServiceHelper.registerListener(this@LocationApp)
            } catch (e: Throwable) {
                e.printStackTrace()
            }
        }.start()
    }

    override fun onServiceBind(service: XposedService) {
        XposedModuleStatus.update(service)
    }

    override fun onServiceDied(service: XposedService) {
        XposedModuleStatus.clear(service)
    }
}
