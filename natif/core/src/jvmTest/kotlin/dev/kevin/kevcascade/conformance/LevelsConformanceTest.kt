package dev.kevin.kevcascade.conformance

import dev.kevin.kevcascade.domain.levels.Levels
import kotlin.test.Test
import kotlin.test.assertEquals

/** Les niveaux Kotlin (générés) égalent ceux du jeu web, valeur pour valeur. */
class LevelsConformanceTest {
    private val spec = Fixtures.load("niveaux")

    @Test
    fun `les 24 niveaux sont identiques au jeu web`() {
        val expected = spec["levels"]!!.arr.map { it.level() }
        assertEquals(24, expected.size)
        assertEquals(expected, Levels.all)
    }

    @Test
    fun `les mondes sont identiques au jeu web`() {
        val worlds = spec["worlds"]!!.arr.map { Triple(it.obj["id"]!!.s, it.obj["name"]!!.s, it.obj["subtitle"]!!.s) }
        assertEquals(worlds, Levels.worlds.map { Triple(it.id.code, it.name, it.subtitle) })
    }
}
