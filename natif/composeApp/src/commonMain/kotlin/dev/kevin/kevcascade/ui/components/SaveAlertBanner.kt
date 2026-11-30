package dev.kevin.kevcascade.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.save_alert
import dev.kevin.kevcascade.resources.save_alert_ok
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.Pal
import org.jetbrains.compose.resources.stringResource

private val SHAPE = RoundedCornerShape(16.dp)

/** Bandeau « sauvegarde impossible » du web (`.save-alert`) : le jeu continue en mémoire, le joueur est prévenu. */
@Composable
fun SaveAlertBanner(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(visible, modifier, enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { -it / 2 }, exit = fadeOut()) {
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 10.dp, start = 12.dp, end = 12.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .shadow(18.dp, SHAPE)
                .background(Color(0xFF5A1F2B), SHAPE)
                .border(2.dp, Pal.Coral, SHAPE)
                .padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Assertive }
                .testTag("save-alert"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "⚠ " + stringResource(Res.string.save_alert),
                style = Kev.type.body.copy(color = Color.White),
                modifier = Modifier.weight(1f),
            )
            KevButton(stringResource(Res.string.save_alert_ok), onDismiss, Modifier.testTag("save-alert-close"))
        }
    }
}
