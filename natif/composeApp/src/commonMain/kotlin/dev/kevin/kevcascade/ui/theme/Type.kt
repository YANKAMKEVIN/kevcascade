package dev.kevin.kevcascade.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.resources.fraunces_bold_italic
import dev.kevin.kevcascade.resources.fraunces_extrabold
import dev.kevin.kevcascade.resources.fraunces_semibold
import dev.kevin.kevcascade.resources.nunito_extrabold
import dev.kevin.kevcascade.resources.nunito_semibold
import org.jetbrains.compose.resources.Font

/** Typographie du jeu web : Fraunces (titres, logo en italique) et Nunito (interface), embarquées. */
@Immutable
data class KevTypography(
    val logo: TextStyle,
    val modalTitle: TextStyle,
    val screenTitle: TextStyle,
    val worldTitle: TextStyle,
    val levelTitle: TextStyle,
    val body: TextStyle,
    val bodyBold: TextStyle,
    val small: TextStyle,
    val button: TextStyle,
    val buttonLarge: TextStyle,
    val levelNumber: TextStyle,
    val badge: TextStyle,
)

@Composable
fun kevTypography(): KevTypography {
    val serif =
        FontFamily(
            Font(Res.font.fraunces_semibold, FontWeight.SemiBold),
            Font(Res.font.fraunces_extrabold, FontWeight.ExtraBold),
            Font(Res.font.fraunces_bold_italic, FontWeight.Bold, FontStyle.Italic),
        )
    val sans =
        FontFamily(
            Font(Res.font.nunito_semibold, FontWeight.SemiBold),
            Font(Res.font.nunito_extrabold, FontWeight.ExtraBold),
        )
    return KevTypography(
        logo =
            TextStyle(
                fontFamily = serif,
                fontWeight = FontWeight.Bold,
                fontStyle = FontStyle.Italic,
                fontSize = 64.sp,
                lineHeight = 64.sp,
            ),
        modalTitle =
            TextStyle(
                fontFamily = serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                lineHeight = 34.sp,
                color = Pal.Ink,
            ),
        screenTitle = TextStyle(fontFamily = serif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, color = Pal.Paper),
        worldTitle = TextStyle(fontFamily = serif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, color = Pal.Paper),
        levelTitle = TextStyle(fontFamily = serif, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, color = Pal.Paper),
        body = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp, color = Pal.Paper),
        bodyBold = TextStyle(fontFamily = sans, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 20.sp, color = Pal.Ink),
        small = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, color = Pal.Paper),
        button = TextStyle(fontFamily = sans, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, letterSpacing = 0.02.em),
        buttonLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, letterSpacing = 0.02.em),
        levelNumber = TextStyle(fontFamily = sans, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = Pal.Ink),
        badge =
            TextStyle(
                fontFamily = sans,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                color = androidx.compose.ui.graphics.Color.White,
            ),
    )
}

val LocalKevTypography = staticCompositionLocalOf<KevTypography> { error("KevTheme absent") }
