package dev.kevin.kevcascade.conformance

import dev.kevin.kevcascade.data.save.SaveCodec
import dev.kevin.kevcascade.data.save.SaveStore
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.LevelRecord
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kit.save.KeyValueStore
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals

/** La sauvegarde native lit les sauvegardes web et écrit exactement les mêmes chaînes. */
class SaveConformanceTest {
    private val spec = Fixtures.load("sauvegarde")

    /** Payload attendu : le JSON de la fixture réécrit tel que le web l'écrirait. */
    private fun expectedText(el: JsonElement): String = SaveCodec.payload(SaveCodec.normalize(el))

    @Test
    fun `cles et sauvegarde par defaut`() {
        assertEquals(spec["cles"]!!.obj["save"]!!.s, SaveStore.SAVE_KEY)
        assertEquals(spec["cles"]!!.obj["backup"]!!.s, SaveStore.BACKUP_KEY)
        assertEquals(spec["defaut"].toString(), SaveCodec.payload(SaveData()))
    }

    @Test
    fun `nettoyage et migration de donnees quelconques`() {
        for (n in spec["normalises"]!!.arr) {
            val o = n.obj
            val got = SaveCodec.normalize(o["input"])
            assertEquals(o["output"].toString(), SaveCodec.payload(got), "${o["input"]}")
            assertEquals(o["text"]!!.s, SaveCodec.serialize(got))
        }
    }

    @Test
    fun `lecture des chaines stockees`() {
        for (l in spec["lectures"]!!.arr) {
            val o = l.obj
            val got = SaveCodec.parse(o["text"].optS())
            val expected = if (o["result"].isNull) null else o["result"].toString()
            assertEquals(expected, got?.let(SaveCodec::payload), "${o["text"]}")
        }
        for (s in spec["sommes"]!!.arr) assertEquals(s.obj["sum"]!!.s, SaveCodec.checksum(s.obj["text"]!!.s))
    }

    private class Memoire(
        initial: Map<String, String>,
        private val plein: Boolean,
        private val lecturesCassees: Boolean,
    ) : KeyValueStore {
        val data = LinkedHashMap(initial)

        override fun read(key: String): String? {
            if (lecturesCassees) error("lecture")
            return data[key]
        }

        override fun write(
            key: String,
            value: String,
        ): Boolean {
            if (plein && (if (key == SaveStore.SAVE_KEY) SaveStore.BACKUP_KEY in data else true)) return false
            data[key] = value
            return true
        }

        override fun remove(key: String) {
            data.remove(key)
        }
    }

    @Test
    fun `magasin de sauvegarde - secours, reprise et stockage plein`() {
        for (sc in spec["scenarios"]!!.arr) {
            val o = sc.obj
            val nom = o["nom"]!!.s
            val kv =
                if (o["avant"].isNull) {
                    null
                } else {
                    Memoire(o["avant"]!!.obj.mapValues { it.value.s }, o["plein"]!!.b, o["lecturesCassees"]!!.b)
                }
            val store = SaveStore(kv)
            val statuts = ArrayList<Boolean>()
            store.onWriteStatus = { statuts.add(it) }
            assertEquals(o["initial"].toString(), SaveCodec.payload(store.data), nom)
            assertEquals(o["recovered"]!!.b, store.recovered, nom)
            store.update {
                it.copy(
                    stats = it.stats.copy(launches = it.stats.launches + 1),
                    levels = it.levels + ("1-1" to LevelRecord(true, 2, 1, 1)),
                )
            }
            store.update {
                it.copy(drafts = it.drafts + ("1-2" to Levels.all[1].solution), settings = it.settings.copy(music = false))
            }
            assertEquals(o["apres"].toString(), SaveCodec.payload(store.data), nom)
            assertEquals(o["ecritureOk"]!!.b, store.lastWriteOk, nom)
            store.reset()
            assertEquals(o["statuts"]!!.arr.map { it.b }, statuts, nom)
            assertEquals(o["apresReset"].toString(), SaveCodec.payload(store.data), nom)
            if (kv != null) {
                val final = o["final"]!!.obj.mapValues { it.value.s }
                assertEquals(final, kv.data.toMap(), nom)
            }
        }
    }
}
