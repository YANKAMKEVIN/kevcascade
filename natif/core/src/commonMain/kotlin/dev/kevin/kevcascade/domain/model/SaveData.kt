package dev.kevin.kevcascade.domain.model

/** Meilleur résultat obtenu sur un niveau. */
data class LevelRecord(
    val solved: Boolean,
    val stars: Int,
    val sparks: Int,
    /** Nombre de pièces de la meilleure réussite. */
    val pieces: Int,
)

data class Settings(
    val sfx: Boolean = true,
    val music: Boolean = true,
    val haptics: Boolean = true,
)

data class Stats(
    val launches: Long = 0,
    val wins: Long = 0,
)

/**
 * Toute la progression du joueur, au même format que la sauvegarde web (version 2).
 * Les tables gardent l'ordre d'insertion : la sauvegarde écrite est identique, caractère pour caractère.
 */
data class SaveData(
    val levels: Map<String, LevelRecord> = emptyMap(),
    /** Pièces posées mais pas encore réussies, par niveau (brouillons de l'atelier). */
    val drafts: Map<String, List<Placement>> = emptyMap(),
    val settings: Settings = Settings(),
    val stats: Stats = Stats(),
) {
    companion object {
        const val VERSION = 2
    }
}
