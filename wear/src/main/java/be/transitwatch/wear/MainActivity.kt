package be.transitwatch.wear

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import be.transitwatch.core.Access
import be.transitwatch.core.AlertResult
import be.transitwatch.core.AlertScheduler
import be.transitwatch.core.Departure
import be.transitwatch.core.FavType
import be.transitwatch.core.Favorite
import be.transitwatch.core.FavoritesStore
import be.transitwatch.core.Format
import be.transitwatch.core.Mode
import be.transitwatch.core.TransitApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ------------------------------------------------------------------ Couleurs

private object W {
    val Surface = Color(0xFF151C33)
    val SurfaceHigh = Color(0xFF1E2747)
    val Accent = Color(0xFF3D8BFF)
    val Accent2 = Color(0xFF7B5CFF)
    val Yellow = Color(0xFFFFC83D)
    val Green = Color(0xFF2ED47A)
    val Orange = Color(0xFFFF9F43)
    val Red = Color(0xFFFF5470)
    val Text = Color(0xFFF2F5FF)
    val TextDim = Color(0xFF9AA4C4)
}

private val wearColors = Colors(
    primary = W.Accent,
    primaryVariant = W.Accent2,
    secondary = W.Yellow,
    background = Color.Black,
    surface = W.Surface,
    error = W.Red,
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onBackground = W.Text,
    onSurface = W.Text,
    onSurfaceVariant = W.TextDim,
)

// ------------------------------------------------------------------ Activité

class MainActivity : ComponentActivity() {

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { WearApp() }
    }
}

@Composable
fun WearApp() {
    val context = LocalContext.current
    val store = remember { FavoritesStore(context) }
    val nav = rememberSwipeDismissableNavController()

    val accessVersion by AccessEvents.version.collectAsState()
    var allowed by remember { mutableStateOf(Access.saved(context) != null) }
    var accessMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { ConfigSync.pull(context) }

    // Vérifie l'accès au démarrage et à chaque changement envoyé par le téléphone
    LaunchedEffect(accessVersion) {
        if (Access.saved(context) == null) {
            allowed = false
            accessMessage = null
        } else {
            val problem = Access.revalidate(context)
            allowed = problem == null
            accessMessage = problem
        }
    }

    MaterialTheme(colors = wearColors) {
      androidx.compose.runtime.CompositionLocalProvider(androidx.wear.compose.material.LocalContentColor provides W.Text) {
        if (!allowed) {
            LockedScreen(accessMessage) {
                ConfigSync.pull(context)
                AccessEvents.changed()
            }
            return@CompositionLocalProvider
        }
        SwipeDismissableNavHost(navController = nav, startDestination = "home") {
            composable("home") {
                HomeScreen(store) { index -> nav.navigate("deps/$index") }
            }
            composable("deps/{index}") { entry ->
                val index = entry.arguments?.getString("index")?.toIntOrNull() ?: 0
                val fav = store.favorites.getOrNull(index)
                if (fav != null) DeparturesScreen(store, fav)
            }
        }
    }
      }
}

// ------------------------------------------------------------------ Accès

@Composable
private fun LockedScreen(message: String?, onRetry: suspend () -> Unit) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Scaffold(timeText = { TimeText() }) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("🔒", fontSize = 24.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                message ?: "Connecte-toi dans l'app Transit Watch de ton téléphone.",
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                color = W.TextDim,
            )
            Spacer(Modifier.height(8.dp))
            Chip(
                onClick = {
                    busy = true
                    scope.launch {
                        onRetry()
                        busy = false
                    }
                },
                label = { Text(if (busy) "Vérification…" else "Réessayer") },
                colors = ChipDefaults.primaryChipColors(),
            )
        }
    }
}

// ------------------------------------------------------------------ Données

private data class LoadState(
    val deps: List<Departure> = emptyList(),
    val loading: Boolean = true,
    val error: Boolean = false,
)

@Composable
private fun rememberDepartures(fav: Favorite): State<LoadState> = produceState(LoadState(), fav) {
    while (true) {
        value = value.copy(loading = true)
        value = try {
            LoadState(TransitApi.departuresFor(fav), loading = false, error = false)
        } catch (e: Exception) {
            value.copy(loading = false, error = true)
        }
        delay(30_000)
    }
}

@Composable
private fun rememberNow(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(10_000)
    }
}

private fun Departure.color(): Color = lineColor?.let { Color(it) } ?: when (mode) {
    Mode.TRAIN -> W.Accent
    Mode.BUS -> W.Yellow
    Mode.TRAM -> W.Red
    Mode.METRO -> W.Accent2
}

private fun favIcon(type: FavType): Int = when (type) {
    FavType.STATION -> be.transitwatch.core.R.drawable.ic_train
    FavType.ROUTE -> be.transitwatch.core.R.drawable.ic_route
    FavType.STOP -> be.transitwatch.core.R.drawable.ic_bus
}

// ------------------------------------------------------------------ Écran d'accueil

