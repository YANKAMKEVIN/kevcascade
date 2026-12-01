package dev.kevin.kevcascade.domain.progress

import dev.kevin.kevcascade.domain.model.Postcard
import dev.kevin.kevcascade.domain.model.Streak
import kotlin.math.max

/** Règles de la série quotidienne : un jour joué prolonge la série, un jour sauté la remet à un. */
object Streaks {
    private const val MS_PER_DAY = 86_400_000L

    /** Numéro du jour (depuis 1970) d'un instant en millisecondes, décalage horaire compris. */
    fun dayOf(
        epochMs: Long,
        offsetMs: Long = 0,
    ): Long = (epochMs + offsetMs).floorDiv(MS_PER_DAY)

    /** La série après avoir joué le jour [today]. */
    fun touch(
        s: Streak,
        today: Long,
    ): Streak =
        when {
            today <= s.lastDay -> s
            today == s.lastDay + 1 && s.count > 0 -> Streak(today, s.count + 1, max(s.best, s.count + 1))
            else -> Streak(today, 1, max(s.best, 1))
        }

    /** Longueur de la série encore en vie le jour [today] (0 si un jour a été sauté). */
    fun alive(
        s: Streak,
        today: Long,
    ): Int = if (s.count > 0 && today - s.lastDay <= 1) s.count else 0
}

/** Règles de l'album : on garde la plus belle réussite de chaque niveau. */
object Postcards {
    fun best(
        prev: Postcard?,
        next: Postcard,
    ): Postcard =
        when {
            prev == null -> next
            next.stars != prev.stars -> if (next.stars > prev.stars) next else prev
            next.chain > prev.chain -> next
            else -> prev
        }
}
