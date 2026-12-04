package io.github.zenqingtao.nearfold.di

import io.github.zenqingtao.nearfold.data.repository.SpoofingServiceController
import io.github.zenqingtao.nearfold.service.SpoofingServiceControllerImpl
import org.koin.dsl.module

val serviceModule = module {
    single<SpoofingServiceController> { SpoofingServiceControllerImpl() }
}
