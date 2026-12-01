package dev.kevin.kevcascade.domain.repository

import dev.kevin.kevcascade.domain.model.MetaData
import kotlinx.coroutines.flow.StateFlow

/** Album et série quotidienne de la version native, chargés au démarrage et écrits à chaque changement. */
interface MetaRepository {
    val meta: StateFlow<MetaData>

    fun update(transform: (MetaData) -> MetaData)

    fun reset()
}
