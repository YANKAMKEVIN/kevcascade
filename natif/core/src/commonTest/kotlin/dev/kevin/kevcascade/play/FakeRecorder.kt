package dev.kevin.kevcascade.play

import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.play.PlayRecorder
import dev.kevin.kevcascade.domain.progress.Progression

class FakeRecorder : PlayRecorder {
    val drafts = ArrayList<List<Placement>>()
    var launches = 0
    val wins = ArrayList<Triple<Int, Int, Int>>()

    override fun saveDraft(placements: List<Placement>) {
        drafts.add(placements)
    }

    override fun recordLaunch() {
        launches++
    }

    override fun recordWin(
        sparks: Int,
        totalSparks: Int,
        pieces: Int,
    ): Int {
        wins.add(Triple(sparks, totalSparks, pieces))
        return Progression.starsFor(true, sparks, totalSparks)
    }
}
