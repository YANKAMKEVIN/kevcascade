package dev.kevin.kevcascade.presentation.navigation

import dev.kevin.kit.navigation.BackStack
import kotlinx.coroutines.flow.StateFlow

/**
 * Navigation du jeu, en Kotlin pur, avec le comportement du bouton retour du web (`actionRetour`) :
 * un niveau revient à la carte (le brouillon des pièces est gardé), la carte revient au titre,
 * et le titre laisse le système fermer l'appli.
 */
class AppNavigator {
    private var nextId = 0L
    private val stack = BackStack(entry(Route.Title))

    val entries: StateFlow<List<Entry>> = stack.stack

    val current: Route get() = stack.current.route

    val lastWasPop: Boolean get() = stack.lastWasPop

    val canGoBack: Boolean get() = stack.canPop

    fun openMap() = stack.push(entry(Route.Map))

    fun openAlbum() {
        if (current !is Route.Album) stack.push(entry(Route.Album))
    }

    /** Ouvre un niveau ; depuis un autre niveau (« Suivant »), il le remplace. */
    fun openLevel(id: String) {
        if (current is Route.Level) stack.replaceTop(entry(Route.Level(id))) else stack.push(entry(Route.Level(id)))
    }

    /** Quitte le niveau pour la carte des dioramas (même depuis « Continuer » au titre). */
    fun exitToMap() = stack.resetTo(entry(Route.Map))

    /** Revient au titre (après l'effacement de la progression). */
    fun home() = stack.resetTo()

    fun back(): Boolean =
        if (current is Route.Level) {
            exitToMap()
            true
        } else {
            stack.pop()
        }

    private fun entry(route: Route) = Entry(nextId++, route)
}
