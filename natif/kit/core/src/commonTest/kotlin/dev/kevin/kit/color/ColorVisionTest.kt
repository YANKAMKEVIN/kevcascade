package dev.kevin.kit.color

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ColorVisionTest {
    private val white = Rgb(255, 255, 255)
    private val black = Rgb(0, 0, 0)

    @Test
    fun hexColoursAreSplitIntoChannels() {
        assertEquals(Rgb(0x93, 0x5a, 0x5a), Rgb.of(0x935a5a))
        assertEquals(Rgb(0xFF, 0xCF, 0x5A), Rgb.of(0xFFFFCF5A))
    }

    @Test
    fun contrastFollowsTheWcagFormula() {
        assertEquals(21.0, ColorVision.contrast(white, black), 1e-9)
        assertEquals(21.0, ColorVision.contrast(black, white), 1e-9)
        assertEquals(1.0, ColorVision.contrast(white, white), 1e-9)
        // Mesure du carnet de QA : texte brun-prune de Meowdoku sur son fond crème.
        assertEquals(4.9, ColorVision.contrast(Rgb.of(0x935a5a), Rgb.of(0xf7f2ef)), 0.15)
        // Blanc sur l'orange d'action de Meowdoku : trop faible pour un texte courant.
        assertTrue(ColorVision.contrast(white, Rgb.of(0xf19320)) < ColorVision.LARGE_TEXT_CONTRAST)
    }

    @Test
    fun translucentColoursAreComposedOverTheirBackground() {
        assertEquals(Rgb(128, 128, 128), ColorVision.over(white, 0.5, black))
        assertEquals(white, ColorVision.over(white, 2.0, black))
        assertEquals(black, ColorVision.over(white, -1.0, black))
    }

    @Test
    fun greysSurviveEveryDichromacy() {
        val grey = Rgb(120, 120, 120)
        assertEquals(grey, ColorVision.simulate(grey, Vision.NORMAL))
        for (v in listOf(Vision.PROTAN, Vision.DEUTAN, Vision.TRITAN)) {
            val s = ColorVision.simulate(grey, v)
            assertTrue(ColorVision.deltaE(grey, s) < 2.5, "$v : $s")
        }
    }

    @Test
    fun redAndGreenCollapseForProtansAndDeutans() {
        val red = Rgb.of(0xD23B3B)
        val green = Rgb.of(0x6A8F1F)
        val normal = ColorVision.minDeltaE(listOf(red, green), Vision.NORMAL)
        assertTrue(normal > 60, "normal $normal")
        assertTrue(ColorVision.minDeltaE(listOf(red, green), Vision.PROTAN) < normal / 2)
        assertTrue(ColorVision.minDeltaE(listOf(red, green), Vision.DEUTAN) < normal / 2)
        // Le bleu et le jaune restent bien séparés pour eux, mais se rapprochent pour les tritanopes.
        val blueYellow = listOf(Rgb.of(0x2255DD), Rgb.of(0xFFD23A))
        assertTrue(ColorVision.minDeltaE(blueYellow, Vision.DEUTAN) > 60)
        assertTrue(ColorVision.minDeltaE(blueYellow, Vision.TRITAN) < ColorVision.minDeltaE(blueYellow, Vision.NORMAL))
    }

    @Test
    fun deltaEIsZeroForTheSameColourAndLargeBetweenBlackAndWhite() {
        assertEquals(0.0, ColorVision.deltaE(Rgb.of(0x4FD1C5), Rgb.of(0x4FD1C5)), 1e-9)
        assertEquals(100.0, ColorVision.deltaE(black, white), 0.5)
        assertEquals(Double.MAX_VALUE, ColorVision.minDeltaE(listOf(white), Vision.NORMAL))
    }
}
