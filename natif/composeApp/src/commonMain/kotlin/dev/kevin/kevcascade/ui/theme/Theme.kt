package dev.kevin.kevcascade.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/** Thème du jeu : palette de la nuit d'atelier et typographie Fraunces/Nunito. */
@Composable
fun KevTheme(content: @Composable () -> Unit) {
    val type = kevTypography()
    MaterialTheme(
        colorScheme =
            darkColorScheme(
                primary = Pal.Lumi,
                onPrimary = Pal.Ink,
                secondary = Pal.Teal,
                background = Pal.Night,
                surface = Pal.Ink,
                onBackground = Pal.Paper,
                onSurface = Pal.Paper,
                error = Pal.Coral,
            ),
    ) {
        CompositionLocalProvider(LocalKevTypography provides type, content = content)
    }
}

object Kev {
    val type: KevTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalKevTypography.current
}
