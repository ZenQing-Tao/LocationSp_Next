package io.github.zenqingtao.groundfold.di

import io.github.zenqingtao.groundfold.data.repository.SpoofingServiceController
import io.github.zenqingtao.groundfold.service.SpoofingServiceControllerImpl
import org.koin.dsl.module

val serviceModule = module {
    single<SpoofingServiceController> { SpoofingServiceControllerImpl() }
}
