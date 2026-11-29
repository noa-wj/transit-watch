package be.transitwatch.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.time.Instant

/**
 * Sources de données en direct, sans clé d'API :
 *  - iRail (api.irail.be) : trains SNCB en temps réel (retards, voies, suppressions).
 *  - Transitous (api.transitous.org) : bus, trams et métros belges (TEC, De Lijn, STIB),
 *    avec le temps réel quand l'opérateur le publie.
 */
object TransitApi {

    private const val IRAIL = "https://api.irail.be/v1"
    private const val TRANSITOUS = "https://api.transitous.org/api/v1"
    private const val USER_AGENT = "TransitWatch/1.0 (https://github.com/noa-wj/transit-watch)"

    @Volatile
    private var stationsCache: List<Place>? = null

    // ---------------------------------------------------------------- HTTP

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", USER_AGENT)
        c.setRequestProperty("Accept", "application/json")
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        try {
            val code = c.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase()
            .replace('-', ' ')
            .trim()

    // ---------------------------------------------------------------- Gares SNCB

    /** Recherche une gare SNCB (liste complète mise en cache, filtrée localement). */
    suspend fun searchStations(query: String): List<Place> = withContext(Dispatchers.IO) {
        val all = stationsCache ?: loadStations().also { stationsCache = it }
        val q = normalize(query)
        if (q.isEmpty()) return@withContext emptyList()
        all.asSequence()
            .map { it to normalize(it.name + " " + it.subtitle) }
            .filter { (_, n) -> q.split(' ').all { part -> n.contains(part) } }
            .sortedBy { (p, _) ->
                val n = normalize(p.name)
                when {
                    n == q -> 0
                    n.startsWith(q) -> 1
                    else -> 2
                }
            }
            .map { it.first }
            .take(30)
            .toList()
    }

    private fun loadStations(): List<Place> {
        val json = JSONObject(get("$IRAIL/stations/?format=json&lang=fr"))
        val arr = json.getJSONArray("station")
        return (0 until arr.length()).map { i ->
            val s = arr.getJSONObject(i)
            val name = s.getString("name")
            val std = s.optString("standardname", name)
            Place(
                id = s.getString("id"),
                name = name,
                subtitle = if (std != name) std else "Gare SNCB",
            )
        }
    }

    /** Prochains départs d'une gare SNCB. */
    suspend fun liveboard(stationId: String): List<Departure> = withContext(Dispatchers.IO) {
        val json = JSONObject(
            get("$IRAIL/liveboard/?id=${enc(stationId)}&format=json&lang=fr&arrdep=departure&alerts=false")
        )
        val deps = json.optJSONObject("departures") ?: return@withContext emptyList()
        val arr = deps.optJSONArray("departure") ?: return@withContext emptyList()
        (0 until arr.length()).map { i ->
            val d = arr.getJSONObject(i)
            val vinfo = d.optJSONObject("vehicleinfo")
            val type = vinfo?.optString("type").orEmpty()
            val platform = d.optString("platform").takeIf { it.isNotEmpty() && it != "?" }
            Departure(
                line = vinfo?.optString("shortname")?.takeIf { it.isNotEmpty() } ?: type,
                lineColor = trainColor(type),
                mode = if (type.equals("BUS", true)) Mode.BUS else Mode.TRAIN,
                destination = d.optString("station"),
                scheduled = d.optString("time").toLongOrNull() ?: 0L,
                delaySec = d.optString("delay").toIntOrNull() ?: 0,
                platform = platform,
                platformChanged = d.optJSONObject("platforminfo")?.optString("normal") == "0",
                cancelled = d.optString("canceled") == "1",
                realtime = true,
            )
        }
    }

    /** Liaisons en train d'une gare A vers une gare B. */
    suspend fun connections(fromId: String, toId: String): List<Departure> = withContext(Dispatchers.IO) {
        val json = JSONObject(
            get("$IRAIL/connections/?from=${enc(fromId)}&to=${enc(toId)}&format=json&lang=fr&results=8&alerts=false")
        )
        val arr = json.optJSONArray("connection") ?: return@withContext emptyList()
        (0 until arr.length()).map { i ->
            val c = arr.getJSONObject(i)
            val dep = c.getJSONObject("departure")
            val arrv = c.getJSONObject("arrival")
            val vinfo = dep.optJSONObject("vehicleinfo")
            val type = vinfo?.optString("type").orEmpty()
            val platform = dep.optString("platform").takeIf { it.isNotEmpty() && it != "?" }
            val vias = c.optJSONObject("vias")?.optString("number")?.toIntOrNull() ?: 0
            Departure(
                line = vinfo?.optString("shortname")?.takeIf { it.isNotEmpty() } ?: type,
                lineColor = trainColor(type),
                mode = if (type.equals("BUS", true)) Mode.BUS else Mode.TRAIN,
                destination = dep.optJSONObject("direction")?.optString("name")
                    ?: arrv.optString("station"),
                scheduled = dep.optString("time").toLongOrNull() ?: 0L,
                delaySec = dep.optString("delay").toIntOrNull() ?: 0,
                platform = platform,
                platformChanged = dep.optJSONObject("platforminfo")?.optString("normal") == "0",
                cancelled = dep.optString("canceled") == "1" || arrv.optString("canceled") == "1",
                realtime = true,
                arrival = arrv.optString("time").toLongOrNull(),
                arrivalDelaySec = arrv.optString("delay").toIntOrNull() ?: 0,
                transfers = vias,
            )
        }
    }

    /** Couleurs par type de train SNCB. */
    private fun trainColor(type: String): Long = when {
        type.equals("IC", true) -> 0xFF3D8BFF
        type.startsWith("S", true) -> 0xFFB06BFF
        type.equals("L", true) -> 0xFF8A94A6
        type.equals("P", true) -> 0xFFFF9F43
        type.equals("BUS", true) -> 0xFFFFC83D
        type.equals("EXTRA", true) -> 0xFFFF6B6B
        else -> 0xFF22C3A6 // EC, ICE, TGV, EUROSTAR, ...
    }

    // ---------------------------------------------------------------- Bus / tram / métro

    /** Recherche un arrêt de bus, tram ou métro en Belgique. */
    suspend fun searchStops(query: String): List<Place> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val arr = JSONArray(get("$TRANSITOUS/geocode?text=${enc(query)}&type=STOP&language=fr"))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            if (o.optString("type") != "STOP") return@mapNotNull null
            if (o.optString("country") != "BE") return@mapNotNull null
            val id = o.getString("id")
            val operator = when {
                id.startsWith("be-tec") -> "TEC"
                id.startsWith("be-delijn") || id.contains("delijn") -> "De Lijn"
                id.startsWith("be-stib") || id.contains("stib") -> "STIB"
                id.startsWith("be-sncb") -> "SNCB"
                else -> "Belgique"
            }
            val city = o.optJSONArray("areas")?.let { areas ->
                (0 until areas.length()).map { areas.getJSONObject(it) }
                    .firstOrNull { it.optBoolean("default") }?.optString("name")
            }
            val modes = o.optJSONArray("modes")?.let { m ->
                (0 until m.length()).joinToString(" · ") { modeLabel(m.getString(it)) }
            }.orEmpty()
            Place(
                id = id,
                name = o.getString("name"),
                subtitle = listOfNotNull(operator, city, modes.takeIf { it.isNotEmpty() }).joinToString(" — "),
            )
        }.distinctBy { it.id }
    }

    private fun modeLabel(m: String) = when (m) {
        "BUS" -> "Bus"
        "TRAM" -> "Tram"
        "SUBWAY", "METRO" -> "Métro"
        "COACH" -> "Car"
        else -> "Train"
    }

    /** Prochains passages à un arrêt (bus / tram / métro). */
    suspend fun stopTimes(stopId: String, lineFilter: String? = null): List<Departure> =
        withContext(Dispatchers.IO) {
            val filters = lineFilter?.split(',', ';', ' ')
                ?.map { it.trim().lowercase() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val n = if (filters.isEmpty()) 25 else 60
            val json = JSONObject(get("$TRANSITOUS/stoptimes?stopId=${enc(stopId)}&n=$n&language=fr"))
            val arr = json.optJSONArray("stopTimes") ?: return@withContext emptyList()
            (0 until arr.length()).mapNotNull { i ->
                val st = arr.getJSONObject(i)
                val place = st.getJSONObject("place")
                val line = st.optString("displayName").ifEmpty { st.optString("routeShortName") }
                if (filters.isNotEmpty() && line.lowercase() !in filters) return@mapNotNull null
                val schedStr = place.optStringOrNull("scheduledDeparture") ?: return@mapNotNull null
                val sched = parseIso(schedStr) ?: return@mapNotNull null
                val actual = place.optStringOrNull("departure")?.let { parseIso(it) } ?: sched
                val track = place.optStringOrNull("track")
                val schedTrack = place.optStringOrNull("scheduledTrack")
                Departure(
                    line = line,
                    lineColor = parseColor(st.optString("routeColor")),
                    mode = when (st.optString("mode")) {
                        "BUS", "COACH" -> Mode.BUS
                        "TRAM" -> Mode.TRAM
                        "SUBWAY", "METRO" -> Mode.METRO
                        else -> Mode.TRAIN
                    },
                    destination = st.optString("headsign"),
                    scheduled = sched,
                    delaySec = (actual - sched).toInt(),
                    platform = track,
                    platformChanged = track != null && schedTrack != null && track != schedTrack,
                    cancelled = st.optBoolean("cancelled") || st.optBoolean("tripCancelled"),
                    realtime = st.optBoolean("realTime"),
                )
            }
        }

    private fun parseIso(s: String): Long? = try {
        Instant.parse(s).epochSecond
    } catch (e: Exception) {
        null
    }

    private fun parseColor(hex: String?): Long? {
        if (hex.isNullOrBlank() || hex.length != 6) return null
        return hex.toLongOrNull(16)?.let { 0xFF000000 or it }
    }

    // ---------------------------------------------------------------- Point d'entrée unique

    /** Récupère les prochains départs pour n'importe quel favori. */
    suspend fun departuresFor(fav: Favorite): List<Departure> {
        val now = System.currentTimeMillis() / 1000
        val list = when (fav.type) {
            FavType.STATION -> liveboard(fav.fromId)
            FavType.ROUTE -> connections(fav.fromId, fav.toId ?: return emptyList())
            FavType.STOP -> stopTimes(fav.fromId, fav.lineFilter)
        }
        // On garde les départs encore à venir (avec retard compris), triés.
        return list.filter { it.expected >= now - 60 }.sortedBy { it.expected }
    }
}
