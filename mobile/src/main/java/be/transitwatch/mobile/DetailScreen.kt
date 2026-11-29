package be.transitwatch.mobile

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.transitwatch.core.AlertResult
import be.transitwatch.core.AlertScheduler
import be.transitwatch.core.Departure
import be.transitwatch.core.FavType
import be.transitwatch.core.FavoritesStore
import be.transitwatch.core.Format

@Composable
fun DetailScreen(
    store: FavoritesStore,
    favId: String,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
) {
    val fav = remember(favId) { store.find(favId) }
    if (fav == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }
        return
    }
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val state by rememberDepartures(fav, refresh)
    val now by rememberNow()
    var selected by remember { mutableStateOf<Departure?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val alerts = remember { mutableStateOf(setOf<String>()) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { refresh++ }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Actualiser", tint = Tw.TextDim)
                }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Supprimer", tint = Tw.TextDim)
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                Text(
                    fav.title,
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fav.subtitle, color = Tw.TextDim, fontSize = 14.sp)
                    if (state.updatedAt > 0) {
                        Text(
                            "  ·  mis à jour ${Format.hhmm(state.updatedAt / 1000)}",
                            color = Tw.TextDim,
                            fontSize = 14.sp,
                        )
                    }
                    if (state.loading) {
                        Spacer(Modifier.size(8.dp))
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = Tw.Accent)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Touche un départ pour recevoir une vibration avant de partir.",
                    color = Tw.TextDim,
                    fontSize = 13.sp,
                )
            }
        }
        if (state.error != null && state.deps.isEmpty()) {
            item { EmptyHint("Pas de connexion", state.error ?: "") }
        } else if (!state.loading && state.deps.isEmpty()) {
            item { EmptyHint("Aucun départ", "Rien de prévu pour le moment sur ce trajet.") }
        }
        items(state.deps) { dep ->
            DepartureRow(
                dep = dep,
                now = now,
                showArrival = fav.type == FavType.ROUTE,
                alertSet = dep.key in alerts.value,
                onClick = { selected = dep },
            )
        }
    }

    selected?.let { dep ->
        val minutes = store.alertMinutes
        AlertDialog(
            onDismissRequest = { selected = null },
            containerColor = Tw.SurfaceHigh,
            title = { Text("${dep.line} → ${dep.destination}") },
            text = {
                Text(
                    "Départ ${Format.hhmm(dep.expected)}" +
                        (dep.platform?.let { " · voie $it" } ?: "") +
                        "\n\nTon téléphone vibrera $minutes min avant le départ (réglable dans les réglages)."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val r = AlertScheduler.schedule(context, dep, fav.fromName, minutes)
                    if (r == AlertResult.SCHEDULED) {
                        alerts.value = alerts.value + dep.key
                        Toast.makeText(context, "Vibration programmée 📳", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Ce départ est déjà passé", Toast.LENGTH_SHORT).show()
                    }
                    selected = null
                }) { Text("Me prévenir", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) { Text("Annuler") }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Tw.SurfaceHigh,
            title = { Text("Supprimer ce trajet ?") },
            text = { Text("Il disparaîtra aussi de ta montre.") },
            confirmButton = {
                TextButton(onClick = {
                    store.remove(fav.id)
                    confirmDelete = false
                    onDeleted()
                }) { Text("Supprimer", color = Tw.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Annuler") }
            },
        )
    }
}
