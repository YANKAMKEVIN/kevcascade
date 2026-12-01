package dev.kevin.kevcascade.domain.play

import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.Point
import dev.kevin.kevcascade.domain.sim.Actor
import dev.kevin.kevcascade.domain.sim.ActorKind
import dev.kevin.kevcascade.domain.sim.Outcome
import dev.kevin.kevcascade.domain.sim.SimEvent
import dev.kevin.kevcascade.domain.sim.Simulation
import kotlin.math.hypot

/** Début du trajet de Lumi avec les pièces posées : le chemin jusqu'au premier rebond, et où il a lieu. */
class TrajectoryPreview(
    val path: BallPath,
    /** Point du premier rebond, ou nul si Lumi ne touche rien pendant l'aperçu. */
    val bounce: Point?,
) {
    companion object {
        val EMPTY = TrajectoryPreview(BallPath.EMPTY, null)
    }
}

/**
 * Trajectoire fantôme de l'atelier : avant de lancer, le joueur voit où Lumi part et comment elle
 * rebondit sur le premier obstacle. On s'arrête là : la suite de la réaction reste à découvrir.
 * La simulation étant déterministe, l'aperçu est exactement le début de la vraie tentative.
 */
object Trajectory {
    /** Durée maximale de l'aperçu (4 s de simulation). */
    const val MAX_STEPS = 240

    /** Pas montrés après le premier rebond, pour lire la direction du renvoi. */
    const val AFTER_BOUNCE = 16
    private const val SAMPLE = 2
    private const val NEAR_BALL = 0.9
    private const val NEAR_SPRING = 1.4
    private const val MIN_TRAVEL = 0.3

    fun preview(
        level: LevelDef,
        placements: List<Placement>,
    ): TrajectoryPreview {
        val sim = Simulation(level, placements)
        val ball = sim.mainBall() ?: return TrajectoryPreview.EMPTY
        val startX = ball.x
        val startY = ball.y
        val rec = PathRecorder(MAX_STEPS / SAMPLE + 2)
        rec.add(startX, startY)
        sim.launch()
        var bounce: Point? = null
        var left = AFTER_BOUNCE
        var travelled = 0.0
        for (i in 1..MAX_STEPS) {
            val events = sim.step()
            if (ball.gone) break
            travelled = maxOf(travelled, hypot(ball.x - startX, ball.y - startY))
            if (i % SAMPLE == 0) rec.add(ball.x, ball.y)
            if (bounce == null) {
                bounce = firstHit(events, ball)
            } else if (--left <= 0) {
                break
            }
            if (sim.outcome != Outcome.RUNNING) break
        }
        if (travelled < MIN_TRAVEL) return TrajectoryPreview.EMPTY
        return TrajectoryPreview(rec.build(), bounce)
    }

    /** Le premier choc franc de Lumi (ou son premier ressort) parmi les évènements d'un pas. */
    private fun firstHit(
        events: List<SimEvent>,
        ball: Actor,
    ): Point? {
        for (e in events) {
            when (e) {
                is SimEvent.Impact ->
                    if (e.kind == ActorKind.BALL && hypot(e.x - ball.x, e.y - ball.y) < NEAR_BALL) return Point(e.x, e.y)
                is SimEvent.Spring -> if (hypot(e.x - ball.x, e.y - ball.y) < NEAR_SPRING) return Point(e.x, e.y)
                else -> Unit
            }
        }
        return null
    }
}
