package dev.kevin.kit.physics

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/** Fixtures produites par le jeu web (natif/spec), lues par les tests de conformité. */
internal object Spec {
    private val dir = File(System.getProperty("kev.spec") ?: "../../spec")

    fun load(name: String): JsonObject = Json.parseToJsonElement(File(dir, "$name.json").readText()).jsonObject
}

/** Double écrit par ses 64 bits en hexadécimal. */
internal fun JsonElement.bits(): Double =
    java.lang.Long
        .parseUnsignedLong(jsonPrimitive.content, 16)
        .let(Double::fromBits)

internal fun hex(v: Double): String =
    java.lang.Long
        .toUnsignedString(v.toRawBits(), 16)
        .padStart(16, '0')

/** Même empreinte FNV-1a que `natif/outils/fixtures/commun.ts`. */
internal class Empreinte {
    private var h = 0x811c9dc5.toInt()

    fun ajoute(v: Double) {
        var b = (v + 0.0).toRawBits()
        repeat(8) {
            h = h xor (b and 0xff).toInt()
            h *= 0x01000193
            b = b ushr 8
        }
    }

    val hex: String get() = Integer.toUnsignedString(h, 16).padStart(8, '0')
}
