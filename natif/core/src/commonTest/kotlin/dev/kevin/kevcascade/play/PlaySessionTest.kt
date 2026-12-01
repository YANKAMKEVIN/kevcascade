package dev.kevin.kevcascade.play

import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.play.HapticCue
import dev.kevin.kevcascade.domain.play.PlayCue
import dev.kevin.kevcascade.domain.play.PlayMode
import dev.kevin.kevcascade.domain.play.PlaySession
import dev.kevin.kevcascade.domain.play.UiCue
import dev.kevin.kevcascade.domain.sim.SimEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

private const val FRAME = 1.0 / 60

/** Glisse une pièce du plateau d'outils jusqu'au point voulu puis la tourne, comme le parcours web. */
private fun PlaySession.placeLikeAPlayer(p: Placement) {
    val before = placements.size
    beginTrayDrag(p.kind, 0.0, 0.0, touch = false)
    pointerMove(p.x, p.y - 0.3, farEnough = true)
    pointerMove(p.x, p.y, farEnough = true)
    pointerUp()
    assertEquals(before + 1, placements.size, "pièce ${p.kind} non posée en (${p.x}, ${p.y})")
    val dir = if (p.angle <= 180) 1 else -1
    repeat(26) {
        val cur = placements[before]
        assertEquals(p.x, cur.x, 1e-9)
        assertEquals(p.y, cur.y, 1e-9)
        if (cur.angle == p.angle) return
        rotateSelected(dir)
    }
    fail("Angle ${p.angle} jamais atteint")
}

/** Fait tourner la partie image par image jusqu'à la fenêtre de résultat (ou l'abandon). */
private fun PlaySession.playUntilResult(maxSeconds: Double = 60.0): PlayCue.Result? {
    var t = 0.0
    while (t < maxSeconds) {
        update(FRAME)
        t += FRAME
        drain().filterIsInstance<PlayCue.Result>().firstOrNull()?.let { return it }
    }
    return null
}

class PlaySessionTest {
    @Test
    fun everyLevelIsSolvedThroughTheWorkshopWithThreeStars() {
        for (level in Levels.all) {
            val rec = FakeRecorder()
            val s = PlaySession(level, emptyList(), rec)
            for (p in level.solution) s.placeLikeAPlayer(p)
            assertEquals(level.solution, s.placements, level.id)
            s.launch()
            assertEquals(PlayMode.RUN, s.mode)
            val result = assertNotNull(s.playUntilResult(), "niveau ${level.id} non réussi")
            assertEquals(3, result.stars, level.id)
            assertEquals(PlayMode.DONE, s.mode)
            assertEquals(1, rec.launches)
            assertEquals(1, rec.wins.size)
            assertEquals(level.solution.size, rec.wins[0].pieces)
        }
    }

    @Test
    fun aFailedRunWarnsThePlayerAndReturnsToTheWorkshop() {
        val level = Levels.all.first()
        val s = PlaySession(level, emptyList(), FakeRecorder())
        assertTrue(s.hintVisible == (level.hint != null))
        s.launch()
        assertFalse(s.hintVisible)
        assertEquals(listOf(PlayCue.Reset, PlayCue.Ui(UiCue.LAUNCH)), s.drain())
        var failed = false
        var t = 0.0
        while (t < 40 && !(failed && s.mode == PlayMode.EDIT)) {
            s.update(FRAME)
            t += FRAME
            if (s.drain().any { it is PlayCue.Failed }) failed = true
        }
        assertTrue(failed)
        assertEquals(PlayMode.EDIT, s.mode)
        assertFalse(s.sim.launched)
    }

    @Test
    fun stopDuringARunGoesBackToTheWorkshopWithTheSamePieces() {
        val level = Levels.byId("1-2")!!
        val s = PlaySession(level, level.solution, FakeRecorder())
        s.toggleRun()
        repeat(30) { s.update(FRAME) }
        assertTrue(s.sim.time > 0)
        s.toggleRun()
        assertEquals(PlayMode.EDIT, s.mode)
        assertEquals(level.solution, s.placements)
        assertEquals(0.0, s.sim.time)
        s.launch()
        s.launch()
        assertEquals(PlayMode.RUN, s.mode)
    }

    @Test
    fun simulationEventsAndVibrationsAreRelayed() {
        val level = Levels.all.first { l -> l.entities.any { it is dev.kevin.kevcascade.domain.model.EntityDef.Firecracker } }
        val s = PlaySession(level, level.solution, FakeRecorder())
        s.launch()
        val cues = ArrayList<PlayCue>()
        repeat(60 * 20) {
            s.update(FRAME)
            cues += s.drain()
        }
        val events = cues.filterIsInstance<PlayCue.Sim>().flatMap { it.events }
        assertTrue(events.any { it is SimEvent.Explode })
        assertTrue(events.any { it is SimEvent.Goal })
        assertTrue(PlayCue.Vibrate(HapticCue.EXPLODE) in cues)
        assertTrue(PlayCue.Vibrate(HapticCue.GOAL) in cues)
    }

