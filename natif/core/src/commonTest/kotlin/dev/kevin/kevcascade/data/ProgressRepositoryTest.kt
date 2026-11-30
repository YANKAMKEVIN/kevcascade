package dev.kevin.kevcascade.data

import dev.kevin.kevcascade.data.repository.ProgressRepositoryImpl
import dev.kevin.kevcascade.data.save.SaveStore
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevcascade.domain.usecase.ObserveSaveHealthUseCase
import dev.kevin.kevcascade.domain.usecase.RecordLaunchUseCase
import dev.kevin.kevcascade.domain.usecase.RecordWinUseCase
import dev.kevin.kevcascade.domain.usecase.ResetProgressUseCase
import dev.kevin.kevcascade.domain.usecase.SaveDraftUseCase
import dev.kevin.kevcascade.domain.usecase.UpdateSettingsUseCase
import dev.kevin.kit.save.KeyValueStore
import dev.kevin.kit.save.MemoryStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Stockage qui peut refuser les écritures (mémoire pleine). */
private class FlakyStore : KeyValueStore {
    val inner = MemoryStore()
    var full = false

    override fun read(key: String) = inner.read(key)

    override fun write(
        key: String,
        value: String,
    ) = if (full) false else inner.write(key, value)

    override fun remove(key: String) = inner.remove(key)
}

class ProgressRepositoryTest {
    @Test
    fun useCasesWriteTheWebSaveFormat() {
        val store = MemoryStore()
        val repo = ProgressRepositoryImpl(store)
        assertFalse(repo.recovered)
        val pl = Placement(PieceKind.PLANK, 5.0, 8.0, 15.0)
        SaveDraftUseCase(repo)("1-1", listOf(pl))
        RecordLaunchUseCase(repo)()
        assertEquals(3, RecordWinUseCase(repo)("1-1", 2, 2, 1))
        assertEquals(1, RecordWinUseCase(repo)("1-2", 0, 2, 3))
        UpdateSettingsUseCase(repo)({ it.copy(music = false) })
        val data = ObserveProgressUseCase(repo)().value
        assertEquals(listOf(pl), data.drafts["1-1"])
        assertEquals(1, data.stats.launches)
        assertEquals(2, data.stats.wins)
        assertEquals(3, data.levels["1-1"]?.stars)
        assertFalse(data.settings.music)
        // Relue telle quelle par une autre session.
        assertEquals(data, ProgressRepositoryImpl(store).progress.value)
        assertTrue(store.read(SaveStore.SAVE_KEY)!!.startsWith("{\"payload\":"))
        ResetProgressUseCase(repo)()
        assertTrue(
            repo.progress.value.levels
                .isEmpty(),
        )
    }

    @Test
    fun aFailedWriteIsReportedThenCleared() {
        val store = FlakyStore()
        val repo = ProgressRepositoryImpl(store)
        val health = ObserveSaveHealthUseCase(repo)()
        assertTrue(health.value)
        store.full = true
        RecordLaunchUseCase(repo)()
        assertFalse(health.value)
        assertEquals(1, repo.progress.value.stats.launches)
        store.full = false
        RecordLaunchUseCase(repo)()
        assertTrue(health.value)
    }

    @Test
    fun aDamagedSaveIsRecoveredFromTheBackup() {
        val store = MemoryStore()
        val repo = ProgressRepositoryImpl(store)
        RecordLaunchUseCase(repo)()
        RecordLaunchUseCase(repo)()
        store.write(SaveStore.SAVE_KEY, "{abîmée")
        val again = ProgressRepositoryImpl(store)
        assertTrue(again.recovered)
        assertEquals(1, again.progress.value.stats.launches)
    }
}
