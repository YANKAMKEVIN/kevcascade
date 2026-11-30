package dev.kevin.kevcascade.data.save

import dev.kevin.kevcascade.domain.atelier.Placements
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.LevelRecord
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.model.Settings
import dev.kevin.kevcascade.domain.model.Stats
import dev.kevin.kit.physics.JsMath
import dev.kevin.kit.save.fnv1a
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

private const val MAX_STARS = 3.0
private const val MAX_SMALL = 99.0
private const val MAX_STAT = 1e9

/**
 * Format de la sauvegarde, identique au jeu web : enveloppe `{"payload","sum"}` (FNV-1a sur le texte
 * du payload), migration de la version 1 et nettoyage défensif (jamais de plantage au chargement).
 */
object SaveCodec {
    private val json = Json

    fun checksum(text: String): String = fnv1a(text)

    /** Texte du payload, caractère pour caractère comme `JSON.stringify` du jeu web. */
    fun payload(data: SaveData): String {
        val sb = StringBuilder()
        sb.append("{\"version\":").append(SaveData.VERSION)
        sb.append(",\"levels\":{")
        data.levels.entries.forEachIndexed { i, (id, r) ->
            if (i > 0) sb.append(',')
            sb.append(JsJson.quote(id)).append(":{\"solved\":").append(r.solved)
            sb
                .append(",\"stars\":")
                .append(r.stars)
                .append(",\"sparks\":")
                .append(r.sparks)
            sb.append(",\"pieces\":").append(r.pieces).append('}')
        }
        sb.append("},\"drafts\":{")
        data.drafts.entries.forEachIndexed { i, (id, list) ->
            if (i > 0) sb.append(',')
            sb.append(JsJson.quote(id)).append(":[")
            list.forEachIndexed { j, p ->
                if (j > 0) sb.append(',')
                sb.append("{\"kind\":").append(JsJson.quote(p.kind.code))
                sb.append(",\"x\":").append(JsJson.number(p.x))
                sb.append(",\"y\":").append(JsJson.number(p.y))
                sb.append(",\"angle\":").append(JsJson.number(p.angle)).append('}')
            }
            sb.append(']')
        }
        val s = data.settings
        sb
            .append("},\"settings\":{\"sfx\":")
            .append(s.sfx)
            .append(",\"music\":")
            .append(s.music)
        sb.append(",\"haptics\":").append(s.haptics).append('}')
        sb
            .append(",\"stats\":{\"launches\":")
            .append(data.stats.launches)
            .append(",\"wins\":")
            .append(data.stats.wins)
        sb.append("}}")
        return sb.toString()
    }

    /** Chaîne stockée : l'enveloppe avec sa somme de contrôle. */
    fun serialize(data: SaveData): String {
        val p = payload(data)
        return "{\"payload\":" + JsJson.quote(p) + ",\"sum\":" + JsJson.quote(checksum(p)) + "}"
    }

