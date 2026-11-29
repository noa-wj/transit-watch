package be.transitwatch.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Format {
    private val zone: ZoneId = ZoneId.of("Europe/Brussels")
    private val hm: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun hhmm(epochSec: Long): String = hm.format(Instant.ofEpochSecond(epochSec).atZone(zone))

    /** Minutes restantes avant l'heure donnée (peut être négatif). */
    fun minutesUntil(epochSec: Long, nowMs: Long = System.currentTimeMillis()): Int =
        Math.floorDiv(epochSec * 1000 - nowMs, 60_000L).toInt()

    /** "maint.", "4 min", "1 h 05" */
    fun countdown(epochSec: Long, nowMs: Long = System.currentTimeMillis()): String {
        val m = minutesUntil(epochSec, nowMs)
        return when {
            m <= 0 -> "maint."
            m < 60 -> "$m min"
            else -> "${m / 60} h ${(m % 60).toString().padStart(2, '0')}"
        }
    }

    fun duration(fromSec: Long, toSec: Long): String {
        val m = ((toSec - fromSec) / 60).toInt()
        return if (m < 60) "$m min" else "${m / 60} h ${(m % 60).toString().padStart(2, '0')}"
    }
}
