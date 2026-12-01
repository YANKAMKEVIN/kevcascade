package dev.kevin.kevcascade.domain.usecase

import dev.kevin.kevcascade.domain.model.MetaData
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.Postcard
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.model.Settings
import dev.kevin.kevcascade.domain.progress.Postcards
import dev.kevin.kevcascade.domain.progress.Progression
import dev.kevin.kevcascade.domain.progress.Streaks
import dev.kevin.kevcascade.domain.repository.MetaRepository
import dev.kevin.kevcascade.domain.repository.ProgressRepository
import kotlinx.coroutines.flow.StateFlow

class ObserveProgressUseCase(
    private val repo: ProgressRepository,
) {
    operator fun invoke(): StateFlow<SaveData> = repo.progress
}

/** L'état des écritures, pour prévenir le joueur quand la sauvegarde échoue. */
class ObserveSaveHealthUseCase(
    private val repo: ProgressRepository,
) {
    operator fun invoke(): StateFlow<Boolean> = repo.writeOk
}

/** Garde les pièces posées d'un niveau (brouillon de l'atelier), comme à chaque modification sur le web. */
class SaveDraftUseCase(
    private val repo: ProgressRepository,
) {
    operator fun invoke(
        levelId: String,
        placements: List<Placement>,
    ) = repo.update { it.copy(drafts = it.drafts + (levelId to placements.toList())) }
}

/** Compte un lancer. */
class RecordLaunchUseCase(
    private val repo: ProgressRepository,
) {
    operator fun invoke() = repo.update { it.copy(stats = it.stats.copy(launches = it.stats.launches + 1)) }
}

/** Enregistre une réussite : meilleur résultat du niveau et compteur de victoires. Renvoie les étoiles gagnées. */
class RecordWinUseCase(
    private val repo: ProgressRepository,
) {
    operator fun invoke(
        levelId: String,
        sparks: Int,
        totalSparks: Int,
        pieces: Int,
    ): Int {
        val stars = Progression.starsFor(true, sparks, totalSparks)
        repo.update {
            val record = Progression.mergeRecord(it.levels[levelId], stars, sparks, pieces)
            it.copy(levels = it.levels + (levelId to record), stats = it.stats.copy(wins = it.stats.wins + 1))
        }
        return stars
    }
}

class UpdateSettingsUseCase(
    private val repo: ProgressRepository,
) {
    operator fun invoke(transform: (Settings) -> Settings) = repo.update { it.copy(settings = transform(it.settings)) }
}

class ResetProgressUseCase(
    private val repo: ProgressRepository,
    private val meta: MetaRepository? = null,
) {
    /** Efface la progression, l'album et la série. */
    operator fun invoke() {
        repo.reset()
        meta?.reset()
    }
}

class ObserveMetaUseCase(
    private val meta: MetaRepository,
) {
    operator fun invoke(): StateFlow<MetaData> = meta.meta
}

/** Range la carte postale d'une réussite dans l'album (la plus belle de chaque niveau est gardée). */
class RecordPostcardUseCase(
    private val meta: MetaRepository,
) {
    operator fun invoke(
        levelId: String,
        card: Postcard,
    ) = meta.update { it.copy(postcards = it.postcards + (levelId to Postcards.best(it.postcards[levelId], card))) }
}

/** Compte le jour [today] dans la série quotidienne ; renvoie la longueur de la série. */
class TouchStreakUseCase(
    private val meta: MetaRepository,
) {
    operator fun invoke(today: Long): Int {
        meta.update { it.copy(streak = Streaks.touch(it.streak, today)) }
        return meta.meta.value.streak.count
    }
}
