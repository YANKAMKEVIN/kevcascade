package dev.kevin.kevcascade.presentation

import dev.kevin.kevcascade.domain.usecase.ObserveSaveHealthUseCase
import dev.kevin.kevcascade.presentation.feedback.SoundBank
import dev.kevin.kit.save.KeyValueStore
import dev.kevin.kit.save.MemoryStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Stockage qui peut refuser les écritures (mémoire pleine). */
class FlakyStore : KeyValueStore {
    private val inner = MemoryStore()
    var full = false

    override fun read(key: String) = inner.read(key)

    override fun write(
        key: String,
        value: String,
    ) = if (full) false else inner.write(key, value)

    override fun remove(key: String) = inner.remove(key)
}

fun CoroutineScope.launchFollow(c: AppController): Job = launch { c.followSaveHealth() }

class AppControllerTest {
    @Test
    fun loadsEverySoundAndSkipsMissingOnes() =
        runTest {
            val w = TestWorld()
            val c = AppController(w.observe, ObserveSaveHealthUseCase(w.repo), w.feedback, w.sounds)
            c.loadSounds { path ->
                if (path.endsWith("perdu.wav")) error("absent")
                path.encodeToByteArray()
            }
            assertTrue(c.isLoaded)
            assertEquals(SoundBank.ALL.size - 1, w.sounds.loaded.size)
            assertEquals("files/sons/ui_tap.wav", w.sounds.loaded["ui_tap"]!!.decodeToString())
        }

    @Test
    fun musicFollowsTheSettingAndTheAppGoesQuietInTheBackground() =
        runTest {
            val w = TestWorld()
            val c = AppController(w.observe, ObserveSaveHealthUseCase(w.repo), w.feedback, w.sounds)
            val job = backgroundScope.launch { c.followMusic() }
            testScheduler.runCurrent()
            assertEquals("musique_etabli", w.sounds.looping)
            w.repo.update { it.copy(settings = it.settings.copy(music = false)) }
            testScheduler.runCurrent()
            assertEquals(null, w.sounds.looping)
            w.repo.update { it.copy(settings = it.settings.copy(music = true)) }
            testScheduler.runCurrent()
            assertEquals("musique_etabli", w.sounds.looping)
            c.onBackground(true)
            assertTrue(w.sounds.suspended)
            c.onBackground(false)
            assertFalse(w.sounds.suspended)
            job.cancel()
        }
}
