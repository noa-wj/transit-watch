package be.transitwatch.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Accès testeurs (même principe que Repère) : tant que l'app n'est pas sur les stores,
 * chaque personne reçoit de l'équipe un code d'accès + un mot de passe, liés à son nom.
 *
 * La liste des accès est le fichier access.json du dépôt GitHub, chiffré : il ne contient
 * que des empreintes (aucun nom, code ou mot de passe lisible). Elle se gère uniquement
 * avec l'app web de gestion des accès (ADMIN_URL), réservée aux administrateurs.
 */
object Access {

    const val ACCESS_URL = "https://raw.githubusercontent.com/noa-wj/transit-watch/main/access.json"
    const val ADMIN_URL = "https://noa-wj.github.io/transit-watch/acces/"

    /** Durée pendant laquelle l'app reste utilisable hors connexion après la dernière vérification. */
    private const val OFFLINE_GRACE_MS = 14L * 24 * 3600 * 1000

    /** Une ligne de la liste chiffrée : aucun nom ni code en clair. */
    data class Entry(
        /** Empreinte du code d'accès. */
        val id: String,
        /** Empreinte lente (PBKDF2) du nom + code + mot de passe. */
        val verifier: String,
        val active: Boolean,
        val admin: Boolean,
    )

    /** Session enregistrée sur l'appareil (le mot de passe n'est pas gardé, seulement son empreinte). */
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

    // ---------------------------------------------------------------- Empreintes (identiques à l'app de gestion web)

    private const val ITERATIONS = 100_000

    fun normalizeCode(code: String) = code.trim().uppercase().replace(Regex("\\s+"), "")

    private fun normalizeName(name: String) = TransitApi.normalize(name).replace(Regex("\\s+"), " ").trim()

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    /** Empreinte du code d'accès, utilisée pour retrouver la ligne. */
    fun idFor(code: String): String = hex(
        MessageDigest.getInstance("SHA-256").digest("tw-id:${normalizeCode(code)}".toByteArray(Charsets.UTF_8))
    )

    /** Empreinte lente liant le nom, le code et le mot de passe. */
    fun verifierFor(name: String, code: String, password: String): String {
        val salt = "tw-v:${normalizeCode(code)}:${normalizeName(name)}".toByteArray(Charsets.UTF_8)
        val spec = PBEKeySpec(password.trim().toCharArray(), salt, ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return hex(bytes)
    }

    // ---------------------------------------------------------------- Liste distante

    suspend fun fetchEntries(): List<Entry> = withContext(Dispatchers.IO) {
        // Paramètre anti-cache pour avoir la version la plus récente de la liste
        val c = URL("$ACCESS_URL?t=${System.currentTimeMillis() / 60000}").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        c.setRequestProperty("Cache-Control", "no-cache")
        try {
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val arr = json.getJSONArray("entries")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Entry(
                    id = o.getString("id").lowercase(),
                    verifier = o.getString("v").lowercase(),
                    active = o.optBoolean("active", true),
                    admin = o.has("w") && !o.isNull("w"),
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
        val entries = try {
            fetchEntries()
        } catch (e: Exception) {
            return Result.Offline
        }
        val c = normalizeCode(code)
        val e = entries.firstOrNull { it.id == idFor(c) }
            ?: return Result.Denied("Code d'accès inconnu.")
        val v = withContext(Dispatchers.Default) { verifierFor(name, c, password) }
        if (e.verifier != v) {
            return Result.Denied("Nom ou mot de passe incorrect. Utilise le nom exact donné par l'équipe.")
        }
        if (!e.active) return Result.Denied("Cet accès a été désactivé. Contacte l'équipe Transit Watch.")
        return Result.Ok(Session(name.trim(), c, v, e.admin))
    }

    /** Re-vérifie une session existante (accès désactivé entre-temps ?). */
    suspend fun check(session: Session): Result {
        val entries = try {
            fetchEntries()
        } catch (e: Exception) {
            return Result.Offline
        }
        val e = entries.firstOrNull { it.id == idFor(session.code) }
            ?: return Result.Denied("Ton accès n'existe plus. Contacte l'équipe Transit Watch.")
        if (e.verifier != session.hash) return Result.Denied("Ton mot de passe a changé. Reconnecte-toi.")
        if (!e.active) return Result.Denied("Ton accès a été désactivé. Contacte l'équipe Transit Watch.")
        return Result.Ok(session.copy(admin = e.admin))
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
