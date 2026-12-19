package com.tunisianprayertimes

import com.tunisianprayertimes.RamadanOverrideChecker.RamadanOverride
import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.util.Base64
import kotlin.math.abs
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.decodeStructure
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

internal data class VerifiedYearRecord(
    val year: Int,
    val revision: Long,
    val dates: RamadanOverride,
    /** Canonical base64 of the exact signed bytes, for comparing records at the same revision. */
    val payload: String,
    val envelope: String,
)

/** Validates the complete v2 feed before the store can replace any previous announcement. */
internal object SignedIslamicDateRecord {
    const val MAX_ENVELOPE_BYTES = 8192
    private val curveOrder = BigInteger("FFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551", 16)
    private val positiveInteger = Regex("[1-9][0-9]*")
    private val eventFields = listOf("ramadanStart", "eidFitrDate", "eidAdhaDate")
    private val dateFields = listOf("hijriYear", "revision") + eventFields
    private val envelopeFields = Fields("DateEnvelope", listOf("payload", "signature"))
    private val signedFields = Fields("SignedDates", dateFields)
    private val bundledFields = Fields(
        "BundledDates", dateFields + listOf("lastUpdated", "ramadanStartUpdated", "eidFitrUpdated", "eidAdhaUpdated"),
    )

    fun verify(envelope: String, expectedYear: Int, publicKeyDer: ByteArray): VerifiedYearRecord? = try {
        require(envelope.length <= MAX_ENVELOPE_BYTES)
        val fields = Json.decodeFromString(envelopeFields, envelope)
        val payload = fields.getValue("payload").string()
        val payloadBytes = decodeBase64(payload)
        val signature = decodeBase64(fields.getValue("signature").string())
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(publicKeyDer)) as ECPublicKey
        require(key.params.order == curveOrder)
        val verifier = Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(key)
        verifier.update(payloadBytes)
        require(verifier.verify(signature))

        val body = Json.decodeFromString(signedFields, payloadBytes.decodeToString(throwOnInvalidSequence = true))
        require(body.size == dateFields.size)
        val revision = body.getValue("revision").positiveInt().toLong()
        val dates = parseDates(body)
        require(dates.hijriYear == expectedYear)
        VerifiedYearRecord(expectedYear, revision, dates, payload, envelope)
    } catch (_: Exception) {
        null
    }

    /** Assets are trusted by the app package. Older assets predate the revision field. */
    fun parseBundled(json: String): Pair<Long, RamadanOverride>? = try {
        require(json.length <= MAX_ENVELOPE_BYTES)
        val fields = Json.decodeFromString(bundledFields, json)
        val dates = parseDates(fields)
        val revision = fields["revision"]?.positiveInt()?.toLong() ?: 0L
        revision to dates
    } catch (_: Exception) {
        null
    }

    private fun parseDates(fields: Map<String, JsonPrimitive>): RamadanOverride {
        val hijriYear = fields.getValue("hijriYear").positiveInt()
        require(hijriYear in 1300..1600)

        fun event(name: String, month: Int, day: Int): LocalDate? {
            val text = fields[name]?.let { if (it == JsonNull) null else it.string() } ?: return null
            val date = LocalDate.parse(text)
            require(text.length == 10 && text == date.toString())
            val baseline = HijrahDate.of(hijriYear, month, day).toEpochDay()
            require(abs(date.toEpochDay() - baseline) <= 3L)
            return date
        }

        fun stamp(name: String, fallback: String? = null): String? {
            val value = fields[name] ?: return fallback
            return if (value == JsonNull) null else Instant.parse(value.string()).toString()
        }

        val updated = stamp("lastUpdated")
        val dates = RamadanOverride(
            hijriYear = hijriYear,
            ramadanStart = event("ramadanStart", 9, 1),
            eidFitrDate = event("eidFitrDate", 10, 1),
            eidAdhaDate = event("eidAdhaDate", 12, 10),
            lastUpdated = updated,
            ramadanStartUpdated = stamp("ramadanStartUpdated", updated),
            eidFitrUpdated = stamp("eidFitrUpdated", updated),
            eidAdhaUpdated = stamp("eidAdhaUpdated", updated),
        )
        require(compatible(listOf(dates)))
        return dates
    }

    /** Two known month starts must be joinable by 29- or 30-day months, also across Hijri years. */
    fun compatible(records: Collection<RamadanOverride>): Boolean {
        val anchors = buildList {
            for (record in records) {
                val first = record.hijriYear * 12
                record.ramadanStart?.let { add(first + 9 to it.toEpochDay()) }
                record.eidFitrDate?.let { add(first + 10 to it.toEpochDay()) }
                record.eidAdhaDate?.let { add(first + 12 to it.toEpochDay() - 9L) }
            }
        }.sortedBy { it.first }
        return anchors.zipWithNext().all { (before, after) ->
            val months = after.first - before.first
            months > 0 && after.second - before.second in months * 29L..months * 30L
        }
    }

    private fun decodeBase64(text: String): ByteArray {
        val bytes = Base64.getDecoder().decode(text)
        require(bytes.isNotEmpty() && Base64.getEncoder().encodeToString(bytes) == text)
        return bytes
    }

    private fun JsonPrimitive.string(): String {
        require(isString)
        return content
    }

    private fun JsonPrimitive.positiveInt(): Int {
        require(!isString && positiveInteger.matches(content))
        return content.toInt()
    }

    /** Read each key as it appears. A JsonObject would silently collapse duplicate fields. */
    private class Fields(name: String, private val names: List<String>) :
        DeserializationStrategy<Map<String, JsonPrimitive>> {
        override val descriptor = buildClassSerialDescriptor(name) {
            for (field in names) element(field, JsonPrimitive.serializer().descriptor, isOptional = true)
        }

        override fun deserialize(decoder: Decoder): Map<String, JsonPrimitive> = buildMap {
            decoder.decodeStructure(descriptor) {
                while (true) {
                    val index = decodeElementIndex(descriptor)
                    if (index == CompositeDecoder.DECODE_DONE) break
                    val name = names[index]
                    require(name !in this@buildMap)
                    put(name, decodeSerializableElement(descriptor, index, JsonPrimitive.serializer()))
                }
            }
        }
    }
}
