package dev.kevin.kevcascade.presentation

import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevcascade.domain.usecase.ObserveSaveHealthUseCase
import dev.kevin.kevcascade.presentation.feedback.GameFeedback
import dev.kevin.kevcascade.presentation.feedback.SoundBank
import dev.kevin.kit.ui.SoundPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Vie de l'appli hors écrans : banque de sons, musique qui suit les réglages, son coupé en arrière-plan,
 * et bandeau « sauvegarde impossible » (comme `SaveAlert` du web : refermé, il ne revient qu'après un nouvel échec).
 */
class AppController(
    private val observeProgress: ObserveProgressUseCase,
    private val observeSaveHealth: ObserveSaveHealthUseCase,
    private val feedback: GameFeedback,
    private val sounds: SoundPlayer,
) {
    var isLoaded: Boolean = false
        private set

    private val alert = MutableStateFlow(false)
    private var dismissed = false

    /** Le bandeau d'alerte de sauvegarde est-il affiché ? */
    val saveAlert: StateFlow<Boolean> = alert.asStateFlow()

    /** Charge les sons (un fichier illisible est ignoré : le jeu reste jouable en silence). */
    suspend fun loadSounds(read: suspend (path: String) -> ByteArray) {
        val bank = LinkedHashMap<String, ByteArray>()
        for (name in SoundBank.ALL) {
            try {
                bank[name] = read(soundPath(name))
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                println("Son introuvable : $name (${e.message})")
            }
        }
        sounds.load(bank)
        isLoaded = true
    }

    /** Lance la musique et la suit au gré des réglages (suspend tant que l'appli vit). */
    suspend fun followMusic() {
        observeProgress()
            .map { it.settings.music }
            .distinctUntilChanged()
            .collect { feedback.music() }
    }

    /** Suit l'état des écritures (suspend tant que l'appli vit). */
    suspend fun followSaveHealth() {
        observeSaveHealth().collect { ok ->
            if (ok) {
                dismissed = false
                alert.value = false
            } else if (!dismissed) {
                alert.value = true
            }
        }
    }

    fun dismissSaveAlert() {
        dismissed = true
        alert.value = false
    }

    fun onBackground(background: Boolean) = feedback.suspend(background)

    companion object {
        fun soundPath(name: String) = "files/sons/$name.wav"
    }
}
