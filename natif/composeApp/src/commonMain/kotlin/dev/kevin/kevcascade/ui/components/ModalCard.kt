package dev.kevin.kevcascade.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kevin.kevcascade.ui.theme.Pal

private val SHAPE = RoundedCornerShape(26.dp)

/** Rebond de `@keyframes rise` (cubic-bezier(.2, 1.4, .4, 1)). */
private val RISE = CubicBezierEasing(0.2f, 1.4f, 0.4f, 1f)

/**
 * Fenêtre du web (`.modal-back` + `.modal`) : voile sombre, carte crème cerclée de laiton qui monte en rebondissant.
 * Un toucher sur le voile appelle [onDismiss] (s'il est fourni).
 */
@Composable
fun ModalCard(
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
    maxWidth: Dp = 380.dp,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(350, easing = RISE)) }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = rise.value.coerceIn(0f, 1f) }
            .background(Color(0x9E060814))
            .clickable(remember { MutableInteractionSource() }, indication = null) { onDismiss?.invoke() }
            .padding(if (compact) 10.dp else 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val t = rise.value
                        translationY = (1 - t) * 30.dp.toPx()
                        val s = 0.92f + 0.08f * t
                        scaleX = s
                        scaleY = s
                    }.shadow(30.dp, SHAPE)
                    .border(3.dp, Pal.Brass, SHAPE)
                    .background(Brush.verticalGradient(listOf(Pal.Cream, Pal.CreamDeep)), SHAPE)
                    // Un toucher sur la carte ne ferme pas la fenêtre (sans en faire un bouton pour les lecteurs d'écran).
                    .pointerInput(Unit) { detectTapGestures { } }
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (compact) 20.dp else 22.dp, vertical = if (compact) 14.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}
