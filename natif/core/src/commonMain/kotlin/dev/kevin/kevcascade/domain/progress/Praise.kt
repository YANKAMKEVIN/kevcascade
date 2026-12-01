package dev.kevin.kevcascade.domain.progress

import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.model.WorldId

/** Ce que la fenêtre de victoire félicite, du plus rare au plus courant. */
enum class Feat {
    /** Trois étoiles au premier lancer. */
    FIRST_TRY,

    /** Toutes les étincelles ramassées. */
    ALL_SPARKS,

    /** Une longue réaction en chaîne. */
    BIG_CHAIN,

    /** Il reste des étincelles à attraper. */
    MISSED_SPARKS,

    /** La lanterne est allumée, sans plus. */
    LANTERN,
}

/** Félicitation d'une réussite : un titre parmi [Praises.TITLES] et une phrase qui nomme la performance. */
data class Praise(
    /** Indice du titre (0 à [Praises.TITLES] - 1). */
    val title: Int,
    val feat: Feat,
    /** Nombre cité par la phrase (étincelles, maillons...). */
    val value: Int,
)

/** Une réussite, telle que la fenêtre de victoire la raconte. */
data class Performance(
    val stars: Int,
    val sparks: Int,
    val totalSparks: Int,
    val chain: Int,
    val attempts: Int,
)

/**
 * Choix des félicitations. Huit titres : quatre pour trois étoiles, deux pour deux, deux pour une ;
 * le titre change d'un niveau et d'un essai à l'autre, pour ne jamais lire deux fois de suite le même.
 */
object Praises {
    const val TITLES = 8

    /** Longueur de chaîne à partir de laquelle on la félicite. */
    const val BIG_CHAIN = 5
    private const val THREE_STAR_TITLES = 4
    private const val TWO_STAR_FIRST = 4
    private const val ONE_STAR_FIRST = 6
    private const val PAIR = 2
    private const val MAX_STARS = 3

    fun of(
        levelIndex: Int,
        p: Performance,
    ): Praise {
        val turn = (levelIndex + p.attempts).coerceAtLeast(0)
        val title =
            when {
                p.stars >= MAX_STARS -> turn % THREE_STAR_TITLES
                p.stars == 2 -> TWO_STAR_FIRST + turn % PAIR
                else -> ONE_STAR_FIRST + turn % PAIR
            }
        val missed = p.totalSparks - p.sparks
        return when {
            p.stars >= MAX_STARS && p.attempts <= 1 -> Praise(title, Feat.FIRST_TRY, p.chain)
            p.chain >= BIG_CHAIN && (p.stars >= MAX_STARS || missed <= 0) -> Praise(title, Feat.BIG_CHAIN, p.chain)
            p.stars >= MAX_STARS && p.totalSparks > 0 -> Praise(title, Feat.ALL_SPARKS, p.totalSparks)
            missed > 0 -> Praise(title, Feat.MISSED_SPARKS, missed)
            else -> Praise(title, Feat.LANTERN, p.chain)
        }
    }
}

/** La prochaine récompense, montrée au moment de la victoire : l'album du monde qui se remplit. */
data class NextReward(
    val world: WorldId,
    /** Cartes postales du monde déjà gagnées, sur [total]. */
    val done: Int,
    val total: Int,
    /** Monde qui s'ouvre quand celui-ci est fini (nul pour le dernier). */
    val next: WorldId?,
) {
    val left: Int get() = total - done
    val complete: Boolean get() = done >= total
}

object Rewards {
    /** Récompense visée après une réussite sur le niveau [levelId], d'après la progression [save]. */
    fun after(
        save: SaveData,
        levelId: String,
    ): NextReward {
        val level = Levels.byId(levelId) ?: Levels.all.first()
        val inWorld = Levels.of(level.world)
        val done = inWorld.count { save.levels[it.id]?.solved == true }
        val next = WorldId.entries.getOrNull(level.world.ordinal + 1)
        return NextReward(level.world, done, inWorld.size, next)
    }
}
