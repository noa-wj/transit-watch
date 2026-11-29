package be.transitwatch.mobile

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import be.transitwatch.core.FavoritesStore
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data class Detail(val favId: String) : Screen
    data object Add : Screen
    data object Settings : Screen
}

class MainActivity : ComponentActivity() {

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            TransitTheme {
                App()
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun App() {
    val context = LocalContext.current
    val store = remember { FavoritesStore(context) }
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }

    // À chaque ouverture, on renvoie la config à la montre (au cas où elle aurait été réinstallée).
    LaunchedEffect(Unit) { WatchSync.push(context) }

    fun changed() {
        scope.launch { WatchSync.push(context) }
    }

    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

    Box(
        Modifier
            .fillMaxSize()
            .background(Tw.Bg)
    ) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "nav",
        ) { s ->
            when (s) {
                Screen.Home -> HomeScreen(
                    store = store,
                    onOpen = { screen = Screen.Detail(it) },
                    onAdd = { screen = Screen.Add },
                    onSettings = { screen = Screen.Settings },
                )

                is Screen.Detail -> DetailScreen(
                    store = store,
                    favId = s.favId,
                    onBack = { screen = Screen.Home },
                    onDeleted = {
                        changed()
                        screen = Screen.Home
                    },
                )

                Screen.Add -> AddScreen(
                    onBack = { screen = Screen.Home },
                    onSave = { fav ->
                        store.add(fav)
                        changed()
                        screen = Screen.Home
                    },
                )

                Screen.Settings -> SettingsScreen(
                    store = store,
                    onBack = { screen = Screen.Home },
                    onChanged = { changed() },
                )
            }
        }
    }
}
