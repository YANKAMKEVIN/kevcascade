package dev.kevin.kevcascade.presentation

import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.play.PlayMode
import dev.kevin.kevcascade.presentation.level.LevelViewModel
import dev.kevin.kevcascade.presentation.navigation.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

internal const val FRAME = 1.0 / 60

/** Pose une pièce comme le ferait le doigt : glisser depuis le plateau d'outils, puis tourner. */
internal fun LevelViewModel.place(p: Placement) {
    val before = session.placements.size
    beginTrayDrag(p.kind, 0.0, 0.0, touch = false)
    pointerMove(p.x, p.y - 0.3, farEnough = true)
    pointerMove(p.x, p.y, farEnough = true)
    pointerUp()
    assertEquals(before + 1, session.placements.size)
    val dir = if (p.angle <= 180) 1 else -1
    repeat(26) {
        if (session.placements[before].angle == p.angle) return
        rotate(dir)
    }
    fail("Angle ${p.angle} jamais atteint")
}

internal fun LevelViewModel.runUntil(
    maxSeconds: Double = 60.0,
    done: () -> Boolean,
) {
    var t = 0.0
    while (t < maxSeconds && !done()) {
        frame(FRAME)
        t += FRAME
    }
}

class LevelViewModelTest {
    private fun open(
        world: TestWorld,
        id: String,
    ): LevelViewModel {
        world.navigator.openMap()
        world.navigator.openLevel(id)
        return LevelViewModel(id, world.levelDeps())
    }

    @Test
    fun theFirstLevelShowsItsTitleTrayAndHint() =
        withMain {
            val w = TestWorld()
            val level = Levels.all.first()
            val vm = open(w, level.id)
            val s = vm.state.value
            assertEquals("${level.id} · ${level.name}", s.title)
            assertEquals(PlayMode.EDIT, s.mode)
            assertEquals(level.inventory.filterValues { it > 0 }.keys, s.tray.map { it.kind }.toSet())
            assertTrue(s.tray.all { !it.disabled && it.left == level.stock(it.kind) })
            assertEquals(level.hint, s.hint)
            assertFalse(s.showTools)
            assertFalse(s.showClear)
            vm.hideHint()
            assertNull(vm.state.value.hint)
        }

    @Test
    fun solvingALevelThroughTheViewModelSavesTheWinAndOpensTheNextOne() =
        withMain {
            val w = TestWorld()
            val level = Levels.byId("1-2")!!
            val vm = open(w, level.id)
            for (p in level.solution) vm.place(p)
            assertTrue(vm.state.value.showTools)
            assertTrue(
                w.repo.progress.value.drafts[level.id]!!
                    .isNotEmpty(),
            )
            assertTrue("ui_place" in w.sounds.played.map { it.first })
            vm.toggleRun()
            assertEquals(PlayMode.RUN, vm.state.value.mode)
            assertTrue(
                vm.state.value.tray
                    .all { it.disabled },
            )
            assertTrue(w.sounds.played.any { it.first == "ui_launch_etabli" })
            vm.runUntil { vm.state.value.result != null }
            val r = assertNotNull(vm.state.value.result)
            assertEquals(3, r.stars)
            assertEquals(r.total, r.sparks)
            assertEquals(
                3,
                w.repo.progress.value.levels[level.id]
                    ?.stars,
            )
            assertTrue(w.sounds.played.any { it.first == "lanterne_etabli" })
            assertTrue("success" in w.haptics.calls)
            val tick = vm.frameTick
            vm.frame(FRAME)
            assertEquals(tick + 1, vm.frameTick)
            vm.next()
            assertEquals(Route.Level("1-3"), w.navigator.current)
        }

    @Test
    fun retryClosesTheResultAndKeepsThePieces() =
        withMain {
            val w = TestWorld()
            val level = Levels.byId("1-1")!!
            val vm = open(w, level.id)
            level.solution.forEach { vm.place(it) }
            vm.toggleRun()
            vm.runUntil { vm.state.value.result != null }
            assertNotNull(vm.state.value.result)
            vm.retry()
            assertNull(vm.state.value.result)
            assertEquals(PlayMode.EDIT, vm.state.value.mode)
            assertEquals(level.solution, vm.session.placements)
        }

