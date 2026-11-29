package be.transitwatch.core

import org.json.JSONArray
import org.json.JSONObject

/** Type de favori configuré depuis le téléphone. */
enum class FavType {
    /** Tableau des départs d'une gare SNCB. */
    STATION,

    /** Trajet train d'une gare A vers une gare B. */
    ROUTE,

    /** Arrêt de bus / tram / métro (TEC, De Lijn, STIB). */
    STOP
}

enum class Mode { TRAIN, BUS, TRAM, METRO }

data class Favorite(
    val id: String,
    val type: FavType,
    val fromId: String,
    val fromName: String,
    val toId: String? = null,
    val toName: String? = null,
    /** Filtre de lignes séparées par des virgules (ex. "41, 154"), uniquement pour les arrêts. */
    val lineFilter: String? = null,
) {
    val title: String
        get() = when (type) {
            FavType.ROUTE -> "$fromName → ${toName.orEmpty()}"
            else -> fromName
        }

    val subtitle: String
        get() = when (type) {
            FavType.STATION -> "Gare SNCB · départs"
            FavType.ROUTE -> "Trajet en train"
            FavType.STOP -> if (lineFilter.isNullOrBlank()) "Arrêt bus / tram" else "Lignes ${lineFilter.trim()}"
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.name)
        put("fromId", fromId)
        put("fromName", fromName)
        toId?.let { put("toId", it) }
        toName?.let { put("toName", it) }
        lineFilter?.let { put("lineFilter", it) }
    }

    companion object {
        fun fromJson(o: JSONObject): Favorite = Favorite(
            id = o.getString("id"),
            type = FavType.valueOf(o.getString("type")),
            fromId = o.getString("fromId"),
            fromName = o.getString("fromName"),
            toId = o.optStringOrNull("toId"),
            toName = o.optStringOrNull("toName"),
            lineFilter = o.optStringOrNull("lineFilter"),
        )

        fun listToJson(list: List<Favorite>): String =
            JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(json: String?): List<Favorite> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
}

/** Un départ (ou une liaison pour un trajet A → B). */
data class Departure(
    val line: String,
    /** Couleur de la ligne en ARGB, ou null pour la couleur par défaut. */
    val lineColor: Long?,
    val mode: Mode,
    val destination: String,
    /** Heure prévue de départ, en secondes epoch. */
    val scheduled: Long,
    /** Retard en secondes. */
    val delaySec: Int,
    val platform: String?,
    val platformChanged: Boolean,
    val cancelled: Boolean,
    /** true si l'info vient d'un flux temps réel. */
    val realtime: Boolean,
    /** Pour un trajet : heure d'arrivée prévue (secondes epoch). */
    val arrival: Long? = null,
    val arrivalDelaySec: Int = 0,
    val transfers: Int = 0,
) {
    /** Heure réelle estimée du départ (secondes epoch). */
    val expected: Long get() = scheduled + delaySec
    val delayMin: Int get() = delaySec / 60
    val key: String get() = "$line|$scheduled|$destination"
}

/** Résultat de recherche : gare ou arrêt. */
data class Place(
    val id: String,
    val name: String,
    val subtitle: String,
)

internal fun JSONObject.optStringOrNull(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null
