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

/**
 * Écran d'accès. Par défaut : la personne tape son nom, l'app affiche un code à donner
 * à l'équipe, et se débloque toute seule quand l'équipe l'a validé.
 * Les administrateurs peuvent aussi se connecter avec code + mot de passe.
 */
@Composable
fun LoginScreen(initialMessage: String?, onLoggedIn: (Access.Session) -> Unit) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf(Access.pending(context)) }
    var withPassword by remember { mutableStateOf(false) }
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
        Spacer(Modifier.height(32.dp))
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
        Spacer(Modifier.height(24.dp))

        message?.let {
            Text(it, color = Tw.Red, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
        }

        val p = pending
        when {
            withPassword -> PasswordLogin(
                onLoggedIn = onLoggedIn,
                onBack = { withPassword = false },
            )

            p != null -> WaitingForApproval(
                pending = p,
                onApproved = onLoggedIn,
                onCancel = {
                    Access.cancelRequest(context)
                    pending = null
                },
                onRefused = { reason ->
                    Access.cancelRequest(context)
                    pending = null
                    message = reason
                },
            )

            else -> RequestAccess(
                onRequested = { name ->
                    message = null
                    pending = Access.startRequest(context, name)
                },
                onPassword = { withPassword = true },
            )
        }
    }
}

@Composable
private fun RequestAccess(onRequested: (String) -> Unit, onPassword: () -> Unit) {
    var name by remember { mutableStateOf("") }
    Text(
        "L'app est réservée aux testeurs. Tape ton nom : l'app va t'afficher un code à donner " +
            "à l'équipe Transit Watch, qui ouvrira ton accès.",
        color = Tw.TextDim,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(22.dp))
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
    Spacer(Modifier.height(18.dp))
    Button(
        onClick = { onRequested(name) },
        enabled = name.trim().length >= 2,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Tw.Accent),
    ) { Text("Demander l'accès", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
    Spacer(Modifier.height(10.dp))
    androidx.compose.material3.TextButton(onClick = onPassword) {
        Text("J'ai un code d'accès et un mot de passe", color = Tw.TextDim)
    }
}

@Composable
private fun WaitingForApproval(
    pending: Access.Pending,
    onApproved: (Access.Session) -> Unit,
    onCancel: () -> Unit,
    onRefused: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("En attente de validation…") }
    var checking by remember { mutableStateOf(false) }

    suspend fun poll() {
        checking = true
        when (val r = Access.pollActivation(context)) {
            is Access.Result.Ok -> onApproved(r.session)
            is Access.Result.Denied -> onRefused(r.reason)
            Access.Result.Offline -> status = "Pas de connexion internet, nouvel essai bientôt…"
            Access.Result.Waiting -> status = "En attente de validation…"
        }
        checking = false
    }

    // Vérifie automatiquement toutes les 30 secondes
    LaunchedEffect(pending.code) {
        while (true) {
            poll()
            kotlinx.coroutines.delay(30_000)
        }
    }

    Text("Bonjour ${pending.name} 👋", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    Text(
        "Donne ce code à l'équipe Transit Watch. Dès qu'il est validé, l'app s'ouvre toute seule.",
        color = Tw.TextDim,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(20.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Tw.Surface)
            .border(1.5.dp, Tw.Accent, RoundedCornerShape(24.dp))
            .padding(vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("TON CODE", color = Tw.TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            pending.pretty,
            fontSize = 40.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp,
            color = Tw.Text,
        )
    }
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (checking) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Tw.Accent)
            Spacer(Modifier.width(8.dp))
        }
        Text(status, color = Tw.TextDim, fontSize = 14.sp)
    }
    Spacer(Modifier.height(18.dp))
    Button(
        onClick = {
            val text = "Transit Watch — demande d'accès\nNom : ${pending.name}\nCode : ${pending.pretty}"
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            try {
                context.startActivity(Intent.createChooser(send, "Envoyer mon code").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                Toast.makeText(context, "Impossible de partager", Toast.LENGTH_SHORT).show()
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Tw.Accent),
    ) { Text("Envoyer mon code à l'équipe", fontWeight = FontWeight.Bold) }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = { scope.launch { poll() } }, enabled = !checking) { Text("Vérifier maintenant") }
        OutlinedButton(onClick = onCancel) { Text("Annuler la demande") }
    }
    Spacer(Modifier.height(14.dp))
    Text(
        "La validation peut prendre 1 à 2 minutes pour arriver sur ton téléphone.",
        color = Tw.TextDim,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun PasswordLogin(onLoggedIn: (Access.Session) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Text(
        "Connexion avec le nom, le code d'accès et le mot de passe reçus de l'équipe.",
        color = Tw.TextDim,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(20.dp))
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
                    Access.Result.Offline, Access.Result.Waiting ->
                        message = "Pas de connexion internet. Réessaie dans un instant."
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
    Spacer(Modifier.height(10.dp))
    androidx.compose.material3.TextButton(onClick = onBack) {
        Text("← Demander l'accès avec un code", color = Tw.TextDim)
    }
}

// ------------------------------------------------------------------ Administration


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
            Text("Gestion des accès", style = MaterialTheme.typography.headlineSmall)
        }
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AdminCard {
                Text("🔑  App de gestion des accès", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Ajoute un testeur, coupe ou rouvre un accès, change un mot de passe ou nomme un administrateur, " +
                        "en un geste. Connecte-toi avec ton accès administrateur.",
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
            AdminCard {
                Text("🔒  Liste protégée", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "La liste des accès est chiffrée : elle ne contient aucun nom, code ou mot de passe lisible. " +
                        "Seuls les administrateurs peuvent l'afficher, dans l'app de gestion, avec leur mot de passe. " +
                        "Une coupure d'accès s'applique au téléphone et à la montre à leur prochaine ouverture.",
                    color = Tw.TextDim,
                    fontSize = 13.sp,
                )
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


