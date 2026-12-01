package dev.kevin.kevcascade.presentation.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.progress.Progression
import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class LevelCell(
    val id: String,
    /** Numéro affiché dans la case (« 3 » pour « 1-3 »). */
    val number: String,
    val name: String,
    val stars: Int,
    val unlocked: Boolean,
    /** Niveau à jouer ensuite (case qui pulse). */
    val current: Boolean,
)

data class WorldSection(
    val world: WorldId,
    val name: String,
    val subtitle: String,
    val levels: List<LevelCell>,
)

data class MapUiState(
    val stars: Int = 0,
    val maxStars: Int = 0,
    val worlds: List<WorldSection> = emptyList(),
)

class MapViewModel(
    observeProgress: ObserveProgressUseCase,
    private val navigator: AppNavigator,
) : ViewModel() {
    val state: StateFlow<MapUiState> =
        observeProgress()
            .map(::stateOf)
            .stateIn(viewModelScope, SharingStarted.Eagerly, stateOf(observeProgress().value))

    fun open(cell: LevelCell) {
        if (cell.unlocked) navigator.openLevel(cell.id)
    }

    fun back() = navigator.back()

    fun openAlbum() = navigator.openAlbum()

    companion object {
        fun stateOf(save: SaveData): MapUiState {
            val cur = Progression.continueLevelId(save)
            val t = Progression.totalStars(save)
            val worlds =
                Levels.worlds.map { w ->
                    WorldSection(
                        world = w.id,
                        name = w.name,
                        subtitle = w.subtitle,
                        levels =
                            Levels.all.filter { it.world == w.id }.map { l ->
                                LevelCell(
                                    id = l.id,
                                    number = l.id.split('-').getOrNull(1) ?: l.id,
                                    name = l.name,
                                    stars = save.levels[l.id]?.stars ?: 0,
                                    unlocked = Progression.isUnlocked(save, l.id),
                                    current = l.id == cur,
                                )
                            },
                    )
                }
            return MapUiState(t.got, t.max, worlds)
        }
    }
}
