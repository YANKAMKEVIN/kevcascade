package dev.kevin.kevcascade

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.printToString
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.test.fail

/** Durée d'une image des parcours : l'horloge est avancée à la main, la boucle du plateau ne s'arrête jamais. */
internal const val FRAME_MS = 16L

/** Images d'une transition d'écran (fondu et zoom de 380 ms). */
internal const val TRANSITION_FRAMES = 30
internal const val MAX_UI_FRAMES = 300

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.exists(tag: String) =
    onAllNodes(
        hasTestTag(tag),
    ).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.count(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.pump(frames: Int) = repeat(frames) { mainClock.advanceTimeBy(FRAME_MS) }

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.pumpUntil(
    tag: String,
    maxFrames: Int = MAX_UI_FRAMES,
) {
    repeat(maxFrames) {
        if (exists(tag)) return
        mainClock.advanceTimeBy(FRAME_MS)
    }
    fail("« $tag » jamais affiché\n" + onAllNodes(isRoot()).printToString())
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.pumpWhile(tag: String) {
    repeat(MAX_UI_FRAMES) {
        if (!exists(tag)) return
        mainClock.advanceTimeBy(FRAME_MS)
    }
    fail("« $tag » toujours affiché\n" + onAllNodes(isRoot()).printToString())
}

/** Cycle de vie « au premier plan » : la fenêtre de bureau le fournit, pas l'hôte de test. */
private class ResumedOwner : LifecycleOwner {
    private val registry = LifecycleRegistry.createUnsafe(this)
    override val lifecycle: Lifecycle get() = registry

    init {
        registry.currentState = Lifecycle.State.RESUMED
    }
}

@Composable
internal fun TestHost(content: @Composable () -> Unit) {
    val owner = remember { ResumedOwner() }
    CompositionLocalProvider(LocalLifecycleOwner provides owner, content = content)
}
