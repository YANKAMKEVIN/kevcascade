package dev.kevin.kevcascade.presentation

/** Réglages de lancement. Les parcours automatisés lancent le jeu en mode rapide. */
data class AppConfig(
    /** Réactions accélérées et fenêtres instantanées (parcours automatisés). */
    val fast: Boolean = false,
    val version: String = "",
)

/** Le jour courant (nombre de jours depuis 1970), pour la série quotidienne. */
fun interface DayClock {
    fun today(): Long
}
