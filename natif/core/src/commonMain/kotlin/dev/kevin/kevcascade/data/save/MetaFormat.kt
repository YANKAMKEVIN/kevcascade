package dev.kevin.kevcascade.data.save

import dev.kevin.kevcascade.domain.atelier.Placements
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.MetaData
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.Postcard
import dev.kevin.kevcascade.domain.model.Streak
import dev.kevin.kit.save.Lenient
import dev.kevin.kit.save.SaveFormat
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

private const val MAX_STARS = 3L
private const val MAX_CHAIN = 999L
private const val MAX_STREAK = 100_000L
private const val MAX_DAY = 10_000_000L

/**
 * Format de la sauvegarde de l'album et de la série (version 1). Chaque champ est nettoyé à la lecture :
 * un niveau inconnu, une carte dont les pièces ne sont plus posables ou un nombre absurde sont écartés
 * sans jamais faire planter le jeu.
 */
object MetaFormat : SaveFormat<MetaData> {
    override val version: Int = MetaData.VERSION
    override val migrations: Map<Int, (JsonObject) -> JsonObject> = emptyMap()

    override fun default(): MetaData = MetaData()

    override fun sanitize(raw: JsonObject): MetaData {
        val cards = LinkedHashMap<String, Postcard>()
        (raw["postcards"] as? JsonObject)?.forEach { (id, v) -> postcard(id, v)?.let { cards[id] = it } }
        val s = raw["streak"] as? JsonObject
        val count = Lenient.int(s?.get("count"), 0, MAX_STREAK, 0).toInt()
        val lastDay = Lenient.int(s?.get("lastDay"), -1, MAX_DAY, -1)
        val best = maxOf(count, Lenient.int(s?.get("best"), 0, MAX_STREAK, 0).toInt())
        val streak = if (count == 0 || lastDay < 0) Streak(best = best) else Streak(lastDay, count, best)
        return MetaData(cards, streak)
    }

    @Suppress("ReturnCount")
    private fun postcard(
        levelId: String,
        v: JsonElement,
    ): Postcard? {
        val level = Levels.byId(levelId) ?: return null
        val o = v as? JsonObject ?: return null
        val list = o["placements"] as? JsonArray ?: return null
        val placements = ArrayList<Placement>()
        for (p in list) {
            val q = p as? JsonObject ?: return null
            val kind = PieceKind.fromCode(Lenient.string(q["kind"])) ?: return null
            val x = Lenient.number(q["x"]) ?: return null
            val y = Lenient.number(q["y"]) ?: return null
            val angle = Lenient.number(q["angle"]) ?: return null
            placements.add(Placement(kind, x, y, angle))
        }
        if (!Placements.validate(level, placements).ok) return null
        return Postcard(
            placements,
            chain = Lenient.int(o["chain"], 0, MAX_CHAIN, 0).toInt(),
            stars = Lenient.int(o["stars"], 1, MAX_STARS, 1).toInt(),
        )
    }

    override fun encode(data: MetaData): String =
        buildJsonObject {
            put("version", version)
            putJsonObject("postcards") {
                for ((id, c) in data.postcards) {
                    putJsonObject(id) {
                        put("stars", c.stars)
                        put("chain", c.chain)
                        putJsonArray("placements") {
                            for (p in c.placements) add(placement(p))
                        }
                    }
                }
            }
            putJsonObject("streak") {
                put("lastDay", data.streak.lastDay)
                put("count", data.streak.count)
                put("best", data.streak.best)
            }
        }.toString()

    private fun placement(p: Placement): JsonObject =
        buildJsonObject {
            put("kind", p.kind.code)
            put("x", p.x)
            put("y", p.y)
            put("angle", p.angle)
        }
}
