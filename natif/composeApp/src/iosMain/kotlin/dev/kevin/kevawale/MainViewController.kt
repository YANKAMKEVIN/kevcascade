package dev.kevin.kevawale

import androidx.compose.ui.window.ComposeUIViewController
import dev.kevin.kevawale.di.appModules
import dev.kevin.kevawale.presentation.AppConfig
import dev.kevin.kit.ui.IosHaptics
import dev.kevin.kit.ui.IosSounds
import dev.kevin.kit.ui.IosStore
import dev.kevin.kit.ui.PlatformServices
import org.koin.core.context.startKoin
import org.koin.mp.KoinPlatform
import platform.Foundation.NSBundle
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIViewController

/**
 * Point d'entrée iOS, appelé par la coquille SwiftUI. Arguments de lancement des parcours automatisés :
 * `-rapide` (animations instantanées) et `-capia N` (profondeur maximale de l'IA).
 */
@Suppress("FunctionNaming")
fun MainViewController(): UIViewController {
    startGame()
    return ComposeUIViewController { App() }
}

private fun startGame() {
    if (KoinPlatform.getKoinOrNull() != null) return
    val args = NSProcessInfo.processInfo.arguments.map { it.toString() }
    val cap = args.indexOf("-capia").takeIf { it >= 0 }?.let { args.getOrNull(it + 1)?.toIntOrNull() } ?: 0
    val version =
        NSBundle.mainBundle.infoDictionary
            ?.get("CFBundleShortVersionString")
            ?.toString()
            .orEmpty()
    val config = AppConfig(fast = "-rapide" in args, aiCap = cap, version = version)
    val services = PlatformServices(IosStore(), IosHaptics(), IosSounds(), edgeSwipeBack = true)
    startKoin { modules(appModules(services, config)) }
}
