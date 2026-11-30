package dev.kevin.kevcascade.presentation

import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.WORLD_H
import dev.kevin.kevcascade.domain.model.WORLD_W
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.play.HapticCue
import dev.kevin.kevcascade.domain.play.UiCue
import dev.kevin.kevcascade.domain.sim.ActorKind
import dev.kevin.kevcascade.domain.sim.SimEvent
import dev.kevin.kevcascade.domain.sim.Simulation
import dev.kevin.kevcascade.presentation.board.BoardCamera
import dev.kevin.kevcascade.presentation.board.BoardEffects
import dev.kevin.kevcascade.presentation.feedback.SoundBank
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import dev.kevin.kevcascade.presentation.navigation.Route
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameFeedbackTest {
    @Test
    fun soundsFollowTheWorldAndTheSettings() {
        val w = TestWorld()
        w.feedback.ui(UiCue.LAUNCH)
        assertEquals(
            "ui_launch_etabli",
            w.sounds.played
                .last()
                .first,
        )
        w.feedback.enterWorld(WorldId.TOITS)
        assertEquals("musique_toits", w.sounds.looping)
        w.feedback.events(listOf(SimEvent.Goal(1.0, 1.0), SimEvent.Domino(0.0, 0.0, 42)))
        assertEquals(
            listOf("lanterne_toits", "domino_toits_9"),
            w.sounds.played
                .takeLast(2)
                .map { it.first },
        )
        w.repo.update { it.copy(settings = it.settings.copy(sfx = false, music = false, haptics = false)) }
        val before = w.sounds.played.size
        w.feedback.ui(UiCue.TAP)
        w.feedback.events(listOf(SimEvent.Goal(1.0, 1.0)))
        w.feedback.haptic(HapticCue.GOAL)
        w.feedback.music()
        assertEquals(before, w.sounds.played.size)
        assertTrue(w.haptics.calls.isEmpty())
        assertNull(w.sounds.looping)
    }

    @Test
    fun impactsAreRateLimitedAndScaledBySpeed() {
        val w = TestWorld()
        val hit = SimEvent.Impact(0.0, 0.0, 4.5, ActorKind.BALL, ActorKind.WALL)
        w.feedback.events(listOf(hit, hit))
        assertEquals(listOf("choc_bois" to 0.5f), w.sounds.played)
        w.nowMs += 40
        w.feedback.events(listOf(SimEvent.Impact(0.0, 0.0, 30.0, ActorKind.BALL, ActorKind.DOMINO)))
        assertEquals("choc_dur" to 1f, w.sounds.played.last())
    }

    @Test
    fun hapticsMapToTheirPatterns() {
        val w = TestWorld()
        HapticCue.entries.forEach { w.feedback.haptic(it) }
        assertEquals(listOf("click", "thud", "success"), w.haptics.calls)
        w.feedback.suspend(true)
        assertTrue(w.sounds.suspended)
    }

    @Test
    fun theSoundBankNamesEveryVariantOnce() {
        val all = SoundBank.ALL
        assertEquals(all.size, all.toSet().size)
        assertEquals(5 + 7 + WorldId.entries.size * (3 + 10 + 3 + 1), all.size)
        for (w in WorldId.entries) {
            for (c in UiCue.entries) assertTrue(SoundBank.ui(c, w) in all)
            assertTrue(SoundBank.music(w) in all)
        }
        assertNull(SoundBank.event(SimEvent.Launch, WorldId.ETABLI))
        assertEquals("etincelle_jardin_3", SoundBank.event(SimEvent.Spark(0.0, 0.0, 7), WorldId.JARDIN))
    }
}

class BoardTest {
    @Test
    fun theCameraFitsTheBoardAndRoundTrips() {
        val cam = BoardCamera.fit(1000f, 600f, 20f)
        val expected = minOf(960f / WORLD_W.toFloat(), 560f / WORLD_H.toFloat())
        assertEquals(expected, cam.scale, 1e-4f)
        assertEquals(500f, cam.toScreenX(WORLD_W / 2.0), 1e-3f)
        assertEquals(300f, cam.toScreenY(WORLD_H / 2.0), 1e-3f)
        assertEquals(3.25, cam.toWorldX(cam.toScreenX(3.25)), 1e-4)
        assertEquals(1.5, cam.toWorldY(cam.toScreenY(1.5)), 1e-4)
        // Une vue minuscule garde au moins un pixel par mètre.
        assertEquals(1f, BoardCamera.fit(4f, 4f, 10f).scale)
    }

    @Test
    fun effectsReactToEventsAndFade() {
        val level = Levels.byId("1-2")!!
        val sim = Simulation(level, level.solution)
        val fx = BoardEffects(Random(1))
        fx.onEvents(listOf(SimEvent.Explode(1.0, 1.0), SimEvent.Goal(2.0, 2.0)))
        assertTrue(fx.particles.count > 100)
        assertTrue(fx.flash > 0.5)
        assertTrue(fx.shake > 0.3)
        repeat(120) { fx.advance(1.0 / 60, sim) }
        assertEquals(0.0, fx.flash)
        assertEquals(0.0, fx.shake)
        assertEquals(0, fx.trailLength)
        fx.reset()
        assertEquals(0, fx.particles.count)
    }

    @Test
    fun lumiLeavesATrailWhileTheReactionRuns() {
        val level = Levels.byId("1-2")!!
        val sim = Simulation(level, level.solution)
        val fx = BoardEffects(Random(1))
        sim.launch()
        repeat(40) {
            fx.onEvents(sim.step())
            fx.advance(1.0 / 60, sim)
        }
        assertEquals(BoardEffects.TRAIL, fx.trailLength)
        val m = sim.mainBall()!!
        assertEquals(m.x, fx.trailX(fx.trailLength - 1))
        assertEquals(m.y, fx.trailY(fx.trailLength - 1))
        assertTrue(fx.time > 0)
    }
}

class AppNavigatorTest {
    @Test
    fun backFollowsTheWebRules() {
        val n = AppNavigator()
        assertEquals(Route.Title, n.current)
        assertFalse(n.canGoBack)
        n.openMap()
        n.openLevel("1-1")
        n.openLevel("1-2")
        assertEquals(Route.Level("1-2"), n.current)
        assertEquals(3, n.entries.value.size)
        assertTrue(n.back())
        assertEquals(Route.Map, n.current)
        assertTrue(n.back())
        assertEquals(Route.Title, n.current)
        assertFalse(n.back())
        n.openLevel("2-1")
        n.exitToMap()
        assertEquals(listOf(Route.Title, Route.Map), n.entries.value.map { it.route })
        n.home()
        assertEquals(Route.Title, n.current)
    }
}