    @Test
    fun moveRotateRemoveAndClearPieces() {
        val level = Levels.all.first { it.solution.isNotEmpty() && it.inventory.values.sum() >= 2 }
        val rec = FakeRecorder()
        val p = level.solution[0]
        val s = PlaySession(level, listOf(p), rec)
        assertEquals(level.stock(p.kind) - 1, s.stockLeft(p.kind))
        // Toucher la pièce la sélectionne sans la déplacer.
        assertTrue(s.pointerDown(p.x, p.y, touch = true))
        assertEquals(0, s.selected)
        s.pointerMove(p.x + 0.01, p.y, farEnough = false)
        assertEquals(-1, s.hiddenIndex)
        s.pointerUp()
        assertEquals(listOf(p), s.placements)
        assertEquals(UiCue.TAP, (s.drain().single() as PlayCue.Ui).cue)
        // Toucher le vide désélectionne.
        assertFalse(s.pointerDown(-5.0, -5.0, touch = false))
        assertEquals(-1, s.selected)
        // Tourner, puis retirer.
        s.pointerDown(p.x, p.y, touch = false)
        s.pointerUp()
        s.rotateSelected(1)
        assertTrue(s.placements[0].angle != p.angle || s.drain().any { it == PlayCue.Ui(UiCue.ERROR) })
        s.removeSelected()
        assertTrue(s.placements.isEmpty())
        assertEquals(-1, s.selected)
        assertEquals(emptyList(), rec.drafts.last())
        // Tout retirer.
        s.placeFromTray(p.kind)
        assertEquals(1, s.placements.size)
        s.clearAll()
        assertTrue(s.placements.isEmpty())
    }

    @Test
    fun aDraggedPieceIsHiddenUntilDroppedAndAnInvalidDropIsRefused() {
        val level = Levels.all.first()
        val p = level.solution[0]
        val s = PlaySession(level, listOf(p), FakeRecorder())
        s.pointerDown(p.x, p.y, touch = false)
        s.pointerMove(p.x + 1, p.y, farEnough = true)
        assertEquals(0, s.hiddenIndex)
        assertNotNull(s.drag?.ghost)
        s.pointerCancel()
        assertNull(s.drag)
        assertEquals(listOf(p), s.placements)
        // Une pièce lâchée sur une case interdite est refusée.
        val wall = level.entities.first()
        s.beginTrayDrag(p.kind, 0.0, 0.0, touch = true)
        val d = s.drag
        if (d != null) {
            s.pointerMove(p.x, p.y + 1.1, farEnough = true)
            assertFalse(s.drag!!.valid)
            s.pointerUp()
            val cues = s.drain()
            assertTrue(PlayCue.Refused in cues, "$wall $cues")
        }
        assertEquals(listOf(p), s.placements)
    }

    @Test
    fun keyboardWorkshop() {
        val level = Levels.all.first()
        val kind = level.inventory.keys.first()
        val s = PlaySession(level, emptyList(), FakeRecorder())
        s.cycleSelected(1)
        assertEquals(-1, s.selected)
        s.placeFromTray(kind)
        assertEquals(0, s.selected)
        val before = s.placements[0]
        s.nudgeSelected(1, 0)
        assertTrue(s.placements[0] != before || s.drain().contains(PlayCue.Refused))
        s.cycleSelected(1)
        assertEquals(0, s.selected)
        s.cycleSelected(-1)
        assertEquals(0, s.selected)
        // Le stock vidé, la pose au clavier est refusée.
        repeat(level.stock(kind)) { s.placeFromTray(kind) }
        s.drain()
        s.placeFromTray(kind)
        assertTrue(PlayCue.Refused in s.drain())
        s.hideHint()
        assertFalse(s.hintVisible)
    }

    @Test
    fun nothingCanBeEditedDuringARun() {
        val level = Levels.all.first()
        val s = PlaySession(level, level.solution, FakeRecorder())
        s.launch()
        val rev = s.placements
        s.placeFromTray(level.inventory.keys.first())
        s.beginTrayDrag(PieceKind.PLANK, 1.0, 1.0, touch = true)
        assertFalse(s.pointerDown(level.solution[0].x, level.solution[0].y, touch = true))
        s.clearAll()
        s.removeSelected()
        s.rotateSelected(1)
        s.nudgeSelected(1, 0)
        s.cycleSelected(1)
        assertEquals(rev, s.placements)
        assertNull(s.drag)
    }

    @Test
    fun aFasterClockStillPlaysTheSameReaction() {
        val level = Levels.all.last()
        val s = PlaySession(level, level.solution, FakeRecorder(), speed = 8.0, maxSubsteps = 64)
        s.launch()
        val r = assertNotNull(s.playUntilResult(maxSeconds = 8.0))
        assertEquals(3, r.stars)
    }
}
