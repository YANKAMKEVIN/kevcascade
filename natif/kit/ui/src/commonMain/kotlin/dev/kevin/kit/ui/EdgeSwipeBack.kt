package dev.kevin.kit.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** Distance minimale (en dp) pour valider un glisser depuis le bord. */
private const val EDGE_DP = 24
private const val TRIGGER_DP = 72

/**
 * Le geste « retour » d'iOS : glisser depuis le bord gauche de l'écran vers la droite.
 * Ne capte que les gestes nés dans la bande du bord : le reste de l'écran (plateau compris) n'est pas touché.
 */
fun Modifier.edgeSwipeBack(
    enabled: Boolean,
    onBack: () -> Unit,
): Modifier =
    if (!enabled) {
        this
    } else {
        composed {
            val density = LocalDensity.current
            val edge = with(density) { EDGE_DP.dp.toPx() }
            val trigger = with(density) { TRIGGER_DP.dp.toPx() }
            pointerInput(onBack) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (down.position.x > edge) return@awaitEachGesture
                    var dx = 0f
                    var dy = 0f
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val delta = change.positionChange()
                        dx += delta.x
                        dy += delta.y
                        if (dx > trigger && dx > kotlin.math.abs(dy) * 2) {
                            change.consume()
                            onBack()
                            break
                        }
                    }
                }
            }
        }
    }
