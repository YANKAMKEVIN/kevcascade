package dev.kevin.kevcascade.ui.map

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.presentation.map.LevelCell
import dev.kevin.kevcascade.presentation.map.MapUiState
import dev.kevin.kevcascade.presentation.map.MapViewModel
import dev.kevin.kevcascade.presentation.map.WorldSection
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.fond_etabli
import dev.kevin.kevcascade.resources.fond_jardin
import dev.kevin.kevcascade.resources.fond_toits
import dev.kevin.kevcascade.resources.map_album
import dev.kevin.kevcascade.resources.map_back
import dev.kevin.kevcascade.resources.map_level
import dev.kevin.kevcascade.resources.map_level_locked
import dev.kevin.kevcascade.resources.map_stars
import dev.kevin.kevcascade.resources.map_title
import dev.kevin.kevcascade.ui.components.KevIconButton
import dev.kevin.kevcascade.ui.components.KevIcons
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.KevTheme
import dev.kevin.kevcascade.ui.theme.Pal
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun MapScreen(vm: MapViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    MapContent(state, onBack = { vm.back() }, onOpen = vm::open, onAlbum = { vm.openAlbum() })
}

private val CARD = RoundedCornerShape(22.dp)
private val CELL = RoundedCornerShape(16.dp)

private fun banner(w: WorldId): DrawableResource =
    when (w) {
        WorldId.ETABLI -> Res.drawable.fond_etabli
        WorldId.JARDIN -> Res.drawable.fond_jardin
        WorldId.TOITS -> Res.drawable.fond_toits
    }

/** Carte des dioramas du web : une carte par monde (bandeau illustré + grille de 4 niveaux par ligne). */
@Composable
fun MapContent(
    state: MapUiState,
    onBack: () -> Unit,
    onOpen: (LevelCell) -> Unit,
    onAlbum: () -> Unit = {},
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        0f to Color(0xFF2A2350),
                        0.6f to Pal.Night,
                        1f to Color(0xFF0B1022),
                        center = Offset(size.width / 2, 0f),
                        radius = maxOf(size.width, size.height),
                    ),
                )
            }.testTag("map"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            Modifier.widthIn(max = 592.dp).fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = insets.calculateTopPadding() + 16.dp,
                    bottom = insets.calculateBottomPadding() + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KevIconButton(KevIcons.Back, stringResource(Res.string.map_back), onBack, Modifier.testTag("back"))
                    Text(stringResource(Res.string.map_title), style = Kev.type.screenTitle, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(Res.string.map_stars, state.stars, state.maxStars),
                        style = Kev.type.body.copy(fontWeight = FontWeight.ExtraBold, color = Pal.Lumi),
                    )
                    KevIconButton(KevIcons.Album, stringResource(Res.string.map_album), onAlbum, Modifier.testTag("open-album"))
                }
            }
            items(state.worlds, key = { it.world.code }) { WorldCard(it, onOpen) }
        }
    }
}

@Composable
private fun WorldCard(
    w: WorldSection,
    onOpen: (LevelCell) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(18.dp, CARD)
            .clip(CARD)
            .border(1.dp, Pal.Brass.copy(alpha = 0.35f), CARD),
    ) {
        Box(Modifier.fillMaxWidth().height(112.dp), contentAlignment = Alignment.BottomStart) {
            Image(
                painterResource(banner(w.world)),
                null,
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = androidx.compose.ui.BiasAlignment(0f, -0.2f),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(10, 12, 30).copy(alpha = 0.05f), Color(10, 12, 30).copy(alpha = 0.85f))),
                ),
            )
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(w.name, style = Kev.type.worldTitle)
                Text(
                    w.subtitle,
                    style = Kev.type.small.copy(color = Pal.Paper.copy(alpha = 0.85f)),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().background(Color(20, 16, 34).copy(alpha = 0.92f)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (row in w.levels.chunked(4)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (cell in row) LevelButton(cell, Modifier.weight(1f)) { onOpen(cell) }
                    repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun LevelButton(
    cell: LevelCell,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val label =
        if (cell.unlocked) {
            stringResource(Res.string.map_level, cell.id, cell.name)
        } else {
            stringResource(Res.string.map_level_locked, cell.id, cell.name)
        }
    val pulse =
        if (cell.current) {
            val t = rememberInfiniteTransition()
            t.animateFloat(1f, 0.3f, infiniteRepeatable(tween(800), RepeatMode.Reverse)).value
        } else {
            0f
        }
    val lip = if (cell.unlocked) Color(0xFF9B7A48) else Color(0xFF161124)
    val fill = if (cell.unlocked) listOf(Pal.Paper, Color(0xFFE2C99A)) else listOf(Color(0xFF3A3150), Color(0xFF2B2440))
    Box(
        modifier
            .aspectRatio(1f)
            .drawBehind {
                if (cell.current) {
                    val o = 5.dp.toPx()
                    drawRoundRect(
                        Pal.Lumi.copy(alpha = pulse),
                        topLeft = Offset(-o, -o),
                        size =
                            androidx.compose.ui.geometry
                                .Size(size.width + 2 * o, size.height + 2 * o + 4.dp.toPx()),
                        cornerRadius = CornerRadius(20.dp.toPx()),
                        style = Stroke(3.dp.toPx()),
                    )
                }
                drawRoundRect(lip, topLeft = Offset(0f, 4.dp.toPx()), size = size, cornerRadius = CornerRadius(16.dp.toPx()))
            }.background(Brush.verticalGradient(fill), CELL)
            .clickable(enabled = cell.unlocked, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag("level-${cell.id}"),
        contentAlignment = Alignment.Center,
    ) {
        if (cell.unlocked) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(cell.number, style = Kev.type.levelNumber)
                Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    repeat(3) { i ->
                        val on = i < cell.stars
                        Text(
                            // Pleine ou creuse : l'étoile gagnée ne se lit pas qu'à sa couleur.
                            if (on) "★" else "☆",
                            style =
                                Kev.type.small.copy(
                                    fontSize = 12.sp,
                                    color = if (on) Color(0xFFE09B1C) else Color(0xFFB08840),
                                    shadow = if (on) Shadow(Pal.Lumi.copy(alpha = 0.9f), Offset.Zero, 12f) else null,
                                ),
                        )
                    }
                }
            }
        } else {
            Image(KevIcons.Lock, null, Modifier.size(26.dp).offset(y = (-1).dp))
        }
    }
}

@Preview
@Composable
private fun MapPreview() {
    KevTheme { MapContent(MapViewModel.stateOf(SaveData()), {}, {}) }
}
