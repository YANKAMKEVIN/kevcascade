package dev.kevin.kevcascade.ui

import androidx.compose.ui.graphics.Color
import dev.kevin.kevcascade.ui.board.GuideColors
import dev.kevin.kevcascade.ui.components.ButtonStyle
import dev.kevin.kevcascade.ui.level.BADGE_RED
import dev.kevin.kevcascade.ui.theme.Pal
import dev.kevin.kit.color.ColorVision
import dev.kevin.kit.color.Rgb
import dev.kevin.kit.color.Vision
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

private const val BYTE = 255

private fun Color.rgb() = Rgb((red * BYTE).roundToInt(), (green * BYTE).roundToInt(), (blue * BYTE).roundToInt())

/** Texte de couleur [this] (éventuellement translucide) posé sur [bg] : son contraste WCAG. */
private fun Color.contrastOn(bg: Color): Double = ColorVision.contrast(ColorVision.over(rgb(), alpha.toDouble(), bg.rgb()), bg.rgb())

/**
 * Grille de QA, couleurs et texte : chaque texte se lit sur son fond (contraste WCAG), et aucune paire de
 * couleurs qui porte une information ne se confond pour un daltonien (protanope, deutéranope, tritanope).
 */
class AccessibilityTest {
    @Test
    fun everyButtonLabelIsReadableOnItsWholeGradient() {
        for (style in ButtonStyle.entries) {
            // Le texte est au milieu du bouton : contraste de texte courant sur le haut et le cœur du dégradé,
            // et au moins celui d'un grand texte gras sur le liseré du bas.
            for ((i, fill) in style.fill.withIndex()) {
                val min = if (i == style.fill.lastIndex) ColorVision.LARGE_TEXT_CONTRAST else ColorVision.TEXT_CONTRAST
                val got = style.text.contrastOn(fill)
                assertTrue(got >= min, "$style, teinte $i : contraste $got < $min")
            }
        }
    }

    @Test
    fun panelsWindowsAndBadgesKeepTheirTextReadable() {
        val pairs =
            listOf(
                "encre sur crème" to Pal.Ink.contrastOn(Pal.Cream),
                "encre sur crème foncé" to Pal.Ink.contrastOn(Pal.CreamDeep),
                "encre atténuée sur crème foncé" to Pal.Ink.copy(alpha = 0.78f).contrastOn(Pal.CreamDeep),
                "papier sur nuit" to Pal.Paper.contrastOn(Pal.Night),
                "papier atténué sur nuit" to Pal.Paper.copy(alpha = 0.7f).contrastOn(Pal.Night),
                "lumière sur nuit" to Pal.Lumi.contrastOn(Pal.Night),
                "blanc sur pastille de réserve" to Color.White.contrastOn(BADGE_RED),
            )
        for ((name, got) in pairs) assertTrue(got >= ColorVision.TEXT_CONTRAST, "$name : contraste $got")
    }

    @Test
    fun noInformationRestsOnAPairOfColoursADaltonianConfuses() {
        val pairs =
            listOf(
                "Lancer et Arrêter" to (ButtonStyle.GO.fill[1] to ButtonStyle.STOP.fill[1]),
                "pose acceptée et pose refusée" to (GuideColors.Valid to GuideColors.Stop),
                "trajectoire fantôme et trace de l'échec" to (GuideColors.Preview to GuideColors.Trace),
                "trace de l'échec et sa croix" to (GuideColors.Trace to GuideColors.Stop),
            )
        for ((name, pair) in pairs) {
            for (vision in Vision.entries) {
                val d = ColorVision.deltaE(ColorVision.simulate(pair.first.rgb(), vision), ColorVision.simulate(pair.second.rgb(), vision))
                assertTrue(d >= ColorVision.CONFUSION_DELTA, "$name se confondent en vision $vision (écart $d)")
            }
        }
    }
}
