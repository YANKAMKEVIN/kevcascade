package dev.kevin.kevcascade.ui.level

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.kevin.kevcascade.presentation.level.LevelViewModel
import dev.kevin.kevcascade.ui.board.BoardFrame
import dev.kevin.kevcascade.ui.board.BoardPainter
import dev.kevin.kevcascade.ui.board.Postcard

/** Penchée comme une photo posée sur l'établi. */
private const val TILT = -3f

/** La carte postale de la victoire : la scène finale du plateau, lanterne allumée, sans les aides de l'atelier. */
@Composable
internal fun LevelPostcard(
    vm: LevelViewModel,
    painter: BoardPainter,
    modifier: Modifier = Modifier,
) {
    Postcard(painter, modifier, TILT) {
        // Relu à chaque image : la lanterne et les dernières étincelles continuent de vivre dans le cadre.
        vm.frameTick
        val s = vm.session
        BoardFrame(s.level, s.sim, editing = false, selected = -1, drag = null, hiddenIndex = -1, effects = vm.effects)
    }
}