    /** Lit une chaîne stockée ; null si illisible ou corrompue. */
    fun parse(text: String?): SaveData? {
        if (text.isNullOrEmpty()) return null
        return try {
            val env = json.parseToJsonElement(text) as? JsonObject ?: return null
            val payload = env["payload"].stringOrNull()
            val sum = env["sum"].stringOrNull()
            when {
                payload != null && sum != null ->
                    if (checksum(payload) != sum) null else normalize(json.parseToJsonElement(payload))
                // Ancien format non enveloppé (v1).
                env["v"].numberOrNull() != null || env["version"].numberOrNull() != null -> normalize(env)
                else -> null
            }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** Transforme n'importe quelle donnée en sauvegarde valide (migrations comprises). */
    @Suppress("ReturnCount")
    fun normalize(input: JsonElement?): SaveData {
        var raw = input as? JsonObject ?: return SaveData()
        var version = raw["version"].numberOrNull() ?: raw["v"].numberOrNull() ?: SaveData.VERSION.toDouble()
        while (version < SaveData.VERSION) {
            if (version != 1.0) return SaveData()
            raw = migrateV1(raw)
            version++
        }
        if (version > SaveData.VERSION) return SaveData()
        val ids = Levels.all.map { it.id }.toSet()
        val levels = LinkedHashMap<String, LevelRecord>()
        (raw["levels"] as? JsonObject)?.forEach { (id, rec) ->
            if (id !in ids || rec !is JsonObject) return@forEach
            levels[id] =
                LevelRecord(
                    solved = bool(rec["solved"], false),
                    stars = num(rec["stars"], 0.0, MAX_STARS, 0.0).toInt(),
                    sparks = num(rec["sparks"], 0.0, MAX_SMALL, 0.0).toInt(),
                    pieces = num(rec["pieces"], 0.0, MAX_SMALL, 0.0).toInt(),
                )
        }
        val drafts = LinkedHashMap<String, List<Placement>>()
        (raw["drafts"] as? JsonObject)?.forEach { (id, d) -> sanitizeDraft(id, d)?.let { drafts[id] = it } }
        val settings =
            (raw["settings"] as? JsonObject)?.let {
                Settings(bool(it["sfx"], true), bool(it["music"], true), bool(it["haptics"], true))
            } ?: Settings()
        val stats =
            (raw["stats"] as? JsonObject)?.let {
                Stats(num(it["launches"], 0.0, MAX_STAT, 0.0).toLong(), num(it["wins"], 0.0, MAX_STAT, 0.0).toLong())
            } ?: Stats()
        return SaveData(levels, drafts, settings, stats)
    }

    /** Nettoie à nouveau une progression déjà typée (après une modification du jeu). */
    fun normalize(data: SaveData): SaveData = normalize(json.parseToJsonElement(payload(data)))

    /** Version 1 (prototype) : `{ v: 1, done: string[], stars: Record<string, number>, sound: boolean }`. */
    private fun migrateV1(raw: JsonObject): JsonObject {
        val levels = LinkedHashMap<String, JsonElement>()
        val done = raw["done"] as? JsonArray ?: JsonArray(emptyList())
        val stars = raw["stars"] as? JsonObject ?: JsonObject(emptyMap())
        for (id in done) {
            val key = id.stringOrNull() ?: continue
            val s = stars[key]?.takeUnless { it is JsonNull } ?: JsonPrimitive(1)
            levels[key] =
                JsonObject(mapOf("solved" to JsonPrimitive(true), "stars" to s, "sparks" to JsonPrimitive(0), "pieces" to JsonPrimitive(0)))
        }
        val sound = bool(raw["sound"], true)
        return JsonObject(
            mapOf(
                "version" to JsonPrimitive(SaveData.VERSION),
                "levels" to JsonObject(levels),
                "drafts" to JsonObject(emptyMap()),
                "settings" to
                    JsonObject(mapOf("sfx" to JsonPrimitive(sound), "music" to JsonPrimitive(sound), "haptics" to JsonPrimitive(true))),
                "stats" to JsonObject(mapOf("launches" to JsonPrimitive(0), "wins" to JsonPrimitive(0))),
            ),
        )
    }

    @Suppress("ReturnCount")
    private fun sanitizeDraft(
        levelId: String,
        v: JsonElement,
    ): List<Placement>? {
        val level = Levels.byId(levelId) ?: return null
        if (v !is JsonArray) return null
        val out = ArrayList<Placement>()
        for (p in v) {
            if (p !is JsonObject) return null
            val kind = PieceKind.fromCode(p["kind"].stringOrNull()) ?: return null
            val x = p["x"].finiteOrNull() ?: return null
            val y = p["y"].finiteOrNull() ?: return null
            val angle = p["angle"].finiteOrNull() ?: return null
            out.add(Placement(kind, x, y, angle))
        }
        return if (Placements.validate(level, out).ok) out else null
    }

    /** `typeof v === 'number' && Number.isFinite(v) ? clamp(Math.round(v)) : dflt`. */
    private fun num(
        v: JsonElement?,
        min: Double,
        max: Double,
        dflt: Double,
    ): Double {
        val d = v.finiteOrNull() ?: return dflt
        return kotlin.math.min(max, kotlin.math.max(min, JsMath.round(d)))
    }

    private fun bool(
        v: JsonElement?,
        dflt: Boolean,
    ): Boolean {
        val p = v as? JsonPrimitive ?: return dflt
        return if (p.isString) dflt else p.booleanOrNull ?: dflt
    }

    private fun JsonElement?.stringOrNull(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** Valeur de type nombre au sens de JavaScript (`typeof v === 'number'`). */
    private fun JsonElement?.numberOrNull(): Double? {
        val p = this as? JsonPrimitive ?: return null
        if (p.isString || p is JsonNull || p.booleanOrNull != null) return null
        return p.doubleOrNull
    }

    private fun JsonElement?.finiteOrNull(): Double? = numberOrNull()?.takeIf { it.isFinite() }
}
