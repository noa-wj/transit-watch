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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.transitwatch.core.FavType
import be.transitwatch.core.Favorite
import be.transitwatch.core.Place
import be.transitwatch.core.TransitApi
import kotlinx.coroutines.delay

private enum class Target { FROM, TO }

@Composable
fun AddScreen(onBack: () -> Unit, onSave: (Favorite) -> Unit) {
    var type by remember { mutableStateOf(FavType.STATION) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var from by remember { mutableStateOf<Place?>(null) }
    var to by remember { mutableStateOf<Place?>(null) }
    var target by remember { mutableStateOf(Target.FROM) }
    var lines by remember { mutableStateOf("") }

    // Recherche avec un petit délai pendant la frappe
    LaunchedEffect(query, type) {
        error = null
        if (query.trim().length < 2) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        searching = true
        results = try {
            if (type == FavType.STOP) TransitApi.searchStops(query) else TransitApi.searchStations(query)
        } catch (e: Exception) {
            error = "Recherche impossible (connexion ?)"
            emptyList()
        }
        searching = false
    }

    fun pick(p: Place) {
        when (type) {
            FavType.ROUTE -> if (target == Target.FROM) {
                from = p
                target = Target.TO
            } else {
                to = p
            }

            else -> from = p
        }
        query = ""
        results = emptyList()
    }

    val canSave = when (type) {
        FavType.ROUTE -> from != null && to != null && from?.id != to?.id
        else -> from != null
    }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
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
            Text("Ajouter un trajet", style = MaterialTheme.typography.headlineSmall)
        }

        Column(Modifier.padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(8.dp))
            // Sélecteur de type
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Tw.Surface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TypeTab("Gare", FavType.STATION, type, Modifier.weight(1f)) {
                    type = it; from = null; to = null; target = Target.FROM; query = ""
                }
                TypeTab("Trajet A → B", FavType.ROUTE, type, Modifier.weight(1f)) {
                    type = it; from = null; to = null; target = Target.FROM; query = ""
                }
                TypeTab("Bus / Tram", FavType.STOP, type, Modifier.weight(1f)) {
                    type = it; from = null; to = null; target = Target.FROM; query = ""
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                when (type) {
                    FavType.STATION -> "Tous les trains au départ d'une gare SNCB."
                    FavType.ROUTE -> "Les prochains trains entre deux gares, avec correspondances."
                    FavType.STOP -> "Bus, tram et métro : TEC, De Lijn et STIB."
                },
                color = Tw.TextDim,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(14.dp))

            // Sélections actuelles
            when (type) {
                FavType.ROUTE -> {
                    Slot("Départ", from, active = target == Target.FROM) {
                        target = Target.FROM
                    }
                    Spacer(Modifier.height(8.dp))
                    Slot("Arrivée", to, active = target == Target.TO) {
                        target = Target.TO
                    }
                }

                FavType.STATION -> Slot("Gare", from, active = true) {}
                FavType.STOP -> {
                    Slot("Arrêt", from, active = true) {}
                    if (from != null) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = lines,
                            onValueChange = { lines = it },
                            label = { Text("Lignes à suivre (optionnel) — ex. 41, 154") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors(),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        when {
                            type == FavType.STOP -> "Rechercher un arrêt (ex. Charleroi Palais)"
                            type == FavType.ROUTE && target == Target.TO -> "Gare d'arrivée"
                            type == FavType.ROUTE -> "Gare de départ"
                            else -> "Rechercher une gare (ex. Charleroi-Central)"
                        }
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Tw.TextDim) },
                trailingIcon = {
                    when {
                        searching -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        query.isNotEmpty() -> IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Effacer")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors(),
            )
            error?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, color = Tw.Red, fontSize = 13.sp)
            }
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(results, key = { it.id }) { p ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Tw.Surface)
                        .clickable { pick(p) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(
                            if (type == FavType.STOP) be.transitwatch.core.R.drawable.ic_bus
                            else be.transitwatch.core.R.drawable.ic_train
                        ),
                        contentDescription = null,
                        tint = Tw.Accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(p.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(p.subtitle, color = Tw.TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Button(
            onClick = {
                val f = from ?: return@Button
                val fav = Favorite(
                    id = "${type.name}:${f.id}:${to?.id.orEmpty()}:${lines.trim()}",
                    type = type,
                    fromId = f.id,
                    fromName = f.name,
                    toId = if (type == FavType.ROUTE) to?.id else null,
                    toName = if (type == FavType.ROUTE) to?.name else null,
                    lineFilter = if (type == FavType.STOP) lines.trim().ifEmpty { null } else null,
                )
                onSave(fav)
            },
            enabled = canSave,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(18.dp)
                .height(56.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Tw.Accent, disabledContainerColor = Tw.SurfaceHigh),
        ) {
            Text("Enregistrer et envoyer à la montre", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Tw.Accent,
    unfocusedBorderColor = Tw.Stroke,
    focusedContainerColor = Tw.Surface,
    unfocusedContainerColor = Tw.Surface,
)

@Composable
private fun TypeTab(
    label: String,
    value: FavType,
    current: FavType,
    modifier: Modifier,
    onSelect: (FavType) -> Unit,
) {
    val selected = value == current
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) Tw.Accent else Color.Transparent)
            .clickable { onSelect(value) }
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (selected) Color.White else Tw.TextDim,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun Slot(label: String, place: Place?, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Tw.Surface)
            .border(
                1.5.dp,
                if (active) Tw.Accent else Tw.Stroke,
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label.uppercase(), color = Tw.TextDim, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(72.dp))
        Text(
            place?.name ?: "Choisir…",
            color = if (place != null) Tw.Text else Tw.TextDim,
            fontWeight = if (place != null) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
