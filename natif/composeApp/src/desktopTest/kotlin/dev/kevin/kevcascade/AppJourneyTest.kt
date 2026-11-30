package dev.kevin.kevcascade

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.kevin.kevcascade.di.appModules
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.play.PlaySession
import dev.kevin.kevcascade.domain.repository.ProgressRepository
import dev.kevin.kevcascade.presentation.AppConfig
import dev.kevin.kevcascade.presentation.board.BoardCamera
import dev.kevin.kevcascade.presentation.feedback.SoundBank
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kit.save.MemoryStore
import dev.kevin.kit.ui.NoHaptics
import dev.kevin.kit.ui.NoSounds
import dev.kevin.kit.ui.PlatformServices
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Duration.Companion.minutes

/**
 * Parcours de l'interface complète (bureau, format téléphone) : titre, réglages, puis les 24 niveaux
 * joués au doigt (pièces glissées depuis le plateau d'outils, tournées avec les boutons), chacun réussi
 * avec 3 étoiles, jusqu'au retour à la carte. Mode rapide ; l'horloge est avancée image par image car
 * la boucle d'animation du plateau ne s'arrête jamais.
 */
@OptIn(ExperimentalTestApi::class)
class AppJourneyTest {
    @BeforeTest
    fun start() {
        stopKoin()
        startKoin {
            modules(
                appModules(
                    PlatformServices(MemoryStore(), NoHaptics, NoSounds, edgeSwipeBack = false),
                    AppConfig(fast = true, version = "test"),
                ),
            )
        }
    }

    @AfterTest
    fun stop() = stopKoin()

    private val repo get() = GlobalContext.get().get<ProgressRepository>()

    @Test
    fun theWholeGameIsPlayedThroughTheInterface() =
        runDesktopComposeUiTest(width = 420, height = 860, testTimeout = 10.minutes) {
            mainClock.autoAdvance = false
            setContent { TestHost { App() } }
            pumpUntil("title")

            onNodeWithTag("settings").performClick()
            pumpUntil("settings-dialog")
            onNodeWithTag("toggle-music").performClick()
            pump(2)
            assertEquals(false, repo.progress.value.settings.music)
            onNodeWithTag("toggle-music").performClick()
            onNodeWithTag("close-settings").performClick()
            pumpWhile("settings-dialog")
            pumpUntil("play")
            assertTrue(repo.progress.value.settings.music)

            onNodeWithTag("play").performClick()
            for ((i, level) in Levels.all.withIndex()) {
                pumpUntil("board")
                // Fin de la transition d'entrée (fondu et zoom de 380 ms) : le plateau est à sa place.
                pump(TRANSITION_FRAMES)
                for (p in level.solution) placeByTouch(level, p)
                onNodeWithTag("launch").performClick()
                pumpUntil("result", MAX_RUN_FRAMES)
                pump(2)
                assertEquals(3, count("star-on"), "étoiles du niveau ${level.id}")
                assertEquals(
                    3,
                    repo.progress.value.levels[level.id]
                        ?.stars,
                    level.id,
                )
                onNodeWithTag("next").performClick()
                pump(3)
                if (i < Levels.all.lastIndex) pumpWhile("result")
            }
            pumpUntil("map")
            val save = repo.progress.value
            assertEquals(Levels.all.size, save.levels.values.count { it.stars == 3 })
            assertEquals(Levels.all.size.toLong(), save.stats.wins)
        }

    @Test
    fun everySoundOfTheBankIsShipped() =
        runBlocking {
            for (name in SoundBank.ALL) {
                assertTrue(Res.readBytes("files/sons/$name.wav").size > 1000, name)
            }
        }

    /** Glisse la pièce du plateau d'outils au bon endroit (le doigt tient la pièce 1,1 m au-dessus), puis la tourne. */
    private fun ComposeUiTest.placeByTouch(
        level: LevelDef,
        p: Placement,
    ) {
        val before =
            repo.progress.value.drafts[level.id]
                .orEmpty()
                .size
        val board = onNodeWithTag("board").fetchSemanticsNode().boundsInRoot
        val tray = onNodeWithTag("piece-${p.kind.code}").fetchSemanticsNode().boundsInRoot
        val cam = BoardCamera.fit(board.width, board.height, BoardCamera.PAD_DP * density.density)
        val target =
            Offset(
                board.left + cam.toScreenX(p.x) - tray.left,
                board.top + cam.toScreenY(p.y + PlaySession.TOUCH_LIFT) - tray.top,
            )
        onNodeWithTag("piece-${p.kind.code}").performTouchInput {
            down(center)
            moveTo(center + (target - center) * 0.5f)
            moveTo(target - Offset(0f, cam.scale * 0.3f))
            moveTo(target)
            // Un dernier pas infime (moins d'une case) : le doigt s'immobilise sur la cible avant de se lever.
            moveTo(target + Offset(0f, 0.5f))
            up()
        }
        pump(2)
        val placed =
            repo.progress.value.drafts[level.id]
                .orEmpty()
        assertEquals(before + 1, placed.size, "pièce ${p.kind} non posée en (${p.x}, ${p.y}) au niveau ${level.id}")
        val tag = if (p.angle <= 180) "rot-right" else "rot-left"
        val where = "niveau ${level.id}, pièce posée ${placed[before]}, plateau $board, caméra $cam, cible $target"
        repeat(MAX_TURNS) { turn ->
            val cur = repo.progress.value.drafts[level.id]!![before]
            assertEquals(p.x, cur.x, 1e-9, "x après $turn tours ($where)")
            assertEquals(p.y, cur.y, 1e-9, "y après $turn tours ($where)")
            if (cur.angle == p.angle) return
            onNodeWithTag(tag).performClick()
            pump(1)
        }
        fail("Angle ${p.angle} jamais atteint au niveau ${level.id}")
    }

    private fun ComposeUiTest.exists(tag: String) =
        onAllNodes(
            hasTestTag(tag),
        ).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun ComposeUiTest.count(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun ComposeUiTest.pump(frames: Int) = repeat(frames) { mainClock.advanceTimeBy(FRAME_MS) }

    private fun ComposeUiTest.pumpUntil(
        tag: String,
        maxFrames: Int = MAX_UI_FRAMES,
    ) {
        repeat(maxFrames) {
            if (exists(tag)) return
            mainClock.advanceTimeBy(FRAME_MS)
        }
        fail("« $tag » jamais affiché\n" + onAllNodes(isRoot()).printToString())
    }

    private fun ComposeUiTest.pumpWhile(tag: String) {
        repeat(MAX_UI_FRAMES) {
            if (!exists(tag)) return
            mainClock.advanceTimeBy(FRAME_MS)
        }
        fail("« $tag » toujours affiché\n" + onAllNodes(isRoot()).printToString())
    }

    private companion object {
        const val FRAME_MS = 16L
        const val TRANSITION_FRAMES = 30
        const val MAX_UI_FRAMES = 300
        const val MAX_RUN_FRAMES = 2400
        const val MAX_TURNS = 26
    }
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
private fun TestHost(content: @Composable () -> Unit) {
    val owner = remember { ResumedOwner() }
    CompositionLocalProvider(LocalLifecycleOwner provides owner, content = content)
}
