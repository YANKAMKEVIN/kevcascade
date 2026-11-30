package dev.kevin.kit.save

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** D'où vient la sauvegarde chargée. */
enum class SaveSource { MAIN, BACKUP, FRESH }

data class Loaded<T>(
    val data: T,
    val source: SaveSource,
)

/**
 * Format d'une sauvegarde de jeu : version courante, migrations d'une version à la suivante,
 * nettoyage champ par champ (une sauvegarde abîmée ne doit jamais faire planter le jeu) et encodage.
 */
interface SaveFormat<T> {
    val version: Int

    /** migrations[n] transforme une sauvegarde vN en vN+1. */
    val migrations: Map<Int, (JsonObject) -> JsonObject>

    fun default(): T

    fun sanitize(raw: JsonObject): T

    fun encode(data: T): String
}

/**
 * Sauvegarde versionnée et robuste, commune à tous les jeux :
 * enveloppe `{"sum","data"}` avec somme de contrôle FNV-1a (même format que les jeux web),
 * copie de secours de la dernière version valide, migrations successives, nettoyage.
 */
class VersionedSave<T>(
    private val store: KeyValueStore,
    private val format: SaveFormat<T>,
    private val key: String,
) {
    private val backupKey = "$key.bak"

    fun load(): Loaded<T> {
        decode(safeRead(key))?.let { return Loaded(it, SaveSource.MAIN) }
        decode(safeRead(backupKey))?.let { return Loaded(it, SaveSource.BACKUP) }
        return Loaded(format.default(), SaveSource.FRESH)
    }

    /** Écrit la sauvegarde ; l'ancienne version valide devient la copie de secours. */
    fun write(data: T): Boolean {
        val previous = safeRead(key)
        if (previous != null && decode(previous) != null) store.write(backupKey, previous)
        return store.write(key, envelope(format.encode(data)))
    }

    fun erase() {
        store.remove(key)
        store.remove(backupKey)
    }

    fun decode(text: String?): T? {
        if (text.isNullOrEmpty()) return null
        return try {
            val env = JSON.parseToJsonElement(text).jsonObject
            val data = (env["data"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
            val sum = (env["sum"] as? JsonPrimitive)?.content
            if (fnv1a(data) != sum) return null
            val raw = JSON.parseToJsonElement(data) as? JsonObject ?: return null
            format.sanitize(migrate(raw))
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
    }

    /** Applique les migrations jusqu'à la version courante ; refuse une sauvegarde plus récente que le jeu. */
    fun migrate(raw: JsonObject): JsonObject {
        var current = raw
        var v = (raw["version"] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.toInt() ?: 1
        check(v <= format.version) { "Sauvegarde plus récente que le jeu (v$v)" }
        while (v < format.version) {
            val step = format.migrations[v] ?: error("Migration manquante depuis v$v")
            current = JsonObject(step(current) + ("version" to JsonPrimitive(v + 1)))
            v++
        }
        return current
    }

    private fun safeRead(k: String): String? = runCatching { store.read(k) }.getOrNull()

    companion object {
        val JSON = Json { ignoreUnknownKeys = true }

        /** Enveloppe `{"sum":…,"data":…}` identique à celle des jeux web. */
        fun envelope(json: String): String =
            buildJsonObject {
                put("sum", fnv1a(json))
                put("data", json)
            }.toString()
    }
}

/** Lectures tolérantes d'un JSON brut, avec les mêmes règles que la version web (`typeof`, `Number.isFinite`, `Math.round`). */
object Lenient {
    fun number(e: JsonElement?): Double? {
        val p = e as? JsonPrimitive ?: return null
        if (p.isString || p.content == "true" || p.content == "false" || p.content == "null") return null
        return p.doubleOrNull?.takeIf { it.isFinite() }
    }

    fun num(
        e: JsonElement?,
        lo: Double,
        hi: Double,
        fallback: Double,
    ): Double = number(e)?.coerceIn(lo, hi) ?: fallback

    /** `Math.round` de JavaScript : arrondi au plus proche, les demis vers +∞. */
    fun int(
        e: JsonElement?,
        lo: Long,
        hi: Long,
        fallback: Long,
    ): Long {
        val v = num(e, lo.toDouble(), hi.toDouble(), fallback.toDouble())
        return kotlin.math.floor(v + 0.5).toLong()
    }

    fun bool(
        e: JsonElement?,
        fallback: Boolean,
    ): Boolean {
        val p = e as? JsonPrimitive ?: return fallback
        if (p.isString) return fallback
        return when (p.content) {
            "true" -> true
            "false" -> false
            else -> fallback
        }
    }

    fun isTrue(e: JsonElement?): Boolean = (e as? JsonPrimitive)?.let { !it.isString && it.content == "true" } ?: false

    fun string(e: JsonElement?): String? = (e as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** Valeur « vraie » au sens de JavaScript (objet, tableau, nombre non nul, chaîne non vide, true). */
    fun truthy(e: JsonElement?): Boolean =
        when (e) {
            null -> false
            is JsonPrimitive ->
                when {
                    e.isString -> e.content.isNotEmpty()
                    e.content == "null" || e.content == "false" -> false
                    e.content == "true" -> true
                    else -> (e.doubleOrNull ?: 0.0).let { it != 0.0 && !it.isNaN() }
                }
            else -> true
        }

    /** Entier au sens de `Number.isInteger`. */
    fun integer(e: JsonElement?): Long? = number(e)?.takeIf { it == kotlin.math.floor(it) }?.toLong()
}
