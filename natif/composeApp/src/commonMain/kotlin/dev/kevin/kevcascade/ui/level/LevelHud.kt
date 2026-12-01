package dev.kevin.kevcascade.ui.level

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.play.GuideStep
import dev.kevin.kevcascade.domain.play.PlayMode
import dev.kevin.kevcascade.presentation.level.LevelUiState
import dev.kevin.kevcascade.presentation.level.TrayPiece
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.level_back
import dev.kevin.kevcascade.resources.level_chain
import dev.kevin.kevcascade.resources.level_chain_count
import dev.kevin.kevcascade.resources.level_clear
import dev.kevin.kevcascade.resources.level_launch
import dev.kevin.kevcascade.resources.level_relaunch
import dev.kevin.kevcascade.resources.level_remove
import dev.kevin.kevcascade.resources.level_rotate_left
import dev.kevin.kevcascade.resources.level_rotate_right
import dev.kevin.kevcascade.resources.level_sparks
import dev.kevin.kevcascade.resources.level_stop
import dev.kevin.kevcascade.resources.piece_fan
import dev.kevin.kevcascade.resources.piece_plank
import dev.kevin.kevcascade.resources.piece_spring
import dev.kevin.kevcascade.resources.piece_stock
import dev.kevin.kevcascade.resources.planche
import dev.kevin.kevcascade.resources.ressort
import dev.kevin.kevcascade.resources.ventilateur
import dev.kevin.kevcascade.ui.components.ButtonStyle
import dev.kevin.kevcascade.ui.components.KevButton
import dev.kevin.kevcascade.ui.components.KevIconButton
import dev.kevin.kevcascade.ui.components.KevIcons
import dev.kevin.kevcascade.ui.components.grayed
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.Pal
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val PANEL_SHAPE = RoundedCornerShape(14.dp)

/** Pastille de réserve : un corail assez sombre pour que le chiffre blanc reste lisible (contraste 5:1). */
val BADGE_RED = Color(0xFFC9382B)
private val PIECE_SHAPE = RoundedCornerShape(16.dp)

fun pieceName(kind: PieceKind): StringResource =
    when (kind) {
        PieceKind.PLANK -> Res.string.piece_plank
        PieceKind.SPRING -> Res.string.piece_spring
        PieceKind.FAN -> Res.string.piece_fan
    }

/** Titre du niveau, nom du monde (`.level-title`). */
@Composable
fun LevelTitle(
    state: LevelUiState,
    side: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = if (side) Alignment.Start else Alignment.CenterHorizontally) {
        Text(
            state.title,
            style =
                Kev.type.levelTitle.copy(
                    fontSize = if (side) 17.sp else 19.sp,
                    shadow = Shadow(Color.Black.copy(alpha = 0.8f), Offset(0f, 4f), 12f),
                ),
            maxLines = if (side) 3 else 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (side) TextAlign.Start else TextAlign.Center,
        )
        Text(state.worldName, style = Kev.type.small.copy(fontSize = 12.sp, color = Pal.Paper.copy(alpha = 0.75f)))
    }
}

/** Compteur d'étincelles (`.spark-meter`) : une perle par étincelle, allumée quand elle est ramassée. */
@Composable
fun SparkMeter(
    got: Int,
    total: Int,
    modifier: Modifier = Modifier,
) {
    if (total <= 0) return
    val label = stringResource(Res.string.level_sparks)
    Row(
        modifier
            .background(Pal.IconFill, PANEL_SHAPE)
            .border(1.dp, Pal.Brass.copy(alpha = 0.4f), PANEL_SHAPE)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { contentDescription = "$label : $got / $total" }
            .testTag("sparks"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(total) { i -> SparkBead(i < got) }
    }
}

@Composable
private fun SparkBead(on: Boolean) {
    val inner by animateColorAsState(if (on) Pal.LumiCore else Pal.Paper.copy(alpha = 0.18f), tween(300))
    val outer by animateColorAsState(if (on) Color(0xFFE09B1C) else Pal.Paper.copy(alpha = 0.18f), tween(300))
    Box(
        Modifier
            .size(16.dp)
            .then(if (on) Modifier.shadow(6.dp, CircleShape, ambientColor = Pal.Lumi, spotColor = Pal.Lumi) else Modifier)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(
                        0f to inner,
                        0.6f to if (on) Pal.Lumi else outer,
                        1f to outer,
                        center = Offset(size.width * 0.4f, size.height * 0.35f),
                        radius = size.width * 0.75f,
                    ),
                )
            },
    )
}

