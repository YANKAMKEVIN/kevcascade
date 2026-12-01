package dev.kevin.kevcascade.ui.album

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kevin.kevcascade.presentation.album.AlbumCard
import dev.kevin.kevcascade.presentation.album.AlbumPage
import dev.kevin.kevcascade.presentation.album.AlbumUiState
import dev.kevin.kevcascade.presentation.album.AlbumViewModel
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.album_card
import dev.kevin.kevcascade.resources.album_card_empty
import dev.kevin.kevcascade.resources.album_count
import dev.kevin.kevcascade.resources.album_empty
import dev.kevin.kevcascade.resources.album_title
import dev.kevin.kevcascade.resources.map_back
import dev.kevin.kevcascade.ui.board.BOARD_RATIO
import dev.kevin.kevcascade.ui.board.BoardPainter
import dev.kevin.kevcascade.ui.board.rememberSprites
import dev.kevin.kevcascade.ui.components.KevIconButton
import dev.kevin.kevcascade.ui.components.KevIcons
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.Pal
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private const val PER_ROW = 4
private val PAGE = RoundedCornerShape(22.dp)
private val SLOT = RoundedCornerShape(6.dp)
private val PAGE_FILL = Color(20, 16, 34).copy(alpha = 0.92f)
private val SLOT_FILL = Color(0xFF241C38)

@Composable
fun AlbumScreen(vm: AlbumViewModel = koinViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    AlbumContent(state, onBack = { vm.back() }, onOpen = vm::open)
}

/** L'album : une page par monde, la carte postale de chaque niveau réussi et l'emplacement des cartes à gagner. */
@Composable
fun AlbumContent(
    state: AlbumUiState,
    onBack: () -> Unit,
    onOpen: (AlbumCard) -> Unit,
) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val sprites = rememberSprites()
    val painter = remember(sprites) { BoardPainter(sprites) }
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
            }.testTag("album"),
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
                    Text(stringResource(Res.string.album_title), style = Kev.type.screenTitle, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(Res.string.album_count, state.got, state.total),
                        style = Kev.type.body.copy(fontWeight = FontWeight.ExtraBold, color = Pal.Lumi),
                        modifier = Modifier.testTag("album-count"),
                    )
                }
            }
            if (state.got == 0) {
                item {
                    Text(
                        stringResource(Res.string.album_empty),
                        style = Kev.type.body.copy(color = Pal.Paper.copy(alpha = 0.85f)),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    )
                }
            }
            items(state.pages, key = { it.world.code }) { AlbumPageCard(it, painter, onOpen) }
        }
    }
}

@Composable
private fun AlbumPageCard(
    page: AlbumPage,
    painter: BoardPainter,
    onOpen: (AlbumCard) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(PAGE_FILL, PAGE)
            .border(1.dp, Pal.Brass.copy(alpha = if (page.complete) 0.9f else 0.35f), PAGE)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(page.name, style = Kev.type.worldTitle, modifier = Modifier.weight(1f))
            Text(
                stringResource(Res.string.album_count, page.got, page.cards.size),
                style = Kev.type.small.copy(color = Pal.Paper.copy(alpha = 0.85f)),
            )
        }
        for (row in page.cards.chunked(PER_ROW)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (card in row) AlbumSlot(card, painter, Modifier.weight(1f)) { onOpen(card) }
                repeat(PER_ROW - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** Une case de l'album : la carte postale gagnée (un toucher rouvre le niveau) ou son emplacement vide. */
@Composable
private fun AlbumSlot(
    card: AlbumCard,
    painter: BoardPainter,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val label =
        if (card.won) {
            stringResource(Res.string.album_card, card.id, card.name)
        } else {
            stringResource(Res.string.album_card_empty, card.id)
        }
    Column(
        modifier
            .clickable(enabled = card.won, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag("postcard-${card.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (card.won) {
            WonCard(card, painter, Modifier.fillMaxWidth())
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    // Même encombrement qu'une carte gagnée (cadre de 5 dp autour de la scène).
                    .padding(5.dp)
                    .aspectRatio(BOARD_RATIO)
                    .background(SLOT_FILL, SLOT)
                    .border(1.dp, Pal.Paper.copy(alpha = 0.25f), SLOT),
                contentAlignment = Alignment.Center,
            ) {
                Image(KevIcons.Lock, null, Modifier.size(24.dp))
            }
        }
        Text(
            if (card.won) {
                "${card.number} · " +
                    "★".repeat(
                        card.stars,
                    ) + "☆".repeat((MAX_STARS - card.stars).coerceAtLeast(0))
            } else {
                card.number
            },
            style = Kev.type.small.copy(color = if (card.won) Pal.Lumi else Pal.Paper.copy(alpha = 0.7f)),
            maxLines = 1,
        )
    }
}

private const val MAX_STARS = 3
