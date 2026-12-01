package dev.kevin.kevcascade.progress

import dev.kevin.kevcascade.data.repository.MetaRepositoryImpl
import dev.kevin.kevcascade.data.repository.ProgressRepositoryImpl
import dev.kevin.kevcascade.data.save.MetaFormat
import dev.kevin.kevcascade.domain.levels.Levels
import dev.kevin.kevcascade.domain.model.LevelRecord
import dev.kevin.kevcascade.domain.model.MetaData
import dev.kevin.kevcascade.domain.model.PieceKind
import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.model.Postcard
import dev.kevin.kevcascade.domain.model.SaveData
import dev.kevin.kevcascade.domain.model.Streak
import dev.kevin.kevcascade.domain.model.WorldId
import dev.kevin.kevcascade.domain.progress.Feat
import dev.kevin.kevcascade.domain.progress.Performance
import dev.kevin.kevcascade.domain.progress.Postcards
import dev.kevin.kevcascade.domain.progress.Praises
import dev.kevin.kevcascade.domain.progress.Rewards
import dev.kevin.kevcascade.domain.progress.Streaks
import dev.kevin.kevcascade.domain.usecase.ObserveMetaUseCase
import dev.kevin.kevcascade.domain.usecase.RecordPostcardUseCase
import dev.kevin.kevcascade.domain.usecase.RecordWinUseCase
import dev.kevin.kevcascade.domain.usecase.ResetProgressUseCase
import dev.kevin.kevcascade.domain.usecase.TouchStreakUseCase
import dev.kevin.kit.save.KeyValueStore
import dev.kevin.kit.save.MemoryStore
import dev.kevin.kit.save.VersionedSave
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Album de cartes postales, série quotidienne, félicitations et prochaine récompense. */
class MetaTest {
    private val first = Levels.all.first()
    private val card = Postcard(first.solution, chain = 3, stars = 3)

    private fun sanitize(json: String): MetaData = MetaFormat.sanitize(Json.parseToJsonElement(json) as JsonObject)

    @Test
    fun daysAreCountedFromTheEpochWithTheLocalOffset() {
        val day = 86_400_000L
        assertEquals(0, Streaks.dayOf(0))
        assertEquals(0, Streaks.dayOf(day - 1))
        assertEquals(1, Streaks.dayOf(day))
        assertEquals(-1, Streaks.dayOf(-1))
        // 23 h 30 UTC à Paris (UTC+1) : c'est déjà le lendemain.
        assertEquals(1, Streaks.dayOf(day - 1_800_000, offsetMs = 3_600_000))
    }

    @Test
    fun aStreakGrowsDayAfterDayAndRestartsAfterAGap() {
        var s = Streaks.touch(Streak(), 100)
        assertEquals(Streak(100, 1, 1), s)
        assertEquals(s, Streaks.touch(s, 100), "le même jour ne compte qu'une fois")
        assertEquals(s, Streaks.touch(s, 99), "une horloge reculée ne casse rien")
        s = Streaks.touch(s, 101)
        s = Streaks.touch(s, 102)
        assertEquals(Streak(102, 3, 3), s)
        assertEquals(3, Streaks.alive(s, 102))
        assertEquals(3, Streaks.alive(s, 103), "la série tient jusqu'au lendemain soir")
        assertEquals(0, Streaks.alive(s, 104))
        s = Streaks.touch(s, 105)
        assertEquals(Streak(105, 1, 3), s, "un jour sauté : la série repart à un, le record reste")
        assertEquals(0, Streaks.alive(Streak(), 5))
    }

    @Test
    fun theAlbumKeepsTheBestPostcardOfEachLevel() {
        val two = Postcard(first.solution, chain = 9, stars = 2)
        val three = Postcard(first.solution, chain = 2, stars = 3)
        assertEquals(two, Postcards.best(null, two))
        assertEquals(three, Postcards.best(two, three), "plus d'étoiles l'emporte")
        assertEquals(three, Postcards.best(three, two))
        val longer = three.copy(chain = 4)
        assertEquals(longer, Postcards.best(three, longer), "à étoiles égales, la plus longue chaîne")
        assertEquals(longer, Postcards.best(longer, three))
        assertEquals(three, Postcards.best(three, three.copy()))
    }

    @Test
    fun theSaveSurvivesARoundTrip() {
        val data =
            MetaData(
                postcards = mapOf(first.id to card, Levels.all[1].id to Postcard(Levels.all[1].solution, 7, 2)),
                streak = Streak(20_000, 4, 9),
            )
        assertEquals(data, sanitize(MetaFormat.encode(data)))
        assertEquals(MetaData(), sanitize(MetaFormat.encode(MetaData())))
        assertEquals(MetaData(), MetaFormat.default())
        assertEquals(1, MetaFormat.version)
        assertTrue(MetaFormat.migrations.isEmpty())
    }

