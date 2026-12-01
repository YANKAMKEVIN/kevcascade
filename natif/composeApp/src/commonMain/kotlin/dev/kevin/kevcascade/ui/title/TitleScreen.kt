package dev.kevin.kevcascade.ui.title

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kevin.kevcascade.presentation.title.TitleUiState
import dev.kevin.kevcascade.presentation.title.TitleViewModel
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.fond_titre
import dev.kevin.kevcascade.resources.title_album
import dev.kevin.kevcascade.resources.title_continue
import dev.kevin.kevcascade.resources.title_credit
import dev.kevin.kevcascade.resources.title_levels
import dev.kevin.kevcascade.resources.title_logo
import dev.kevin.kevcascade.resources.title_play
import dev.kevin.kevcascade.resources.title_settings
import dev.kevin.kevcascade.resources.title_streak
import dev.kevin.kevcascade.resources.title_streak_one
import dev.kevin.kevcascade.resources.title_tagline
import dev.kevin.kevcascade.ui.components.ButtonStyle
import dev.kevin.kevcascade.ui.components.KevButton
import dev.kevin.kevcascade.ui.components.KevIconLabelButton
import dev.kevin.kevcascade.ui.components.KevIcons
import dev.kevin.kevcascade.ui.settings.SettingsDialog
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.KevTheme
import dev.kevin.kevcascade.ui.theme.Pal
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TitleScreen(vm: TitleViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = remember(vm) { TitleActions(vm::play, vm::openMap, vm::openAlbum, vm::openSettings) }
    TitleContent(state, actions)
    if (state.settingsOpen) SettingsDialog(onClose = vm::closeSettings)
}

/**
 * Écran titre : illustration plein écran, logo doré en Fraunces italique, puis un seul gros bouton « Jouer »
 * aux trois quarts de la hauteur ; niveaux, album et réglages sont trois petites icônes nommées en dessous.
 */
@Composable
fun TitleContent(
    state: TitleUiState,
    actions: TitleActions,
) {
    Box(Modifier.fillMaxSize().background(Color(0xFF0D1328)).testTag("title")) {
        Image(painterResource(Res.drawable.fond_titre), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(10, 12, 30).copy(alpha = 0.55f),
                    0.35f to Color(10, 12, 30).copy(alpha = 0f),
                    0.6f to Color(10, 12, 30).copy(alpha = 0.15f),
                    1f to Color(10, 12, 30).copy(alpha = 0.85f),
                ),
            ),
        )
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Logo(stringResource(Res.string.title_logo))
                Text(
                    stringResource(Res.string.title_tagline),
                    style = Kev.type.body.copy(shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 4f), 12f)),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp).widthIn(max = 420.dp),
                    color = Pal.Paper.copy(alpha = 0.92f),
                )
            }
            Column(
                Modifier.widthIn(max = 340.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (state.streak > 0) StreakPill(state.streak, Modifier.padding(bottom = 14.dp))
                // Un seul gros bouton : jouer. Tout le reste est petit, en dessous.
                KevButton(
                    stringResource(if (state.started) Res.string.title_continue else Res.string.title_play),
                    actions.play,
                    Modifier.fillMaxWidth().height(PLAY_HEIGHT).testTag("play"),
                    style = ButtonStyle.GO,
                    large = true,
                )
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    KevIconLabelButton(KevIcons.Grid, stringResource(Res.string.title_levels), actions.map, Modifier.testTag("open-map"))
                    KevIconLabelButton(
                        KevIcons.Album,
                        stringResource(Res.string.title_album),
                        actions.album,
                        Modifier.testTag("open-album"),
                    )
                    KevIconLabelButton(
                        KevIcons.Gear,
                        stringResource(Res.string.title_settings),
                        actions.settings,
                        Modifier.testTag("settings"),
                    )
                }
                Text(
                    stringResource(Res.string.title_credit, state.stars, state.maxStars),
                    style = Kev.type.small.copy(fontSize = 12.sp),
                    color = Pal.Paper.copy(alpha = 0.72f),
                    modifier = Modifier.padding(top = 8.dp).testTag("credit"),
                )
            }
        }
    }
}

/** Les jours joués d'affilée : une étoile et le compte écrit, jamais la couleur seule. */
@Composable
private fun StreakPill(
    days: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .background(Pal.Panel, PILL)
            .border(1.dp, Pal.GoldBorder, PILL)
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .testTag("streak"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(KevIcons.Star, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(
            if (days == 1) stringResource(Res.string.title_streak_one) else stringResource(Res.string.title_streak, days),
            style = Kev.type.small.copy(color = Pal.Lumi),
        )
    }
}

private val PILL = RoundedCornerShape(50)

/** Hauteur du bouton « Jouer » (lèvre comprise) : la plus grosse cible de l'écran. */
private val PLAY_HEIGHT = 68.dp

/** Les gestes de l'écran titre. */
class TitleActions(
    val play: () -> Unit,
    val map: () -> Unit,
    val album: () -> Unit,
    val settings: () -> Unit,
)

/** « Mécanimo » : dégradé de lumière, ombre d'encre décalée et halo doré (comme `.logo`). */
@Composable
private fun Logo(text: String) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val size = (maxWidth.value * 0.13f).coerceIn(48f, 92f).sp
        val style = Kev.type.logo.copy(fontSize = size, lineHeight = size)
        Text(text, style = style.copy(color = Pal.Ink.copy(alpha = 0.9f)), modifier = Modifier.offset(y = 4.dp))
        Text(
            text,
            style =
                style.copy(
                    brush = Brush.verticalGradient(0f to Pal.LumiCore, 0.55f to Pal.Lumi, 1f to Color(0xFFD98A2A)),
                    shadow = Shadow(Pal.Lumi.copy(alpha = 0.45f), Offset.Zero, 48f),
                ),
        )
    }
}

@Preview
@Composable
private fun TitlePreview() {
    KevTheme { TitleContent(TitleUiState(started = true, stars = 12, maxStars = 72, streak = 3), TitleActions({}, {}, {}, {})) }
}
