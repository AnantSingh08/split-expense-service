package com.splitEz.serialization

import java.math.BigDecimal
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonUnquotedLiteral

/**
 * Serializes [BigDecimal] as a JSON number (e.g. `800`, `10.5`), not a quoted string.
 * Decodes from JSON number or numeric string for request bodies.
 */
@OptIn(ExperimentalSerializationApi::class)
object BigDecimalAsNumberSerializer : KSerializer<BigDecimal> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("java.math.BigDecimal", PrimitiveKind.DOUBLE)

    override fun serialize(encoder: Encoder, value: BigDecimal) {
        val plain = value.stripTrailingZeros().toPlainString()
        when (encoder) {
            is JsonEncoder -> encoder.encodeJsonElement(JsonUnquotedLiteral(plain))
            else -> encoder.encodeString(plain)
        }
    }

    override fun deserialize(decoder: Decoder): BigDecimal {
        if (decoder !is JsonDecoder) {
            return BigDecimal(decoder.decodeString())
        }
        val element = decoder.decodeJsonElement()
        require(element is JsonPrimitive) { "Expected JsonPrimitive for BigDecimal, got $element" }
        return element.content.toBigDecimal()
    }
}
