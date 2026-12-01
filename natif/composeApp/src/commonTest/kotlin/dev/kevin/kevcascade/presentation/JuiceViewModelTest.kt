package dev.kevin.kevcascade.presentation

import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.LevelRecord
import dev.kevin.kevcascade.domain.model.Postcard
import dev.kevin.kevcascade.domain.play.GuideStep
import dev.kevin.kevcascade.domain.play.PlayMode
import dev.kevin.kevcascade.domain.progress.Praises
import dev.kevin.kevcascade.presentation.album.AlbumViewModel
import dev.kevin.kevcascade.presentation.board.BoardEffects
import dev.kevin.kevcascade.presentation.feedback.SoundBank
import dev.kevin.kevcascade.presentation.level.LevelViewModel
import dev.kevin.kevcascade.presentation.map.MapViewModel
import dev.kevin.kevcascade.presentation.navigation.Route
import dev.kevin.kevcascade.presentation.title.TitleViewModel
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La grille de QA côté ViewModel : tutoriel guidé, échec expliqué, relance rapide, victoire racontée, album, série. */
class JuiceViewModelTest {
    private fun open(
        world: TestWorld,
        id: String,
    ): LevelViewModel {
        world.navigator.openMap()
        world.navigator.openLevel(id)
        return LevelViewModel(id, world.levelDeps())
    }

    @Test
    fun theFirstLevelIsAGuidedTutorialUntilItIsWon() =
        withMain {
            val w = TestWorld()
            val level = Levels.all.first()
            val vm = open(w, level.id)
            assertEquals(GuideStep.DRAG, vm.state.value.guide)
            assertNotNull(vm.session.guideTarget)
            level.solution.forEach { vm.place(it) }
            assertEquals(GuideStep.LAUNCH, vm.state.value.guide)
            vm.toggleRun()
            vm.runUntil { vm.state.value.result != null }
            assertNotNull(vm.state.value.result)
            // Une fois réussi, le niveau se rouvre sans tutoriel ; les autres niveaux n'en ont jamais.
            assertEquals(GuideStep.NONE, open(w, level.id).state.value.guide)
            assertEquals(GuideStep.NONE, open(w, Levels.all[1].id).state.value.guide)
        }

    @Test
    fun aFailureIsExplainedAndTheWorkshopIsBackWithinASecond() =
        withMain {
            val w = TestWorld()
            val vm = open(w, Levels.all[1].id)
            assertNull(vm.state.value.failReason)
            assertFalse(vm.state.value.relaunch)
            vm.toggleRun()
            vm.runUntil { vm.state.value.toast }
            assertTrue(vm.state.value.toast)
            assertNotNull(vm.state.value.failReason)
            var wait = 0.0
            while (vm.state.value.mode != PlayMode.EDIT && wait < 5.0) {
                vm.frame(FRAME)
                wait += FRAME
            }
            assertTrue(wait < 1.0, "retour à l'atelier en $wait s")
            // Un seul toucher relance : le bouton propose « Relancer », et la tentative repart aussitôt.
            assertTrue(vm.state.value.relaunch)
            vm.toggleRun()
            assertEquals(PlayMode.RUN, vm.state.value.mode)
            assertFalse(vm.state.value.relaunch)
        }

    @Test
    fun aWinTellsThePerformanceFillsTheAlbumAndKeepsTheStreak() =
        withMain {
            val w = TestWorld()
            val level = Levels.byId("1-2")!!
            val vm = open(w, level.id)
            level.solution.forEach { vm.place(it) }
            vm.toggleRun()
            vm.runUntil { vm.state.value.result != null }
            val r = assertNotNull(vm.state.value.result)
            assertTrue(r.chain >= 1)
            assertTrue(r.praise.title in 0 until Praises.TITLES)
            val reward = assertNotNull(r.reward)
            assertEquals(level.world, reward.world)
            assertEquals(1, reward.done)
            assertEquals(Levels.of(level.world).size, reward.total)
            assertEquals(1, r.streak)
            // La carte postale garde les pièces de la réussite : de quoi rejouer la scène finale.
            val card = assertNotNull(w.meta.meta.value.postcards[level.id])
            assertEquals(level.solution, card.placements)
            assertEquals(r.chain, card.chain)
            assertEquals(r.stars, card.stars)
            assertEquals(1, w.meta.meta.value.streak.count)
            // Chaque maillon a sa vibration légère et sa note, un cran plus haut à chaque fois.
            assertEquals(r.chain, w.haptics.calls.count { it == "tick" })
            assertFalse(vm.state.value.showChain && vm.state.value.chain < 2)
        }

