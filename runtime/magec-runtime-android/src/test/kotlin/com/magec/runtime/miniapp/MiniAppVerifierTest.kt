package com.magec.runtime.miniapp

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

/**
 * Tests del verificador de mini-apps.
 *
 * Genera un par de claves ECDSA P-256 real en el test y firma/verifica
 * paquetes reales — sin mocks ni claves hardcodeadas.
 */
class MiniAppVerifierTest {

    private lateinit var verifier: MiniAppVerifier
    private lateinit var keyPair: KeyPair
    private lateinit var publicKeyPem: String

    private val packageBytes = "PK\u0003\u0004 fake zip payload".toByteArray()

    @BeforeEach
    fun setup() {
        verifier = MiniAppVerifier()

        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        keyPair = generator.generateKeyPair()

        publicKeyPem = buildString {
            append("-----BEGIN PUBLIC KEY-----\n")
            append(Base64.getEncoder().encodeToString(keyPair.public.encoded))
            append("\n-----END PUBLIC KEY-----")
        }
    }

    private fun sign(bytes: ByteArray): String {
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(keyPair.private)
        signer.update(bytes)
        return Base64.getEncoder().encodeToString(signer.sign())
    }

    @Test
    fun `calculate hash is stable sha256 hex`() {
        val hash = verifier.calculateHash(packageBytes)

        assertTrue(hash.matches(Regex("^[0-9a-f]{64}$")))
        assertTrue(verifier.verifyHash(packageBytes, hash))
    }

    @Test
    fun `verify hash accepts sha256 prefix and uppercase`() {
        val hash = verifier.calculateHash(packageBytes)

        assertTrue(verifier.verifyHash(packageBytes, "sha256:${hash.uppercase()}"))
    }

    @Test
    fun `verify hash rejects tampered package`() {
        val hash = verifier.calculateHash(packageBytes)
        val tampered = (String(packageBytes) + "x").toByteArray()

        assertFalse(verifier.verifyHash(tampered, hash))
    }

    @Test
    fun `verify hash rejects wrong expected hash`() {
        assertFalse(verifier.verifyHash(packageBytes, "0".repeat(64)))
    }

    @Test
    fun `verify signature accepts valid signature`() {
        val signature = sign(packageBytes)

        assertTrue(verifier.verifySignature(packageBytes, signature, publicKeyPem))
    }

    @Test
    fun `verify signature rejects tampered package`() {
        val signature = sign(packageBytes)
        val tampered = (String(packageBytes) + "x").toByteArray()

        assertFalse(verifier.verifySignature(tampered, signature, publicKeyPem))
    }

    @Test
    fun `verify signature rejects signature from another key`() {
        val otherGenerator = KeyPairGenerator.getInstance("EC")
        otherGenerator.initialize(ECGenParameterSpec("secp256r1"))
        val otherKey = otherGenerator.generateKeyPair()

        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(otherKey.private)
        signer.update(packageBytes)
        val foreignSignature = Base64.getEncoder().encodeToString(signer.sign())

        assertFalse(verifier.verifySignature(packageBytes, foreignSignature, publicKeyPem))
    }

    @Test
    fun `verify signature rejects malformed pem`() {
        val signature = sign(packageBytes)

        assertFalse(verifier.verifySignature(packageBytes, signature, "not a pem"))
    }

    @Test
    fun `verify signature rejects malformed signature`() {
        assertFalse(verifier.verifySignature(packageBytes, "!!!not-base64!!!", publicKeyPem))
    }

    @Test
    fun `verify combines hash and signature`() {
        val hash = verifier.calculateHash(packageBytes)
        val signature = sign(packageBytes)

        assertTrue(verifier.verify(packageBytes, hash, signature, publicKeyPem))
        assertFalse(verifier.verify(packageBytes, "0".repeat(64), signature, publicKeyPem))
        assertFalse(verifier.verify(packageBytes, hash, "invalid", publicKeyPem))
    }
}
