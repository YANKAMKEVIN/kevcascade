package dev.kevin.kevcascade.ui.level

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kevin.kevcascade.domain.play.FailReason
import dev.kevin.kevcascade.domain.play.GuideStep
import dev.kevin.kevcascade.domain.play.PlayMode
import dev.kevin.kevcascade.presentation.board.BoardEffects
import dev.kevin.kevcascade.presentation.level.LevelUiState
import dev.kevin.kevcascade.presentation.level.LevelViewModel
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.guide_drag
import dev.kevin.kevcascade.resources.guide_launch
import dev.kevin.kevcascade.resources.level_board
import dev.kevin.kevcascade.resources.level_failed
import dev.kevin.kevcascade.resources.level_failed_fell
import dev.kevin.kevcascade.resources.level_failed_stopped
import dev.kevin.kevcascade.resources.level_failed_timeout
import dev.kevin.kevcascade.ui.board.BoardPainter
import dev.kevin.kevcascade.ui.board.paintBackdrop
import dev.kevin.kevcascade.ui.board.paintFlash
import dev.kevin.kevcascade.ui.board.rememberSprites
import dev.kevin.kit.ui.KeepScreenOn
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.roundToInt

private const val NANOS = 1e9

/** Téléphone couché (comme `SIDE_LAYOUT_QUERY` du web) : l'interface passe sur les côtés du plateau. */
private val SIDE_MAX_HEIGHT = 560.dp
private val SIDE_TOP_WIDTH = 184.dp
private val SIDE_TRAY_WIDTH = 176.dp

@Composable
fun LevelScreen(
    levelId: String,
    vm: LevelViewModel = koinViewModel(key = "level-$levelId") { parametersOf(levelId) },
) {
    val state by vm.state.collectAsStateWithLifecycle()
    KeepScreenOn()
    // Boucle d'animation : une image par rafraîchissement de l'écran, suspendue appli en arrière-plan.
    LaunchedEffect(vm) {
        var last = 0L
        while (isActive) {
            androidx.compose.runtime.withFrameNanos { now ->
                // Une image au même instant (rendu forcé, tests) n'avance rien et ne redessine pas.
                if (now != last) {
                    vm.frame(if (last == 0L) 1.0 / 60 else (now - last) / NANOS)
                    last = now
                }
            }
        }
    }
    LevelContent(vm, state)
}

@Composable
private fun LevelContent(
    vm: LevelViewModel,
    state: LevelUiState,
) {
    val sprites = rememberSprites()
    val painter = remember(sprites) { BoardPainter(sprites) }
    val geometry = remember { BoardGeometry() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val actions = rememberTrayActions(vm, geometry)
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1022))
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e -> e.type == KeyEventType.KeyDown && onKey(vm, state, e) },
    ) {
        val side = maxWidth > maxHeight && maxHeight < SIDE_MAX_HEIGHT
        Canvas(Modifier.fillMaxSize()) { paintBackdrop(sprites, state.world) }
        val label = stringResource(Res.string.level_board)
        val board: @Composable (Modifier) -> Unit = { m ->
            Box(m) {
                BoardView(vm, painter, geometry, label)
                // Le compteur de chaîne flotte en haut du plateau, là où arrivent les « +1 ».
                ChainBadge(
                    state.chain,
                    state.showChain,
                    Modifier.align(Alignment.TopCenter).offset {
                        val cam = geometry.camera
                        IntOffset(0, (cam.oy + BoardEffects.COUNTER_Y.toFloat() * cam.scale).roundToInt() - CHAIN_HALF.roundToPx())
                    },
                )
            }
        }
        if (side) SideLayout(vm, state, actions, board) else StackLayout(vm, state, actions, board)
        Canvas(Modifier.fillMaxSize()) {
            vm.frameTick
            paintFlash(vm.effects.flash)
        }
        HintBubble(
            when (state.guide) {
                GuideStep.DRAG -> stringResource(Res.string.guide_drag)
                GuideStep.LAUNCH -> stringResource(Res.string.guide_launch)
                GuideStep.NONE -> state.hint
            },
            vm::hideHint,
            Modifier
                .align(if (side) Alignment.BottomStart else Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .then(if (side) SIDE_HINT else TOP_HINT),
        )
        Toast(stringResource(failText(state.failReason)), state.toast, Modifier.align(BiasCenter))
        state.result?.let { r ->
            ResultDialog(r, compact = side, onRetry = vm::retry, onNext = vm::next, onMap = vm::exit) { m ->
                LevelPostcard(vm, painter, m)
            }
        }
    }
}

