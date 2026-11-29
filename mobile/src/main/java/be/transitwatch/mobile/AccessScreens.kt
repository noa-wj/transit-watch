package be.transitwatch.mobile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import be.transitwatch.core.Access
import kotlinx.coroutines.launch

@Composable
private fun accessFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Tw.Accent,
    unfocusedBorderColor = Tw.Stroke,
    focusedContainerColor = Tw.Surface,
    unfocusedContainerColor = Tw.Surface,
)

// ------------------------------------------------------------------ Connexion

@Composable
fun LoginScreen(initialMessage: String?, onLoggedIn: (Access.Session) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf(initialMessage) }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(40.dp))
        Box(
            Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Tw.Accent, Tw.Accent2))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(be.transitwatch.core.R.drawable.ic_train),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text("Transit Watch", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            "Accès testeurs. Entre le nom, le code d'accès et le mot de passe reçus de l'équipe.",
            color = Tw.TextDim,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nom et prénom") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            shape = RoundedCornerShape(16.dp),
            colors = accessFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = code,
            onValueChange = { code = it.uppercase() },
            label = { Text("Code d'accès (ex. TW-AB12C)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            shape = RoundedCornerShape(16.dp),
            colors = accessFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Mot de passe") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(16.dp),
            colors = accessFieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
        message?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = Tw.Red, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                loading = true
                message = null
                scope.launch {
                    when (val r = Access.login(name, code, password)) {
                        is Access.Result.Ok -> {
                            Access.save(context, r.session)
                            onLoggedIn(r.session)
                        }
                        is Access.Result.Denied -> message = r.reason
                        Access.Result.Offline -> message = "Pas de connexion internet. Réessaie dans un instant."
                    }
                    loading = false
                }
            },
            enabled = !loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Tw.Accent),
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
            } else {
                Text("Se connecter", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Pas encore d'accès ? Demande-le à l'équipe Transit Watch.",
            color = Tw.TextDim,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}

// ------------------------------------------------------------------ Administration

private fun copy(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copié", Toast.LENGTH_SHORT).show()
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(context, "Impossible d'ouvrir le lien", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun AdminScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    var testers by remember { mutableStateOf<List<Access.Tester>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var created by remember { mutableStateOf<Pair<Access.Tester, String>?>(null) }

    LaunchedEffect(reload) {
        error = null
        testers = try {
            Access.fetchTesters()
        } catch (e: Exception) {
            error = "Impossible de charger la liste (connexion ?)"
            null
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
                Text("Gestion des accès", style = MaterialTheme.typography.headlineSmall)
            }
        }

        // --- App web de gestion (la plus simple)
        item {
            AdminCard {
                Text("🔑  App de gestion des accès", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Le plus simple : ajoute, coupe, rouvre un accès ou change un mot de passe en un geste, " +
                        "sans toucher au fichier. Tout est enregistré directement.",
                    color = Tw.TextDim,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { openUrl(context, Access.ADMIN_URL) },
                    colors = ButtonDefaults.buttonColors(containerColor = Tw.Accent),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("Ouvrir la gestion des accès", fontWeight = FontWeight.Bold) }
            }
        }

        // --- Créer un accès
        item {
            AdminCard {
                Text("➕  Créer un accès testeur", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Le code et le mot de passe sont liés au nom : la personne devra taper exactement ce nom.",
                    color = Tw.TextDim,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Nom et prénom du testeur") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(16.dp),
                    colors = accessFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { created = Access.generate(newName) },
                    enabled = newName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Tw.Accent),
                    shape = RoundedCornerShape(14.dp),
                ) { Text("Générer le code et le mot de passe", fontWeight = FontWeight.Bold) }

                created?.let { (t, pw) ->
                    val forTester = "Transit Watch — ton accès testeur\nNom : ${t.name}\nCode d'accès : ${t.code}\nMot de passe : $pw"
                    val line = Access.testerJson(t)
                    Spacer(Modifier.height(14.dp))
                    Text("1. À envoyer au testeur", fontWeight = FontWeight.Bold)
                    Mono(forTester)
                    OutlinedButton(onClick = { copy(context, "Accès", forTester) }) { Text("Copier le message") }
                    Spacer(Modifier.height(10.dp))
                    Text("2. À ajouter dans la liste des accès", fontWeight = FontWeight.Bold)
                    Text(
                        "Ouvre la liste sur GitHub et colle cette ligne dans \"testers\" (avec une virgule entre deux lignes), puis « Commit changes ».",
                        color = Tw.TextDim,
                        fontSize = 13.sp,
                    )
                    Mono(line)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { copy(context, "Ligne", line) }) { Text("Copier la ligne") }
                        Button(
                            onClick = { openUrl(context, Access.EDIT_URL) },
                            colors = ButtonDefaults.buttonColors(containerColor = Tw.Accent2),
                        ) { Text("Ouvrir la liste") }
                    }
                    Text(
                        "Le mot de passe n'est pas enregistré : note-le avant de quitter cet écran.",
                        color = Tw.Orange,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        // --- Désactiver / rouvrir
        item {
            AdminCard {
                Text("🔒  Désactiver ou rouvrir un accès", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Dans la liste sur GitHub, mets \"active\": false pour couper l'accès (l'app se bloque " +
                        "à sa prochaine ouverture, téléphone et montre) ou \"active\": true pour le rouvrir. " +
                        "Code perdu ? Génère un nouvel accès pour la même personne et remplace sa ligne.",
                    color = Tw.TextDim,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { openUrl(context, Access.EDIT_URL) },
                        colors = ButtonDefaults.buttonColors(containerColor = Tw.Accent),
                    ) { Text("Modifier la liste") }
                    OutlinedButton(onClick = { reload++ }) { Text("Actualiser") }
                }
            }
        }

        item { SectionLabel("Accès actuels", Modifier.padding(top = 4.dp)) }
        error?.let { e -> item { Text(e, color = Tw.Red, fontSize = 14.sp) } }
        val list = testers
        if (list == null && error == null) {
            item { CircularProgressIndicator(Modifier.size(24.dp), color = Tw.Accent) }
        }
        items(list.orEmpty()) { t ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Tw.Surface)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(t.name, fontWeight = FontWeight.SemiBold)
                    Text(t.code, color = Tw.TextDim, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                }
                if (t.admin) {
                    Badge("Admin", Tw.Accent2)
                    Spacer(Modifier.width(6.dp))
                }
                Badge(if (t.active) "Actif" else "Désactivé", if (t.active) Tw.Green else Tw.Red)
            }
        }
    }
}

@Composable
private fun AdminCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Tw.Surface)
            .border(1.dp, Tw.Stroke, RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

@Composable
private fun Mono(text: String) {
    Text(
        text,
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        color = Tw.Text,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Tw.Bg)
            .padding(12.dp),
    )
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