    @Test
    fun damagedFieldsAreDroppedOneByOne() {
        val good = MetaFormat.encode(MetaData(mapOf(first.id to card)))
        val placements = good.substringAfter("\"placements\":").substringBefore("]") + "]"
        val json =
            """{"version":1,"postcards":{
              "${first.id}":{"stars":9,"chain":-4,"placements":$placements},
              "9-9":{"stars":3,"chain":1,"placements":[]},
              "1-2":{"stars":3,"chain":1,"placements":[{"kind":"plank","x":5000,"y":1,"angle":0}]},
              "1-3":{"stars":3,"chain":1,"placements":[{"kind":"laser","x":1,"y":1,"angle":0}]},
              "1-4":{"stars":3,"chain":1,"placements":[{"kind":"plank","x":"1","y":1,"angle":0}]},
              "1-5":{"stars":3,"chain":1,"placements":[{"kind":"plank","x":1,"y":null,"angle":0}]},
              "1-6":{"stars":3,"chain":1,"placements":[{"kind":"plank","x":1,"y":1}]},
              "1-7":{"stars":3,"chain":1,"placements":[3]},
              "1-8":{"stars":3,"chain":1,"placements":"non"},
              "2-1":"non"},
              "streak":{"lastDay":12,"count":3,"best":1}}"""
        val meta = sanitize(json)
        assertEquals(setOf(first.id), meta.postcards.keys)
        assertEquals(Postcard(first.solution, chain = 0, stars = 3), meta.postcards[first.id])
        assertEquals(Streak(12, 3, 3), meta.streak, "le record ne peut pas être sous la série en cours")
        assertEquals(MetaData(), sanitize("""{"version":1,"postcards":[],"streak":7}"""))
        assertEquals(Streak(best = 5), sanitize("""{"streak":{"lastDay":-3,"count":2,"best":5}}""").streak)
        assertEquals(Streak(best = 5), sanitize("""{"streak":{"lastDay":8,"count":0,"best":5}}""").streak)
    }

    @Test
    fun theRepositoryWritesAVersionedSaveWithABackup() {
        val store = MemoryStore()
        val repo = MetaRepositoryImpl(store)
        assertEquals(MetaData(), repo.meta.value)
        RecordPostcardUseCase(repo)(first.id, card)
        assertEquals(1, TouchStreakUseCase(repo)(50))
        assertEquals(2, TouchStreakUseCase(repo)(51))
        assertEquals(card, ObserveMetaUseCase(repo)().value.postcards[first.id])
        // Une autre session relit la même chose.
        assertEquals(repo.meta.value, MetaRepositoryImpl(store).meta.value)
        // Sauvegarde principale abîmée : la copie de secours (l'état précédent) est relue.
        val key = MetaRepositoryImpl.META_KEY
        store.write(key, "{\"sum\":\"00000000\",\"data\":\"{}\"}")
        val recovered = MetaRepositoryImpl(store).meta.value
        assertEquals(card, recovered.postcards[first.id])
        assertEquals(1, recovered.streak.count)
        // Tout abîmé : on repart de zéro, sans planter.
        store.write(key, "pas du json")
        store.write("$key.bak", "{")
        assertEquals(MetaData(), MetaRepositoryImpl(store).meta.value)
        // Une sauvegarde d'une version future n'est pas lue de travers.
        store.write(key, VersionedSave.envelope("""{"version":99,"streak":{"lastDay":1,"count":1,"best":1}}"""))
        store.remove("$key.bak")
        assertEquals(MetaData(), MetaRepositoryImpl(store).meta.value)
    }

    @Test
    fun aChangeThatChangesNothingIsNotWritten() {
        var writes = 0
        val store =
            object : KeyValueStore {
                val inner = MemoryStore()

                override fun read(key: String) = inner.read(key)

                override fun write(
                    key: String,
                    value: String,
                ): Boolean {
                    writes++
                    return inner.write(key, value)
                }

                override fun remove(key: String) = inner.remove(key)
            }
        val repo = MetaRepositoryImpl(store)
        TouchStreakUseCase(repo)(7)
        val after = writes
        assertTrue(after > 0)
        TouchStreakUseCase(repo)(7)
        assertEquals(after, writes)
    }

    @Test
    fun aBrokenStoreNeverCrashesTheGame() {
        val broken =
            object : KeyValueStore {
                override fun read(key: String): String? = error("lecture impossible")

                override fun write(
                    key: String,
                    value: String,
                ): Boolean = error("écriture impossible")

                override fun remove(key: String) = error("suppression impossible")
            }
        val repo = MetaRepositoryImpl(broken)
        RecordPostcardUseCase(repo)(first.id, card)
        assertEquals(card, repo.meta.value.postcards[first.id], "gardé en mémoire le temps de la partie")
        repo.reset()
        assertEquals(MetaData(), repo.meta.value)
        // Sans stockage du tout, même chose.
        val none = MetaRepositoryImpl(null)
        TouchStreakUseCase(none)(3)
        assertEquals(1, none.meta.value.streak.count)
    }

