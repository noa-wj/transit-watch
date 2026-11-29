package be.transitwatch.mobile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.transitwatch.core.Access
import be.transitwatch.core.AlertScheduler
import be.transitwatch.core.FavoritesStore
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    store: FavoritesStore,
    session: Access.Session?,
    onBack: () -> Unit,
    onChanged: () -> Unit,
    onAdmin: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var minutes by remember { mutableFloatStateOf(store.alertMinutes.toFloat()) }
    var watches by remember { mutableIntStateOf(-1) }
    var syncing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { watches = WatchSync.connectedWatches(context) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 40.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 18.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
            }
            Text("Réglages", style = MaterialTheme.typography.headlineSmall)
        }

        Column(Modifier.padding(18.dp)) {
            Card {
                Text("👤  Mon accès", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Connecté : ${session?.name.orEmpty()} (${session?.code.orEmpty()})" +
                        if (session?.admin == true) " · administrateur" else "",
                    color = Tw.TextDim,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    if (session?.admin == true) {
                        Button(
                            onClick = onAdmin,
                            colors = ButtonDefaults.buttonColors(containerColor = Tw.Accent2),
                            shape = RoundedCornerShape(14.dp),
                        ) { Text("Gérer les accès", fontWeight = FontWeight.Bold) }
                    }
                    OutlinedButton(onClick = onLogout) { Text("Se déconnecter") }
                }
            }
            Spacer(Modifier.height(14.dp))

            Card {
                Text("📳  Vibration avant le départ", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Ta montre et ton téléphone vibrent ${minutes.toInt()} min avant le départ choisi.",
                    color = Tw.TextDim,
                    fontSize = 14.sp,
                )
                Slider(
                    value = minutes,
                    onValueChange = { minutes = it },
                    onValueChangeFinished = {
                        store.alertMinutes = minutes.toInt()
                        onChanged()
                    },
                    valueRange = 1f..30f,
                    steps = 28,
                    colors = SliderDefaults.colors(thumbColor = Tw.Yellow, activeTrackColor = Tw.Yellow),
                )
                OutlinedButton(onClick = { AlertScheduler.vibrate(context) }) {
                    Text("Tester la vibration")
                }
            }
            Spacer(Modifier.height(14.dp))

            Card {
                Text("⌚  Montre", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        watches < 0 -> "Recherche de la montre…"
                        watches == 0 -> "Aucune montre Wear OS connectée. Installe Transit Watch sur ta montre " +
                            "et vérifie qu'elle est appairée."
                        else -> "Montre connectée ✅ — tes trajets sont envoyés automatiquement."
                    },
                    color = Tw.TextDim,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        syncing = true
                        scope.launch {
                            val ok = WatchSync.push(context)
                            watches = WatchSync.connectedWatches(context)
                            syncing = false
                            Toast.makeText(
                                context,
                                if (ok) "Trajets envoyés à la montre" else "Envoi impossible",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    enabled = !syncing,
                    colors = ButtonDefaults.buttonColors(containerColor = Tw.Accent),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(if (syncing) "Envoi…" else "Synchroniser maintenant", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(14.dp))

            Card {
                Text("ℹ️  Sources des données", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "• Trains SNCB en temps réel : iRail (api.irail.be)\n" +
                        "• Bus, trams et métros (TEC, De Lijn, STIB) : Transitous (transitous.org), " +
                        "temps réel quand l'opérateur le publie\n\n" +
                        "Les horaires sont rafraîchis toutes les 30 secondes.",
                    color = Tw.TextDim,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Tw.Surface)
            .border(1.dp, Tw.Stroke, RoundedCornerShape(22.dp))
            .padding(18.dp),
        content = content,
    )
}
