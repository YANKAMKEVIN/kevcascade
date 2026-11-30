package dev.kevin.kit.navigation

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackStackTest {
    @Test
    fun `empile - depile et ne quitte jamais la racine`() {
        val s = BackStack("titre")
        assertFalse(s.pop())
        s.push("campagne")
        s.push("maitre")
        assertEquals("maitre", s.current)
        s.replaceTop("jeu")
        assertEquals(listOf("titre", "campagne", "jeu"), s.stack.value)
        assertTrue(s.pop())
        assertTrue(s.lastWasPop)
        assertEquals("campagne", s.current)
        s.resetTo("rapide")
        assertEquals(listOf("titre", "rapide"), s.stack.value)
    }

    @Test
    fun `publie chaque changement de pile`() =
        runTest {
            val s = BackStack(0)
            s.stack.test {
                assertEquals(listOf(0), awaitItem())
                s.push(1)
                assertEquals(listOf(0, 1), awaitItem())
                s.pop()
                assertEquals(listOf(0), awaitItem())
            }
        }
}
