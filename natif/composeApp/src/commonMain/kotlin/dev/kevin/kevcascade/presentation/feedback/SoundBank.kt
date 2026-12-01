package dev.kevin.kevcascade.presentation.feedback

import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.play.UiCue
import dev.kevin.kevcascade.domain.sim.ActorKind
import dev.kevin.kevcascade.domain.sim.SimEvent

/**
 * Noms des sons rendus par `natif/outils/sons.ts` (fichiers `files/sons/<nom>.wav`).
 * Les sons qui suivent la gamme du monde existent en une variante par monde.
 */
object SoundBank {
    /** Variantes de domino et d'étincelle rendues (voir `DOMINO_VARIANTS` et `SPARK_VARIANTS` du script). */
    const val DOMINO_VARIANTS = 10
    const val SPARK_VARIANTS = 3

    private val UI_SOUNDS = listOf("tap", "place", "rotate", "remove", "error")
    private val PLAIN = listOf("choc_bois", "choc_dur", "bouton", "porte", "explosion", "ressort", "perdu")

    fun ui(
        cue: UiCue,
        world: WorldId,
    ): String =
        when (cue) {
            UiCue.TAP -> "ui_tap"
            UiCue.PLACE -> "ui_place"
            UiCue.ROTATE -> "ui_rotate"
            UiCue.REMOVE -> "ui_remove"
            UiCue.ERROR -> "ui_error"
            UiCue.LAUNCH -> "ui_launch_${world.code}"
        }

    /** Note du [count]-ième maillon d'une chaîne : la gamme des dominos, un cran plus haut à chaque maillon. */
    fun link(
        count: Int,
        world: WorldId,
    ): String = "domino_${world.code}_${(count - 1).coerceIn(0, DOMINO_VARIANTS - 1)}"

    fun music(world: WorldId): String = "musique_${world.code}"

    /** Son d'un évènement de simulation, ou null s'il est muet. */
    fun event(
        e: SimEvent,
        world: WorldId,
    ): String? =
        when (e) {
            is SimEvent.Impact -> if (e.other == ActorKind.WALL || e.other == ActorKind.PLANK) "choc_bois" else "choc_dur"
            is SimEvent.Domino -> "domino_${world.code}_${e.index.coerceIn(0, DOMINO_VARIANTS - 1)}"
            is SimEvent.Button -> "bouton"
            is SimEvent.Gate -> "porte"
            is SimEvent.Release -> "liberation_${world.code}"
            is SimEvent.Explode -> "explosion"
            is SimEvent.Spring -> "ressort"
            is SimEvent.Spark -> "etincelle_${world.code}_${e.count.coerceIn(1, SPARK_VARIANTS)}"
            is SimEvent.Goal -> "lanterne_${world.code}"
            is SimEvent.Lost -> "perdu"
            else -> null
        }

    /** Tous les sons à charger au démarrage. */
    val ALL: List<String> =
        buildList {
            UI_SOUNDS.forEach { add("ui_$it") }
            addAll(PLAIN)
            for (w in WorldId.entries) {
                add("ui_launch_${w.code}")
                add("liberation_${w.code}")
                add("lanterne_${w.code}")
                for (k in 0 until DOMINO_VARIANTS) add("domino_${w.code}_$k")
                for (k in 1..SPARK_VARIANTS) add("etincelle_${w.code}_$k")
                add(music(w))
            }
        }
}
