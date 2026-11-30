package dev.kevin.kevcascade.conformance

import dev.kevin.kevcascade.domain.model.LevelRecord
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.progress.Progression
import dev.kevin.kevcascade.domain.progress.StarCount
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals

class ProgressionConformanceTest {
    private val spec = Fixtures.load("progression")

    private fun JsonElement.record() = LevelRecord(obj["solved"]!!.b, obj["stars"]!!.i, obj["sparks"]!!.i, obj["pieces"]!!.i)

    private fun JsonElement.stars() = StarCount(obj["got"]!!.i, obj["max"]!!.i)

    @Test
    fun `etoiles et records`() {
        for (e in spec["etoiles"]!!.arr) {
            val o = e.obj
            assertEquals(o["stars"]!!.i, Progression.starsFor(o["won"]!!.b, o["sparks"]!!.i, o["total"]!!.i), "$o")
        }
        for (r in spec["records"]!!.arr) {
            val o = r.obj
            val prev = if (o["prev"].isNull) null else o["prev"]!!.record()
            assertEquals(o["result"]!!.record(), Progression.mergeRecord(prev, o["stars"]!!.i, o["sparks"]!!.i, o["pieces"]!!.i))
        }
    }

    @Test
    fun `deblocage et continuer`() {
        for (s in spec["sauvegardes"]!!.arr) {
            val o = s.obj
            val save = SaveData(levels = o["levels"]!!.obj.mapValues { it.value.record() })
            assertEquals(o["unlocked"]!!.arr.map { it.b }, Levels.all.map { Progression.isUnlocked(save, it.id) })
            assertEquals(o["continue"]!!.s, Progression.continueLevelId(save))
            assertEquals(o["total"]!!.stars(), Progression.totalStars(save))
            assertEquals(o["parMonde"]!!.arr.map { it.stars() }, WorldId.entries.map { Progression.totalStars(save, it) })
        }
        val ids = Levels.all.map { it.id } + "inconnu"
        assertEquals(spec["suivants"]!!.arr.map { it.optS() }, ids.map { Progression.nextLevelId(it) })
        assertEquals(spec["deverrouilleInconnu"]!!.b, Progression.isUnlocked(SaveData(), "inconnu"))
    }
}
