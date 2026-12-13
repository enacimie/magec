package com.magec.runtime.plugins.maps

import java.net.URLEncoder

/**
 * URIs de mapas. Puras (JVM-testables): el plugin solo lanza los intents.
 *
 * Standard schemes are used (`geo:`, `google.navigation:`) with fallback to
 * OpenStreetMap en el navegador cuando no hay app de mapas instalada.
 */
object MapsSupport {

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    /** `geo:0,0?q=<query>`; error when the query is empty. */
    fun searchUrl(query: String): Result<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("maps.search requires 'query'"))
        }
        return Result.success("geo:0,0?q=${encode(trimmed)}")
    }

    fun searchFallbackUrl(query: String): String =
        "https://www.openstreetmap.org/search?query=${encode(query.trim())}"

    /**
     * `google.navigation:q=<destino>` (+ `&mode=` si se indica
     * driving/walking/bicycling/transit); error when the destination is empty.
     */
    fun directionsUrl(destination: String, mode: String? = null): Result<String> {
        val trimmed = destination.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("maps.directions requires 'destination'"))
        }
        val normalizedMode = mode?.trim()?.lowercase()
            ?.takeIf { it in setOf("driving", "walking", "bicycling", "transit") }
        val base = "google.navigation:q=${encode(trimmed)}"
        return Result.success(if (normalizedMode == null) base else "$base&mode=$normalizedMode")
    }

    fun directionsFallbackUrl(destination: String): String =
        "https://www.openstreetmap.org/directions?to=${encode(destination.trim())}"

    /** `geo:lat,lng?q=lat,lng(etiqueta)`; valida rangos. */
    fun coordinatesUrl(latitude: Double, longitude: Double, label: String? = null): Result<String> {
        if (latitude !in -90.0..90.0) {
            return Result.failure(IllegalArgumentException("maps.open: latitud fuera de rango: $latitude"))
        }
        if (longitude !in -180.0..180.0) {
            return Result.failure(IllegalArgumentException("maps.open: longitud fuera de rango: $longitude"))
        }
        val coordinates = "$latitude,$longitude"
        val suffix = label?.trim()?.takeIf { it.isNotEmpty() }?.let { "(${encode(it)})" }.orEmpty()
        return Result.success("geo:$coordinates?q=$coordinates$suffix")
    }

    fun coordinatesFallbackUrl(latitude: Double, longitude: Double): String =
        "https://www.openstreetmap.org/?mlat=$latitude&mlon=$longitude#map=16/$latitude/$longitude"

    /** "40.4168,-3.7038" -> (40.4168, -3.7038); null if it is not a valid pair. */
    fun parseCoordinates(value: String?): Pair<Double, Double>? {
        val parts = value?.trim()?.split(',') ?: return null
        if (parts.size != 2) return null
        val latitude = parts[0].trim().toDoubleOrNull() ?: return null
        val longitude = parts[1].trim().toDoubleOrNull() ?: return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return latitude to longitude
    }
}
