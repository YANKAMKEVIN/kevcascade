package dev.kevin.kevcascade.presentation.feedback

import dev.kevin.kevcascade.domain.model.Settings
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.play.HapticCue
import dev.kevin.kevcascade.domain.play.UiCue
import dev.kevin.kevcascade.domain.sim.SimEvent
import dev.kevin.kit.ui.Haptics
import dev.kevin.kit.ui.SoundPlayer
import kotlin.math.min

private const val IMPACT_GAP_MS = 40L
private const val IMPACT_MAX = 0.5
private const val IMPACT_SPEED = 18.0
private const val EXPLODE_STRENGTH = 0.8f
private const val LINK_VOLUME = 0.45f

/**
 * Sons et vibrations du jeu, mêmes règles que `Sfx` du web : réglages respectés, chocs limités à un
 * toutes les 40 ms et d'autant plus forts que la bille va vite. La musique suit le monde du dernier niveau ouvert.
 */
class GameFeedback(
    private val sounds: SoundPlayer,
    private val haptics: Haptics,
    private val settings: () -> Settings,
    private val clockMs: () -> Long,
) {
    /** Monde dont la gamme colore les sons et la musique (le dernier niveau ouvert, l'Établi au départ). */
    var world: WorldId = WorldId.ETABLI
        private set

    private var lastImpact = Long.MIN_VALUE / 2

    fun enterWorld(w: WorldId) {
        if (w == world) return
        world = w
        music()
    }

    fun ui(cue: UiCue) {
        if (settings().sfx) sounds.play(SoundBank.ui(cue, world), 1f)
    }

    fun events(events: List<SimEvent>) {
        if (!settings().sfx) return
        for (e in events) {
            val name = SoundBank.event(e, world) ?: continue
            var volume = 1f
            if (e is SimEvent.Impact) {
                val now = clockMs()
                if (now - lastImpact < IMPACT_GAP_MS) continue
                lastImpact = now
                volume = (min(IMPACT_MAX, e.speed / IMPACT_SPEED) / IMPACT_MAX).toFloat()
            }
            sounds.play(name, volume)
        }
    }

    /**
     * Un maillon de plus dans la réaction : un léger tic sous le doigt et, si [note], la note suivante de la
     * gamme du monde. Le son monte d'un cran à chaque maillon, jusqu'en haut de la gamme.
     */
    fun link(
        count: Int,
        note: Boolean,
    ) {
        val s = settings()
        if (s.haptics) haptics.tick()
        if (s.sfx && note) sounds.play(SoundBank.link(count, world), LINK_VOLUME)
    }

    fun haptic(cue: HapticCue) {
        if (!settings().haptics) return
        when (cue) {
            HapticCue.PLACE -> haptics.click()
            HapticCue.EXPLODE -> haptics.thud(EXPLODE_STRENGTH)
            HapticCue.GOAL -> haptics.success()
        }
    }

    /** Applique le réglage de la musique (boucle du monde courant, ou silence). */
    fun music() {
        if (settings().music) sounds.loop(SoundBank.music(world), 1f) else sounds.stopLoop()
    }

    fun suspend(background: Boolean) = sounds.suspendAll(background)
}
