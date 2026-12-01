package dev.kevin.kevcascade

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import dev.kevin.kevcascade.di.appModules
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.presentation.AppConfig
import dev.kevin.kit.save.MemoryStore
import dev.kevin.kit.ui.NoHaptics
import dev.kevin.kit.ui.NoSounds
import dev.kevin.kit.ui.PlatformServices
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/**
 * La grille de QA des meilleurs jeux mobiles, vérifiée sur l'interface réelle au format d'un petit téléphone
 * (360 × 800 dp, densité 1 : un pixel vaut un dp) : un seul gros bouton sous le pouce, des cibles d'au
 * moins 44 dp, un toucher du titre au plateau, un échec qui se relance d'un toucher, un album à portée.
 */
@OptIn(ExperimentalTestApi::class)
class QaGridTest {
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

    private fun phone(block: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT, testTimeout = 3.minutes) {
            mainClock.autoAdvance = false
            setContent { TestHost { App() } }
            pumpUntil("title")
            pump(2)
            block()
        }

    private fun ComposeUiTest.bounds(tag: String): Rect = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    /** Toutes les cibles qu'un doigt peut toucher sur l'écran courant (zones cliquables activées). */
    private fun ComposeUiTest.assertTargetsAreBigEnough(screen: String) {
        val targets = onAllNodes(hasClickAction() and ENABLED).fetchSemanticsNodes()
        assertTrue(targets.isNotEmpty(), "aucune cible sur $screen")
        for (n in targets) {
            val b = n.boundsInRoot
            val what = n.config.getOrNull(SemanticsProperties.TestTag) ?: n.config.toString()
            assertTrue(b.width >= MIN_TARGET && b.height >= MIN_TARGET, "cible trop petite sur $screen : $what (${b.width} × ${b.height})")
        }
    }

    @Test
    fun theTitleHasOneBigButtonUnderTheThumb() =
        phone {
            val play = bounds("play")
            assertTrue(play.width >= MAIN_WIDTH, "largeur de Jouer : ${play.width}")
            assertTrue(play.height >= MAIN_HEIGHT, "hauteur de Jouer : ${play.height}")
            val at = play.center.y / HEIGHT
            assertTrue(at in THUMB_ZONE, "Jouer est à ${at * 100} % de la hauteur")
            // Le reste est petit et rangé dessous : rien ne dispute la vedette au bouton principal.
            for (tag in listOf("open-map", "open-album", "settings")) {
                val b = bounds(tag)
                assertTrue(b.top >= play.bottom, "$tag doit être sous Jouer")
                assertTrue(b.width * b.height < play.width * play.height / 2, "$tag est trop gros")
            }
            assertTargetsAreBigEnough("le titre")
        }

    @Test
    fun oneTapLeadsFromTheTitleToTheBoard() =
        phone {
            onNodeWithTag("play").performClick()
            pumpUntil("board")
            pump(TRANSITION_FRAMES)
            // Le plateau occupe l'essentiel de l'écran, et Lancer est la plus grosse cible, en bas.
            val board = bounds("board")
            assertTrue(board.height >= HEIGHT * 0.5f, "hauteur du plateau : ${board.height}")
            val launch = bounds("launch")
            assertTrue(launch.height >= MAIN_HEIGHT, "hauteur de Lancer : ${launch.height}")
            assertTrue(launch.width >= LAUNCH_WIDTH, "largeur de Lancer : ${launch.width}")
            assertTrue(launch.top >= board.bottom, "Lancer doit être sous le plateau")
            onNodeWithTag("launch").assertTextEquals("Lancer")
            assertTargetsAreBigEnough("le niveau")
        }

    @Test
    fun aFailedRunIsRelaunchedInOneTap() =
        phone {
            onNodeWithTag("play").performClick()
            pumpUntil("board")
            pump(TRANSITION_FRAMES)
            // Lancer sans rien poser : Lumi rate la lanterne, la bulle dit pourquoi, puis l'atelier revient seul.
            onNodeWithTag("launch").performClick()
            pump(1)
            onNodeWithTag("launch").assertTextEquals("Arrêter")
            pumpUntil("toast", MAX_FAIL_FRAMES)
            repeat(RETURN_FRAMES) { pump(1) }
            onNodeWithTag("launch").assertTextEquals("Relancer")
            // Aucun écran intermédiaire : le même bouton relance aussitôt.
            onNodeWithTag("launch").performClick()
            pump(1)
            onNodeWithTag("launch").assertTextEquals("Arrêter")
            assertEquals(false, exists("result"))
        }

    @Test
    fun theAlbumIsOneTapFromTheTitle() =
        phone {
            onNodeWithTag("open-album").performClick()
            pumpUntil("album")
            pump(TRANSITION_FRAMES)
            onNodeWithTag("album-count").assertTextEquals("0 / ${Levels.all.size} cartes")
            assertTrue(exists("postcard-1-1"))
            assertTargetsAreBigEnough("l'album")
            onNodeWithTag("back").performClick()
            pumpUntil("play")
        }

    @Test
    fun theMapOffersTheAlbumAndBigEnoughLevels() =
        phone {
            onNodeWithTag("open-map").performClick()
            pumpUntil("map")
            pump(TRANSITION_FRAMES)
            assertTargetsAreBigEnough("la carte")
            val cell = bounds("level-1-1")
            assertTrue(cell.width >= MIN_TARGET && cell.height >= MIN_TARGET)
            onNodeWithTag("open-album").performClick()
            pumpUntil("album")
        }

    private companion object {
        const val WIDTH = 360
        const val HEIGHT = 800

        /** Plus petite cible acceptée (dp). */
        const val MIN_TARGET = 44f

        /** Bouton principal : au moins 240 × 52 dp, centré entre 70 % et 80 % de la hauteur. */
        const val MAIN_WIDTH = 240f
        const val MAIN_HEIGHT = 52f
        val THUMB_ZONE = 0.70f..0.80f

        /** Lancer partage sa ligne avec les trois outils de la pièce choisie : il garde le reste de la largeur. */
        const val LAUNCH_WIDTH = 160f
        const val MAX_FAIL_FRAMES = 2400

        /** Une seconde d'images à 60 Hz : le retour à l'atelier doit tenir dedans. */
        const val RETURN_FRAMES = 60

        val ENABLED = SemanticsMatcher("activée") { it.config.getOrNull(SemanticsProperties.Disabled) == null }
    }
}
