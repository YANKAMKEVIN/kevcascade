package dev.kevin.kevcascade.data.save

import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kit.save.KeyValueStore

/**
 * Sauvegarde versionnée et robuste, comme le `SaveStore` du jeu web :
 * - mêmes clés (`kevcascade.save` et sa copie de secours `kevcascade.save.bak`), une sauvegarde web se relit telle quelle ;
 * - la dernière sauvegarde saine devient la copie de secours avant chaque écriture ;
 * - stockage plein : la copie de secours est sacrifiée pour garder la sauvegarde principale à jour ;
 * - une sauvegarde abîmée ou illisible ne fait jamais planter le jeu.
 */
class SaveStore(
    private val kv: KeyValueStore?,
) {
    var data: SaveData
        private set

    /** La sauvegarde principale était-elle abîmée au démarrage ? */
    val recovered: Boolean

    /** La dernière écriture a-t-elle atteint le stockage ? (faux : partie gardée en mémoire seulement) */
    var lastWriteOk = true
        private set

    /** Appelé quand l'écriture passe d'un état à l'autre (réussie ↔ échouée), pour prévenir le joueur. */
    var onWriteStatus: ((Boolean) -> Unit)? = null

    init {
        val main = SaveCodec.parse(raw(SAVE_KEY))
        if (main != null) {
            data = main
            recovered = false
        } else {
            val hadMain = raw(SAVE_KEY) != null
            data = SaveCodec.parse(raw(BACKUP_KEY)) ?: SaveData()
            recovered = hadMain
        }
    }

    fun update(transform: (SaveData) -> SaveData) {
        data = SaveCodec.normalize(transform(data))
        persist()
    }

    fun reset() {
        data = SaveData()
        persist()
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun raw(key: String): String? =
        try {
            kv?.read(key)
        } catch (e: Exception) {
            null
        }

    private fun persist() {
        val before = lastWriteOk
        lastWriteOk = tryPersist()
        if (lastWriteOk != before) onWriteStatus?.invoke(lastWriteOk)
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun tryPersist(): Boolean {
        val store = kv ?: return false
        val text = SaveCodec.serialize(data)
        try {
            val prev = store.read(SAVE_KEY)
            if (!prev.isNullOrEmpty() && prev != text && SaveCodec.parse(prev) != null) store.write(BACKUP_KEY, prev)
        } catch (e: Exception) {
            // La copie de secours est un bonus : son échec n'empêche pas la sauvegarde principale.
        }
        if (write(SAVE_KEY, text)) return true
        try {
            store.remove(BACKUP_KEY)
        } catch (e: Exception) {
            // ignoré
        }
        return write(SAVE_KEY, text)
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun write(
        key: String,
        text: String,
    ): Boolean =
        try {
            kv?.write(key, text) ?: false
        } catch (e: Exception) {
            false
        }

    companion object {
        // Clés héritées du nom de travail « Kevcascade » : conservées pour garder les sauvegardes existantes.
        const val SAVE_KEY = "kevcascade.save"
        const val BACKUP_KEY = "kevcascade.save.bak"
    }
}
