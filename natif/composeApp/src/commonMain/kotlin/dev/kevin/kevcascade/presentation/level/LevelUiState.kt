package dev.kevin.kevcascade.presentation.level

import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.play.FailReason
import dev.kevin.kevcascade.domain.play.GuideStep
import dev.kevin.kevcascade.domain.play.PlayMode
import dev.kevin.kevcascade.domain.progress.Feat
import dev.kevin.kevcascade.domain.progress.NextReward
import dev.kevin.kevcascade.domain.progress.Praise

/** Une pièce du plateau d'outils et ce qu'il en reste. */
data class TrayPiece(
    val kind: PieceKind,
    val left: Int,
    /** Grisée : stock vide ou réaction en cours. */
    val disabled: Boolean,
)

data class LevelResult(
    val stars: Int,
    val sparks: Int,
    val total: Int,
    /** Maillons de la réaction en chaîne. */
    val chain: Int = 0,
    /** Titre et phrase de félicitation. */
    val praise: Praise = Praise(0, Feat.LANTERN, 0),
    /** L'album du monde qui se remplit (nul dans les aperçus). */
    val reward: NextReward? = null,
    /** Jours joués d'affilée. */
    val streak: Int = 0,
)

data class LevelUiState(
    val id: String,
    /** « 1-3 · La trappe » */
    val title: String,
    val world: WorldId,
    val worldName: String,
    val mode: PlayMode = PlayMode.EDIT,
    val tray: List<TrayPiece> = emptyList(),
    /** Une pièce posée est sélectionnée : outils tourner / retirer. */
    val selection: Boolean = false,
    val hasPieces: Boolean = false,
    val sparks: Int = 0,
    val totalSparks: Int = 0,
    val hint: String? = null,
    val toast: Boolean = false,
    /** Pourquoi la dernière tentative a échoué (texte de la bulle d'échec). */
    val failReason: FailReason? = null,
    /** La dernière tentative a échoué : le bouton propose de relancer. */
    val relaunch: Boolean = false,
    /** Maillons de la réaction en cours. */
    val chain: Int = 0,
    /** Étape du tutoriel guidé (premier niveau, jamais réussi). */
    val guide: GuideStep = GuideStep.NONE,
    /** Change à chaque pose refusée : le plateau d'outils tremble. */
    val refusals: Int = 0,
    val result: LevelResult? = null,
) {
    val showTools: Boolean get() = selection && mode == PlayMode.EDIT
    val showClear: Boolean get() = !selection && hasPieces && mode == PlayMode.EDIT
    val launchEnabled: Boolean get() = mode != PlayMode.DONE

    /** Le compteur de chaîne s'affiche dès le deuxième maillon, tant que la réaction tourne. */
    val showChain: Boolean get() = chain >= 2 && mode != PlayMode.EDIT
}
