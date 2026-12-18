package com.tunisianprayertimes

import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

/** A throwaway signing key per test keeps private keys out of stored fixtures. */
internal class TestDateSigner {
    private val pair = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    val publicKeyDer: ByteArray get() = pair.public.encoded

    fun envelope(
        year: Int = 1447,
        revision: Long = 1,
        ramadan: String? = null,
        fitr: String? = null,
        adha: String? = null,
    ): String {
        fun quoted(date: String?) = date?.let { "\"$it\"" } ?: "null"
        return sign(
            """{"hijriYear":$year,"revision":$revision,"ramadanStart":${quoted(ramadan)},"eidFitrDate":${quoted(fitr)},"eidAdhaDate":${quoted(adha)}}"""
        )
    }

    fun sign(payload: String): String = signBytes(payload.toByteArray(Charsets.UTF_8))

    fun signBytes(payload: ByteArray): String {
        val signature = Signature.getInstance("SHA256withECDSA").apply {
            initSign(pair.private)
            update(payload)
        }.sign()
        val encoder = Base64.getEncoder()
        return """{"payload":"${encoder.encodeToString(payload)}","signature":"${encoder.encodeToString(signature)}"}"""
    }
}
