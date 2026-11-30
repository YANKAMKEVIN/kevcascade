package dev.kevin.kevcascade.ui.theme

import androidx.compose.ui.graphics.Color
import dev.kevin.kevcascade.domain.model.WorldId

/** Palette de la direction artistique (identique au jeu web et aux prompts des illustrations). */
@Suppress("MagicNumber")
object Pal {
    val Night = Color(0xFF14213D)
    val Ink = Color(0xFF2B1D3A)
    val Honey = Color(0xFFC8874A)
    val HoneyLight = Color(0xFFE6B070)
    val Brass = Color(0xFFD9A441)
    val Paper = Color(0xFFF4E6C8)
    val Lumi = Color(0xFFFFCF5A)
    val LumiCore = Color(0xFFFFF6D8)
    val Teal = Color(0xFF4FD1C5)
    val Coral = Color(0xFFFF6B5B)
    val WallTop = Color(0xFF6B4A3A)
    val WallBottom = Color(0xFF3A2636)

    /** Panneaux translucides de l'interface (`--panel`, boutons-icônes, compteur d'étincelles). */
    val Panel = Color(0xDB1C162C)
    val IconFill = Color(0xD12B1D3A)
    val Gold = Color(0xFFD9A441)
    val GoldBorder = Color(0x73D9A441)
    val Cream = Color(0xFFF8EDD5)
    val CreamDeep = Color(0xFFEAD3A6)
}

/** Teinte du ciel et lueur de chaque monde (`WORLD_TINT`). */
data class WorldTint(
    val sky: Color,
    val glow: Color,
)

@Suppress("MagicNumber")
fun worldTint(world: WorldId): WorldTint =
    when (world) {
        WorldId.ETABLI -> WorldTint(Color(0xFF2A1D2E), Color(255, 190, 110).copy(alpha = 0.18f))
        WorldId.JARDIN -> WorldTint(Color(0xFF10262C), Color(110, 230, 200).copy(alpha = 0.14f))
        WorldId.TOITS -> WorldTint(Color(0xFF141A38), Color(170, 180, 255).copy(alpha = 0.14f))
    }