/** Barre du haut (`.hud-top`) : retour, titre, étincelles. En paysage, une colonne à gauche du plateau. */
@Composable
fun TopBar(
    state: LevelUiState,
    side: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val back = stringResource(Res.string.level_back)
    if (side) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                KevIconButton(KevIcons.Back, back, onBack, Modifier.testTag("back"))
                SparkMeter(state.sparks, state.totalSparks)
            }
            LevelTitle(state, side = true)
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            KevIconButton(KevIcons.Back, back, onBack, Modifier.testTag("back"))
            LevelTitle(state, side = false, modifier = Modifier.weight(1f))
            SparkMeter(state.sparks, state.totalSparks)
            if (state.totalSparks == 0) Box(Modifier.size(48.dp))
        }
    }
}

/** Hauteur du bouton Lancer, lèvre comprise : 56 dp de face, au-dessus des 52 dp de la grille de QA. */
private val LAUNCH_HEIGHT = 60.dp
private val TOOL_SIZE = 48.dp
private val TOOL_GAP = 6.dp
private val TOOLS_WIDTH = TOOL_SIZE * 3 + TOOL_GAP * 2

/** Ce que le plateau d'outils fait faire au niveau. */
class TrayActions(
    val launch: () -> Unit,
    val rotate: (Int) -> Unit,
    val remove: () -> Unit,
    val clear: () -> Unit,
    val place: (PieceKind) -> Unit,
    /** Un doigt prend la pièce : coordonnées de la pièce et point touché, type de pointeur et suite du geste. */
    val drag: suspend androidx.compose.ui.input.pointer.AwaitPointerEventScope.(
        PieceKind,
        LayoutCoordinates,
        androidx.compose.ui.input.pointer.PointerInputChange,
    ) -> Unit,
)

/**
 * Plateau d'outils (`.tray`) : pièces à glisser avec leur réserve, outils de la pièce choisie, « Tout retirer »
 * et le grand bouton Lancer / Arrêter. Il tremble quand une pose est refusée.
 */
@Composable
fun Tray(
    state: LevelUiState,
    side: Boolean,
    actions: TrayActions,
    modifier: Modifier = Modifier,
) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(state.refusals) {
        if (state.refusals > 0) {
            shake.snapTo(0f)
            shake.animateTo(
                0f,
                keyframes {
                    durationMillis = 220
                    -8f at 70
                    8f at 150
                },
            )
        }
    }
    val moved = modifier.graphicsLayer { translationX = shake.value * density }
    if (side) {
        Column(
            moved,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PiecesRow(state.tray, actions, side)
            ToolSlot(state, actions)
            LaunchButton(state, actions, Modifier.fillMaxWidth())
        }
    } else {
        // Téléphone debout : les pièces, puis outils et Lancer. Deux lignes pour tenir sur 360 dp avec trois
        // sortes de pièces, et une hauteur fixe pour que le plateau ne change jamais de taille.
        Column(
            moved,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PiecesRow(state.tray, actions, side)
            // Le bouton principal prend toute la largeur restante : grand, sous le pouce, impossible à manquer.
            Row(
                Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolSlot(state, actions)
                LaunchButton(state, actions, Modifier.weight(1f))
            }
        }
    }
}

