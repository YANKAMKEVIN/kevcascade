package dev.kevin.kit.random

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Mulberry32Test {
    @Test
    fun `reproduit les tirages de la version web`() {
        // Valeurs relevées dans le navigateur : mulberry32(1)() et mulberry32(12346)().
        val r = Mulberry32(1)
        assertEquals(0.6270739405881613, r.next(), 1e-15)
        assertEquals(0.002735721180215478, r.next(), 1e-15)
    }

    @Test
    fun `reste dans l'intervalle et se rejoue a l'identique`() {
        val a = Mulberry32(42)
        val b = Mulberry32(42)
        repeat(1000) {
            val x = a.next()
            assertTrue(x >= 0.0 && x < 1.0)
            assertEquals(x, b.next())
        }
        assertTrue((0 until 100).map { Mulberry32(it.toLong()).nextInt(6) }.all { it in 0..5 })
    }
}
