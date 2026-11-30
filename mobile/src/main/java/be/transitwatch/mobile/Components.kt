package be.transitwatch.mobile

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.transitwatch.core.Departure
import be.transitwatch.core.FavType
import be.transitwatch.core.Favorite
import be.transitwatch.core.Format
import be.transitwatch.core.Mode
import be.transitwatch.core.TransitApi
import kotlinx.coroutines.delay

// ------------------------------------------------------------------ État de chargement

data class LoadState(
    val deps: List<Departure> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val updatedAt: Long = 0L,
)

/** Charge les départs d'un favori et les rafraîchit toutes les 30 secondes. */
@Composable
fun rememberDepartures(fav: Favorite, refreshKey: Int = 0): State<LoadState> =
    produceState(LoadState(), fav, refreshKey) {
        while (true) {
            value = value.copy(loading = true)
            value = try {
                LoadState(TransitApi.departuresFor(fav), false, null, System.currentTimeMillis())
            } catch (e: Exception) {
                value.copy(loading = false, error = "Impossible de charger les horaires")
            }
            delay(30_000)
        }
    }

/** Horloge qui se met à jour toutes les 15 s pour les comptes à rebours. */
@Composable
fun rememberNow(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(15_000)
    }
}

// ------------------------------------------------------------------ Éléments visuels

fun Departure.color(): Color = lineColor?.let { Color(it) } ?: when (mode) {
    Mode.TRAIN -> Tw.Accent
    Mode.BUS -> Tw.Yellow
    Mode.TRAM -> Tw.Red
    Mode.METRO -> Tw.Accent2
}

fun modeIcon(mode: Mode): Int = when (mode) {
    Mode.TRAIN -> be.transitwatch.core.R.drawable.ic_train
    else -> be.transitwatch.core.R.drawable.ic_bus
}

fun favIcon(type: FavType): Int = when (type) {
    FavType.STATION -> be.transitwatch.core.R.drawable.ic_train
    FavType.ROUTE -> be.transitwatch.core.R.drawable.ic_route
    FavType.STOP -> be.transitwatch.core.R.drawable.ic_bus
}

@Composable
fun LineBadge(dep: Departure, modifier: Modifier = Modifier) {
    val bg = dep.color()
    val fg = if (bg.luminance() > 0.55f) Color(0xFF0B1020) else Color.White
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(modeIcon(dep.mode)),
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            dep.line,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
fun DelayChip(dep: Departure) {
    val (label, color) = when {
        dep.cancelled -> "Supprimé" to Tw.Red
        dep.delayMin >= 5 -> "+${dep.delayMin} min" to Tw.Red
        dep.delayMin > 0 -> "+${dep.delayMin} min" to Tw.Orange
        dep.realtime -> "À l'heure" to Tw.Green
        else -> "Horaire" to Tw.TextDim
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PlatformPill(platform: String, changed: Boolean) {
    val bg = if (changed) Tw.Yellow else Tw.SurfaceHigh
    val fg = if (changed) Color(0xFF0B1020) else Tw.Text
    Column(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("VOIE", color = fg.copy(alpha = 0.7f), fontSize = 8.sp, fontWeight = FontWeight.Bold)
        Text(platform, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Black)
    }
}

/** Ligne de départ : badge, destination, heure, retard, voie, compte à rebours. */
@Composable
fun DepartureRow(
    dep: Departure,
    now: Long,
    showArrival: Boolean,
    alertSet: Boolean,
    onClick: () -> Unit,
) {
    val minutes = Format.minutesUntil(dep.expected, now)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Tw.Surface)
            .border(1.dp, if (alertSet) Tw.Yellow.copy(alpha = 0.7f) else Tw.Stroke, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .padding(end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(5.dp)
                .fillMaxHeight()
                .background(if (dep.cancelled) Tw.Red else dep.color())
        )
        Spacer(Modifier.width(12.dp))
        Column(
            Modifier
                .weight(1f)
                .padding(vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LineBadge(dep)
                Spacer(Modifier.width(10.dp))
                DelayChip(dep)
                if (alertSet) {
                    Spacer(Modifier.width(8.dp))
                    Text("📳", fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                dep.destination,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (dep.cancelled) TextDecoration.LineThrough else null,
            )
            Spacer(Modifier.height(2.dp))
            val sub = buildString {
                append(Format.hhmm(dep.scheduled))
                if (dep.delayMin > 0 && !dep.cancelled) append(" → ${Format.hhmm(dep.expected)}")
                val arr = dep.arrival
                if (showArrival && arr != null) {
                    append("  ·  arrivée ${Format.hhmm(arr + dep.arrivalDelaySec)}")
                    append("  ·  ${Format.duration(dep.scheduled, arr)}")
                    if (dep.transfers > 0) append("  ·  ${dep.transfers} corresp.")
                }
            }
            Text(sub, color = Tw.TextDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        val platform = dep.platform
        if (platform != null) {
            PlatformPill(platform, dep.platformChanged)
            Spacer(Modifier.width(10.dp))
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(min = 56.dp)) {
            Text(
                when {
                    dep.cancelled -> "—"
                    minutes <= 0 -> "maint."
                    minutes < 60 -> "$minutes"
                    else -> Format.hhmm(dep.expected)
                },
                fontSize = if (minutes in 1..59 && !dep.cancelled) 28.sp else 18.sp,
                fontWeight = FontWeight.Black,
                color = when {
                    dep.cancelled -> Tw.Red
                    minutes <= 2 -> Tw.Yellow
                    else -> Tw.Text
                },
            )
            if (minutes in 1..59 && !dep.cancelled) {
                Text("min", color = Tw.TextDim, fontSize = 11.sp)
            }
        }
    }
}

/** Point vert qui pulse : les horaires sont en direct. */
@Composable
fun LiveDot() {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "live")
    val a by t.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(900),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "alpha",
    )
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Tw.Green.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(Tw.Green.copy(alpha = a))
        )
        Spacer(Modifier.width(5.dp))
        Text("En direct", color = Tw.Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        color = Tw.TextDim,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
    )
}

@Composable
fun EmptyHint(title: String, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Tw.Surface)
            .border(1.dp, Tw.Stroke, RoundedCornerShape(24.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("🚆", fontSize = 40.sp)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, color = Tw.TextDim, fontSize = 14.sp)
    }
}