/** Outils de la pièce choisie, ou « Tout retirer », dans une place de taille fixe. */
@Composable
private fun ToolSlot(
    state: LevelUiState,
    actions: TrayActions,
) {
    // Place fixe pour les outils (ou « Tout retirer ») : le plateau d'outils ne bouge pas quand la
    // sélection change, même pendant qu'un doigt glisse une pièce vers le plateau.
    Box(Modifier.size(TOOLS_WIDTH, TOOL_SIZE), contentAlignment = Alignment.Center) {
        if (state.showTools) {
            Row(horizontalArrangement = Arrangement.spacedBy(TOOL_GAP)) {
                KevIconButton(
                    KevIcons.RotateLeft,
                    stringResource(Res.string.level_rotate_left),
                    { actions.rotate(-1) },
                    Modifier.testTag("rot-left"),
                )
                KevIconButton(
                    KevIcons.RotateRight,
                    stringResource(Res.string.level_rotate_right),
                    { actions.rotate(1) },
                    Modifier.testTag("rot-right"),
                )
                KevIconButton(KevIcons.Trash, stringResource(Res.string.level_remove), actions.remove, Modifier.testTag("remove"))
            }
        } else if (state.showClear) {
            KevIconButton(KevIcons.Reset, stringResource(Res.string.level_clear), actions.clear, Modifier.testTag("clear"))
        }
    }
}

/**
 * Le grand bouton Lancer / Arrêter. Après un échec il propose de relancer, d'un seul toucher ;
 * à la dernière étape du tutoriel il bat doucement pour appeler le doigt.
 */
@Composable
private fun LaunchButton(
    state: LevelUiState,
    actions: TrayActions,
    modifier: Modifier = Modifier,
) {
    val edit = state.mode == PlayMode.EDIT
    val label =
        when {
            !edit -> Res.string.level_stop
            state.relaunch -> Res.string.level_relaunch
            else -> Res.string.level_launch
        }
    val beat = remember { Animatable(1f) }
    val calling = state.guide == GuideStep.LAUNCH
    LaunchedEffect(calling) {
        if (calling) {
            beat.animateTo(1.06f, infiniteRepeatable(tween(520), RepeatMode.Reverse))
        } else {
            beat.snapTo(1f)
        }
    }
    KevButton(
        stringResource(label),
        actions.launch,
        modifier
            .height(LAUNCH_HEIGHT)
            .graphicsLayer {
                scaleX = beat.value
                scaleY = beat.value
            }.testTag("launch"),
        style = if (edit) ButtonStyle.GO else ButtonStyle.STOP,
        enabled = state.launchEnabled,
        large = true,
    )
}

/** Compteur de chaîne (« ×7 ») posé en haut du plateau : il saute à chaque maillon. */
@Composable
fun ChainBadge(
    chain: Int,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val pop = remember { Animatable(1f) }
    LaunchedEffect(chain) {
        if (chain > 0) {
            pop.snapTo(1.35f)
            pop.animateTo(1f, tween(220))
        }
    }
    val label = stringResource(Res.string.level_chain_count, chain)
    AnimatedVisibility(
        visible,
        modifier,
        enter = fadeIn(tween(120)) + scaleIn(tween(160), initialScale = 0.6f),
        exit = fadeOut(tween(300)),
    ) {
        Row(
            Modifier
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                }.shadow(8.dp, PANEL_SHAPE)
                .background(Pal.Panel, PANEL_SHAPE)
                .border(1.5.dp, Pal.Lumi.copy(alpha = 0.8f), PANEL_SHAPE)
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .semantics { contentDescription = label }
                .testTag("chain"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.level_chain),
                style = Kev.type.small.copy(fontSize = 12.sp, color = Pal.Paper.copy(alpha = 0.85f)),
            )
            Text("×$chain", style = Kev.type.levelNumber.copy(color = Pal.Lumi))
        }
    }
}

@Composable
private fun PiecesRow(
    tray: List<TrayPiece>,
    actions: TrayActions,
    side: Boolean,
) {
    val pieces: @Composable () -> Unit = { for (p in tray) TrayPieceButton(p, actions) }
    if (side && tray.size > 2) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            for (row in tray.chunked(
                2,
            )) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (p in row) TrayPieceButton(p, actions) }
            }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { pieces() }
    }
}

