package dev.kevin.kevcascade.ui.level

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.progress.NextReward
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.result_streak
import dev.kevin.kevcascade.resources.reward_complete
import dev.kevin.kevcascade.resources.reward_left
import dev.kevin.kevcascade.resources.reward_left_one
import dev.kevin.kevcascade.resources.reward_next_world
import dev.kevin.kevcascade.ui.theme.Kev
import dev.kevin.kevcascade.ui.theme.Pal
import org.jetbrains.compose.resources.stringResource

private val TRACK = RoundedCornerShape(6.dp)
private val TRACK_FILL = Color(0x332B1D3A)
private val BAR_FILL = Brush.horizontalGradient(listOf(Color(0xFFF0A93A), Color(0xFFD9822B)))

/** Une série se fête à partir de deux jours d'affilée. */
private const val STREAK_SHOWN = 2

private fun worldName(w: WorldId): String = Levels.worlds.first { it.id == w }.name

/** La prochaine récompense, visible dès la victoire : l'album du monde et ce qu'il reste à gagner. */
@Composable
internal fun RewardBar(
    reward: NextReward,
    streak: Int,
    modifier: Modifier = Modifier,
) {
    val name = worldName(reward.world)
    val next = reward.next
    val text =
        when {
            reward.complete && next != null ->
                stringResource(Res.string.reward_complete, name) + " " + stringResource(Res.string.reward_next_world, worldName(next))
            reward.complete -> stringResource(Res.string.reward_complete, name)
            reward.left == 1 -> stringResource(Res.string.reward_left_one, name)
            else -> stringResource(Res.string.reward_left, name, reward.left)
        }
    Column(modifier.fillMaxWidth().testTag("result-reward"), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, style = Kev.type.small.copy(color = Pal.Ink), textAlign = TextAlign.Center)
        Box(
            Modifier
                .padding(top = 5.dp)
                .fillMaxWidth()
                .height(10.dp)
                .background(TRACK_FILL, TRACK),
        ) {
            val part = if (reward.total > 0) (reward.done.toFloat() / reward.total).coerceIn(0f, 1f) else 0f
            if (part > 0f) Box(Modifier.fillMaxWidth(part).fillMaxHeight().background(BAR_FILL, TRACK))
        }
        if (streak >= STREAK_SHOWN) {
            Text(
                stringResource(Res.string.result_streak, streak),
                style = Kev.type.small.copy(color = Pal.Ink.copy(alpha = 0.78f)),
                modifier = Modifier.padding(top = 5.dp).testTag("result-streak"),
            )
        }
    }
}
