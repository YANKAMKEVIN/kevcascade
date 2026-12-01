package dev.kevin.kevcascade.domain.model

/** Carte postale d'un niveau réussi : les pièces de la plus belle réussite, de quoi rejouer la scène finale. */
data class Postcard(
    val placements: List<Placement>,
    /** Maillons de la réaction en chaîne. */
    val chain: Int,
    val stars: Int,
)

/** Série de jours joués d'affilée. Les jours sont comptés depuis le 1er janvier 1970. */
data class Streak(
    /** Dernier jour où une réaction a été lancée (-1 : jamais). */
    val lastDay: Long = -1,
    val count: Int = 0,
    val best: Int = 0,
)

/**
 * Ce que la version native garde en plus de la progression commune au jeu web : l'album de cartes postales
 * et la série quotidienne. Sauvegardé à part, pour que la progression reste lisible par le jeu web.
 */
data class MetaData(
    val postcards: Map<String, Postcard> = emptyMap(),
    val streak: Streak = Streak(),
) {
    companion object {
        const val VERSION = 1
    }
}
