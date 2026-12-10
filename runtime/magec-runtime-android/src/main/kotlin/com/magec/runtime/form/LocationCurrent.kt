package com.magec.runtime.form

import android.Manifest
import android.content.Context
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.magec.runtime.model.Location
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Obtención de la ubicación del dispositivo para campos `location` (T5).
 *
 * [fetch] intenta primero el último posicionamiento conocido de los
 * providers activos; si no hay, pide UNA actualización y espera hasta
 * [timeoutMs] (luego [IOException]: sin fix no hay valor que fingir).
 * Requiere el permiso de ubicación concedido en runtime — sin él lanza
 * [SecurityException] con mensaje accionable. Corre en Main porque
 * `requestLocationUpdates` necesita un looper para el callback.
 */
object LocationCurrent {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    suspend fun fetch(context: Context, timeoutMs: Long = 10_000): Location {
        if (!hasPermission(context)) {
            throw SecurityException("Permiso de ubicación no concedido")
        }
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: throw IOException("Este dispositivo no ofrece servicios de ubicación")
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) {
            throw IOException("GPS/red de ubicación desactivados en el dispositivo")
        }
        return withContext(Dispatchers.Main) {
            val best = providers.mapNotNull {
                runCatching { manager.getLastKnownLocation(it) }.getOrNull()
            }.filter { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
                .maxByOrNull { it.time }
            if (best != null) {
                Location(best.latitude, best.longitude)
            } else {
                val done = AtomicBoolean(false)
                var result: Location? = null
                val listener = object : LocationListener {
                    override fun onLocationChanged(l: android.location.Location) {
                        if (l.latitude in -90.0..90.0 && l.longitude in -180.0..180.0) {
                            result = Location(l.latitude, l.longitude)
                        }
                        done.set(true)
                    }

                    @Deprecated("Required by the listener contract")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                }
                val registered = providers.mapNotNull { provider ->
                    runCatching {
                        manager.requestLocationUpdates(provider, 1_000L, 0f, listener, Looper.getMainLooper())
                        provider
                    }.getOrNull()
                }
                val deadline = System.currentTimeMillis() + timeoutMs
                while (!done.get() && System.currentTimeMillis() < deadline) {
                    delay(100)
                }
                registered.forEach { runCatching { manager.removeUpdates(listener) } }
                result ?: throw IOException("Sin posicionamiento en ${timeoutMs / 1000} s")
            }
        }
    }

    /** True si [text] ("lat, lng") representa exactamente a [location]. */
    fun matchesText(location: Location?, text: String): Boolean {
        val parts = text.split(",")
        val lat = parts.getOrNull(0)?.trim()?.toDoubleOrNull()
        val lng = parts.getOrNull(1)?.trim()?.toDoubleOrNull()
        return parts.size == 2 && lat == location?.lat && lng == location?.lng
    }

    /** "lat, lng" canónico o null si falta parte/está fuera de rango. */
    fun parse(text: String): Location? {
        val parts = text.split(",")
        if (parts.size != 2) return null
        val lat = parts[0].trim().toDoubleOrNull() ?: return null
        val lng = parts[1].trim().toDoubleOrNull() ?: return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        return Location(lat, lng)
    }
}
