package dev.kevin.kit.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pile d'écrans d'un jeu, en Kotlin pur (testable sans interface).
 * Le retour système (bouton ou geste Android, glisser depuis le bord sur iOS) appelle [pop].
 */
class BackStack<R : Any>(
    root: R,
) {
    private val entries = MutableStateFlow(listOf(root))

    val stack: StateFlow<List<R>> = entries.asStateFlow()

    val current: R get() = entries.value.last()

    val canPop: Boolean get() = entries.value.size > 1

    /** Sens de la dernière transition, pour animer l'écran entrant du bon côté. */
    var lastWasPop: Boolean = false
        private set

    fun push(route: R) {
        lastWasPop = false
        entries.update { it + route }
    }

    /** Remplace l'écran du dessus (ex. : la partie remplace la fiche du Maître). */
    fun replaceTop(route: R) {
        lastWasPop = false
        entries.update { it.dropLast(1) + route }
    }

    /** Revient à la racine, puis empile éventuellement un écran. */
    fun resetTo(vararg routes: R) {
        lastWasPop = true
        entries.update { listOf(it.first()) + routes }
    }

    fun pop(): Boolean {
        if (!canPop) return false
        lastWasPop = true
        entries.update { it.dropLast(1) }
        return true
    }
}
