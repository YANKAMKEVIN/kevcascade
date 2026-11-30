package dev.kevin.kevcascade.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kevin.kevcascade.presentation.settings.SettingKey
import dev.kevin.kevcascade.presentation.settings.SettingsUiState
import dev.kevin.kevcascade.presentation.settings.SettingsViewModel
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.settings_close
import dev.kevin.kevcascade.resources.settings_haptics
import dev.kevin.kevcascade.resources.settings_music
import dev.kevin.kevcascade.resources.settings_reset
import dev.kevin.kevcascade.resources.settings_reset_confirm
import dev.kevin.kevcascade.resources.settings_sfx
import dev.kevin.kevcascade.resources.settings_title
import dev.kevin.kevcascade.resources.settings_version
import dev.kevin.kevcascade.ui.components.ButtonStyle
import dev.kevin.kevcascade.ui.components.KevButton
import dev.kevin.kevcascade.ui.components.ModalCard
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.KevTheme
import dev.kevin.kevcascade.ui.theme.Pal
import dev.kevin.kit.ui.PlatformBackHandler
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsDialog(
    onClose: () -> Unit,
    vm: SettingsViewModel = koinViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    PlatformBackHandler(enabled = true, onBack = onClose)
    SettingsContent(
        state,
        onToggle = vm::set,
        onReset = { if (vm.reset()) onClose() },
        onClose = {
            vm.disarm()
            onClose()
        },
    )
}

/** Fenêtre des réglages du web : trois interrupteurs, effacement en deux touchers, « Fermer ». */
@Composable
fun SettingsContent(
    state: SettingsUiState,
    onToggle: (SettingKey, Boolean) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
) {
    BoxWithConstraints {
        val compact = maxHeight < 560.dp && maxWidth > maxHeight
        ModalCard(
            onDismiss = onClose,
            compact = compact,
            maxWidth = if (compact) 520.dp else 380.dp,
            modifier = Modifier.testTag("settings-dialog"),
        ) {
            Text(stringResource(Res.string.settings_title), style = Kev.type.modalTitle)
            val toggles =
                listOf(
                    Triple(SettingKey.SFX, Res.string.settings_sfx, state.settings.sfx),
                    Triple(SettingKey.MUSIC, Res.string.settings_music, state.settings.music),
                    Triple(SettingKey.HAPTICS, Res.string.settings_haptics, state.settings.haptics),
                )
            if (compact) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((key, label, on) in toggles) {
                        Toggle(
                            stringResource(label),
                            on,
                            Modifier.weight(1f).testTag("toggle-${key.name.lowercase()}"),
                        ) {
                            onToggle(key, it)
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((key, label, on) in toggles) {
                        Toggle(
                            stringResource(label),
                            on,
                            Modifier.testTag("toggle-${key.name.lowercase()}"),
                        ) {
                            onToggle(key, it)
                        }
                    }
                }
            }
            Spacer(Modifier.height(if (compact) 10.dp else 18.dp))
            KevButton(
                stringResource(if (state.resetArmed) Res.string.settings_reset_confirm else Res.string.settings_reset),
                onReset,
                Modifier.testTag("reset"),
                style = ButtonStyle.SECONDARY,
            )
            Spacer(Modifier.height(if (compact) 10.dp else 18.dp))
            KevButton(stringResource(Res.string.settings_close), onClose, Modifier.testTag("close-settings"))
            if (state.version.isNotEmpty()) {
                Text(
                    stringResource(Res.string.settings_version, state.version),
                    style = Kev.type.small.copy(color = Pal.Ink.copy(alpha = 0.55f)),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun Toggle(
    label: String,
    on: Boolean,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Pal.Ink.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .clickable(role = Role.Switch) { onChange(!on) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = Kev.type.bodyBold, modifier = Modifier.weight(1f))
        Switch(
            checked = on,
            onCheckedChange = onChange,
            colors =
                SwitchDefaults.colors(
                    checkedThumbColor = Pal.Cream,
                    checkedTrackColor = Pal.Honey,
                    uncheckedThumbColor = Pal.Cream,
                    uncheckedTrackColor = Pal.Ink.copy(alpha = 0.25f),
                    uncheckedBorderColor = Pal.Ink.copy(alpha = 0.3f),
                ),
        )
    }
}

@Preview
@Composable
private fun SettingsPreview() {
    KevTheme { SettingsContent(SettingsUiState(resetArmed = true, version = "1.2.0"), { _, _ -> }, {}, {}) }
}
