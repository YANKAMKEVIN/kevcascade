package dev.kevin.kevcascade.domain.play

import dev.kevin.kevcascade.domain.model.Point
import dev.kevin.kevcascade.domain.sim.SimEvent

/** Pourquoi une tentative a échoué : c'est ce que la bulle d'échec explique au joueur. */
enum class FailReason {
    /** Lumi est sortie du diorama. */
    FELL,

    /** Plus rien ne bouge et la lanterne est restée éteinte. */
    STOPPED,

    /** La réaction a duré trop longtemps. */
    TIMEOUT,
}

/** Étape du tutoriel guidé du premier niveau. */
enum class GuideStep { NONE, DRAG, LAUNCH }

/**
 * Maillons d'une réaction en chaîne : chaque domino tombé, bouton enfoncé, trappe ouverte, objet lâché,
 * pétard, ressort, étincelle et la lanterne comptent pour un. Les simples chocs ne comptent pas.
 */
object Chain {
    /** Où s'est produit le maillon [e], ou nul si l'évènement n'en est pas un. */
    fun linkAt(e: SimEvent): Point? =
        when (e) {
            is SimEvent.Domino -> Point(e.x, e.y)
            is SimEvent.Button -> Point(e.x, e.y)
            is SimEvent.Gate -> Point(e.x, e.y)
            is SimEvent.Release -> Point(e.x, e.y)
            is SimEvent.Explode -> Point(e.x, e.y)
            is SimEvent.Spring -> Point(e.x, e.y)
            is SimEvent.Spark -> Point(e.x, e.y)
            is SimEvent.Goal -> Point(e.x, e.y)
            else -> null
        }
}
