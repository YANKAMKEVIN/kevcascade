package dev.kevin.kevcascade.ui.level

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kevin.kevcascade.domain.progress.Feat
import dev.kevin.kevcascade.domain.progress.Praise
import dev.kevin.kevcascade.presentation.level.LevelResult
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.feat_all_sparks
import dev.kevin.kevcascade.resources.feat_big_chain
import dev.kevin.kevcascade.resources.feat_first_try
import dev.kevin.kevcascade.resources.feat_lantern
import dev.kevin.kevcascade.resources.feat_missed_spark_one
import dev.kevin.kevcascade.resources.feat_missed_sparks
import dev.kevin.kevcascade.resources.praise_0
import dev.kevin.kevcascade.resources.praise_1
import dev.kevin.kevcascade.resources.praise_2
import dev.kevin.kevcascade.resources.praise_3
import dev.kevin.kevcascade.resources.praise_4
import dev.kevin.kevcascade.resources.praise_5
import dev.kevin.kevcascade.resources.praise_6
import dev.kevin.kevcascade.resources.praise_7
import dev.kevin.kevcascade.resources.result_done
import dev.kevin.kevcascade.resources.result_label
import dev.kevin.kevcascade.resources.result_map
import dev.kevin.kevcascade.resources.result_next
import dev.kevin.kevcascade.resources.result_postcard
import dev.kevin.kevcascade.resources.result_retry
import dev.kevin.kevcascade.resources.result_sparks
import dev.kevin.kevcascade.ui.components.ButtonStyle
import dev.kevin.kevcascade.ui.components.KevButton
import dev.kevin.kevcascade.ui.components.KevIcons
import dev.kevin.kevcascade.ui.components.ModalCard
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.KevTheme
import dev.kevin.kevcascade.ui.theme.Pal
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Rebond des étoiles (`@keyframes star`, cubic-bezier(.2, 1.6, .4, 1)). */
private val STAR_EASING = CubicBezierEasing(0.2f, 1.6f, 0.4f, 1f)

/** Les éléments de la fenêtre arrivent un par un, toutes les 300 ms. */
private const val STAGGER_MS = 300
private const val REVEAL_MS = 260

/** Hauteur du bouton principal (hors lèvre) : la cible la plus grosse de l'écran. */
private val NEXT_HEIGHT = 60.dp

private val TITLES =
    listOf(
        Res.string.praise_0,
        Res.string.praise_1,
        Res.string.praise_2,
        Res.string.praise_3,
        Res.string.praise_4,
        Res.string.praise_5,
        Res.string.praise_6,
        Res.string.praise_7,
    )

internal fun praiseTitle(praise: Praise): StringResource = TITLES[praise.title.coerceIn(0, TITLES.lastIndex)]

/** La phrase qui nomme la performance. */
@Composable
internal fun featText(praise: Praise): String =
    when (praise.feat) {
        Feat.FIRST_TRY -> stringResource(Res.string.feat_first_try)
        Feat.ALL_SPARKS -> stringResource(Res.string.feat_all_sparks, praise.value)
        Feat.BIG_CHAIN -> stringResource(Res.string.feat_big_chain, praise.value)
        Feat.MISSED_SPARKS ->
            if (praise.value == 1) {
                stringResource(Res.string.feat_missed_spark_one)
            } else {
                stringResource(Res.string.feat_missed_sparks, praise.value)
            }
        Feat.LANTERN -> stringResource(Res.string.feat_lantern)
    }

/**
 * Fenêtre de victoire : un titre qui change, la carte postale de la scène finale, les étoiles, la phrase
 * qui nomme la performance, l'album du monde qui se remplit, puis un seul gros bouton « Suivant ».
 * Les éléments arrivent en cascade sans jamais bloquer : les boutons répondent dès la première image.
 */
