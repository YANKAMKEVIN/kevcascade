package dev.kevin.kevcascade.presentation.album

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.MetaData
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.usecase.ObserveMetaUseCase
import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Une case de l'album : la carte postale d'un niveau réussi, ou son emplacement encore vide. */
data class AlbumCard(
    val id: String,
    /** Numéro affiché (« 3 » pour « 1-3 »). */
    val number: String,
    val name: String,
    /** Pièces de la réussite gardée, de quoi rejouer la scène finale ; nul tant que le niveau n'est pas réussi. */
    val placements: List<Placement>?,
    val stars: Int,
    /** Maillons de la réaction gardée (0 : inconnu, réussite d'avant l'album). */
    val chain: Int,
) {
    val won: Boolean get() = placements != null
}

data class AlbumPage(
    val world: WorldId,
    val name: String,
    val cards: List<AlbumCard>,
) {
    val got: Int get() = cards.count { it.won }
    val complete: Boolean get() = got == cards.size
}

data class AlbumUiState(
    val got: Int = 0,
    val total: Int = 0,
    val pages: List<AlbumPage> = emptyList(),
)

/** L'album : une page par monde, une carte postale par niveau réussi. */
class AlbumViewModel(
    observeProgress: ObserveProgressUseCase,
    observeMeta: ObserveMetaUseCase,
    private val navigator: AppNavigator,
) : ViewModel() {
    val state: StateFlow<AlbumUiState> =
        combine(observeProgress(), observeMeta(), ::stateOf)
            .stateIn(viewModelScope, SharingStarted.Eagerly, stateOf(observeProgress().value, observeMeta().value))

    /** Toucher une carte gagnée rouvre son niveau. */
    fun open(card: AlbumCard) {
        if (card.won) navigator.openLevel(card.id)
    }

    fun back() = navigator.back()

    companion object {
        fun stateOf(
            save: SaveData,
            meta: MetaData,
        ): AlbumUiState {
            val pages =
                Levels.worlds.map { w ->
                    AlbumPage(
                        world = w.id,
                        name = w.name,
                        cards =
                            Levels.of(w.id).map { l ->
                                val record = save.levels[l.id]?.takeIf { it.solved }
                                val card = meta.postcards[l.id]
                                AlbumCard(
                                    id = l.id,
                                    number = l.id.split('-').getOrNull(1) ?: l.id,
                                    name = l.name,
                                    // Réussite d'avant l'album : la carte montre la scène de la solution de référence.
                                    placements = if (record == null) null else card?.placements ?: l.solution,
                                    stars = record?.stars ?: 0,
                                    chain = if (record == null) 0 else card?.chain ?: 0,
                                )
                            },
                    )
                }
            return AlbumUiState(pages.sumOf { it.got }, pages.sumOf { it.cards.size }, pages)
        }
    }
}
