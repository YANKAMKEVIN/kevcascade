package dev.kevin.kevcascade.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import dev.kevin.kevcascade.presentation.navigation.AppNavigator
import dev.kevin.kevcascade.presentation.navigation.Entry
import dev.kevin.kevcascade.presentation.navigation.Route
import dev.kevin.kevcascade.ui.album.AlbumScreen
import dev.kevin.kevcascade.ui.level.LevelScreen
import dev.kevin.kevcascade.ui.map.MapScreen
import dev.kevin.kevcascade.ui.title.TitleScreen
import dev.kevin.kit.ui.PlatformBackHandler
import dev.kevin.kit.ui.edgeSwipeBack

/** Vrai sur iOS : le retour se fait en glissant depuis le bord gauche. */
val LocalEdgeSwipeBack = staticCompositionLocalOf { false }

/** Un magasin de ViewModels par écran de la pile : vidé dès que l'écran la quitte. */
private class EntryStores {
    private val stores = HashMap<Long, ViewModelStore>()

    fun ownerFor(id: Long): ViewModelStoreOwner {
        val store = stores.getOrPut(id) { ViewModelStore() }
        return object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = store
        }
    }

    fun retain(ids: Set<Long>) {
        val gone = stores.keys - ids
        gone.forEach { stores.remove(it)?.clear() }
    }

    fun clearAll() {
        stores.values.forEach { it.clear() }
        stores.clear()
    }
}

/**
 * Hôte de navigation : l'écran du haut de la pile avec une transition (glissé à l'aller et au retour,
 * fondu vers un niveau). Retour système sur Android, glisser depuis le bord sur iOS.
 */
@Composable
fun AppNavHost(
    navigator: AppNavigator,
    modifier: Modifier = Modifier,
) {
    val entries by navigator.entries.collectAsStateWithLifecycle()
    val stores = remember { EntryStores() }
    LaunchedEffect(entries) { stores.retain(entries.map { it.id }.toSet()) }
    DisposableEffect(Unit) { onDispose { stores.clearAll() } }
    val top = entries.last()
    val canBack = entries.size > 1
    PlatformBackHandler(enabled = canBack) { navigator.back() }
    AnimatedContent(
        targetState = top,
        transitionSpec = { transition(initialState, targetState, navigator.lastWasPop) },
        contentKey = { it.id },
        modifier = modifier.fillMaxSize().edgeSwipeBack(LocalEdgeSwipeBack.current && canBack) { navigator.back() },
        label = "navigation",
    ) { entry ->
        CompositionLocalProvider(LocalViewModelStoreOwner provides remember(entry.id) { stores.ownerFor(entry.id) }) {
            Box(Modifier.fillMaxSize()) { Screen(entry) }
        }
    }
}

@Composable
private fun Screen(entry: Entry) {
    when (val r = entry.route) {
        Route.Title -> TitleScreen()
        Route.Map -> MapScreen()
        Route.Album -> AlbumScreen()
        is Route.Level -> LevelScreen(r.id)
    }
}

private fun transition(
    from: Entry,
    to: Entry,
    pop: Boolean,
): ContentTransform {
    val ms = TRANSITION_MS
    return when {
        to.route is Route.Level ->
            (fadeIn(tween(ms)) + scaleIn(tween(ms), initialScale = LEVEL_SCALE)) togetherWith fadeOut(tween(ms / 2))
        from.route is Route.Level -> fadeIn(tween(ms)) togetherWith fadeOut(tween(ms / 2))
        pop ->
            (slideInHorizontally(tween(ms)) { -it / SLIDE_DIV } + fadeIn(tween(ms))) togetherWith
                (slideOutHorizontally(tween(ms)) { it } + fadeOut(tween(ms)))
        else ->
            (slideInHorizontally(tween(ms)) { it } + fadeIn(tween(ms))) togetherWith
                (slideOutHorizontally(tween(ms)) { -it / SLIDE_DIV } + fadeOut(tween(ms)))
    }
}

private const val TRANSITION_MS = 380
private const val SLIDE_DIV = 4
private const val LEVEL_SCALE = 0.96f