@Composable
fun ResultDialog(
    result: LevelResult,
    compact: Boolean,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onMap: () -> Unit,
    postcard: (@Composable (Modifier) -> Unit)? = null,
) {
    val label = stringResource(Res.string.result_label)
    ModalCard(
        compact = compact,
        maxWidth = if (compact) 560.dp else 380.dp,
        modifier = Modifier.semantics { contentDescription = label }.testTag("result"),
    ) {
        Text(
            stringResource(praiseTitle(result.praise)),
            style = Kev.type.modalTitle.copy(fontSize = if (compact) Kev.type.modalTitle.fontSize * 0.8f else Kev.type.modalTitle.fontSize),
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("result-title"),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = if (compact) 6.dp else 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (postcard != null) {
                val card = stringResource(Res.string.result_postcard)
                postcard(
                    Modifier
                        .width(if (compact) 84.dp else 118.dp)
                        .reveal(1)
                        .semantics { contentDescription = card }
                        .testTag("result-postcard"),
                )
            }
            Column(Modifier.weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
                    repeat(3) { i -> BigStar(i < result.stars, i, if (compact) 38.dp else 46.dp) }
                }
                Text(
                    featText(result.praise),
                    style = Kev.type.bodyBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp).reveal(2).testTag("result-feat"),
                )
                Text(
                    if (result.total > 0) {
                        stringResource(Res.string.result_sparks, result.sparks, result.total)
                    } else {
                        stringResource(Res.string.result_done)
                    },
                    style = Kev.type.small.copy(color = Pal.Ink.copy(alpha = 0.78f)),
                    modifier = Modifier.padding(top = 4.dp).reveal(2).testTag("result-sparks"),
                )
            }
        }
        result.reward?.let { RewardBar(it, result.streak, Modifier.padding(top = if (compact) 8.dp else 14.dp).reveal(3)) }
        Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
        KevButton(
            stringResource(Res.string.result_next),
            onNext,
            Modifier.fillMaxWidth().height(NEXT_HEIGHT).testTag("next"),
            style = ButtonStyle.GO,
            large = true,
        )
        Row(Modifier.padding(top = if (compact) 6.dp else 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KevButton(stringResource(Res.string.result_retry), onRetry, Modifier.testTag("retry"), style = ButtonStyle.SECONDARY)
            KevButton(stringResource(Res.string.result_map), onMap, Modifier.testTag("result-map"), style = ButtonStyle.SECONDARY)
        }
    }
}

/** Apparition en cascade : l'élément [step] monte en fondu [step] × 300 ms après l'ouverture (il reste présent pour les tests). */
@Composable
private fun Modifier.reveal(step: Int): Modifier {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(REVEAL_MS, delayMillis = step * STAGGER_MS)) }
    return graphicsLayer {
        alpha = t.value
        translationY = (1 - t.value) * 10.dp.toPx()
    }
}

@Composable
private fun BigStar(
    on: Boolean,
    index: Int,
    size: Dp,
) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(on) {
        if (on) t.animateTo(1f, tween(500, delayMillis = 150 + index * STAGGER_MS, easing = STAR_EASING))
    }
    Image(
        KevIcons.Star,
        contentDescription = null,
        modifier =
            Modifier
                .size(size)
                .drawBehind {
                    // Halo doré (`drop-shadow(0 0 10px rgba(255, 190, 60, .9))`).
                    if (on && t.value > 0f) {
                        val r = this.size.minDimension * 0.75f
                        drawCircle(Brush.radialGradient(listOf(Color(255, 190, 60).copy(alpha = 0.55f), Color.Transparent), radius = r), r)
                    }
                }.graphicsLayer {
                    if (on) {
                        val s = 0.2f + 0.8f * t.value
                        scaleX = s
                        scaleY = s
                        rotationZ = -40f * (1 - t.value)
                        alpha = if (t.value > 0f) 1f else 0.25f
                    } else {
                        scaleX = 0.6f
                        scaleY = 0.6f
                        alpha = 0.25f
                    }
                }.testTag(if (on) "star-on" else "star-off"),
    )
}

@Preview
@Composable
private fun ResultPreview() {
    KevTheme { ResultDialog(LevelResult(2, 1, 2), compact = false, {}, {}, {}) }
}
