package dev.kevin.kevcascade.conformance

import dev.kevin.kevcascade.domain.model.EntityDef
import dev.kevin.kevcascade.domain.model.LevelDef
import dev.kevin.kevcascade.domain.model.Obb
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.Point
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.model.Zone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/** Lecture des fixtures de conformité produites par le jeu web (natif/spec). */
object Fixtures {
    private val dir = File(System.getProperty("kev.spec") ?: "../spec")

    fun load(name: String): JsonObject = Json.parseToJsonElement(File(dir, "$name.json").readText()).jsonObject
}

val JsonElement.obj: JsonObject get() = jsonObject
val JsonElement.arr: JsonArray get() = jsonArray
val JsonElement.i: Int get() = jsonPrimitive.int
val JsonElement.d: Double get() = jsonPrimitive.double
val JsonElement.b: Boolean get() = jsonPrimitive.boolean
val JsonElement.s: String get() = jsonPrimitive.content
val JsonElement?.isNull: Boolean get() = this == null || this is JsonNull

fun JsonElement?.optD(): Double? = if (isNull) null else this!!.d

fun JsonElement?.optS(): String? = if (isNull) null else this!!.s

fun JsonElement.placement(): Placement {
    val o = obj
    return Placement(PieceKind.fromCode(o["kind"]!!.s)!!, o["x"]!!.d, o["y"]!!.d, o["angle"]!!.d)
}

fun JsonElement.placements(): List<Placement> = arr.map { it.placement() }

fun JsonElement.point(): Point = Point(obj["x"]!!.d, obj["y"]!!.d)

fun JsonElement.obb(): Obb {
    val o = obj
    return Obb(o["x"]!!.d, o["y"]!!.d, o["w"]!!.d, o["h"]!!.d, o["angle"]!!.d)
}

@Suppress("CyclomaticComplexMethod")
fun JsonElement.entity(): EntityDef {
    val o = obj
    val x = o["x"]!!.d
    val y = o["y"]!!.d
    val id = o["id"].optS()
    val angle = o["angle"].optD()
    val heldBy = o["heldBy"].optS()
    return when (o["type"]!!.s) {
        "wall" -> EntityDef.Wall(x, y, o["w"]!!.d, o["h"]!!.d, angle, id)
        "ball" -> EntityDef.Ball(x, y, heldBy, o["main"]?.b ?: false, id)
        "domino" -> EntityDef.Domino(x, y, angle, id)
        "crate" -> EntityDef.Crate(x, y, o["size"].optD(), id)
        "weight" -> EntityDef.Weight(x, y, heldBy, id)
        "seesaw" -> EntityDef.Seesaw(x, y, o["length"]!!.d, angle, id)
        "spring" -> EntityDef.Spring(x, y, angle, id)
        "fan" -> EntityDef.Fan(x, y, angle, heldBy, id)
        "button" -> EntityDef.Button(id!!, x, y, angle)
        "gate" -> EntityDef.Gate(x, y, o["w"]!!.d, o["h"]!!.d, heldBy!!, id)
        "firecracker" -> EntityDef.Firecracker(id!!, x, y, heldBy)
        "goal" -> EntityDef.Goal(x, y, id)
        "spark" -> EntityDef.Spark(x, y, id)
        else -> error("type inconnu")
    }
}

fun JsonElement.level(): LevelDef {
    val o = obj
    return LevelDef(
        id = o["id"]!!.s,
        world = WorldId.fromCode(o["world"]!!.s),
        name = o["name"]!!.s,
        hint = o["hint"].optS(),
        entities = o["entities"]!!.arr.map { it.entity() },
        zones = o["zones"]!!.arr.map { z -> Zone(z.obj["x"]!!.d, z.obj["y"]!!.d, z.obj["w"]!!.d, z.obj["h"]!!.d) },
        inventory = o["inventory"]!!.obj.entries.associate { (k, v) -> PieceKind.fromCode(k)!! to v.i },
        solution = o["solution"]!!.placements(),
    )
}
