package be.transitwatch.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.transitwatch.core.Departure
import be.transitwatch.core.Favorite
import be.transitwatch.core.FavoritesStore
import be.transitwatch.core.Format
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    store: FavoritesStore,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
) {
    val favorites by remember { store.observe() }.collectAsState(initial = store.favorites)
    val now by rememberNow()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { Header(onSettings) }
            if (favorites.isEmpty()) {
                item {
                    EmptyHint(
                        "Aucun trajet pour l'instant",
                        "Ajoute ta gare, ton trajet domicile → travail ou ton arrêt de bus. " +
                            "Ils apparaîtront ici et sur ta montre.",
                    )
                }
            } else {
                item { SectionLabel("Mes trajets", Modifier.padding(top = 4.dp)) }
                items(favorites, key = { it.id }) { fav ->
                    FavoriteCard(fav, now, onClick = { onOpen(fav.id) })
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onAdd,
            containerColor = Tw.Accent,
            contentColor = Color.White,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Ajouter", fontWeight = FontWeight.Bold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(20.dp),
        )
    }
}

@Composable
private fun Header(onSettings: () -> Unit) {
    val date = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH))
            .replaceFirstChar { it.uppercase() }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp, bottom = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Tw.Accent, Tw.Accent2))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(be.transitwatch.core.R.drawable.ic_train),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Transit Watch", style = MaterialTheme.typography.headlineSmall)
                Text(date, color = Tw.TextDim, fontSize = 13.sp)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Réglages", tint = Tw.TextDim)
            }
        }
        Spacer(Modifier.height(22.dp))
        val hour = remember { java.time.LocalTime.now().hour }
        Text(
            when (hour) {
                in 5..11 -> "Bonjour ☀️"
                in 12..17 -> "Bon après-midi 👋"
                else -> "Bonsoir 🌙"
            },
            color = Tw.TextDim,
            fontSize = 15.sp,
        )
        Text(
            "Tes prochains départs",
            style = MaterialTheme.typography.headlineLarge,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoPill("🚆 SNCB")
            InfoPill("🚌 TEC · De Lijn · STIB")
            InfoPill("📳 Montre")
        }
    }
}

@Composable
private fun InfoPill(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = Tw.Text.copy(alpha = 0.85f),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Tw.Surface)
            .border(1.dp, Tw.Stroke, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

/** Couleur selon l'urgence : jaune si on doit partir, rouge si retard important. */
private fun urgencyColor(dep: Departure, minutes: Int): Color = when {
    dep.cancelled || dep.delayMin >= 5 -> Tw.Red
    minutes <= 3 -> Tw.Yellow
    dep.delayMin > 0 -> Tw.Orange
    else -> Tw.Green
}

@Composable
private fun FavoriteCard(fav: Favorite, now: Long, onClick: () -> Unit) {
    val state by rememberDepartures(fav)
    val next = state.deps.firstOrNull()
    val accent = next?.color() ?: Tw.Accent
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.16f), Tw.Surface, Tw.Surface)
                )
            )
            .border(1.dp, Tw.Stroke, RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .padding(18.dp)
    ) {
        // En-tête : icône, nom du trajet, indicateur « en direct »
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(favIcon(fav.type)),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(fav.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(fav.subtitle, color = Tw.TextDim, fontSize = 13.sp)
            }
            when {
                state.loading && state.deps.isEmpty() ->
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Tw.Accent)
                state.error == null && state.updatedAt > 0 -> LiveDot()
            }
        }

        when {
            state.error != null && next == null -> {
                Spacer(Modifier.height(14.dp))
                Text(state.error ?: "", color = Tw.Red, fontSize = 13.sp)
            }

            !state.loading && next == null -> {
                Spacer(Modifier.height(14.dp))
                Text("Aucun départ prévu prochainement", color = Tw.TextDim, fontSize = 13.sp)
            }

            next != null -> {
                val minutes = Format.minutesUntil(next.expected, now)
                val urgency = urgencyColor(next, minutes)
                Spacer(Modifier.height(16.dp))
                // Prochain départ en grand
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LineBadge(next)
                            val platform = next.platform
                            if (platform != null) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Voie $platform",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (next.platformChanged) Color(0xFF0B1020) else Tw.Text,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (next.platformChanged) Tw.Yellow else Tw.SurfaceHigh)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "→ ${next.destination}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (next.cancelled) androidx.compose.ui.text.style.TextDecoration.LineThrough else null,
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (next.delayMin > 0 && !next.cancelled)
                                    "${Format.hhmm(next.scheduled)} → ${Format.hhmm(next.expected)}"
                                else Format.hhmm(next.scheduled),
                                color = Tw.TextDim,
                                fontSize = 13.sp,
                            )
                            Spacer(Modifier.width(10.dp))
                            DelayChip(next)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            when {
                                next.cancelled -> "✕"
                                minutes <= 0 -> "0"
                                minutes < 60 -> "$minutes"
                                else -> Format.hhmm(next.expected)
                            },
                            fontSize = if (minutes < 60 || next.cancelled) 46.sp else 26.sp,
                            fontWeight = FontWeight.Black,
                            color = urgency,
                            lineHeight = 46.sp,
                        )
                        if (minutes < 60 && !next.cancelled) {
                            Text(if (minutes <= 0) "maintenant" else "min", color = Tw.TextDim, fontSize = 12.sp)
                        }
                    }
                }
                // Barre de temps restant (sur 30 minutes)
                if (!next.cancelled) {
                    Spacer(Modifier.height(12.dp))
                    val fraction = (1f - minutes.coerceIn(0, 30) / 30f).coerceIn(0.04f, 1f)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Tw.SurfaceHigh)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(fraction)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Brush.horizontalGradient(listOf(urgency.copy(alpha = 0.6f), urgency)))
                        )
                    }
                }

                // Départs suivants
                val others = state.deps.drop(1).take(2)
                if (others.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Tw.Stroke)
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        others.forEach { dep ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    Format.hhmm(dep.expected),
                                    fontSize = 13.sp,
                                    color = Tw.TextDim,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.width(46.dp),
                                )
                                LineBadge(dep)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    dep.destination,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 14.sp,
                                )
                                if (dep.delayMin > 0 || dep.cancelled) {
                                    Text(
                                        if (dep.cancelled) "Supprimé" else "+${dep.delayMin}'",
                                        color = if (dep.cancelled || dep.delayMin >= 5) Tw.Red else Tw.Orange,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                    if (dep.cancelled) "—" else Format.countdown(dep.expected, now),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
