package com.magec.runtime.plugins.maps

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MapsSupportTest {

    @Test
    fun `search builds a geo uri and rejects blanks`() {
        assertEquals("geo:0,0?q=Calle+Mayor+1%2C+Madrid", MapsSupport.searchUrl(" Calle Mayor 1, Madrid ").getOrThrow())
        assertTrue(MapsSupport.searchUrl("   ").isFailure)
        assertEquals(
            "https://www.openstreetmap.org/search?query=Pizza",
            MapsSupport.searchFallbackUrl("Pizza"),
        )
    }

    @Test
    fun `directions build a navigation uri with optional mode`() {
        assertEquals(
            "google.navigation:q=Museo+del+Prado",
            MapsSupport.directionsUrl("Museo del Prado").getOrThrow(),
        )
        assertEquals(
            "google.navigation:q=Torre+Eiffel&mode=walking",
            MapsSupport.directionsUrl("Torre Eiffel", "walking").getOrThrow(),
        )
        // Unknown mode: it is ignored, nothing breaks.
        assertEquals(
            "google.navigation:q=Casa",
            MapsSupport.directionsUrl("Casa", "teletransporte").getOrThrow(),
        )
        assertTrue(MapsSupport.directionsUrl("").isFailure)
        assertEquals(
            "https://www.openstreetmap.org/directions?to=Sagrada+Familia",
            MapsSupport.directionsFallbackUrl("Sagrada Familia"),
        )
    }

    @Test
    fun `coordinates validate ranges and encode the label`() {
        assertEquals(
            "geo:40.4168,-3.7038?q=40.4168,-3.7038",
            MapsSupport.coordinatesUrl(40.4168, -3.7038).getOrThrow(),
        )
        assertEquals(
            "geo:40.4168,-3.7038?q=40.4168,-3.7038(Plaza+Mayor)",
            MapsSupport.coordinatesUrl(40.4168, -3.7038, "Plaza Mayor").getOrThrow(),
        )
        assertTrue(MapsSupport.coordinatesUrl(91.0, 0.0).isFailure)
        assertTrue(MapsSupport.coordinatesUrl(0.0, -181.0).isFailure)
    }

    @Test
    fun `coordinate parsing accepts lat,lng pairs only`() {
        assertEquals(40.4 to -3.7, MapsSupport.parseCoordinates(" 40.4 , -3.7 "))
        assertNull(MapsSupport.parseCoordinates("40.4"))
        assertNull(MapsSupport.parseCoordinates("norte, sur"))
        assertNull(MapsSupport.parseCoordinates("95, 0"))
        assertNull(MapsSupport.parseCoordinates(null))
    }
}
