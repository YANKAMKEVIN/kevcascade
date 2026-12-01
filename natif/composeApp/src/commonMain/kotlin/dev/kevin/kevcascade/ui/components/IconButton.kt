package dev.kevin.kevcascade.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.Pal

private val SHAPE = RoundedCornerShape(14.dp)

/** Bouton-icône carré du web (`.icon-btn`) : encre translucide, filet de laiton, rétrécit sous le doigt. */
@Composable
fun KevIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(80))
    Box(
        modifier =
            modifier
                .size(48.dp)
                .scale(scale)
                .shadow(8.dp, SHAPE, clip = false)
                .background(Pal.IconFill, SHAPE)
                .border(1.dp, Pal.GoldBorder, SHAPE)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Image(icon, contentDescription = null, modifier = Modifier.size(24.dp))
    }
}

/** Bouton-icône avec son nom dessous : une action secondaire d'un écran d'accueil (cible de 64 dp au moins). */
@Composable
fun KevIconLabelButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, tween(80))
    Column(
        modifier
            .defaultMinSize(minWidth = 72.dp, minHeight = 72.dp)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier
                .size(48.dp)
                .scale(scale)
                .shadow(8.dp, SHAPE, clip = false)
                .background(Pal.IconFill, SHAPE)
                .border(1.dp, Pal.GoldBorder, SHAPE),
            contentAlignment = Alignment.Center,
        ) {
            Image(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        }
        Text(label, style = Kev.type.small.copy(shadow = Shadow(Color.Black.copy(alpha = 0.8f), Offset(0f, 1f), 6f)))
    }
}
