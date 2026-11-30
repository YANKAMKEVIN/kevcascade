package dev.kevin.kevcascade.domain.progress

import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.LevelRecord
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.model.WorldId
import kotlin.math.max
import kotlin.math.min

data class StarCount(
    val got: Int,
    val max: Int,
)

/** Étoiles, records et déblocage des niveaux (mêmes règles que le jeu web). */
object Progression {
    /** Une étoile pour la lanterne, puis les étincelles font le reste. */
    fun starsFor(
        won: Boolean,
        sparks: Int,
        total: Int,
    ): Int =
        when {
            !won -> 0
            total <= 0 -> 3
            sparks >= total -> 3
            sparks * 2 >= total -> 2
            else -> 1
        }

    /** Fusionne un nouveau résultat avec le meilleur enregistré. */
    fun mergeRecord(
        prev: LevelRecord?,
        stars: Int,
        sparks: Int,
        pieces: Int,
    ): LevelRecord {
        if (prev == null || !prev.solved) return LevelRecord(true, stars, sparks, pieces)
        return LevelRecord(
            solved = true,
            stars = max(prev.stars, stars),
            sparks = max(prev.sparks, sparks),
            pieces = if (prev.pieces == 0) pieces else min(prev.pieces, pieces),
        )
    }

    /** Déblocage linéaire : un niveau s'ouvre quand le précédent est réussi. */
    fun isUnlocked(
        save: SaveData,
        levelId: String,
    ): Boolean {
        val i = Levels.indexOf(levelId)
        if (i <= 0) return i == 0
        return save.levels[Levels.all[i - 1].id]?.solved == true
    }

    fun nextLevelId(levelId: String): String? {
        val i = Levels.indexOf(levelId)
        return if (i >= 0) Levels.all.getOrNull(i + 1)?.id else null
    }

    fun totalStars(
        save: SaveData,
        world: WorldId? = null,
    ): StarCount {
        val ls = Levels.all.filter { world == null || it.world == world }
        return StarCount(ls.sumOf { save.levels[it.id]?.stars ?: 0 }, ls.size * 3)
    }

    /** Premier niveau débloqué et non résolu (bouton « Continuer »), sinon le dernier. */
    fun continueLevelId(save: SaveData): String {
        val first = Levels.all.firstOrNull { save.levels[it.id]?.solved != true && isUnlocked(save, it.id) }
        return (first ?: Levels.all.last()).id
    }
}
