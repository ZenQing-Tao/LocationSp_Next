package io.github.zenqingtao.nearfold.di

import io.github.zenqingtao.nearfold.viewmodel.ManageDataViewModel
import io.github.zenqingtao.nearfold.viewmodel.MainViewModel
import io.github.zenqingtao.nearfold.viewmodel.UpdateViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val viewModelModule = module {
    viewModel { MainViewModel(get(), get(), get(), get(), get(), get(), get(), get(), androidContext()) }
    viewModel { UpdateViewModel(androidContext()) }
    viewModel { ManageDataViewModel(get()) }
}
