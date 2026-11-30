package dev.kevin.kevcascade.presentation.level

import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.play.PlayMode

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
    /** Change à chaque pose refusée : le plateau d'outils tremble. */
    val refusals: Int = 0,
    val result: LevelResult? = null,
) {
    val showTools: Boolean get() = selection && mode == PlayMode.EDIT
    val showClear: Boolean get() = !selection && hasPieces && mode == PlayMode.EDIT
    val launchEnabled: Boolean get() = mode != PlayMode.DONE
}
