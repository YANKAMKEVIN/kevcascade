package dev.kevin.kevcascade.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.Pal

/** Styles de bouton du web : `.btn` (or), `.btn.go` (lumière), `.btn.stop` (corail), `.btn.secondary` (encre). */
enum class ButtonStyle(
    val fill: List<Color>,
    val stops: List<Float>,
    val lip: Color,
    val text: Color,
) {
    GOLD(listOf(Color(0xFFF6D37C), Color(0xFFD9A441), Color(0xFFB8822B)), listOf(0f, 0.55f, 1f), Color(0xFF7A5420), Pal.Ink),
    GO(listOf(Color(0xFFFFE39A), Color(0xFFFFCF5A), Color(0xFFF0A93A)), listOf(0f, 0.5f, 1f), Color(0xFF7A5420), Pal.Ink),
    STOP(listOf(Color(0xFFFF8F80), Color(0xFFFF6B5B), Color(0xFFC9473A)), listOf(0f, 0.55f, 1f), Color(0xFF7D2B22), Color.White),
    SECONDARY(listOf(Color(0xFF3D2F57), Color(0xFF2B1D3A), Color(0xFF2B1D3A)), listOf(0f, 1f, 1f), Color(0xFF160E22), Pal.Paper),
}

private val SHAPE = RoundedCornerShape(16.dp)
private val LIP = 4.dp
private val PRESSED = 3.dp

/** Grisé comme `filter: grayscale(0.8) brightness(0.7)` du web. */
fun Color.grayed(): Color {
    val l = 0.2126f * red + 0.7152f * green + 0.0722f * blue
    val k = 0.7f
    return Color((red + (l - red) * 0.8f) * k, (green + (l - green) * 0.8f) * k, (blue + (l - blue) * 0.8f) * k, alpha)
}

/**
 * Bouton laqué du jeu : dégradé vertical, liseré clair, lèvre sombre de 4 dp en dessous ;
 * il s'enfonce de 3 dp sous le doigt, comme `.btn:active`.
 */
@Composable
fun KevButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.GOLD,
    enabled: Boolean = true,
    large: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val down by animateDpAsState(if (pressed && enabled) PRESSED else 0.dp, tween(80))
    val lip = LIP - down
    val fill = if (enabled) style.fill else style.fill.map { it.grayed() }
    val lipColor = if (enabled) style.lip else style.lip.grayed()
    val textColor = if (enabled) style.text else style.text.grayed()
    Box(
        modifier =
            modifier
                .defaultMinSize(minWidth = if (large) 132.dp else 0.dp, minHeight = 48.dp + LIP)
                .padding(bottom = LIP)
                .offset(y = down)
                .shadow(10.dp, SHAPE, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                .drawBehind {
                    drawRoundRect(lipColor, topLeft = Offset(0f, lip.toPx()), size = size, cornerRadius = CornerRadius(16.dp.toPx()))
                }.background(
                    Brush.verticalGradient(*fill.indices.map { style.stops[it] to fill[it] }.toTypedArray()),
                    SHAPE,
                ).drawBehind {
                    // Reflet du haut (`inset 0 1px 0 rgba(255,255,255,.6)`).
                    drawLine(
                        Color.White.copy(alpha = if (style == ButtonStyle.SECONDARY) 0.15f else 0.6f),
                        Offset(16.dp.toPx(), 1.dp.toPx()),
                        Offset(size.width - 16.dp.toPx(), 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }.clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = (if (large) Kev.type.buttonLarge else Kev.type.button).copy(color = textColor),
            textAlign = TextAlign.Center,
        )
    }
}
