package io.github.zenqingtao.groundfold.di

import io.github.zenqingtao.groundfold.data.db.AppDatabase
import io.github.zenqingtao.groundfold.data.motion.ConfigMotionSink
import io.github.zenqingtao.groundfold.data.motion.MotionController
import io.github.zenqingtao.groundfold.data.state.SpoofingState
import io.github.zenqingtao.groundfold.data.repository.LocationRepository
import io.github.zenqingtao.groundfold.data.repository.SettingsRepository
import io.github.zenqingtao.groundfold.data.repository.WifiRepository
import io.github.zenqingtao.groundfold.utils.ConfigManager
import io.github.zenqingtao.groundfold.utils.EnvironmentScanner
import io.github.zenqingtao.groundfold.utils.LSPosedManager
import io.github.zenqingtao.groundfold.utils.OpenCellIdClient
import io.github.zenqingtao.groundfold.utils.RootManager
import io.github.zenqingtao.groundfold.utils.SettingsManager
import io.github.zenqingtao.groundfold.utils.WigleClient
import io.github.zenqingtao.groundfold.data.repository.HookStatusRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val coreDataModule = module {
    single { RootManager() }
    single { ConfigManager(androidContext(), get()) }
    single { LSPosedManager() }
    single { SettingsManager(androidContext()) }
    single { EnvironmentScanner(androidContext()) }

    single { WigleClient() }
    single { OpenCellIdClient() }
    single { WifiRepository(get()) }

    single { LocationRepository(get(), get(), get(), get(), get(), get(), get()) }
    single { SettingsRepository(get()) }
    single { HookStatusRepository(get()) }
    single {
        val settings = get<SettingsManager>()
        MotionController(
            sink = ConfigMotionSink(get(), get()),
            realismParams = {
                (SpoofingState.realismLevel.takeIf { it >= 0 } ?: settings.realismLevel) to
                    (SpoofingState.speedFluctuationPct.takeIf { it >= 0 } ?: settings.speedFluctuationPct)
            }
        )
    }

    single { AppDatabase.getDatabase(androidContext()) }
    single { get<AppDatabase>().environmentDao() }
    single { get<AppDatabase>().savedRouteDao() }
    single { get<AppDatabase>().trajectoryDao() }
}
