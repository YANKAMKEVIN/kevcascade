package dev.kevin.kit.save

/** Stockage clé/valeur de la plateforme (préférences Android, NSUserDefaults sur iOS, mémoire en test). */
interface KeyValueStore {
    fun read(key: String): String?

    /** Écrit durablement ; renvoie faux si le système a refusé l'écriture. */
    fun write(
        key: String,
        value: String,
    ): Boolean

    fun remove(key: String)
}

/** Stockage en mémoire : tests et repli quand le stockage du système est indisponible. */
class MemoryStore : KeyValueStore {
    private val values = mutableMapOf<String, String>()

    override fun read(key: String): String? = values[key]

    override fun write(
        key: String,
        value: String,
    ): Boolean {
        values[key] = value
        return true
    }

    override fun remove(key: String) {
        values.remove(key)
    }
}
