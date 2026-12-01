package dev.kevin.kevcascade.presentation.navigation

/** Les écrans du jeu. Les réglages s'ouvrent en fenêtre par-dessus le titre, comme sur le web. */
sealed interface Route {
    data object Title : Route

    data object Map : Route

    /** L'album des cartes postales. */
    data object Album : Route

    data class Level(
        val id: String,
    ) : Route
}

/** Une entrée de la pile : un écran et son identifiant unique (durée de vie de ses ViewModels). */
data class Entry(
    val id: Long,
    val route: Route,
)
