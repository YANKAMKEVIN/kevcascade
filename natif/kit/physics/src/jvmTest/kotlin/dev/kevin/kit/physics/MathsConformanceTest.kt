package dev.kevin.kit.physics

import kotlinx.serialization.json.jsonArray
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class MathsConformanceTest {
    private val spec = Spec.load("maths")

    @Test
    fun `sin cos atan et round donnent les memes bits que JavaScript`() {
        val rows = spec["un"]!!.jsonArray
        for (row in rows) {
            val r = row.jsonArray
            val v = r[0].bits()
            assertEquals(hex(r[1].bits()), hex(JsMath.sin(v)), "sin($v)")
            assertEquals(hex(r[2].bits()), hex(JsMath.cos(v)), "cos($v)")
            assertEquals(hex(r[3].bits()), hex(JsMath.atan(v)), "atan($v)")
            assertEquals(hex(r[4].bits()), hex(JsMath.round(v)), "round($v)")
        }
    }

    @Test
    fun `atan2 et hypot donnent les memes bits que JavaScript`() {
        for (row in spec["deux"]!!.jsonArray) {
            val r = row.jsonArray
            val a = r[0].bits()
            val b = r[1].bits()
            assertEquals(hex(r[2].bits()), hex(JsMath.atan2(a, b)), "atan2($a, $b)")
            assertEquals(hex(r[3].bits()), hex(JsMath.hypot(a, b)), "hypot($a, $b)")
        }
    }

    @Test
    fun `fdlibm porte en Kotlin egale StrictMath de la JVM`() {
        val rng = Random(7)
        repeat(200_000) {
            val v = (rng.nextDouble() - 0.5) * if (it % 2 == 0) 20.0 else 4000.0
            assertEquals(StrictMath.sin(v).toRawBits(), JsMath.sin(v).toRawBits(), "sin($v)")
            assertEquals(StrictMath.cos(v).toRawBits(), JsMath.cos(v).toRawBits(), "cos($v)")
            assertEquals(StrictMath.atan(v).toRawBits(), JsMath.atan(v).toRawBits(), "atan($v)")
            val w = (rng.nextDouble() - 0.5) * 30.0
            assertEquals(StrictMath.atan2(v, w).toRawBits(), JsMath.atan2(v, w).toRawBits(), "atan2($v, $w)")
        }
    }
}
