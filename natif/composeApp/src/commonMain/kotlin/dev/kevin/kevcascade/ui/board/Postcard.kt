package dev.kevin.kevcascade.ui.board

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.kevin.kevcascade.domain.model.WORLD_H
import dev.kevin.kevcascade.domain.model.WORLD_W
import dev.kevin.kevcascade.presentation.board.BoardCamera

/** Papier de la carte postale : un blanc chaud, plus clair que le crème des fenêtres. */
private val CARD_PAPER = Color(0xFFFFFBF0)
private val CARD_SHAPE = RoundedCornerShape(6.dp)
private val SCENE_SHAPE = RoundedCornerShape(3.dp)
private val SCENE_BACK = Color(0xFF0B1022)

/** Proportions du plateau (10 m × 16 m). */
val BOARD_RATIO = (WORLD_W / WORLD_H).toFloat()

/**
 * Carte postale : la scène finale d'un niveau, figée dans un cadre de papier un peu penché.
 * [frame] est relu à chaque dessin (renvoie nul tant que la scène n'est pas prête).
 */
@Composable
fun Postcard(
    painter: BoardPainter,
    modifier: Modifier = Modifier,
    tilt: Float = 0f,
    frame: () -> BoardFrame?,
) {
    Box(
        modifier
            .graphicsLayer { rotationZ = tilt }
            .shadow(8.dp, CARD_SHAPE)
            .background(CARD_PAPER, CARD_SHAPE)
            .padding(5.dp),
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(BOARD_RATIO)
                .background(SCENE_BACK, SCENE_SHAPE)
                .clipToBounds(),
        ) {
            val f = frame() ?: return@Canvas
            with(painter) { paint(f, BoardCamera.fit(size.width, size.height, 0f)) }
        }
    }
}
