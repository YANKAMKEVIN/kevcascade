package dev.kevin.kevcascade.ui.level

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kevin.kevcascade.presentation.level.LevelResult
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.result_done
import dev.kevin.kevcascade.resources.result_label
import dev.kevin.kevcascade.resources.result_map
import dev.kevin.kevcascade.resources.result_next
import dev.kevin.kevcascade.resources.result_retry
import dev.kevin.kevcascade.resources.result_sparks
import dev.kevin.kevcascade.resources.result_title_1
import dev.kevin.kevcascade.resources.result_title_2
import dev.kevin.kevcascade.resources.result_title_3
import dev.kevin.kevcascade.ui.components.ButtonStyle
import dev.kevin.kevcascade.ui.components.KevButton
import dev.kevin.kevcascade.ui.components.KevIcons
import dev.kevin.kevcascade.ui.components.ModalCard
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.KevTheme
import dev.kevin.kevcascade.ui.theme.Pal
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Rebond des étoiles (`@keyframes star`, cubic-bezier(.2, 1.6, .4, 1)). */
private val STAR_EASING = CubicBezierEasing(0.2f, 1.6f, 0.4f, 1f)

/** Fenêtre de victoire du web : titre selon les étoiles, trois étoiles qui jaillissent, étincelles, Rejouer / Suivant / Carte. */
@Composable
fun ResultDialog(
    result: LevelResult,
    compact: Boolean,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onMap: () -> Unit,
) {
    val title =
        when (result.stars) {
            1 -> Res.string.result_title_1
            2 -> Res.string.result_title_2
            else -> Res.string.result_title_3
        }
    val label = stringResource(Res.string.result_label)
    ModalCard(
        compact = compact,
        maxWidth = if (compact) 520.dp else 380.dp,
        modifier =
            Modifier
                .semantics {
                    contentDescription = label
                }.testTag("result"),
    ) {
        Text(
            stringResource(title),
            style = Kev.type.modalTitle.copy(fontSize = if (compact) Kev.type.modalTitle.fontSize * 0.8f else Kev.type.modalTitle.fontSize),
        )
        Row(Modifier.padding(top = if (compact) 4.dp else 10.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) { i -> BigStar(i < result.stars, i, if (compact) 44.dp else 58.dp) }
        }
        Text(
            if (result.total >
                0
            ) {
                stringResource(Res.string.result_sparks, result.sparks, result.total)
            } else {
                stringResource(Res.string.result_done)
            },
            style = Kev.type.small.copy(color = Pal.Ink.copy(alpha = 0.75f)),
            modifier = Modifier.testTag("result-sparks"),
        )
        Spacer(Modifier.height(if (compact) 10.dp else 18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KevButton(stringResource(Res.string.result_retry), onRetry, Modifier.testTag("retry"), style = ButtonStyle.SECONDARY)
            KevButton(stringResource(Res.string.result_next), onNext, Modifier.testTag("next"))
        }
        Spacer(Modifier.height(if (compact) 10.dp else 18.dp))
        KevButton(stringResource(Res.string.result_map), onMap, Modifier.testTag("result-map"), style = ButtonStyle.SECONDARY)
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
        if (on) t.animateTo(1f, tween(500, delayMillis = 150 + index * 220, easing = STAR_EASING))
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
                        drawCircle(
                            androidx.compose.ui.graphics.Brush.radialGradient(
                                listOf(
                                    androidx.compose.ui.graphics
                                        .Color(255, 190, 60)
                                        .copy(alpha = 0.55f),
                                    androidx.compose.ui.graphics.Color.Transparent,
                                ),
                                radius = this.size.minDimension * 0.75f,
                            ),
                            radius = this.size.minDimension * 0.75f,
                        )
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
