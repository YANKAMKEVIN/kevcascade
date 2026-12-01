package dev.kevin.kevcascade.ui.album

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.sim.Simulation
import dev.kevin.kevcascade.presentation.album.AlbumCard
import dev.kevin.kevcascade.presentation.board.BoardEffects
import dev.kevin.kevcascade.ui.board.BoardFrame
import dev.kevin.kevcascade.ui.board.BoardPainter
import dev.kevin.kevcascade.ui.board.Postcard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Assez de temps d'effets pour que la lanterne soit pleinement allumée et les portes ouvertes. */
private const val SETTLE_SECONDS = 1.0

/**
 * Rejoue la réussite gardée jusqu'à son verdict et fige la scène finale. La simulation est déterministe :
 * les mêmes pièces redonnent la même image, il suffit de garder les pièces dans la sauvegarde.
 */
internal fun finalScene(
    levelId: String,
    placements: List<Placement>,
): BoardFrame? {
    val level = Levels.byId(levelId) ?: return null
    val sim = Simulation(level, placements)
    sim.run()
    val effects = BoardEffects(particleCapacity = 1)
    effects.advance(SETTLE_SECONDS, sim)
    return BoardFrame(level, sim, editing = false, selected = -1, drag = null, hiddenIndex = -1, effects = effects)
}

/** La carte postale d'un niveau réussi ; la scène est calculée hors du fil de l'interface, puis gardée. */
@Composable
internal fun WonCard(
    card: AlbumCard,
    painter: BoardPainter,
    modifier: Modifier = Modifier,
) {
    val scene by produceState<BoardFrame?>(null, card.id, card.placements) {
        val placements = card.placements
        value = if (placements == null) null else withContext(Dispatchers.Default) { finalScene(card.id, placements) }
    }
    Postcard(painter, modifier) { scene }
}