@Composable
private fun TrayPieceButton(
    piece: TrayPiece,
    actions: TrayActions,
) {
    val name = stringResource(pieceName(piece.kind))
    val label = stringResource(Res.string.piece_stock, name, piece.left)
    val image =
        when (piece.kind) {
            PieceKind.PLANK -> Res.drawable.planche
            PieceKind.SPRING -> Res.drawable.ressort
            PieceKind.FAN -> Res.drawable.ventilateur
        }
    val coords = remember { CoordinatesHolder() }
    val fill = listOf(Pal.Paper, Color(0xFFDCC290)).map { if (piece.disabled) it.grayed() else it }
    val lip = if (piece.disabled) Color(0xFF9B7A48).grayed() else Color(0xFF9B7A48)
    Box(
        Modifier
            .size(64.dp)
            .onGloballyPositioned { coords.value = it }
            .shadow(9.dp, PIECE_SHAPE, clip = false)
            .drawBehind { drawRoundRect(lip, topLeft = Offset(0f, 4.dp.toPx()), size = size, cornerRadius = CornerRadius(16.dp.toPx())) }
            .background(Brush.verticalGradient(fill), PIECE_SHAPE)
            .pointerInput(piece.kind, piece.disabled) {
                if (piece.disabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val c = coords.value ?: return@awaitEachGesture
                    down.consume()
                    actions.drag(this, piece.kind, c, down)
                }
            }.semantics {
                role = Role.Button
                contentDescription = label
                if (piece.disabled) {
                    disabled()
                } else {
                    onClick {
                        actions.place(piece.kind)
                        true
                    }
                }
            }.testTag("piece-${piece.kind.code}"),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(image),
            null,
            Modifier.size(52.dp),
            contentScale = ContentScale.Fit,
            colorFilter = if (piece.disabled) ColorFilter.tint(Color(0x99000000), androidx.compose.ui.graphics.BlendMode.SrcAtop) else null,
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(6.dp, (-6).dp)
                .widthIn(min = 24.dp)
                .shadow(4.dp, RoundedCornerShape(12.dp))
                .background(if (piece.disabled) Color(0xFF555555) else BADGE_RED, RoundedCornerShape(12.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(piece.left.toString(), style = Kev.type.badge)
        }
    }
}

/** Place d'un élément à l'écran, gardée d'une recomposition à l'autre (lue au début d'un glisser). */
private class CoordinatesHolder {
    var value: LayoutCoordinates? = null
}

/** Bulle d'aide du tutoriel (`.hint`), refermée d'un toucher. */
@Composable
fun HintBubble(
    text: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        text != null,
        modifier,
        enter =
            fadeIn(tween(400)) +
                slideInVertically(tween(400)) {
                    -it / 4
                },
        exit = fadeOut(tween(200)),
    ) {
        Text(
            "💡 " + text.orEmpty(),
            style = Kev.type.bodyBold.copy(fontSize = 15.sp),
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .widthIn(max = 420.dp)
                    .shadow(14.dp, RoundedCornerShape(16.dp))
                    .background(Pal.Paper.copy(alpha = 0.96f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("hint"),
        )
    }
}

/** Bulle d'échec (`.toast`) au milieu de l'écran. */
@Composable
fun Toast(
    text: String,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible,
        modifier,
        enter = fadeIn(tween(250)) + scaleIn(tween(250), initialScale = 0.9f),
        exit = fadeOut(tween(200)),
    ) {
        Text(
            text,
            style = Kev.type.body.copy(fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold),
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .padding(horizontal = 24.dp)
                    .background(Pal.Panel, RoundedCornerShape(18.dp))
                    .border(1.dp, Pal.Brass.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 22.dp, vertical = 14.dp)
                    .testTag("toast"),
        )
    }
}
