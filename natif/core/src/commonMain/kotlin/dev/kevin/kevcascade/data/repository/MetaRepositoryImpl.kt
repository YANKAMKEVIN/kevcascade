package dev.kevin.kevcascade.data.repository

import dev.kevin.kevcascade.data.save.MetaFormat
import dev.kevin.kevcascade.domain.model.MetaData
import dev.kevin.kevcascade.domain.repository.MetaRepository
import dev.kevin.kit.save.KeyValueStore
import dev.kevin.kit.save.MemoryStore
import dev.kevin.kit.save.VersionedSave
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Album et série, gardés par la sauvegarde versionnée du socle (somme de contrôle, copie de secours,
 * migrations) sous leur propre clé. Sans stockage, tout reste en mémoire le temps de la partie.
 */
class MetaRepositoryImpl(
    store: KeyValueStore?,
) : MetaRepository {
    private val save = VersionedSave(store ?: MemoryStore(), MetaFormat, META_KEY)
    private val state = MutableStateFlow(save.load().data)

    override val meta: StateFlow<MetaData> = state.asStateFlow()

    override fun update(transform: (MetaData) -> MetaData) {
        val next = transform(state.value)
        if (next == state.value) return
        state.value = next
        runCatching { save.write(next) }
    }

    override fun reset() {
        state.value = MetaData()
        runCatching { save.erase() }
    }

    companion object {
        const val META_KEY = "kevcascade.meta"
    }
}