/** Les gestes du plateau d'outils : boutons, et glisser d'une pièce jusqu'au plateau. */
@Composable
private fun rememberTrayActions(
    vm: LevelViewModel,
    geometry: BoardGeometry,
): TrayActions {
    val threshold = with(LocalDensity.current) { 8.dp.toPx() }
    return remember(vm, threshold) {
        TrayActions(
            launch = vm::toggleRun,
            rotate = vm::rotate,
            remove = vm::remove,
            clear = vm::clear,
            place = vm::placeFromTray,
            drag = { kind, coords, down ->
                val p = geometry.boardPoint(coords, down.position)
                if (p != null) {
                    val cam = geometry.camera
                    vm.beginTrayDrag(kind, cam.toWorldX(p.x), cam.toWorldY(p.y), down.type == PointerType.Touch)
                    followPointer(down.id, down.position, threshold, vm, geometry) { geometry.boardPoint(coords, it) }
                }
            },
        )
    }
}

/** Téléphone couché : barre du haut à gauche, plateau au centre, plateau d'outils à droite. */
@Composable
private fun SideLayout(
    vm: LevelViewModel,
    state: LevelUiState,
    actions: TrayActions,
    board: @Composable (Modifier) -> Unit,
) {
    Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        TopBar(
            state,
            side = true,
            onBack = vm::exit,
            modifier = Modifier.width(SIDE_TOP_WIDTH).padding(start = 12.dp, top = 10.dp, end = 8.dp),
        )
        board(Modifier.weight(1f).fillMaxHeight())
        Box(
            Modifier
                .width(SIDE_TRAY_WIDTH)
                .fillMaxHeight()
                .background(Brush.horizontalGradient(0f to Color.Transparent, 0.3f to TRAY_FADE, 1f to TRAY_FADE)),
            contentAlignment = Alignment.Center,
        ) {
            Tray(state, side = true, actions = actions, modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp))
        }
    }
}

/** Téléphone debout (et tablette) : barre du haut, plateau, plateau d'outils en bas. */
@Composable
private fun StackLayout(
    vm: LevelViewModel,
    state: LevelUiState,
    actions: TrayActions,
    board: @Composable (Modifier) -> Unit,
) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        TopBar(
            state,
            side = false,
            onBack = vm::exit,
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp),
        )
        board(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.3f to TRAY_FADE, 1f to TRAY_FADE)),
            contentAlignment = Alignment.Center,
        ) {
            Tray(
                state,
                side = false,
                actions = actions,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
            )
        }
    }
}

/** La bulle d'échec dit pourquoi la tentative a raté. */
private fun failText(reason: FailReason?): StringResource =
    when (reason) {
        FailReason.FELL -> Res.string.level_failed_fell
        FailReason.STOPPED -> Res.string.level_failed_stopped
        FailReason.TIMEOUT -> Res.string.level_failed_timeout
        null -> Res.string.level_failed
    }

/** Demi-hauteur du compteur de chaîne, pour le centrer sur son point d'arrivée. */
private val CHAIN_HALF = 18.dp

private val SIDE_HINT =
    Modifier
        .padding(12.dp)
        .width(168.dp)

private val TOP_HINT =
    Modifier
        .padding(top = 70.dp, start = 16.dp, end = 16.dp)

private val TRAY_FADE = Color(20, 16, 34).copy(alpha = 0.88f)

/** Centre horizontal, à 42 % de la hauteur (`.toast { top: 42% }`). */
private val BiasCenter = androidx.compose.ui.BiasAlignment(0f, -0.16f)

/** Raccourcis clavier de l'atelier (`keyAction` du web). Renvoie vrai si la touche est utilisée. */
private fun onKey(
    vm: LevelViewModel,
    state: LevelUiState,
    e: androidx.compose.ui.input.key.KeyEvent,
): Boolean {
    if (e.isCtrlPressed || e.isMetaPressed || e.isAltPressed) return false
    // Pendant la fenêtre de victoire, seules ses touches comptent.
    if (state.result != null) return false
    val edit = state.mode == PlayMode.EDIT
    if (!nudgeKey(vm, e.key)) {
        when (e.key) {
            Key.Spacebar, Key.Enter -> vm.toggleRun()
            Key.R, Key.E -> vm.rotate(1)
            Key.Q -> vm.rotate(-1)
            Key.N -> vm.cycle(if (e.isShiftPressed) -1 else 1)
            Key.Delete, Key.Backspace -> vm.remove()
            Key.Escape -> vm.exit()
            else -> return false
        }
    }
    return edit || e.key == Key.Spacebar || e.key == Key.Enter || e.key == Key.Escape
}

/** Flèches : déplace la pièce sélectionnée d'une case. */
private fun nudgeKey(
    vm: LevelViewModel,
    key: Key,
): Boolean {
    when (key) {
        Key.DirectionLeft -> vm.nudge(-1, 0)
        Key.DirectionRight -> vm.nudge(1, 0)
        Key.DirectionUp -> vm.nudge(0, -1)
        Key.DirectionDown -> vm.nudge(0, 1)
        else -> return false
    }
    return true
}
