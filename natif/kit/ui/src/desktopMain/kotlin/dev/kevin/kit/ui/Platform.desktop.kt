package dev.kevin.kit.ui

import androidx.compose.runtime.Composable

/** Cible bureau : sert aux tests d'interface automatisés (CI Linux) ; pas de retour système. */
@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) = Unit

@Composable
actual fun KeepScreenOn() = Unit

@Composable
actual fun ImmersiveMode() = Unit
