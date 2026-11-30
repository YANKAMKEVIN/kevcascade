package dev.kevin.kevcascade.domain.model

/** Largeur et hauteur du plateau (m). Repère : x vers la droite, y vers le bas, angles en degrés sens horaire. */
const val WORLD_W = 10.0
const val WORLD_H = 16.0

/** Pièces que le joueur peut poser. L'ordre est celui de l'inventaire. */
enum class PieceKind(
    val code: String,
) {
    PLANK("plank"),
    SPRING("spring"),
    FAN("fan"),
    ;

    companion object {
        fun fromCode(code: String?): PieceKind? = entries.firstOrNull { it.code == code }
    }
}

/** Les trois mondes de la campagne. */
enum class WorldId(
    val code: String,
) {
    ETABLI("etabli"),
    JARDIN("jardin"),
    TOITS("toits"),
    ;

    companion object {
        fun fromCode(code: String): WorldId = entries.first { it.code == code }
    }
}

/** Une pièce posée : son type, son centre (sur la grille) et son angle (multiple de 15°). */
data class Placement(
    val kind: PieceKind,
    val x: Double,
    val y: Double,
    val angle: Double,
)

/** Zone rectangulaire où le joueur peut poser des pièces. */
data class Zone(
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
)

data class LevelDef(
    val id: String,
    val world: WorldId,
    val name: String,
    /** Petite phrase d'aide affichée au début (tutoriel). */
    val hint: String?,
    val entities: List<EntityDef>,
    val zones: List<Zone>,
    val inventory: Map<PieceKind, Int>,
    /** Solution de référence, vérifiée par les tests et la partie automatisée. */
    val solution: List<Placement>,
) {
    fun stock(kind: PieceKind): Int = inventory[kind] ?: 0
}

data class WorldInfo(
    val id: WorldId,
    val name: String,
    val subtitle: String,
)
