package dev.kevin.kit.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication

/** Sur iOS, il n'y a pas de bouton retour : le glisser depuis le bord ([edgeSwipeBack]) en tient lieu. */
@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) = Unit

@Composable
actual fun KeepScreenOn() {
    DisposableEffect(Unit) {
        UIApplication.sharedApplication.idleTimerDisabled = true
        onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
    }
}

/** La barre d'état et l'indicateur d'accueil sont réglés par la coquille SwiftUI (iosApp). */
@Composable
actual fun ImmersiveMode() = Unit
