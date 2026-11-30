package dev.kevin.kit.save

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private data class Toy(
    val version: Int,
    val coins: Long,
)

private object ToyFormat : SaveFormat<Toy> {
    override val version = 3
    override val migrations: Map<Int, (JsonObject) -> JsonObject> =
        mapOf(
            1 to { _ -> buildJsonObject { put("coins", 1) } },
            2 to { raw -> JsonObject(raw + ("coins" to JsonPrimitive((Lenient.number(raw["coins"]) ?: 0.0) * 10))) },
        )

    override fun default() = Toy(3, 0)

    override fun sanitize(raw: JsonObject) = Toy(3, Lenient.int(raw["coins"], 0, 1000, 0))

    override fun encode(data: Toy) =
        buildJsonObject {
            put("version", data.version)
            put("coins", data.coins)
        }.toString()
}

class VersionedSaveTest {
    private val store = MemoryStore()
    private val save = VersionedSave(store, ToyFormat, "jeu.save")

    @Test
    fun `une sauvegarde neuve sans rien sur le disque`() {
        assertEquals(Loaded(Toy(3, 0), SaveSource.FRESH), save.load())
    }

    @Test
    fun `ecrit puis relit - la version precedente devient la copie de secours`() {
        assertTrue(save.write(Toy(3, 5)))
        assertTrue(save.write(Toy(3, 7)))
        assertEquals(Loaded(Toy(3, 7), SaveSource.MAIN), save.load())
        store.write("jeu.save", store.read("jeu.save")!!.replace("7", "9"))
        assertEquals(Loaded(Toy(3, 5), SaveSource.BACKUP), save.load())
        save.erase()
        assertEquals(SaveSource.FRESH, save.load().source)
    }

    @Test
    fun `refuse une somme de controle fausse et les textes illisibles`() {
        assertNull(save.decode("""{"sum":"00000000","data":"{\"coins\":3}"}"""))
        assertNull(save.decode("pas du json"))
        assertNull(save.decode("""{"sum":1}"""))
        assertNull(save.decode("[]"))
        assertNull(save.decode(null))
    }

    @Test
    fun `applique les migrations successives et refuse le futur`() {
        assertEquals(Toy(3, 10), save.decode(VersionedSave.envelope("""{"version":1}""")))
        assertEquals(Toy(3, 40), save.decode(VersionedSave.envelope("""{"version":2,"coins":4}""")))
        assertFailsWith<IllegalStateException> { save.migrate(buildJsonObject { put("version", 9) }) }
        assertNull(save.decode(VersionedSave.envelope("""{"version":9}""")))
    }

    @Test
    fun `l'enveloppe est celle des jeux web`() {
        val env = VersionedSave.envelope("""{"a":1}""")
        assertEquals("""{"sum":"${fnv1a("""{"a":1}""")}","data":"{\"a\":1}"}""", env)
    }

    @Test
    fun `lectures tolerantes facon JavaScript`() {
        assertEquals(4, Lenient.int(JsonPrimitive(3.5), 0, 10, 0))
        assertEquals(-3, Lenient.int(JsonPrimitive(-3.5), -10, 10, 0))
        assertEquals(10, Lenient.int(JsonPrimitive(1e20), 0, 10, 0))
        assertEquals(2, Lenient.int(JsonPrimitive("5"), 0, 10, 2))
        assertEquals(2, Lenient.int(JsonPrimitive(true), 0, 10, 2))
        assertTrue(Lenient.bool(JsonPrimitive(true), false))
        assertFalse(Lenient.bool(JsonPrimitive("true"), false))
        assertTrue(Lenient.truthy(buildJsonObject { }))
        assertFalse(Lenient.truthy(JsonPrimitive(0)))
        assertFalse(Lenient.truthy(JsonPrimitive("")))
        assertEquals(3L, Lenient.integer(JsonPrimitive(3.0)))
        assertNull(Lenient.integer(JsonPrimitive(3.2)))
        assertEquals("x", Lenient.string(JsonPrimitive("x")))
        assertNull(Lenient.string(JsonPrimitive(1)))
        assertEquals("1", buildJsonObject { put("a", 1) }["a"]!!.jsonPrimitive.content)
    }
}
