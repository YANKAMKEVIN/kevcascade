package dev.kevin.kevcascade.presentation.title

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.progress.Progression
import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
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
)

class TitleViewModel(
    private val observeProgress: ObserveProgressUseCase,
    private val navigator: AppNavigator,
) : ViewModel() {
    private val settingsOpen = MutableStateFlow(false)

    val state: StateFlow<TitleUiState> =
        combine(observeProgress(), settingsOpen) { save, open -> stateOf(save, open) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, stateOf(observeProgress().value, false))

    private fun stateOf(
        save: SaveData,
        open: Boolean,
    ): TitleUiState {
        val t = Progression.totalStars(save)
        return TitleUiState(save.levels.isNotEmpty(), t.got, t.max, open)
    }

    /** « Jouer » / « Continuer » : premier niveau débloqué et non résolu. */
    fun play() = navigator.openLevel(Progression.continueLevelId(observeProgress().value))

    fun openMap() = navigator.openMap()

    fun openSettings() {
        settingsOpen.value = true
    }

    fun closeSettings() {
        settingsOpen.value = false
    }
}
