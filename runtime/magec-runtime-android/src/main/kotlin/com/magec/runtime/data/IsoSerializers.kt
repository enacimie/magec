package com.magec.runtime.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * kotlinx serializers for the `java.time` temporal types used by
 * REST entities (T19). The wire is ISO-8601 (the same format accepted by
 * the Room converters and the DSL's `parse`), so server JSON
 * and the UI share one representation.
 */
object IsoLocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("magec.LocalDate", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): LocalDate {
        val raw = decoder.decodeString()
        return try {
            LocalDate.parse(raw)
        } catch (error: Exception) {
            throw IllegalArgumentException("Fecha ISO-8601 inválida en la respuesta: '$raw'", error)
        }
    }
}

object IsoLocalTimeSerializer : KSerializer<LocalTime> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("magec.LocalTime", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: LocalTime) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): LocalTime {
        val raw = decoder.decodeString()
        return try {
            LocalTime.parse(raw)
        } catch (error: Exception) {
            throw IllegalArgumentException("Hora ISO-8601 inválida en la respuesta: '$raw'", error)
        }
    }
}

object IsoInstantSerializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("magec.Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): Instant {
        val raw = decoder.decodeString()
        return try {
            Instant.parse(raw)
        } catch (error: Exception) {
            throw IllegalArgumentException("Instante ISO-8601 inválido en la respuesta: '$raw'", error)
        }
    }
}