    @Test
    fun theChainCounterOnlyShowsFromTheSecondLinkWhileTheReactionRuns() {
        val base =
            dev.kevin.kevcascade.presentation.level
                .LevelUiState("1-1", "t", Levels.all.first().world, "w")
        assertFalse(base.copy(chain = 1, mode = PlayMode.RUN).showChain)
        assertTrue(base.copy(chain = 2, mode = PlayMode.RUN).showChain)
        assertTrue(base.copy(chain = 5, mode = PlayMode.DONE).showChain)
        assertFalse(base.copy(chain = 5, mode = PlayMode.EDIT).showChain)
    }

    @Test
    fun linkNotesClimbTheScaleAndRespectTheSettings() {
        val w = TestWorld()
        w.feedback.link(1, note = true)
        w.feedback.link(4, note = true)
        w.feedback.link(99, note = true)
        assertEquals(
            listOf("domino_etabli_0", "domino_etabli_3", "domino_etabli_${SoundBank.DOMINO_VARIANTS - 1}"),
            w.sounds.played.map { it.first },
        )
        assertTrue(w.sounds.played.all { it.second < 1f })
        assertTrue(w.sounds.played.all { it.first in SoundBank.ALL })
        // Un domino a déjà sa note : le maillon ne la double pas, mais vibre quand même.
        w.feedback.link(2, note = false)
        assertEquals(3, w.sounds.played.size)
        assertEquals(4, w.haptics.calls.count { it == "tick" })
        w.repo.update { it.copy(settings = it.settings.copy(sfx = false, haptics = false)) }
        w.feedback.link(3, note = true)
        assertEquals(3, w.sounds.played.size)
        assertEquals(4, w.haptics.calls.size)
    }

    @Test
    fun plusOnesFlyToTheCounterInLessThanHalfASecond() {
        val level = Levels.byId("1-2")!!
        val sim =
            dev.kevin.kevcascade.domain.sim
                .Simulation(level, level.solution)
        val fx = BoardEffects(Random(1))
        fx.onLink(2.0, 9.0)
        val m = fx.motes.single { it.alive }
        assertEquals(2.0, m.x, 1e-9)
        assertEquals(9.0, m.y, 1e-9)
        fx.advance(BoardEffects.MOTE_SECONDS / 2, sim)
        assertTrue(m.alive)
        assertTrue(m.x > 2.0 && m.x < BoardEffects.COUNTER_X)
        assertTrue(m.y < 9.0)
        assertEquals(0.0, fx.linkPulse)
        fx.advance(BoardEffects.MOTE_SECONDS / 2 + 0.01, sim)
        // Arrivé : le « +1 » disparaît et le compteur bat.
        assertFalse(m.alive)
        assertEquals(1.0, fx.linkPulse)
        fx.advance(0.5, sim)
        assertEquals(0.0, fx.linkPulse)
        // Plus de maillons que de « +1 » en réserve : le plus avancé est recyclé, rien ne casse.
        repeat(BoardEffects.MOTES + 3) { fx.onLink(1.0, 1.0) }
        assertEquals(BoardEffects.MOTES, fx.motes.count { it.alive })
        fx.reset()
        assertEquals(0, fx.motes.count { it.alive })
    }

