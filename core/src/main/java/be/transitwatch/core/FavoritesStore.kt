package be.transitwatch.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Chemins utilisés pour la synchronisation téléphone ↔ montre (Wear OS Data Layer). */
object SyncPaths {
    const val PREFIX = "/transitwatch"
    const val CONFIG = "/transitwatch/config"
    const val KEY_FAVORITES = "favorites"
    const val KEY_ALERT_MINUTES = "alertMinutes"
    const val KEY_TIMESTAMP = "ts"
    const val KEY_ACCESS = "access"
}

/** Stockage local des favoris et réglages (identique sur le téléphone et la montre). */
class FavoritesStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("transitwatch", Context.MODE_PRIVATE)

    var favorites: List<Favorite>
        get() = Favorite.listFromJson(prefs.getString(SyncPaths.KEY_FAVORITES, null))
        set(value) {
            prefs.edit().putString(SyncPaths.KEY_FAVORITES, Favorite.listToJson(value)).apply()
        }

    var favoritesJson: String
        get() = prefs.getString(SyncPaths.KEY_FAVORITES, null) ?: "[]"
        set(value) {
            prefs.edit().putString(SyncPaths.KEY_FAVORITES, value).apply()
        }

    /** Nombre de minutes avant le départ pour la vibration. */
    var alertMinutes: Int
        get() = prefs.getInt(SyncPaths.KEY_ALERT_MINUTES, 5)
        set(value) {
            prefs.edit().putInt(SyncPaths.KEY_ALERT_MINUTES, value.coerceIn(1, 60)).apply()
        }

    fun add(f: Favorite) {
        favorites = favorites.filterNot { it.id == f.id } + f
    }

    fun remove(id: String) {
        favorites = favorites.filterNot { it.id == id }
    }

    fun move(id: String, delta: Int) {
        val list = favorites.toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in list.indices) return
        val tmp = list[i]
        list[i] = list[j]
        list[j] = tmp
        favorites = list
    }

    fun find(id: String): Favorite? = favorites.firstOrNull { it.id == id }

    /** Flux qui émet la liste des favoris à chaque changement. */
    fun observe(): Flow<List<Favorite>> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SyncPaths.KEY_FAVORITES) trySend(favorites)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(favorites)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    /** Flux qui émet le réglage de vibration à chaque changement. */
    fun observeAlertMinutes(): Flow<Int> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == SyncPaths.KEY_ALERT_MINUTES) trySend(alertMinutes)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(alertMinutes)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}
