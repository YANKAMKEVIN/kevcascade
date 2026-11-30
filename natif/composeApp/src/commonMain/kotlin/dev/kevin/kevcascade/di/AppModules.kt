package dev.kevin.kevcascade.di

import dev.kevin.kevcascade.data.repository.ProgressRepositoryImpl
import dev.kevin.kevcascade.domain.repository.ProgressRepository
import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevcascade.domain.usecase.ObserveSaveHealthUseCase
import dev.kevin.kevcascade.domain.usecase.RecordLaunchUseCase
import dev.kevin.kevcascade.domain.usecase.RecordWinUseCase
import dev.kevin.kevcascade.domain.usecase.ResetProgressUseCase
import dev.kevin.kevcascade.domain.usecase.SaveDraftUseCase
import dev.kevin.kevcascade.domain.usecase.UpdateSettingsUseCase
import dev.kevin.kevcascade.presentation.AppConfig
import dev.kevin.kevcascade.presentation.AppController
import dev.kevin.kevcascade.presentation.feedback.GameFeedback
import dev.kevin.kevcascade.presentation.level.LevelDeps
import dev.kevin.kevcascade.presentation.level.LevelViewModel
import dev.kevin.kevcascade.presentation.map.MapViewModel
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import dev.kevin.kevcascade.presentation.settings.SettingsViewModel
import dev.kevin.kevcascade.presentation.title.TitleViewModel
import dev.kevin.kit.ui.PlatformServices
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlin.time.TimeSource

/** Services du système fournis par la plateforme (stockage, vibrations, sons) et réglages de lancement. */
fun platformModule(
    services: PlatformServices,
    config: AppConfig,
): Module =
    module {
        single { services }
        single { services.store }
        single { services.haptics }
        single { services.sounds }
        single { config }
    }

val dataModule: Module =
    module {
        single<ProgressRepository> { ProgressRepositoryImpl(get()) }
    }

val domainModule: Module =
    module {
        factory { ObserveProgressUseCase(get()) }
        factory { ObserveSaveHealthUseCase(get()) }
        factory { SaveDraftUseCase(get()) }
        factory { RecordLaunchUseCase(get()) }
        factory { RecordWinUseCase(get()) }
        factory { UpdateSettingsUseCase(get()) }
        factory { ResetProgressUseCase(get()) }
    }

val presentationModule: Module =
    module {
        single { AppNavigator() }
        single {
            val progress = get<ObserveProgressUseCase>()
            val start = TimeSource.Monotonic.markNow()
            GameFeedback(get(), get(), { progress().value.settings }) { start.elapsedNow().inWholeMilliseconds }
        }
        single { AppController(get(), get(), get(), get()) }
        factory { LevelDeps(get(), get(), get(), get(), get(), get(), get()) }
        viewModel { TitleViewModel(get(), get()) }
        viewModel { MapViewModel(get(), get()) }
        viewModel { SettingsViewModel(get(), get(), get(), get(), get()) }
        viewModel { (id: String) -> LevelViewModel(id, get()) }
    }

/** Tous les modules de l'appli. */
fun appModules(
    services: PlatformServices,
    config: AppConfig,
): List<Module> = listOf(platformModule(services, config), dataModule, domainModule, presentationModule)
