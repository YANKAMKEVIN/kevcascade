package dev.kevin.kevcascade.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.kevin.kevcascade.domain.model.Settings
import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevcascade.domain.usecase.ResetProgressUseCase
import dev.kevin.kevcascade.domain.usecase.UpdateSettingsUseCase
import dev.kevin.kevcascade.presentation.AppConfig
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SettingsUiState(
    val settings: Settings = Settings(),
    /** Premier toucher sur « Effacer la progression » : le second confirme. */
    val resetArmed: Boolean = false,
    val version: String = "",
)

enum class SettingKey { SFX, MUSIC, HAPTICS }

class SettingsViewModel(
    observeProgress: ObserveProgressUseCase,
    private val updateSettings: UpdateSettingsUseCase,
    private val resetProgress: ResetProgressUseCase,
    private val navigator: AppNavigator,
    config: AppConfig,
) : ViewModel() {
    private val armed = MutableStateFlow(false)

    val state: StateFlow<SettingsUiState> =
        combine(observeProgress(), armed) { save, a -> SettingsUiState(save.settings, a, config.version) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState(observeProgress().value.settings, false, config.version))

    fun set(
        key: SettingKey,
        on: Boolean,
    ) = updateSettings {
        when (key) {
            SettingKey.SFX -> it.copy(sfx = on)
            SettingKey.MUSIC -> it.copy(music = on)
            SettingKey.HAPTICS -> it.copy(haptics = on)
        }
    }

    /** Deux touchers : le premier arme, le second efface tout et revient au titre. Renvoie vrai si c'est effacé. */
    fun reset(): Boolean {
        if (!armed.value) {
            armed.value = true
            return false
        }
        armed.value = false
        resetProgress()
        navigator.home()
        return true
    }

    fun disarm() {
        armed.value = false
    }
}
