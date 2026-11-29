package be.transitwatch.wear

import android.content.Context
import be.transitwatch.core.Access
import be.transitwatch.core.FavoritesStore
import be.transitwatch.core.SyncPaths
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.tasks.await

/** Applique une configuration reçue du téléphone. */
private fun applyItem(context: Context, item: DataItem) {
    if (item.uri.path != SyncPaths.CONFIG) return
    val map = DataMapItem.fromDataItem(item).dataMap
    val store = FavoritesStore(context)
    map.getString(SyncPaths.KEY_FAVORITES)?.let { store.favoritesJson = it }
    if (map.containsKey(SyncPaths.KEY_ACCESS)) {
        val session = Access.Session.fromJson(map.getString(SyncPaths.KEY_ACCESS))
        if (session != null) Access.save(context, session) else Access.clear(context)
        AccessEvents.changed()
    }
    if (map.containsKey(SyncPaths.KEY_ALERT_MINUTES)) {
        store.alertMinutes = map.getInt(SyncPaths.KEY_ALERT_MINUTES)
    }
}

/** Prévient l'écran quand l'accès change (connexion / déconnexion sur le téléphone). */
object AccessEvents {
    val version = kotlinx.coroutines.flow.MutableStateFlow(0)
    fun changed() {
        version.value = version.value + 1
    }
}

object ConfigSync {
    /** Lit la dernière config disponible (utile au démarrage de l'app). */
    suspend fun pull(context: Context): Boolean = try {
        val items = Wearable.getDataClient(context).dataItems.await()
        var found = false
        try {
            for (item in items) {
                if (item.uri.path == SyncPaths.CONFIG) {
                    applyItem(context, item)
                    found = true
                }
            }
        } finally {
            items.release()
        }
        found
    } catch (e: Exception) {
        false
    }
}

/** Service appelé par Wear OS dès que le téléphone envoie une nouvelle config. */
class ConfigListenerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED) {
                applyItem(this, event.dataItem)
            }
        }
    }
}