    @Test
    fun erasingTheProgressAlsoEmptiesTheAlbum() {
        val store = MemoryStore()
        val progress = ProgressRepositoryImpl(store)
        val meta = MetaRepositoryImpl(store)
        RecordWinUseCase(progress)(first.id, 2, 2, 1)
        RecordPostcardUseCase(meta)(first.id, card)
        TouchStreakUseCase(meta)(9)
        ResetProgressUseCase(progress, meta)()
        assertTrue(
            progress.progress.value.levels
                .isEmpty(),
        )
        assertEquals(MetaData(), meta.meta.value)
        assertEquals(MetaData(), MetaRepositoryImpl(store).meta.value)
        // Sans album (ancienne construction), l'effacement de la progression marche toujours.
        RecordWinUseCase(progress)(first.id, 2, 2, 1)
        ResetProgressUseCase(progress)()
        assertTrue(
            progress.progress.value.levels
                .isEmpty(),
        )
    }

    @Test
    fun praiseNamesWhatThePlayerDid() {
        val flawless = Performance(stars = 3, sparks = 2, totalSparks = 2, chain = 3, attempts = 1)
        assertEquals(Feat.FIRST_TRY, Praises.of(0, flawless).feat)
        val chain = Praises.of(0, flawless.copy(attempts = 3, chain = 7))
        assertEquals(Feat.BIG_CHAIN, chain.feat)
        assertEquals(7, chain.value)
        val sparks = Praises.of(0, flawless.copy(attempts = 2))
        assertEquals(Feat.ALL_SPARKS, sparks.feat)
        assertEquals(2, sparks.value)
        val missed = Praises.of(0, Performance(stars = 1, sparks = 0, totalSparks = 2, chain = 9, attempts = 2))
        assertEquals(Feat.MISSED_SPARKS, missed.feat)
        assertEquals(2, missed.value)
        assertEquals(Feat.LANTERN, Praises.of(0, Performance(3, 0, 0, 2, 2)).feat)
        assertEquals(Feat.BIG_CHAIN, Praises.of(0, Performance(3, 0, 0, 6, 2)).feat)
    }

    @Test
    fun titlesVaryAndMatchTheStars() {
        val seen = HashSet<Int>()
        for (level in 0 until 24) {
            for (attempts in 1..4) {
                for (stars in 1..3) {
                    val t = Praises.of(level, Performance(stars, stars, 3, 2, attempts)).title
                    assertTrue(t in 0 until Praises.TITLES)
                    when (stars) {
                        3 -> assertTrue(t in 0..3)
                        2 -> assertTrue(t in 4..5)
                        else -> assertTrue(t in 6..7)
                    }
                    seen += t
                }
            }
        }
        assertEquals(Praises.TITLES, seen.size, "les huit titres servent tous")
        // Deux essais de suite sur le même niveau ne donnent pas le même titre.
        val a = Praises.of(4, Performance(3, 2, 2, 2, 2)).title
        val b = Praises.of(4, Performance(3, 2, 2, 2, 3)).title
        assertFalse(a == b)
        assertTrue(Praises.of(-5, Performance(3, 2, 2, 2, 0)).title in 0..3)
    }

    @Test
    fun theNextRewardIsTheAlbumOfTheWorld() {
        val etabli = Levels.of(WorldId.ETABLI)
        val solved = LevelRecord(true, 3, 0, 1)
        val one = SaveData(levels = mapOf(first.id to solved))
        val r = Rewards.after(one, first.id)
        assertEquals(WorldId.ETABLI, r.world)
        assertEquals(1, r.done)
        assertEquals(etabli.size, r.total)
        assertEquals(etabli.size - 1, r.left)
        assertFalse(r.complete)
        assertEquals(WorldId.JARDIN, r.next)
        val all = SaveData(levels = Levels.all.associate { it.id to solved })
        val last = Rewards.after(all, Levels.all.last().id)
        assertTrue(last.complete)
        assertEquals(WorldId.TOITS, last.world)
        assertNull(last.next)
        // Un niveau inconnu retombe sur le premier monde, sans planter.
        assertEquals(WorldId.ETABLI, Rewards.after(SaveData(), "9-9").world)
        // Une réussite non résolue ne compte pas.
        assertEquals(0, Rewards.after(SaveData(levels = mapOf(first.id to solved.copy(solved = false))), first.id).done)
    }
}
