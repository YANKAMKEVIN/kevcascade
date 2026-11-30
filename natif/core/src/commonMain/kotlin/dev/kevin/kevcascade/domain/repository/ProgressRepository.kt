package dev.kevin.kevcascade.domain.repository

import dev.kevin.kevcascade.domain.model.SaveData
import kotlinx.coroutines.flow.StateFlow

/** Progression du joueur, chargée au démarrage et écrite à chaque changement. */
interface ProgressRepository {
    val progress: StateFlow<SaveData>

    /** Vrai tant que les écritures atteignent le stockage ; faux : la partie n'est gardée qu'en mémoire. */
    val writeOk: StateFlow<Boolean>

    /** La sauvegarde principale était abîmée au démarrage (relue depuis la copie de secours ou repartie de zéro). */
    val recovered: Boolean

    /** Remplace la progression et l'écrit durablement. */
    fun update(transform: (SaveData) -> SaveData)

    /** Efface toute la progression. */
    fun reset()
}
