package dev.kevin.kevcascade.di

import dev.kevin.kevcascade.data.repository.MetaRepositoryImpl
import dev.kevin.kevcascade.data.repository.ProgressRepositoryImpl
import dev.kevin.kevcascade.domain.progress.Streaks
import dev.kevin.kevcascade.domain.repository.MetaRepository
import dev.kevin.kevcascade.domain.repository.ProgressRepository
import dev.kevin.kevcascade.domain.usecase.ObserveMetaUseCase
import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevcascade.domain.usecase.ObserveSaveHealthUseCase
import dev.kevin.kevcascade.domain.usecase.RecordLaunchUseCase
import dev.kevin.kevcascade.domain.usecase.RecordPostcardUseCase
import dev.kevin.kevcascade.domain.usecase.RecordWinUseCase
import dev.kevin.kevcascade.domain.usecase.ResetProgressUseCase
import dev.kevin.kevcascade.domain.usecase.SaveDraftUseCase
import dev.kevin.kevcascade.domain.usecase.TouchStreakUseCase
import dev.kevin.kevcascade.domain.usecase.UpdateSettingsUseCase
import dev.kevin.kevcascade.presentation.AppConfig
import dev.kevin.kevcascade.presentation.AppController
import dev.kevin.kevcascade.presentation.DayClock
import dev.kevin.kevcascade.presentation.album.AlbumViewModel
import dev.kevin.kevcascade.presentation.feedback.GameFeedback
import dev.kevin.kevcascade.presentation.level.LevelDeps
import dev.kevin.kevcascade.presentation.level.LevelMeta
import dev.kevin.kevcascade.presentation.level.LevelViewModel
import dev.kevin.kevcascade.presentation.map.MapViewModel
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import dev.kevin.kevcascade.presentation.settings.SettingsViewModel
import dev.kevin.kevcascade.presentation.title.TitleViewModel
import dev.kevin.kit.ui.PlatformServices
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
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
        single<MetaRepository> { MetaRepositoryImpl(get()) }
    }

val domainModule: Module =
    module {
        factory { ObserveProgressUseCase(get()) }
        factory { ObserveSaveHealthUseCase(get()) }
        factory { SaveDraftUseCase(get()) }
        factory { RecordLaunchUseCase(get()) }
        factory { RecordWinUseCase(get()) }
        factory { UpdateSettingsUseCase(get()) }
        factory { ResetProgressUseCase(get(), get()) }
        factory { ObserveMetaUseCase(get()) }
        factory { RecordPostcardUseCase(get()) }
        factory { TouchStreakUseCase(get()) }
    }

val presentationModule: Module =
    module {
        single { AppNavigator() }
        single<DayClock> { systemDayClock() }
        factory { LevelMeta(get(), get(), get(), get()) }
        single {
            val progress = get<ObserveProgressUseCase>()
            val start = TimeSource.Monotonic.markNow()
            GameFeedback(get(), get(), { progress().value.settings }) { start.elapsedNow().inWholeMilliseconds }
        }
        single { AppController(get(), get(), get(), get()) }
        factory { LevelDeps(get(), get(), get(), get(), get(), get(), get(), get()) }
        viewModel { TitleViewModel(get(), get(), get(), get()) }
        viewModel { AlbumViewModel(get(), get(), get()) }
        viewModel { MapViewModel(get(), get()) }
        viewModel { SettingsViewModel(get(), get(), get(), get(), get()) }
        viewModel { (id: String) -> LevelViewModel(id, get()) }
    }

/**
 * Jour courant d'après l'horloge du système, en temps universel : la série quotidienne change de jour à
 * minuit UTC (1 h ou 2 h du matin en France), ce qui laisse les parties du soir dans la même journée.
 */
@OptIn(ExperimentalTime::class)
private fun systemDayClock(): DayClock = DayClock { Streaks.dayOf(Clock.System.now().toEpochMilliseconds()) }

/** Tous les modules de l'appli. */
fun appModules(
    services: PlatformServices,
    config: AppConfig,
): List<Module> = listOf(platformModule(services, config), dataModule, domainModule, presentationModule)
