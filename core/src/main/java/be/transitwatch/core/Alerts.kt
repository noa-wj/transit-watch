package be.transitwatch.core

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/** Résultat de la programmation d'une alerte. */
enum class AlertResult { SCHEDULED, TOO_LATE }

/**
 * Programme une vibration X minutes avant un départ.
 * Fonctionne pareil sur le téléphone et sur la montre.
 */
object AlertScheduler {

    private const val CHANNEL_ID = "departures"

    fun schedule(context: Context, dep: Departure, originName: String, minutesBefore: Int): AlertResult {
        val triggerAt = (dep.expected - minutesBefore * 60L) * 1000L
        val now = System.currentTimeMillis()
        if (dep.expected * 1000L <= now) return AlertResult.TOO_LATE

        val title = "${dep.line} → ${dep.destination}"
        val text = buildString {
            append("Départ à ${Format.hhmm(dep.expected)} de $originName")
            dep.platform?.let { append(" · voie $it") }
            if (dep.delayMin > 0) append(" (+${dep.delayMin} min)")
        }

        // Si on est déjà dans la fenêtre, on vibre tout de suite.
        if (triggerAt <= now) {
            fire(context, title, text)
            return AlertResult.SCHEDULED
        }

        val intent = Intent(context, AlertReceiver::class.java)
            .putExtra("title", title)
            .putExtra("text", text)
        val pi = PendingIntent.getBroadcast(
            context,
            dep.key.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
        return AlertResult.SCHEDULED
    }

    /** Vibre et affiche la notification. */
    fun fire(context: Context, title: String, text: String) {
        vibrate(context)
        notify(context, title, text)
    }

    fun vibrate(context: Context) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val pattern = longArrayOf(0, 350, 150, 350, 150, 700)
        vibrator?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    @SuppressLint("MissingPermission")
    private fun notify(context: Context, title: String, text: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Départs", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Rappels avant le départ de ton train ou bus"
                    enableVibration(true)
                }
            )
        }
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val contentPi = launch?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_train)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .apply { contentPi?.let { setContentIntent(it) } }
            .build()
        val compat = NotificationManagerCompat.from(context)
        if (compat.areNotificationsEnabled()) {
            compat.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), n)
        }
    }
}

class AlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AlertScheduler.fire(
            context,
            intent.getStringExtra("title") ?: "Transit Watch",
            intent.getStringExtra("text") ?: "Ton départ approche",
        )
    }
}
