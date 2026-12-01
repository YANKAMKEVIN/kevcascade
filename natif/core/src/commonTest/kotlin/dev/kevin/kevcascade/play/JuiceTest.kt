package dev.kevin.kevcascade.play

import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.play.BallPath
import dev.kevin.kevcascade.domain.play.Chain
import dev.kevin.kevcascade.domain.play.FailReason
import dev.kevin.kevcascade.domain.play.GuideStep
import dev.kevin.kevcascade.domain.play.PathRecorder
import dev.kevin.kevcascade.domain.play.PlayCue
import dev.kevin.kevcascade.domain.play.PlayMode
import dev.kevin.kevcascade.domain.play.PlaySession
import dev.kevin.kevcascade.domain.play.Trajectory
import dev.kevin.kevcascade.domain.play.TrajectoryPreview
import dev.kevin.kevcascade.domain.sim.ActorKind
import dev.kevin.kevcascade.domain.sim.SimEvent
import dev.kevin.kevcascade.domain.sim.Simulation
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val FRAME = 1.0 / 60

/** Trajectoire fantôme, compteur de chaîne, échec expliqué, relance rapide et tutoriel guidé. */
class JuiceTest {
    private val first = Levels.all.first()

    private fun PlaySession.runFrames(
        seconds: Double,
        until: (List<PlayCue>) -> Boolean = { false },
    ): List<PlayCue> {
        val all = ArrayList<PlayCue>()
        var t = 0.0
        while (t < seconds) {
            update(FRAME)
            t += FRAME
            val cues = drain()
            all += cues
            if (until(cues)) break
        }
        return all
    }

    @Test
    fun aPathRecorderKeepsPointsInOrderUpToItsCapacity() {
        val rec = PathRecorder(2)
        assertSame(BallPath.EMPTY, rec.build())
        rec.add(1.0, 2.0)
        rec.add(3.0, 4.0)
        rec.add(5.0, 6.0)
        val path = rec.build()
        assertEquals(2, path.size)
        assertFalse(path.isEmpty)
        assertEquals(3.0, path.x(1))
        assertEquals(4.0, path.y(1))
        rec.clear()
        assertTrue(rec.build().isEmpty)
    }

    @Test
    fun thePreviewIsTheExactStartOfTheRealRun() {
        for (level in Levels.all) {
            val p = Trajectory.preview(level, level.solution)
            if (p.path.isEmpty) continue
            val sim = Simulation(level, level.solution)
            val ball = assertNotNull(sim.mainBall())
            assertEquals(ball.x, p.path.x(0), 1e-12, level.id)
            assertEquals(ball.y, p.path.y(0), 1e-12, level.id)
            sim.launch()
            // Le point n° i de l'aperçu est la position de Lumi après 2 i pas de la vraie simulation.
            for (i in 1 until p.path.size) {
                sim.step()
                sim.step()
                assertEquals(ball.x, p.path.x(i), 1e-12, "${level.id} point $i")
                assertEquals(ball.y, p.path.y(i), 1e-12, "${level.id} point $i")
            }
        }
    }

    @Test
    fun thePreviewStopsShortlyAfterTheFirstBounce() {
        val p = Trajectory.preview(first, first.solution)
        val bounce = assertNotNull(p.bounce, "Lumi rebondit sur la planche du premier niveau")
        assertTrue(p.path.size <= Trajectory.MAX_STEPS / 2 + 2)
        // Le chemin passe par le point du rebond, puis continue un court instant.
        val near = (0 until p.path.size).indexOfFirst { hypot(p.path.x(it) - bounce.x, p.path.y(it) - bounce.y) < 0.6 }
        assertTrue(near >= 0, "le chemin passe près du rebond")
        assertTrue(p.path.size - near <= Trajectory.AFTER_BOUNCE / 2 + 3, "l'aperçu s'arrête juste après le rebond")
        // Sans la planche, Lumi tombe plus bas avant de toucher quoi que ce soit : l'aperçu change.
        val bare = Trajectory.preview(first, emptyList())
        assertFalse(bare.path.isEmpty)
        assertTrue(bare.bounce == null || bare.bounce != bounce)
    }

    @Test
    fun levelsWhereNothingMovesHaveNoPreview() {
        assertSame(BallPath.EMPTY, TrajectoryPreview.EMPTY.path)
        assertNull(TrajectoryPreview.EMPTY.bounce)
        // Là où Lumi attend sans bouger qu'on lui pose une pièce, il n'y a rien à montrer.
        var still = 0
        for (level in Levels.all) {
            val p = Trajectory.preview(level, emptyList())
            if (p.path.isEmpty) {
                still++
                assertNull(p.bounce, level.id)
            } else {
                assertTrue(p.path.size >= 2, level.id)
            }
        }
        assertTrue(still in 1 until Levels.all.size, "$still niveaux sans aperçu")
    }