@Composable
private fun HomeScreen(store: FavoritesStore, onOpen: (Int) -> Unit) {
    val context = LocalContext.current
    val favorites by remember { store.observe() }.collectAsState(initial = store.favorites)
    val listState = rememberScalingLazyListState()
    var refreshing by remember { mutableStateOf(false) }

    LaunchedEffect(refreshing) {
        if (refreshing) {
            ConfigSync.pull(context)
            refreshing = false
        }
    }

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
    ) {
        ScalingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            autoCentering = AutoCenteringParams(itemIndex = 0),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                ListHeader {
                    Text(
                        "Transit Watch",
                        fontWeight = FontWeight.Bold,
                        color = W.Text,
                    )
                }
            }
            if (favorites.isEmpty()) {
                item {
                    Text(
                        "Ajoute tes gares, trajets et arrêts dans l'app Transit Watch du téléphone.",
                        textAlign = TextAlign.Center,
                        color = W.TextDim,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                item {
                    Chip(
                        onClick = { refreshing = true },
                        label = { Text(if (refreshing) "Recherche…" else "Synchroniser") },
                        colors = ChipDefaults.primaryChipColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                items(favorites.size) { i ->
                    FavoriteChip(favorites[i]) { onOpen(i) }
                }
            }
        }
    }
}

@Composable
private fun FavoriteChip(fav: Favorite, onClick: () -> Unit) {
    val state by rememberDepartures(fav)
    val now by rememberNow()
    val next = state.deps.firstOrNull()
    val secondary = when {
        next != null -> buildString {
            append(next.line)
            append(" · ")
            append(if (next.cancelled) "supprimé" else Format.countdown(next.expected, now))
            if (next.delayMin > 0 && !next.cancelled) append(" (+${next.delayMin}')")
        }
        state.loading -> "Chargement…"
        state.error -> "Hors connexion"
        else -> "Aucun départ"
    }
    Chip(
        onClick = onClick,
        label = { Text(fav.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        secondaryLabel = {
            Text(
                secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = when {
                    next == null -> W.TextDim
                    next.cancelled || next.delayMin >= 5 -> W.Red
                    next.delayMin > 0 -> W.Orange
                    else -> W.Green
                },
            )
        },
        icon = {
            Icon(
                painterResource(favIcon(fav.type)),
                contentDescription = null,
                modifier = Modifier.size(ChipDefaults.IconSize),
                tint = W.Accent,
            )
        },
        colors = ChipDefaults.gradientBackgroundChipColors(
            startBackgroundColor = (next?.color() ?: W.Accent).copy(alpha = 0.35f),
            endBackgroundColor = W.Surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

// ------------------------------------------------------------------ Écran des départs

@Composable
private fun DeparturesScreen(store: FavoritesStore, fav: Favorite) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val state by rememberDepartures(fav)
    val now by rememberNow()
    val listState = rememberScalingLazyListState()
    val alerts = remember { mutableStateOf(setOf<String>()) }

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
    ) {
        ScalingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            autoCentering = AutoCenteringParams(itemIndex = 0),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        fav.title,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 14.sp,
                        color = W.Text,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                    Text(
                        "Touche pour vibrer ${store.alertMinutes} min avant",
                        fontSize = 10.sp,
                        color = W.TextDim,
                    )
                }
            }
            when {
                state.deps.isEmpty() && state.loading -> item {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), indicatorColor = W.Accent)
                }

                state.deps.isEmpty() && state.error -> item {
                    Text("Hors connexion", color = W.Red, fontSize = 13.sp)
                }

                state.deps.isEmpty() -> item {
                    Text("Aucun départ prévu", color = W.TextDim, fontSize = 13.sp)
                }
            }
            items(state.deps.size.coerceAtMost(12)) { i ->
                val dep = state.deps[i]
                DepartureCard(dep, now, alertSet = dep.key in alerts.value) {
                    val r = AlertScheduler.schedule(context, dep, fav.fromName, store.alertMinutes)
                    if (r == AlertResult.SCHEDULED) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        alerts.value = alerts.value + dep.key
                        Toast.makeText(context, "Je vibrerai ${store.alertMinutes} min avant 📳", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Départ déjà passé", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun DepartureCard(dep: Departure, now: Long, alertSet: Boolean, onClick: () -> Unit) {
    val minutes = Format.minutesUntil(dep.expected, now)
    val line = if (dep.cancelled) W.Red else dep.color()
    val badgeText = if (line.luminance() > 0.55f) Color(0xFF0B1020) else Color.White
    val urgency = when {
        dep.cancelled || dep.delayMin >= 5 -> W.Red
        minutes <= 3 -> W.Yellow
        dep.delayMin > 0 -> W.Orange
        else -> W.Text
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (alertSet) Brush.horizontalGradient(listOf(Color(0xFF3A2F0B), W.Surface))
                else Brush.horizontalGradient(listOf(line.copy(alpha = 0.22f), W.Surface, W.Surface))
            )
            .clickable(onClick = onClick)
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(line)
        )
        Column(
            Modifier
                .weight(1f)
                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    dep.line,
                    color = badgeText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(line)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
                val platform = dep.platform
                if (platform != null) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "V.$platform",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (dep.platformChanged) Color(0xFF0B1020) else W.Text,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (dep.platformChanged) W.Yellow else W.SurfaceHigh)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
                if (alertSet) {
                    Spacer(Modifier.width(4.dp))
                    Text("📳", fontSize = 10.sp)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                dep.destination,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = W.Text,
                textDecoration = if (dep.cancelled) TextDecoration.LineThrough else null,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(Format.hhmm(dep.scheduled), fontSize = 10.sp, color = W.TextDim)
                if (dep.delayMin > 0 && !dep.cancelled) {
                    Text(
                        "  +${dep.delayMin}'",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (dep.delayMin >= 5) W.Red else W.Orange,
                    )
                } else if (dep.realtime && !dep.cancelled) {
                    Text("  à l'heure", fontSize = 10.sp, color = W.Green)
                }
            }
        }
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(end = 12.dp, start = 4.dp),
        ) {
            Text(
                when {
                    dep.cancelled -> "✕"
                    minutes <= 0 -> "0"
                    minutes < 60 -> "$minutes"
                    else -> Format.hhmm(dep.expected)
                },
                fontSize = if (minutes < 60 || dep.cancelled) 24.sp else 14.sp,
                fontWeight = FontWeight.Black,
                color = urgency,
            )
            if (minutes < 60 && !dep.cancelled) {
                Text("min", fontSize = 9.sp, color = W.TextDim)
            }
        }
    }
}
