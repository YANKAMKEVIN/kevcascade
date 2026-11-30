package dev.kevin.kevcascade.domain.model

/** Ce qui compose un niveau, comme `EntityDef` du jeu web (mêmes champs, mêmes valeurs par défaut). */
sealed interface EntityDef {
    val id: String?
    val x: Double
    val y: Double

    /** Angle en degrés, 0 si l'entité n'en a pas. */
    val angleOrZero: Double get() = 0.0

    data class Wall(
        override val x: Double,
        override val y: Double,
        val w: Double,
        val h: Double,
        val angle: Double? = null,
        override val id: String? = null,
    ) : EntityDef {
        override val angleOrZero get() = angle ?: 0.0
    }

    data class Ball(
        override val x: Double,
        override val y: Double,
        /** La bille reste suspendue jusqu'à ce déclencheur. */
        val heldBy: String? = null,
        /** Bille principale (Lumi). Par défaut la première bille libre. */
        val main: Boolean = false,
        override val id: String? = null,
    ) : EntityDef

    /** (x, y) est le centre de la base du domino. */
    data class Domino(
        override val x: Double,
        override val y: Double,
        val angle: Double? = null,
        override val id: String? = null,
    ) : EntityDef {
        override val angleOrZero get() = angle ?: 0.0
    }

    data class Crate(
        override val x: Double,
        override val y: Double,
        val size: Double? = null,
        override val id: String? = null,
    ) : EntityDef

    data class Weight(
        override val x: Double,
        override val y: Double,
        val heldBy: String? = null,
        override val id: String? = null,
    ) : EntityDef

    /** (x, y) est le pivot. */
    data class Seesaw(
        override val x: Double,
        override val y: Double,
        val length: Double,
        val angle: Double? = null,
        override val id: String? = null,
    ) : EntityDef {
        override val angleOrZero get() = angle ?: 0.0
    }

    data class Spring(
        override val x: Double,
        override val y: Double,
        val angle: Double? = null,
        override val id: String? = null,
    ) : EntityDef {
        override val angleOrZero get() = angle ?: 0.0
    }

    data class Fan(
        override val x: Double,
        override val y: Double,
        val angle: Double? = null,
        /** Éteint jusqu'à ce déclencheur. */
        val heldBy: String? = null,
        override val id: String? = null,
    ) : EntityDef {
        override val angleOrZero get() = angle ?: 0.0
    }

    data class Button(
        override val id: String,
        override val x: Double,
        override val y: Double,
        val angle: Double? = null,
    ) : EntityDef {
        override val angleOrZero get() = angle ?: 0.0
    }

    data class Gate(
        override val x: Double,
        override val y: Double,
        val w: Double,
        val h: Double,
        /** Déclencheur qui ouvre la porte. */
        val heldBy: String,
        override val id: String? = null,
    ) : EntityDef

    data class Firecracker(
        override val id: String,
        override val x: Double,
        override val y: Double,
        /** Explose aussi quand ce déclencheur s'active. */
        val heldBy: String? = null,
    ) : EntityDef

    data class Goal(
        override val x: Double,
        override val y: Double,
        override val id: String? = null,
    ) : EntityDef

    data class Spark(
        override val x: Double,
        override val y: Double,
        override val id: String? = null,
    ) : EntityDef
}
