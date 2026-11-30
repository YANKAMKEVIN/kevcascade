package dev.kevin.kit.ui

import androidx.compose.runtime.Composable
import dev.kevin.kit.save.KeyValueStore

/** Retours haptiques du système : moteur de vibration riche d'Android, Taptic Engine sur iPhone. */
interface Haptics {
    /** Effleurement très léger (une graine qui tombe). */
    fun tick()

    /** Clic net (prise des graines, bouton). */
    fun click()

    /** Choc sourd, d'autant plus fort que `strength` (0..1) est grand (capture). */
    fun thud(strength: Float)

    /** Réussite (victoire, étoile). */
    fun success()

    /** Échec (défaite). */
    fun failure()
}

/** Lecteur de sons du système, à partir de fichiers audio (WAV) chargés une fois. */
interface SoundPlayer {
    /** Charge les sons (nom -> octets du fichier). Appelé une fois au démarrage. */
    suspend fun load(sounds: Map<String, ByteArray>)

    /** Joue un son court ; `volume` dans 0..1. */
    fun play(
        name: String,
        volume: Float,
    )

    /** Lance (ou ajuste) la musique en boucle. */
    fun loop(
        name: String,
        volume: Float,
    )

    fun stopLoop()

    /** Coupe tout quand l'appli passe derrière (true), le rend au retour (false). */
    fun suspendAll(suspended: Boolean)
}

/** Services du système fournis par chaque plateforme. */
class PlatformServices(
    val store: KeyValueStore,
    val haptics: Haptics,
    val sounds: SoundPlayer,
    /** Vrai sur iOS : le retour se fait en glissant depuis le bord gauche de l'écran. */
    val edgeSwipeBack: Boolean,
)

object NoHaptics : Haptics {
    override fun tick() = Unit

    override fun click() = Unit

    override fun thud(strength: Float) = Unit

    override fun success() = Unit

    override fun failure() = Unit
}

object NoSounds : SoundPlayer {
    override suspend fun load(sounds: Map<String, ByteArray>) = Unit

    override fun play(
        name: String,
        volume: Float,
    ) = Unit

    override fun loop(
        name: String,
        volume: Float,
    ) = Unit

    override fun stopLoop() = Unit

    override fun suspendAll(suspended: Boolean) = Unit
}

/** Retour système : bouton ou geste retour d'Android. Sur iOS, voir [edgeSwipeBack]. */
@Composable
expect fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
)

/** Garde l'écran allumé tant que ce composant est affiché (pendant une partie). */
@Composable
expect fun KeepScreenOn()

/** Masque les barres du système (plein écran immersif) tant que ce composant est affiché. */
@Composable
expect fun ImmersiveMode()
