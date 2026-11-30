package dev.kevin.kevcascade

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kevin.kevcascade.presentation.AppController
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import dev.kevin.kevcascade.resources.Res
import dev.kevin.kevcascade.ui.components.SaveAlertBanner
import dev.kevin.kevcascade.ui.navigation.AppNavHost
import dev.kevin.kevcascade.ui.navigation.LocalEdgeSwipeBack
import dev.kevin.kevcascade.ui.theme.KevTheme
import dev.kevin.kit.ui.PlatformServices
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** Point d'entrée Compose partagé par Android, iOS et le bureau (tests). Koin est démarré par la plateforme. */
@Composable
fun App(
    services: PlatformServices = koinInject(),
    controller: AppController = koinInject(),
    navigator: AppNavigator = koinInject(),
) {
    LaunchedEffect(Unit) {
        launch { controller.followSaveHealth() }
        controller.loadSounds { path -> Res.readBytes(path) }
        controller.followMusic()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { controller.onBackground(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { controller.onBackground(false) }
    val alert by controller.saveAlert.collectAsStateWithLifecycle()
    KevTheme {
        CompositionLocalProvider(LocalEdgeSwipeBack provides services.edgeSwipeBack) {
            Box(Modifier.fillMaxSize()) {
                AppNavHost(navigator)
                SaveAlertBanner(alert, controller::dismissSaveAlert, Modifier.align(Alignment.TopCenter))
            }
        }
    }
}
