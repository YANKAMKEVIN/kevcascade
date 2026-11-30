package dev.kevin.kevcascade.presentation

import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.LevelRecord
import dev.kevin.kevcascade.domain.usecase.ObserveSaveHealthUseCase
import dev.kevin.kevcascade.domain.usecase.ResetProgressUseCase
import dev.kevin.kevcascade.domain.usecase.UpdateSettingsUseCase
import dev.kevin.kevcascade.presentation.map.MapViewModel
import dev.kevin.kevcascade.presentation.navigation.Route
import dev.kevin.kevcascade.presentation.settings.SettingKey
import dev.kevin.kevcascade.presentation.settings.SettingsViewModel
import dev.kevin.kevcascade.presentation.title.TitleViewModel
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MenuViewModelsTest {
    @Test
    fun titleOffersToPlayThenToContinue() =
        withMain {
            val w = TestWorld()
            val vm = TitleViewModel(w.observe, w.navigator)
            assertFalse(vm.state.value.started)
            assertEquals(72, vm.state.value.maxStars)
            vm.play()
            assertEquals(Route.Level("1-1"), w.navigator.current)
            w.repo.update { it.copy(levels = mapOf("1-1" to LevelRecord(true, 2, 1, 1))) }
            assertTrue(vm.state.value.started)
            assertEquals(2, vm.state.value.stars)
            w.navigator.home()
            vm.play()
            assertEquals(Route.Level("1-2"), w.navigator.current)
            vm.openSettings()
            assertTrue(vm.state.value.settingsOpen)
            vm.closeSettings()
            assertFalse(vm.state.value.settingsOpen)
            w.navigator.home()
            vm.openMap()
            assertEquals(Route.Map, w.navigator.current)
        }

    @Test
    fun mapShowsWorldsStarsLocksAndTheLevelToPlay() =
        withMain {
            val w = TestWorld()
            w.repo.update { it.copy(levels = mapOf("1-1" to LevelRecord(true, 3, 2, 1))) }
            val vm = MapViewModel(w.observe, w.navigator)
            val s = vm.state.value
            assertEquals(3, s.worlds.size)
            assertEquals(Levels.all.size, s.worlds.sumOf { it.levels.size })
            val cells = s.worlds.flatMap { it.levels }
            assertEquals(3, cells[0].stars)
            assertEquals("1", cells[0].number)
            assertTrue(cells[1].unlocked && cells[1].current)
            assertFalse(cells[2].unlocked)
            assertEquals(3, s.stars)
            w.navigator.openMap()
            vm.open(cells[2])
            assertEquals(Route.Map, w.navigator.current)
            vm.open(cells[1])
            assertEquals(Route.Level(cells[1].id), w.navigator.current)
            w.navigator.back()
            assertEquals(Route.Map, w.navigator.current)
            vm.back()
            assertEquals(Route.Title, w.navigator.current)
        }

    @Test
    fun settingsToggleAndResetInTwoTaps() =
        withMain {
            val w = TestWorld()
            w.repo.update { it.copy(levels = mapOf("1-1" to LevelRecord(true, 3, 2, 1))) }
            val vm = SettingsViewModel(w.observe, UpdateSettingsUseCase(w.repo), ResetProgressUseCase(w.repo), w.navigator, w.config)
            assertEquals("test", vm.state.value.version)
            vm.set(SettingKey.SFX, false)
            vm.set(SettingKey.MUSIC, false)
            vm.set(SettingKey.HAPTICS, false)
            val st = vm.state.value.settings
            assertFalse(st.sfx || st.music || st.haptics)
            vm.set(SettingKey.MUSIC, true)
            assertTrue(vm.state.value.settings.music)
            w.navigator.openMap()
            assertFalse(vm.reset())
            assertTrue(vm.state.value.resetArmed)
            vm.disarm()
            assertFalse(vm.state.value.resetArmed)
            assertFalse(vm.reset())
            assertTrue(vm.reset())
            assertTrue(
                w.repo.progress.value.levels
                    .isEmpty(),
            )
            assertEquals(Route.Title, w.navigator.current)
        }

    @Test
    fun saveAlertFollowsWritesAndStaysClosedUntilTheNextFailure() =
        runTest {
            val store = FlakyStore()
            val w =
                TestWorld(
                    repo =
                        dev.kevin.kevcascade.data.repository
                            .ProgressRepositoryImpl(store),
                )
            val c = AppController(w.observe, ObserveSaveHealthUseCase(w.repo), w.feedback, w.sounds)
            val job = backgroundScope.launchFollow(c)
            testScheduler.runCurrent()
            assertFalse(c.saveAlert.value)
            store.full = true
            w.repo.update { it.copy(stats = it.stats.copy(launches = 1)) }
            testScheduler.runCurrent()
            assertTrue(c.saveAlert.value)
            c.dismissSaveAlert()
            assertFalse(c.saveAlert.value)
            w.repo.update { it.copy(stats = it.stats.copy(launches = 2)) }
            testScheduler.runCurrent()
            assertFalse(c.saveAlert.value)
            store.full = false
            w.repo.update { it.copy(stats = it.stats.copy(launches = 3)) }
            testScheduler.runCurrent()
            store.full = true
            w.repo.update { it.copy(stats = it.stats.copy(launches = 4)) }
            testScheduler.runCurrent()
            assertTrue(c.saveAlert.value)
            job.cancel()
        }
}
