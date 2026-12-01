package dev.kevin.kevcascade.presentation

import dev.kevin.kevcascade.data.repository.MetaRepositoryImpl
import dev.kevin.kevcascade.data.repository.ProgressRepositoryImpl
import dev.kevin.kevcascade.domain.repository.MetaRepository
import dev.kevin.kevcascade.domain.repository.ProgressRepository
import dev.kevin.kevcascade.domain.usecase.ObserveMetaUseCase
import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevcascade.domain.usecase.RecordLaunchUseCase
import dev.kevin.kevcascade.domain.usecase.RecordPostcardUseCase
import dev.kevin.kevcascade.domain.usecase.RecordWinUseCase
import dev.kevin.kevcascade.domain.usecase.SaveDraftUseCase
import dev.kevin.kevcascade.domain.usecase.TouchStreakUseCase
import dev.kevin.kevcascade.presentation.feedback.GameFeedback
import dev.kevin.kevcascade.presentation.level.LevelDeps
import dev.kevin.kevcascade.presentation.level.LevelMeta
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import dev.kevin.kit.save.MemoryStore
import dev.kevin.kit.ui.Haptics
import dev.kevin.kit.ui.SoundPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

class RecordingSounds : SoundPlayer {
    val played = mutableListOf<Pair<String, Float>>()
    val loaded = mutableMapOf<String, ByteArray>()
    var looping: String? = null
    var suspended = false

    override suspend fun load(sounds: Map<String, ByteArray>) {
        loaded += sounds
    }

    override fun play(
        name: String,
        volume: Float,
    ) {
        played += name to volume
    }

    override fun loop(
        name: String,
        volume: Float,
    ) {
        looping = name
    }

    override fun stopLoop() {
        looping = null
    }

    override fun suspendAll(suspended: Boolean) {
        this.suspended = suspended
    }
}

class RecordingHaptics : Haptics {
    val calls = mutableListOf<String>()

    override fun tick() {
        calls += "tick"
    }

    override fun click() {
        calls += "click"
    }

    override fun thud(strength: Float) {
        calls += "thud"
    }

    override fun success() {
        calls += "success"
    }

    override fun failure() {
        calls += "failure"
    }
}

/** Un monde de test complet : progression en mémoire, sons et vibrations enregistrés, horloge réglable. */
class TestWorld(
    val repo: ProgressRepository = ProgressRepositoryImpl(MemoryStore()),
    val config: AppConfig = AppConfig(version = "test"),
    val meta: MetaRepository = MetaRepositoryImpl(MemoryStore()),
) {
    /** Jour courant de l'horloge de test (série quotidienne). */
    var today = 20_000L
    val clock = DayClock { today }
    val observeMeta = ObserveMetaUseCase(meta)
    val sounds = RecordingSounds()
    val haptics = RecordingHaptics()
    val navigator = AppNavigator()
    var nowMs = 0L
    val observe = ObserveProgressUseCase(repo)
    val feedback = GameFeedback(sounds, haptics, { observe().value.settings }) { nowMs }

    fun levelDeps() =
        LevelDeps(
            observe,
            SaveDraftUseCase(repo),
            RecordLaunchUseCase(repo),
            RecordWinUseCase(repo),
            feedback,
            navigator,
            config,
            LevelMeta(observeMeta, RecordPostcardUseCase(meta), TouchStreakUseCase(meta), clock),
        )
}

/** Exécute un test avec un fil principal de test (les ViewModels lancent leurs tâches sur Dispatchers.Main). */
@OptIn(ExperimentalCoroutinesApi::class)
fun withMain(block: () -> Unit) {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    try {
        block()
    } finally {
        Dispatchers.resetMain()
    }
}