    @Test
    fun thePreviewFollowsThePieceHeldByTheFinger() {
        val s = PlaySession(first, emptyList(), FakeRecorder())
        val empty = s.preview
        val target = first.solution.single()
        s.beginTrayDrag(PieceKind.PLANK, 0.0, 0.0, touch = false)
        s.pointerMove(target.x, target.y, farEnough = true)
        val held = s.preview
        assertTrue(held !== empty, "l'aperçu est recalculé avec la pièce tenue")
        s.pointerCancel()
        assertEquals(empty.path.size, s.preview.path.size, "geste annulé : l'aperçu revient aux pièces posées")
        s.beginTrayDrag(PieceKind.PLANK, 0.0, 0.0, touch = false)
        s.pointerMove(target.x, target.y, farEnough = true)
        s.pointerUp()
        assertEquals(1, s.placements.size)
        assertEquals(Trajectory.preview(first, s.placements).path.size, s.preview.path.size)
    }

    @Test
    fun onlyRealLinksCountInAChain() {
        assertNull(Chain.linkAt(SimEvent.Launch))
        assertNull(Chain.linkAt(SimEvent.Impact(1.0, 2.0, 9.0, ActorKind.BALL, ActorKind.WALL)))
        assertNull(Chain.linkAt(SimEvent.Trigger("b1")))
        assertNull(Chain.linkAt(SimEvent.Lost(1.0, 2.0)))
        val links =
            listOf(
                SimEvent.Domino(1.0, 2.0, 0),
                SimEvent.Button(1.0, 2.0, "b"),
                SimEvent.Gate(1.0, 2.0),
                SimEvent.Release(1.0, 2.0),
                SimEvent.Explode(1.0, 2.0),
                SimEvent.Spring(1.0, 2.0),
                SimEvent.Spark(1.0, 2.0, 1),
                SimEvent.Goal(1.0, 2.0),
            )
        for (e in links) {
            val at = assertNotNull(Chain.linkAt(e), e.toString())
            assertEquals(1.0, at.x)
            assertEquals(2.0, at.y)
        }
    }

    @Test
    fun theChainCounterClimbsOneLinkAtATimeAndIsReportedWithTheResult() {
        for (level in Levels.all) {
            val rec = FakeRecorder()
            val s = PlaySession(level, level.solution, rec)
            s.launch()
            s.drain()
            val cues = s.runFrames(60.0) { c -> c.any { it is PlayCue.Result } }
            val links = cues.filterIsInstance<PlayCue.Link>()
            assertEquals((1..links.size).toList(), links.map { it.count }, level.id)
            val sparks = cues.filterIsInstance<PlayCue.Sim>().sumOf { c -> c.events.count { it is SimEvent.Spark } }
            // Au moins les étincelles et la lanterne.
            assertTrue(links.size >= sparks + 1, level.id)
            val result = cues.filterIsInstance<PlayCue.Result>().single()
            assertEquals(links.size, result.chain, level.id)
            assertEquals(s.chain, result.chain, level.id)
            assertEquals(level.solution.size, result.pieces, level.id)
            assertEquals(1, result.attempts, level.id)
            assertEquals(links.size, rec.wins.single().chain, level.id)
            assertEquals(level.solution, rec.wins.single().placements, level.id)
        }
    }

    @Test
    fun theChainRestartsAtEveryLaunch() {
        val s = PlaySession(first, first.solution, FakeRecorder())
        s.launch()
        s.runFrames(60.0) { c -> c.any { it is PlayCue.Result } }
        assertTrue(s.chain > 0)
        s.stop()
        s.launch()
        assertEquals(0, s.chain)
        assertEquals(2, s.attempts)
    }

    @Test
    fun aFailureIsExplainedAndTheWorkshopIsBackWithinASecond() {
        // Sans planche, Lumi roule hors du diorama ou s'arrête loin de la lanterne.
        val s = PlaySession(first, emptyList(), FakeRecorder())
        assertNull(s.lastFail)
        s.launch()
        s.drain()
        val cues = s.runFrames(40.0) { c -> c.any { it is PlayCue.Failed } }
        val failed = cues.filterIsInstance<PlayCue.Failed>().single()
        assertEquals(failed.reason, s.lastFail)
        assertTrue(failed.reason == FailReason.FELL || failed.reason == FailReason.STOPPED)
        assertEquals(PlayMode.RUN, s.mode)
        // Moins d'une seconde plus tard, l'atelier est de retour, prêt à relancer d'un toucher.
        var t = 0.0
        while (s.mode != PlayMode.EDIT) {
            s.update(FRAME)
            t += FRAME
            assertTrue(t < 1.0, "retour à l'atelier en moins d'une seconde")
        }
        assertEquals(failed.reason, s.lastFail, "la raison reste affichable après le retour à l'atelier")
        assertFalse(s.lastTrace.isEmpty, "le chemin de la tentative ratée reste visible")
        val before = s.attempts
        s.launch()
        assertEquals(PlayMode.RUN, s.mode)
        assertEquals(before + 1, s.attempts)
        assertNull(s.lastFail)
        assertTrue(s.lastTrace.isEmpty)
    }

