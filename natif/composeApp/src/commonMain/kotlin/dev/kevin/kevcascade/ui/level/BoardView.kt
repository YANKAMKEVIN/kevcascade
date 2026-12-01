package dev.kevin.kevcascade.ui.level

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kevin.kevcascade.domain.play.GuideStep
import dev.kevin.kevcascade.domain.play.PlayMode
import dev.kevin.kevcascade.presentation.board.BoardCamera
import dev.kevin.kevcascade.presentation.level.LevelViewModel
import dev.kevin.kevcascade.ui.board.BoardAids
import dev.kevin.kevcascade.ui.board.BoardFrame
import dev.kevin.kevcascade.ui.board.BoardPainter
import kotlinx.coroutines.CancellationException

/** Où est le plateau à l'écran : sa projection et sa place dans la fenêtre (pour les glisser depuis le plateau d'outils). */
@Stable
class BoardGeometry {
    var camera by mutableStateOf(BoardCamera(1f, 0f, 0f))
    var coordinates: LayoutCoordinates? = null

    /** Point du plateau (pixels) sous un point d'un autre élément de l'écran (une pièce du plateau d'outils). */
    fun boardPoint(
        from: LayoutCoordinates,
        local: Offset,
    ): Offset? {
        val board = coordinates?.takeIf { it.isAttached } ?: return null
        if (!from.isAttached) return null
        return board.localPositionOf(from, local)
    }
}

/** Seuil de glisser du web (8 px CSS) avant qu'une pièce touchée ne parte avec le doigt. */
private val DRAG_THRESHOLD = 8.dp

/**
 * Le plateau : dessin de chaque image et gestes de l'atelier (toucher une pièce pour la choisir,
 * la glisser pour la déplacer, molette pour la tourner).
 */
@Composable
fun BoardView(
    vm: LevelViewModel,
    painter: BoardPainter,
    geometry: BoardGeometry,
    label: String,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val threshold = with(density) { DRAG_THRESHOLD.toPx() }
    val pad = with(density) { BoardCamera.PAD_DP.dp.toPx() }
    Canvas(
        modifier
            .fillMaxSize()
            .onGloballyPositioned {
                geometry.coordinates = it
                val cam = BoardCamera.fit(it.size.width.toFloat(), it.size.height.toFloat(), pad)
                if (cam != geometry.camera) geometry.camera = cam
            }.pointerInput(vm) { awaitEachGesture { boardGesture(vm, geometry, threshold) } }
            .pointerInput(vm) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.type == PointerEventType.Scroll && vm.session.selected >= 0) {
                            val dy =
                                e.changes
                                    .firstOrNull()
                                    ?.scrollDelta
                                    ?.y ?: 0f
                            if (dy != 0f) {
                                vm.rotate(if (dy > 0) 1 else -1)
                                e.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            }.semantics { contentDescription = label }
            .testTag("board"),
    ) {
        // Lu ici : seule la phase de dessin est rejouée à chaque image.
        vm.frameTick
        val s = vm.session
        val aids = BoardAids(s.preview, s.lastTrace, s.guideTarget.takeIf { s.guideStep == GuideStep.DRAG })
        val frame = BoardFrame(s.level, s.sim, s.mode == PlayMode.EDIT, s.selected, s.drag, s.hiddenIndex, vm.effects, aids)
        with(painter) { paint(frame, geometry.camera) }
    }
}

private suspend fun AwaitPointerEventScope.boardGesture(
    vm: LevelViewModel,
    geometry: BoardGeometry,
    threshold: Float,
) {
    val down = awaitFirstDown(requireUnconsumed = false)
    val cam = geometry.camera
    val touch = down.type == PointerType.Touch
    if (!vm.pointerDown(cam.toWorldX(down.position.x), cam.toWorldY(down.position.y), touch)) return
    down.consume()
    followPointer(down.id, down.position, threshold, vm, geometry)
}

/** Suit le doigt qui tient une pièce jusqu'à ce qu'il se lève (pose) ou que le geste soit annulé. */
internal suspend fun AwaitPointerEventScope.followPointer(
    id: PointerId,
    start: Offset,
    threshold: Float,
    vm: LevelViewModel,
    geometry: BoardGeometry,
    toBoard: (Offset) -> Offset? = { it },
) {
    try {
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == id } ?: continue
            // Le lever peut porter le dernier déplacement (évènements regroupés) : il compte avant la pose.
            if (change.pressed || change.position != change.previousPosition) {
                val p = toBoard(change.position)
                if (p != null) {
                    val cam = geometry.camera
                    val far = (change.position - start).getDistance() >= threshold
                    vm.pointerMove(cam.toWorldX(p.x), cam.toWorldY(p.y), far)
                }
            }
            change.consume()
            if (!change.pressed) {
                vm.pointerUp()
                return
            }
        }
    } catch (e: CancellationException) {
        vm.pointerCancel()
        throw e
    }
}
