package dev.kevin.kevcascade.android

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.kevin.kevcascade.App
import dev.kevin.kevcascade.di.appModules
import dev.kevin.kevcascade.presentation.AppConfig
import dev.kevin.kit.ui.AndroidHaptics
import dev.kevin.kit.ui.AndroidSounds
import dev.kevin.kit.ui.AndroidStore
import dev.kevin.kit.ui.PlatformServices
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin

/** Coquille Android : écran de démarrage du système, bord à bord, puis le jeu partagé. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        startGame(applicationContext, configFrom(intent))
        setContent { App() }
    }

    companion object {
        /** Mode rapide pour les parcours automatisés (réactions accélérées). */
        const val EXTRA_FAST = "rapide"

        /** Préférences où vit la sauvegarde (clés `kevcascade.save` et `kevcascade.save.bak`, comme le web). */
        const val STORE = "kevcascade"

        fun configFrom(intent: Intent?): AppConfig =
            AppConfig(
                fast = intent?.getBooleanExtra(EXTRA_FAST, false) ?: false,
                version = BuildConfig.VERSION_NAME,
            )

        /** Démarre Koin une seule fois par processus (l'activité peut être recréée). */
        fun startGame(
            context: Context,
            config: AppConfig,
        ) {
            if (GlobalContext.getOrNull() != null) return
            val services =
                PlatformServices(AndroidStore(context, STORE), AndroidHaptics(context), AndroidSounds(context), edgeSwipeBack = false)
            startKoin { modules(appModules(services, config)) }
        }
    }
}