    @Test
    fun aRunThatNeverSettlesTimesOut() {
        // Niveau où une tentative sans pièce s'éternise ou s'arrête : la raison est toujours l'une des trois.
        for (level in Levels.all.take(6)) {
            val s = PlaySession(level, emptyList(), FakeRecorder(), speed = 6.0, maxSubsteps = 48)
            s.launch()
            val cues = s.runFrames(40.0) { c -> c.any { it is PlayCue.Failed || it is PlayCue.Result } }
            val failed = cues.filterIsInstance<PlayCue.Failed>().firstOrNull() ?: continue
            assertTrue(failed.reason in FailReason.entries, level.id)
        }
    }

    @Test
    fun theTraceOfAFailedRunFollowsTheBall() {
        val s = PlaySession(first, emptyList(), FakeRecorder())
        val sim = Simulation(first, emptyList())
        val start = assertNotNull(sim.mainBall())
        s.launch()
        s.runFrames(40.0) { c -> c.any { it is PlayCue.Failed } }
        val trace = s.lastTrace
        assertTrue(trace.size > 10)
        assertTrue(hypot(trace.x(0) - start.x, trace.y(0) - start.y) < 0.5, "le chemin part de Lumi")
        for (i in 1 until trace.size) {
            assertTrue(hypot(trace.x(i) - trace.x(i - 1), trace.y(i) - trace.y(i - 1)) < 1.5, "pas de saut au point $i")
        }
    }

    @Test
    fun aWinClearsTheFailureAndItsTrace() {
        val s = PlaySession(first, emptyList(), FakeRecorder())
        s.launch()
        s.runFrames(40.0) { c -> c.any { it is PlayCue.Failed } }
        s.runFrames(1.0)
        for (p in first.solution) s.placeFromTrayAt(p)
        s.launch()
        s.runFrames(60.0) { c -> c.any { it is PlayCue.Result } }
        assertNull(s.lastFail)
        assertTrue(s.lastTrace.isEmpty)
    }

    private fun PlaySession.placeFromTrayAt(p: Placement) {
        beginTrayDrag(p.kind, 0.0, 0.0, touch = false)
        pointerMove(p.x, p.y, farEnough = true)
        pointerUp()
        var guard = 0
        while (placements.last().angle != p.angle && guard++ < 26) rotateSelected(if (p.angle <= 180) 1 else -1)
    }

    @Test
    fun theGuidedTutorialSnapsThePieceOntoTheSilhouetteAlreadyTurned() {
        val target = first.solution.single()
        val s = PlaySession(first, emptyList(), FakeRecorder(), guided = true)
        assertEquals(target, s.guideTarget)
        assertEquals(GuideStep.DRAG, s.guideStep)
        // Lâchée loin de la silhouette, la pièce reste où elle est, à plat : le tutoriel montre encore le glisser.
        s.beginTrayDrag(PieceKind.PLANK, 0.0, 0.0, touch = false)
        s.pointerMove(target.x + 2.5, target.y + 2.0, farEnough = true)
        s.pointerUp()
        assertEquals(1, s.placements.size)
        assertEquals(0.0, s.placements[0].angle)
        assertEquals(GuideStep.DRAG, s.guideStep)
        // Reprise et approchée à moins d'un mètre : elle s'aimante sur la silhouette, avec le bon angle.
        assertTrue(s.pointerDown(s.placements[0].x, s.placements[0].y, touch = false))
        s.pointerMove(target.x + 0.75, target.y - 0.5, farEnough = true)
        assertEquals(target, s.drag?.ghost)
        s.pointerUp()
        assertEquals(listOf(target), s.placements)
        assertEquals(GuideStep.LAUNCH, s.guideStep)
        s.launch()
        assertEquals(GuideStep.NONE, s.guideStep)
        val cues = s.runFrames(60.0) { c -> c.any { it is PlayCue.Result } }
        assertEquals(3, cues.filterIsInstance<PlayCue.Result>().single().stars, "le tutoriel se gagne en un glisser et un lancer")
        s.stop()
        assertEquals(GuideStep.NONE, s.guideStep, "une fois le niveau réussi, le tutoriel ne revient pas")
    }

    @Test
    fun withoutGuidanceNothingSnapsAndNoStepIsShown() {
        val target = first.solution.single()
        val s = PlaySession(first, emptyList(), FakeRecorder())
        assertNull(s.guideTarget)
        assertEquals(GuideStep.NONE, s.guideStep)
        s.beginTrayDrag(PieceKind.PLANK, 0.0, 0.0, touch = false)
        s.pointerMove(target.x + 0.75, target.y - 0.5, farEnough = true)
        assertEquals(0.0, s.drag?.ghost?.angle)
        // Un niveau à plusieurs pièces n'est jamais guidé, même si on le demande.
        val two = Levels.all[1]
        assertNull(PlaySession(two, emptyList(), FakeRecorder(), guided = true).guideTarget)
    }
}
