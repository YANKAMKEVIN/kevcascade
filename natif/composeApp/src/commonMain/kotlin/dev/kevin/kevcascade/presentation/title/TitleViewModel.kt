package dev.kevin.kevcascade.presentation.title

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.kevin.kevcascade.domain.model.MetaData
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.progress.Progression
import dev.kevin.kevcascade.domain.progress.Streaks
import dev.kevin.kevcascade.domain.usecase.ObserveMetaUseCase
import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevcascade.presentation.DayClock
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class TitleUiState(
    /** Au moins un niveau réussi : le bouton principal devient « Continuer ». */
    val started: Boolean = false,
    val stars: Int = 0,
    val maxStars: Int = 0,
    val settingsOpen: Boolean = false,
    /** Jours joués d'affilée (0 : pas de série en cours). */
    val streak: Int = 0,
    /** Cartes postales gagnées. */
    val postcards: Int = 0,
)

class TitleViewModel(
    private val observeProgress: ObserveProgressUseCase,
    private val navigator: AppNavigator,
    observeMeta: ObserveMetaUseCase? = null,
    private val clock: DayClock = DayClock { 0 },
) : ViewModel() {
    private val settingsOpen = MutableStateFlow(false)
    private val meta: StateFlow<MetaData> = observeMeta?.invoke() ?: MutableStateFlow(MetaData())

    val state: StateFlow<TitleUiState> =
        combine(observeProgress(), settingsOpen, meta) { save, open, m -> stateOf(save, open, m) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, stateOf(observeProgress().value, false, meta.value))

    private fun stateOf(
        save: SaveData,
        open: Boolean,
        meta: MetaData,
    ): TitleUiState {
        val t = Progression.totalStars(save)
        return TitleUiState(
            started = save.levels.isNotEmpty(),
            stars = t.got,
            maxStars = t.max,
            settingsOpen = open,
            streak = Streaks.alive(meta.streak, clock.today()),
            postcards = save.levels.values.count { it.solved },
        )
    }

    /** « Jouer » / « Continuer » : premier niveau débloqué et non résolu. */
    fun play() = navigator.openLevel(Progression.continueLevelId(observeProgress().value))

    fun openMap() = navigator.openMap()

    fun openAlbum() = navigator.openAlbum()

    fun openSettings() {
        settingsOpen.value = true
    }

    fun closeSettings() {
        settingsOpen.value = false
    }
}
