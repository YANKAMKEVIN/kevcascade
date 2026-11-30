package dev.kevin.kevcascade.data.repository

import dev.kevin.kevcascade.data.save.SaveStore
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.repository.ProgressRepository
import dev.kevin.kit.save.KeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Progression lue et écrite par le [SaveStore] (même format et mêmes clés que le jeu web). */
class ProgressRepositoryImpl(
    store: KeyValueStore?,
) : ProgressRepository {
    private val save = SaveStore(store)
    private val state = MutableStateFlow(save.data)
    private val written = MutableStateFlow(true)

    init {
        save.onWriteStatus = { ok -> written.value = ok }
    }

    override val progress: StateFlow<SaveData> = state.asStateFlow()

    override val writeOk: StateFlow<Boolean> = written.asStateFlow()

    override val recovered: Boolean = save.recovered

    override fun update(transform: (SaveData) -> SaveData) {
        save.update(transform)
        state.value = save.data
    }

    override fun reset() {
        save.reset()
        state.value = save.data
    }
}
