package dev.mobileidentitylab.server

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64

/** Test-only authenticator that creates real P-256 signatures for the Yubico verifier. */
internal class SyntheticPasskeyClient private constructor(
    private val keyPair: KeyPair,
    private val credentialId: ByteArray,
    private val userHandle: ByteArray,
) {
    fun registrationResponse(
        optionsJson: String,
        rpId: String,
        origin: String,
        challengeOverride: String? = null,
    ): String {
        val options = JsonParser.parseString(optionsJson).asJsonObject
        val publicKeyOptions = options.getAsJsonObject("publicKey") ?: options
        val challenge = challengeOverride ?: publicKeyOptions.get("challenge").asString
        val clientData = clientData("webauthn.create", challenge, origin)
        val publicKey = keyPair.public as ECPublicKey
        val coseKey = cbor(
            linkedMapOf(
                1L to 2L,
                3L to -7L,
                -1L to 1L,
                -2L to fixed32(publicKey.w.affineX.toByteArray()),
                -3L to fixed32(publicKey.w.affineY.toByteArray()),
            ),
        )
        val authData = ByteArrayOutputStream().apply {
            write(MessageDigest.getInstance("SHA-256").digest(rpId.toByteArray()))
            write(0x45) // User present, user verified, attested credential data included.
            write(ByteArray(4))
            write(ByteArray(16)) // AAGUID omitted by the none-attestation test authenticator.
            write(ByteBuffer.allocate(2).putShort(credentialId.size.toShort()).array())
            write(credentialId)
            write(coseKey)
        }.toByteArray()
        val attestation = cbor(mapOf("fmt" to "none", "attStmt" to emptyMap<Any, Any>(), "authData" to authData))
        return credentialJson(clientData, "attestationObject", attestation)
    }

    fun assertionResponse(optionsJson: String, rpId: String, origin: String, tamperSignature: Boolean = false): String {
        val challenge = JsonParser.parseString(optionsJson).asJsonObject.getAsJsonObject("publicKey")
            ?.get("challenge")?.asString
            ?: JsonParser.parseString(optionsJson).asJsonObject.get("challenge").asString
        val clientData = clientData("webauthn.get", challenge, origin)
        val authData = MessageDigest.getInstance("SHA-256").digest(rpId.toByteArray()) +
            byteArrayOf(0x05) + ByteBuffer.allocate(4).putInt(1).array()
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(keyPair.private)
        signer.update(authData)
        signer.update(MessageDigest.getInstance("SHA-256").digest(clientData))
        val signature = signer.sign().also { if (tamperSignature) it[0] = (it[0].toInt() xor 1).toByte() }
        return JsonObject().apply {
            addProperty("id", encode(credentialId))
            addProperty("rawId", encode(credentialId))
            addProperty("type", "public-key")
            add("response", JsonObject().apply {
                addProperty("authenticatorData", encode(authData))
                addProperty("clientDataJSON", encode(clientData))
                addProperty("signature", encode(signature))
                addProperty("userHandle", encode(userHandle))
            })
            add("clientExtensionResults", JsonObject())
        }.toString()
    }

    private fun clientData(type: String, challenge: String, origin: String) = JsonObject().apply {
        addProperty("type", type)
        addProperty("challenge", challenge)
        addProperty("origin", origin)
        addProperty("crossOrigin", false)
    }.toString().toByteArray()

    private fun credentialJson(clientData: ByteArray, responseField: String, responseValue: ByteArray): String = JsonObject().apply {
        addProperty("id", encode(credentialId))
        addProperty("rawId", encode(credentialId))
        addProperty("type", "public-key")
        add("response", JsonObject().apply {
            addProperty("clientDataJSON", encode(clientData))
            addProperty(responseField, encode(responseValue))
        })
        add("clientExtensionResults", JsonObject())
    }.toString()

    companion object {
        fun fromRegistrationOptions(optionsJson: String): SyntheticPasskeyClient {
            val options = JsonParser.parseString(optionsJson).asJsonObject
            val publicKeyOptions = options.getAsJsonObject("publicKey") ?: options
            val userId = publicKeyOptions.getAsJsonObject("user")?.get("id")?.asString
                ?: error("Registration options are missing user data; top-level fields: ${options.keySet()}")
            val keyGenerator = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }
            return SyntheticPasskeyClient(keyGenerator.generateKeyPair(), ByteArray(32).also(java.security.SecureRandom()::nextBytes), decode(userId))
        }

        private fun fixed32(value: ByteArray): ByteArray = ByteArray(32 - value.size.coerceAtMost(32)) + value.takeLast(32).toByteArray()
        private fun encode(value: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(value)
        private fun decode(value: String) = Base64.getUrlDecoder().decode(value)

        private fun cbor(value: Any): ByteArray = ByteArrayOutputStream().apply { writeCbor(this, value) }.toByteArray()

        private fun writeCbor(output: ByteArrayOutputStream, value: Any) {
            when (value) {
                is ByteArray -> { writeLength(output, 2, value.size.toLong()); output.write(value) }
                is String -> value.toByteArray().let { writeLength(output, 3, it.size.toLong()); output.write(it) }
                is Map<*, *> -> {
                    writeLength(output, 5, value.size.toLong())
                    value.forEach { (key, item) -> writeCbor(output, key!!); writeCbor(output, item!!) }
                }
                is Number -> {
                    val number = value.toLong()
                    if (number >= 0) writeLength(output, 0, number) else writeLength(output, 1, -1L - number)
                }
                else -> error("Unsupported test CBOR value")
            }
        }

        private fun writeLength(output: ByteArrayOutputStream, major: Int, value: Long) {
            when {
                value < 24 -> output.write((major shl 5) or value.toInt())
                value < 256 -> { output.write((major shl 5) or 24); output.write(value.toInt()) }
                value < 65_536 -> { output.write((major shl 5) or 25); output.write(ByteBuffer.allocate(2).putShort(value.toShort()).array()) }
                else -> error("Test CBOR value is too large")
            }
        }
    }
}
