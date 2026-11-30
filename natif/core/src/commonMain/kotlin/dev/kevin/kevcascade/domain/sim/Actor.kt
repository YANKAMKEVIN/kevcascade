package dev.kevin.kevcascade.domain.sim

import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kit.physics.Body

/** Nature d'un acteur : une entité du niveau ou une pièce posée. */
enum class ActorKind(
    val code: String,
) {
    WALL("wall"),
    BALL("ball"),
    DOMINO("domino"),
    CRATE("crate"),
    WEIGHT("weight"),
    SEESAW("seesaw"),
    SPRING("spring"),
    FAN("fan"),
    BUTTON("button"),
    GATE("gate"),
    FIRECRACKER("firecracker"),
    GOAL("goal"),
    SPARK("spark"),
    PLANK("plank"),
    ;

    companion object {
        fun of(kind: PieceKind): ActorKind =
            when (kind) {
                PieceKind.PLANK -> PLANK
                PieceKind.SPRING -> SPRING
                PieceKind.FAN -> FAN
            }
    }
}

/** Ce que voit le rendu : un objet du niveau dans son état courant. */
@Suppress("LongParameterList")
class Actor internal constructor(
    val uid: Int,
    val kind: ActorKind,
    val id: String?,
    /** Vient-il de l'inventaire du joueur ? */
    val placed: Boolean,
    val w: Double,
    val h: Double,
    val r: Double,
    x: Double,
    y: Double,
    angle: Double,
    internal var body: Body?,
    heldBy: String?,
    on: Boolean,
    /** Bascule : pivot fixe. */
    val pivotX: Double? = null,
    val pivotY: Double? = null,
) {
    var x: Double = x
        internal set
    var y: Double = y
        internal set

    /** Angle en degrés, sens horaire. */
    var angle: Double = angle
        internal set

    /** Déclencheur attendu (bille suspendue, porte, ventilateur éteint...). */
    var heldBy: String? = heldBy
        internal set

    /** Bouton enfoncé, porte ouverte, pétard explosé, étincelle ramassée, lanterne allumée, ventilateur actif. */
    var on: Boolean = on
        internal set

    /** Objet retiré du monde (bille sortie, étincelle ramassée, pétard explosé). */
    var gone: Boolean = false
        internal set

    /** Bille principale (Lumi). */
    var main: Boolean = false
        internal set

    /** L'acteur a-t-il encore un corps dans le monde physique ? */
    val inWorld: Boolean get() = body != null

    /** L'objet bouge-t-il librement (corps dynamique) ? */
    val isDynamic: Boolean get() = body?.isDynamic() ?: false
}

/** Ce qui arrive pendant une tentative (sons, particules, vibrations). */
sealed interface SimEvent {
    data object Launch : SimEvent

    data class Impact(
        val x: Double,
        val y: Double,
        val speed: Double,
        val kind: ActorKind,
        val other: ActorKind,
    ) : SimEvent

    data class Domino(
        val x: Double,
        val y: Double,
        val index: Int,
    ) : SimEvent

    data class Button(
        val x: Double,
        val y: Double,
        val id: String,
    ) : SimEvent

    data class Trigger(
        val id: String,
    ) : SimEvent

    data class Gate(
        val x: Double,
        val y: Double,
    ) : SimEvent

    data class Release(
        val x: Double,
        val y: Double,
    ) : SimEvent

    data class Explode(
        val x: Double,
        val y: Double,
    ) : SimEvent

    data class Spring(
        val x: Double,
        val y: Double,
    ) : SimEvent

    data class Spark(
        val x: Double,
        val y: Double,
        val count: Int,
    ) : SimEvent

    data class Goal(
        val x: Double,
        val y: Double,
    ) : SimEvent

    data class Lost(
        val x: Double,
        val y: Double,
    ) : SimEvent
}

enum class Outcome { RUNNING, WON, FAILED }
