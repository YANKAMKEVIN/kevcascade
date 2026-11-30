package dev.kevin.kevcascade.android

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.play.PlaySession
import dev.kevin.kevcascade.domain.repository.ProgressRepository
import dev.kevin.kevcascade.presentation.board.BoardCamera
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import java.io.File

/**
 * Parcours complet sur un vrai Android : titre, réglages, puis tout l'Établi joué au doigt (pièces glissées
 * depuis le plateau d'outils, tournées avec les boutons), chaque niveau réussi avec 3 étoiles, puis retour
 * système vers la carte. Captures d'écran à chaque étape (récupérées par la CI).
 */
@RunWith(AndroidJUnit4::class)
class GameJourneyTest {
    @get:Rule
    val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val repo get() = GlobalContext.get().get<ProgressRepository>()

    @Before
    fun launch() {
        context
            .getSharedPreferences(MainActivity.STORE, 0)
            .edit()
            .clear()
            .commit()
        rule.mainClock.autoAdvance = false
        scenario = ActivityScenario.launch(Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_FAST, true))
    }

    @After
    fun close() = scenario.close()

    @Test
    fun workshopWorld() {
        rule.pumpUntil("title")
        capture("01-titre")
        rule.onNodeWithTag("settings").performClick()
        rule.pumpUntil("settings-dialog")
        capture("02-reglages")
        rule.onNodeWithTag("close-settings").performClick()
        rule.pumpWhile("settings-dialog")
        rule.pumpUntil("play")
        rule.onNodeWithTag("play").performClick()
        val world = Levels.all.filter { it.world == WorldId.ETABLI }
        for ((i, level) in world.withIndex()) {
            rule.pumpUntil("board")
            // Fin de la transition d'entrée (fondu et zoom de 380 ms) : le plateau est à sa place.
            rule.pump(TRANSITION_FRAMES)
            if (i == 0) capture("03-premier-niveau")
            for (p in level.solution) placeByTouch(level, p)
            if (i == 0) capture("04-pieces-posees")
            rule.onNodeWithTag("launch").performClick()
            if (i == 0) {
                rule.pump(20)
                capture("05-reaction")
            }
            rule.pumpUntil("result", MAX_RUN_FRAMES)
            rule.pump(3)
            assertEquals("étoiles du niveau ${level.id}", 3, rule.count("star-on"))
            if (i == 0) capture("06-resultat")
            rule.onNodeWithTag("next").performClick()
            rule.pump(3)
            rule.pumpWhile("result")
        }
        // Retour système depuis le niveau suivant : la carte des dioramas.
        rule.pumpUntil("board")
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.pumpUntil("map")
        capture("07-carte")
        assertEquals(
            world.size,
            repo.progress.value.levels.values
                .count { it.stars == 3 },
        )
    }

    private fun placeByTouch(
        level: LevelDef,
        p: Placement,
    ) {
        val before =
            repo.progress.value.drafts[level.id]
                .orEmpty()
                .size
        val board = rule.onNodeWithTag("board").fetchSemanticsNode().boundsInRoot
        val tray = rule.onNodeWithTag("piece-${p.kind.code}").fetchSemanticsNode().boundsInRoot
        val cam = BoardCamera.fit(board.width, board.height, BoardCamera.PAD_DP * rule.density.density)
        val target =
            Offset(
                board.left + cam.toScreenX(p.x) - tray.left,
                board.top + cam.toScreenY(p.y + PlaySession.TOUCH_LIFT) - tray.top,
            )
        rule.onNodeWithTag("piece-${p.kind.code}").performTouchInput {
            down(center)
            moveTo(center + (target - center) * 0.5f)
            moveTo(target - Offset(0f, cam.scale * 0.3f))
            moveTo(target)
            // Un dernier pas infime (moins d'une case) : le doigt s'immobilise sur la cible avant de se lever.
            moveTo(target + Offset(0f, 0.5f))
            up()
        }
        rule.pump(2)
        assertEquals(
            "pièce ${p.kind} au niveau ${level.id}",
            before + 1,
            repo.progress.value.drafts[level.id]
                .orEmpty()
                .size,
        )
        val tag = if (p.angle <= 180) "rot-right" else "rot-left"
        repeat(MAX_TURNS) {
            if (repo.progress.value.drafts[level.id]!![before]
                    .angle == p.angle
            ) {
                return
            }
            rule.onNodeWithTag(tag).performClick()
            rule.pump(1)
        }
        fail("Angle ${p.angle} jamais atteint au niveau ${level.id}")
    }

    private fun capture(name: String) {
        rule.pump(1)
        rule.waitForIdle()
        val shot: Bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return
        val dir = File(context.getExternalFilesDir(null), "captures").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    }

    private fun ComposeTestRule.exists(tag: String) =
        onAllNodes(
            hasTestTag(tag),
        ).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun ComposeTestRule.count(tag: String) = onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun ComposeTestRule.pump(frames: Int) = repeat(frames) { mainClock.advanceTimeBy(FRAME_MS) }

    private fun ComposeTestRule.pumpUntil(
        tag: String,
        maxFrames: Int = MAX_UI_FRAMES,
    ) {
        repeat(maxFrames) {
            if (exists(tag)) return
            mainClock.advanceTimeBy(FRAME_MS)
        }
        fail("« $tag » jamais affiché\n" + onAllNodes(isRoot()).printToString())
    }

    private fun ComposeTestRule.pumpWhile(tag: String) {
        repeat(MAX_UI_FRAMES) {
            if (!exists(tag)) return
            mainClock.advanceTimeBy(FRAME_MS)
        }
        fail("« $tag » toujours affiché\n" + onAllNodes(isRoot()).printToString())
    }

    private companion object {
        const val FRAME_MS = 16L
        const val TRANSITION_FRAMES = 30
        const val MAX_UI_FRAMES = 600
        const val MAX_RUN_FRAMES = 3000
        const val MAX_TURNS = 26
        const val PNG_QUALITY = 100
    }
}