    @Test
    fun aFailedRunShowsTheToastThenHidesIt() =
        withMain {
            val w = TestWorld()
            val vm = open(w, Levels.all.first().id)
            vm.toggleRun()
            var sawToast = false
            var t = 0.0
            while (t < 40 && !(sawToast && !vm.state.value.toast)) {
                vm.frame(FRAME)
                t += FRAME
                if (vm.state.value.toast) sawToast = true
            }
            assertTrue(sawToast)
            assertFalse(vm.state.value.toast)
            assertEquals(PlayMode.EDIT, vm.state.value.mode)
        }

    @Test
    fun workshopToolsEditPieces() =
        withMain {
            val w = TestWorld()
            val level = Levels.all.first { it.inventory.values.sum() >= 2 && it.solution.isNotEmpty() }
            val vm = open(w, level.id)
            val kind = level.solution[0].kind
            vm.placeFromTray(kind)
            assertEquals(1, vm.session.placements.size)
            assertTrue(vm.state.value.showTools)
            val angle = vm.session.placements[0].angle
            vm.rotate(1)
            vm.rotate(-1)
            assertEquals(angle, vm.session.placements[0].angle)
            vm.nudge(1, 0)
            vm.cycle(1)
            vm.remove()
            assertFalse(vm.state.value.hasPieces)
            vm.placeFromTray(kind)
            assertTrue(vm.pointerDown(-5.0, -5.0, touch = false).not())
            assertTrue(vm.state.value.showClear)
            vm.clear()
            assertFalse(vm.state.value.hasPieces)
            vm.beginTrayDrag(kind, 1.0, 1.0, touch = true)
            vm.pointerCancel()
            assertFalse(vm.state.value.hasPieces)
        }

    @Test
    fun refusedPlacementsShakeTheTray() =
        withMain {
            val w = TestWorld()
            val level = Levels.all.first()
            val vm = open(w, level.id)
            val kind =
                vm.state.value.tray
                    .first()
                    .kind
            repeat(level.stock(kind)) { vm.placeFromTray(kind) }
            val before = vm.state.value.refusals
            assertTrue(
                vm.state.value.tray
                    .first { it.kind == kind }
                    .disabled,
            )
            vm.beginTrayDrag(kind, 1.0, 1.0, touch = false)
            vm.pointerUp()
            // Stock épuisé : rien n'est pris, rien n'est posé.
            assertEquals(level.stock(kind), vm.session.placements.count { it.kind == kind })
            assertTrue(vm.state.value.refusals >= before)
        }

    @Test
    fun theDraftComesBackWhenTheLevelIsReopened() =
        withMain {
            val w = TestWorld()
            val level = Levels.byId("1-2")!!
            open(w, level.id).place(level.solution[0])
            val again = open(w, level.id)
            assertEquals(listOf(level.solution[0]), again.session.placements)
            again.exit()
            assertEquals(Route.Map, w.navigator.current)
        }

    @Test
    fun theLastLevelLeadsBackToTheMap() =
        withMain {
            val w = TestWorld()
            val vm = open(w, Levels.all.last().id)
            vm.next()
            assertEquals(Route.Map, w.navigator.current)
        }

    @Test
    fun anUnknownLevelFallsBackToTheFirst() =
        withMain {
            val vm = LevelViewModel("x-9", TestWorld().levelDeps())
            assertEquals(Levels.all.first().id, vm.state.value.id)
        }

    @Test
    fun fastModeFinishesALevelInFewerFrames() =
        withMain {
            val w = TestWorld(config = AppConfig(fast = true, version = "test"))
            val level = Levels.byId("1-1")!!
            val vm = open(w, level.id)
            level.solution.forEach { vm.place(it) }
            vm.toggleRun()
            var frames = 0
            while (vm.state.value.result == null && frames < 600) {
                vm.frame(FRAME)
                frames++
            }
            assertNotNull(vm.state.value.result)
            assertTrue(frames < 600)
        }
}
