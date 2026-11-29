package be.transitwatch.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Accès testeurs (même principe que Repère) : tant que l'app n'est pas sur les stores,
 * chaque personne reçoit de l'équipe un code d'accès + un mot de passe, liés à son nom.
 *
 * La liste des accès est le fichier access.json du dépôt GitHub. L'administrateur
 * peut y désactiver un accès (active = false) ou le rouvrir (active = true),
 * sans republier l'app. Les mots de passe ne sont jamais stockés en clair.
 */
object Access {

    const val ACCESS_URL = "https://raw.githubusercontent.com/noa-wj/transit-watch/main/access.json"
    const val ADMIN_URL = "https://noa-wj.github.io/transit-watch/acces/"
    const val EDIT_URL = "https://github.com/noa-wj/transit-watch/edit/main/access.json"

    /** Durée pendant laquelle l'app reste utilisable hors connexion après la dernière vérification. */
    private const val OFFLINE_GRACE_MS = 14L * 24 * 3600 * 1000

    data class Tester(
        val name: String,
        val code: String,
        val hash: String,
        val active: Boolean,
        val admin: Boolean,
    )

    /** Session enregistrée sur l'appareil (le mot de passe n'est pas gardé, seulement son hash). */
    data class Session(val name: String, val code: String, val hash: String, val admin: Boolean) {
        fun toJson(): String = JSONObject()
            .put("name", name).put("code", code).put("hash", hash).put("admin", admin)
            .toString()

        companion object {
            fun fromJson(s: String?): Session? = try {
                if (s.isNullOrBlank()) null else JSONObject(s).let {
                    Session(it.getString("name"), it.getString("code"), it.getString("hash"), it.optBoolean("admin"))
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    sealed interface Result {
        data class Ok(val session: Session) : Result
        data class Denied(val reason: String) : Result
        /** Pas de réseau : on ne peut pas trancher. */
        data object Offline : Result
    }

    // ---------------------------------------------------------------- Outils

    fun normalizeCode(code: String) = code.trim().uppercase().replace(" ", "")

    private fun normalizeName(name: String) = TransitApi.normalize(name).replace(Regex("\\s+"), " ")

    fun hash(code: String, password: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("${normalizeCode(code)}:${password.trim()}".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private val rnd = SecureRandom()

    /** Génère un nouvel accès (pour l'écran administrateur). */
    fun generate(name: String): Pair<Tester, String> {
        val codeChars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val pwChars = "abcdefghjkmnpqrstuvwxyz23456789"
        val code = "TW-" + (1..5).map { codeChars[rnd.nextInt(codeChars.length)] }.joinToString("")
        val pw = (1..8).map { pwChars[rnd.nextInt(pwChars.length)] }.joinToString("")
        return Tester(name.trim(), code, hash(code, pw), active = true, admin = false) to pw
    }

    fun testerJson(t: Tester): String =
        """{ "name": "${t.name.replace("\"", "")}", "code": "${t.code}", "hash": "${t.hash}", "active": ${t.active}, "admin": ${t.admin} }"""

    // ---------------------------------------------------------------- Liste distante

    suspend fun fetchTesters(): List<Tester> = withContext(Dispatchers.IO) {
        // Paramètre anti-cache pour avoir la version la plus récente de la liste
        val c = URL("$ACCESS_URL?t=${System.currentTimeMillis() / 60000}").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        c.setRequestProperty("Cache-Control", "no-cache")
        try {
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val arr = json.getJSONArray("testers")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Tester(
                    name = o.getString("name"),
                    code = normalizeCode(o.getString("code")),
                    hash = o.getString("hash").lowercase(),
                    active = o.optBoolean("active", true),
                    admin = o.optBoolean("admin", false),
                )
            }
        } finally {
            c.disconnect()
        }
    }

    // ---------------------------------------------------------------- Vérifications

    /** Connexion avec nom + code + mot de passe. */
    suspend fun login(name: String, code: String, password: String): Result {
        if (name.isBlank() || code.isBlank() || password.isBlank()) {
            return Result.Denied("Remplis ton nom, ton code d'accès et ton mot de passe.")
        }
        val testers = try {
            fetchTesters()
        } catch (e: Exception) {
            return Result.Offline
        }
        val c = normalizeCode(code)
        val t = testers.firstOrNull { it.code == c }
            ?: return Result.Denied("Code d'accès inconnu.")
        if (normalizeName(t.name) != normalizeName(name)) {
            return Result.Denied("Ce code n'est pas lié à ce nom. Utilise le nom donné par l'équipe.")
        }
        if (t.hash != hash(c, password)) return Result.Denied("Mot de passe incorrect.")
        if (!t.active) return Result.Denied("Cet accès a été désactivé. Contacte l'équipe Transit Watch.")
        return Result.Ok(Session(t.name, t.code, t.hash, t.admin))
    }

    /** Re-vérifie une session existante (accès désactivé entre-temps ?). */
    suspend fun check(session: Session): Result {
        val testers = try {
            fetchTesters()
        } catch (e: Exception) {
            return Result.Offline
        }
        val t = testers.firstOrNull { it.code == session.code }
            ?: return Result.Denied("Ton accès n'existe plus. Contacte l'équipe Transit Watch.")
        if (t.hash != session.hash) return Result.Denied("Ton mot de passe a changé. Reconnecte-toi.")
        if (!t.active) return Result.Denied("Ton accès a été désactivé. Contacte l'équipe Transit Watch.")
        return Result.Ok(Session(t.name, t.code, t.hash, t.admin))
    }

    // ---------------------------------------------------------------- Stockage local

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("transitwatch_access", Context.MODE_PRIVATE)

    fun saved(context: Context): Session? = Session.fromJson(prefs(context).getString("session", null))

    fun save(context: Context, s: Session) {
        prefs(context).edit()
            .putString("session", s.toJson())
            .putLong("verifiedAt", System.currentTimeMillis())
            .apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove("session").remove("verifiedAt").apply()
    }

    /** true si la dernière vérification réussie est assez récente pour tolérer l'absence de réseau. */
    fun withinGrace(context: Context): Boolean {
        val at = prefs(context).getLong("verifiedAt", 0L)
        return System.currentTimeMillis() - at < OFFLINE_GRACE_MS
    }

    /**
     * Vérifie la session enregistrée et met à jour l'état local.
     * Renvoie null si l'accès est valide, sinon le message à afficher.
     */
    suspend fun revalidate(context: Context): String? {
        val s = saved(context) ?: return "Connecte-toi avec ton code d'accès."
        return when (val r = check(s)) {
            is Result.Ok -> {
                save(context, r.session)
                null
            }
            is Result.Denied -> {
                clear(context)
                r.reason
            }
            Result.Offline -> if (withinGrace(context)) null else {
                "Connexion nécessaire pour vérifier ton accès."
            }
        }
    }
}