    @Test
    fun theAlbumHasOnePagePerWorldAndACardPerWin() =
        withMain {
            val w = TestWorld()
            val first = Levels.all[0]
            val second = Levels.all[1]
            val vm = AlbumViewModel(w.observe, w.observeMeta, w.navigator)
            var s = vm.state.value
            assertEquals(0, s.got)
            assertEquals(Levels.all.size, s.total)
            assertEquals(Levels.worlds.map { it.id }, s.pages.map { it.world })
            assertTrue(s.pages.none { it.complete })
            assertFalse(s.pages[0].cards[0].won)
            // Une réussite avec sa carte postale, et une d'avant l'album (sans carte) : la solution de référence sert de scène.
            val kept = listOf(first.solution.first().copy(angle = 90.0))
            w.repo.update { it.copy(levels = mapOf(first.id to LevelRecord(true, 2, 1, 1), second.id to LevelRecord(true, 3, 2, 1))) }
            w.meta.update { it.copy(postcards = mapOf(first.id to Postcard(kept, 4, 2))) }
            s = vm.state.value
            assertEquals(2, s.got)
            val a = s.pages[0].cards[0]
            val b = s.pages[0].cards[1]
            assertTrue(a.won && b.won)
            assertEquals(kept, a.placements)
            assertEquals(4, a.chain)
            assertEquals(2, a.stars)
            assertEquals("1", a.number)
            assertEquals(second.solution, b.placements)
            assertEquals(0, b.chain)
            assertEquals(2, s.pages[0].got)
            // Toucher une carte gagnée rouvre son niveau ; un emplacement vide ne fait rien.
            w.navigator.openAlbum()
            vm.open(s.pages[0].cards[2])
            assertEquals(Route.Album, w.navigator.current)
            vm.open(a)
            assertEquals(Route.Level(first.id), w.navigator.current)
            w.navigator.home()
            w.navigator.openAlbum()
            vm.back()
            assertEquals(Route.Title, w.navigator.current)
        }

    @Test
    fun aWorldWhoseLevelsAreAllWonHasACompletePage() =
        withMain {
            val w = TestWorld()
            val world = Levels.worlds.first().id
            w.repo.update { save -> save.copy(levels = Levels.of(world).associate { it.id to LevelRecord(true, 3, 0, 1) }) }
            val s = AlbumViewModel.stateOf(w.repo.progress.value, w.meta.meta.value)
            assertTrue(s.pages[0].complete)
            assertFalse(s.pages[1].complete)
        }

    @Test
    fun theTitleShowsTheStreakAndOpensTheAlbum() =
        withMain {
            val w = TestWorld()
            val vm = TitleViewModel(w.observe, w.navigator, w.observeMeta, w.clock)
            assertEquals(0, vm.state.value.streak)
            assertEquals(0, vm.state.value.postcards)
            // Deux jours de suite : la série monte ; elle s'affiche encore le lendemain, puis retombe.
            dev.kevin.kevcascade.domain.usecase
                .TouchStreakUseCase(w.meta)(w.today - 1)
            dev.kevin.kevcascade.domain.usecase
                .TouchStreakUseCase(w.meta)(w.today)
            w.repo.update { it.copy(levels = mapOf("1-1" to LevelRecord(true, 3, 2, 1))) }
            assertEquals(2, vm.state.value.streak)
            assertEquals(1, vm.state.value.postcards)
            vm.openAlbum()
            assertEquals(Route.Album, w.navigator.current)
            // Rouvrir l'album depuis l'album n'empile pas un second écran.
            w.navigator.openAlbum()
            assertEquals(2, w.navigator.entries.value.size)
            w.navigator.home()
            MapViewModel(w.observe, w.navigator).openAlbum()
            assertEquals(Route.Album, w.navigator.current)
            // Sans album ni horloge (aperçus), le titre reste utilisable.
            assertEquals(0, TitleViewModel(w.observe, w.navigator).state.value.streak)
        }

    @Test
    fun aStreakLeftForTwoDaysIsNoLongerShown() =
        withMain {
            val w = TestWorld()
            dev.kevin.kevcascade.domain.usecase
                .TouchStreakUseCase(w.meta)(w.today)
            assertEquals(1, TitleViewModel(w.observe, w.navigator, w.observeMeta, w.clock).state.value.streak)
            w.today += 1
            assertEquals(1, TitleViewModel(w.observe, w.navigator, w.observeMeta, w.clock).state.value.streak)
            w.today += 1
            assertEquals(0, TitleViewModel(w.observe, w.navigator, w.observeMeta, w.clock).state.value.streak)
        }
}
