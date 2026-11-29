package be.transitwatch.mobile

import android.content.Context
import be.transitwatch.core.Access
import be.transitwatch.core.FavoritesStore
import be.transitwatch.core.SyncPaths
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await

/** Envoie la configuration (favoris + réglage de vibration) vers la montre. */
object WatchSync {

    suspend fun push(context: Context): Boolean = try {
        val store = FavoritesStore(context)
        val req = PutDataMapRequest.create(SyncPaths.CONFIG).apply {
            dataMap.putString(SyncPaths.KEY_FAVORITES, store.favoritesJson)
            dataMap.putInt(SyncPaths.KEY_ALERT_MINUTES, store.alertMinutes)
            dataMap.putString(SyncPaths.KEY_ACCESS, Access.saved(context)?.toJson() ?: "")
            dataMap.putLong(SyncPaths.KEY_TIMESTAMP, System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context).putDataItem(req).await()
        true
    } catch (e: Exception) {
        false
    }

    /** Nombre de montres connectées (0 si aucune ou si Wear OS n'est pas installé). */
    suspend fun connectedWatches(context: Context): Int = try {
        Wearable.getNodeClient(context).connectedNodes.await().size
    } catch (e: Exception) {
        0
    }
}
