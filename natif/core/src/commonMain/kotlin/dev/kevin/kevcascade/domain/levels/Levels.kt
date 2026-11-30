package dev.kevin.kevcascade.domain.levels

import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.model.WorldInfo

/** La campagne : 24 niveaux répartis en trois mondes, dans l'ordre de déblocage. */
object Levels {
    val all: List<LevelDef> = EtabliLevels.levels + JardinLevels.levels + ToitsLevels.levels

    val worlds: List<WorldInfo> =
        listOf(
            WorldInfo(WorldId.ETABLI, "L'Établi", "Planches, dominos et trappes"),
            WorldInfo(WorldId.JARDIN, "Le Jardin d'horlogerie", "Ressorts et ventilateurs"),
            WorldInfo(WorldId.TOITS, "Les Toits de lune", "Pétards et grandes cascades"),
        )

    private val byId = all.associateBy { it.id }

    fun byId(id: String): LevelDef? = byId[id]

    fun of(world: WorldId): List<LevelDef> = all.filter { it.world == world }

    fun indexOf(id: String): Int = all.indexOfFirst { it.id == id }
}
