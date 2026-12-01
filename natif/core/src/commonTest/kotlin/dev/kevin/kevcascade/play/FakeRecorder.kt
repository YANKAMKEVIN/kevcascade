package dev.kevin.kevcascade.play

import dev.kevin.kevcascade.domain.model.Placement
import dev.kevin.kevcascade.domain.play.PlayRecorder
import dev.kevin.kevcascade.domain.play.Win
import dev.kevin.kevcascade.domain.progress.Progression

class FakeRecorder : PlayRecorder {
    val drafts = ArrayList<List<Placement>>()
    var launches = 0
    val wins = ArrayList<Win>()

    override fun saveDraft(placements: List<Placement>) {
        drafts.add(placements)
    }

    override fun recordLaunch() {
        launches++
    }

    override fun recordWin(win: Win): Int {
        wins.add(win)
        return Progression.starsFor(true, win.sparks, win.totalSparks)
    }
}
