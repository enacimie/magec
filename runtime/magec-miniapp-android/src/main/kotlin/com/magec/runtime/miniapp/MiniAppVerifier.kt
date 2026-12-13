package com.magec.runtime.miniapp

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Verificador de paquetes de mini-apps.
 *
 * Double verification, no stubs:
 * 1. Integrity: SHA-256 of the package against the published hash.
 * 2. Authenticity: ECDSA P-256 signature of the package against the store's
 *    public key.
 *
 * Any parse/verification failure returns `false` (never throws):
 * a package that cannot be verified is not installable.
 */
class MiniAppVerifier {

    /**
     * Verifies integrity and authenticity of a package.
     *
     * @param packageBytes package content (ZIP).
     * @param expectedHash hash SHA-256 en hex (case-insensitive).
     * @param signatureBase64 ECDSA signature of the package in Base64.
     * @param publicKeyPem store public key in PEM format
     *   (X.509/SubjectPublicKeyInfo).
     */
    fun verify(
        packageBytes: ByteArray,
        expectedHash: String,
        signatureBase64: String,
        publicKeyPem: String,
    ): Boolean {
        val hashOk = verifyHash(packageBytes, expectedHash)
        val signatureOk = verifySignature(packageBytes, signatureBase64, publicKeyPem)
        return hashOk && signatureOk
    }

    /** Verifies the SHA-256 hash of the package. */
    fun verifyHash(packageBytes: ByteArray, expectedHash: String): Boolean {
        val normalizedExpected = expectedHash.trim().lowercase().removePrefix("sha256:")
        val actual = calculateHash(packageBytes)
        return constantTimeEquals(actual, normalizedExpected)
    }

    /** Computes the SHA-256 hash in hex (lowercase). */
    fun calculateHash(packageBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(packageBytes).joinToString("") { "%02x".format(it) }
    }

    /**
     * Verifies the ECDSA P-256 signature (or the curve of the public key)
     * of the package. The signature covers the package content as-is.
     */
    fun verifySignature(
        packageBytes: ByteArray,
        signatureBase64: String,
        publicKeyPem: String,
    ): Boolean {
        return try {
            val publicKey = parsePublicKey(publicKeyPem)
            val signatureBytes = Base64.getDecoder().decode(signatureBase64.trim())
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(publicKey)
            verifier.update(packageBytes)
            verifier.verify(signatureBytes)
        } catch (_: Exception) {
            false
        }
    }

    private fun parsePublicKey(pem: String): PublicKey {
        val base64 = pem
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace(Regex("\\s"), "")
        val der = Base64.getDecoder().decode(base64)
        val spec = X509EncodedKeySpec(der)
        return KeyFactory.getInstance("EC").generatePublic(spec)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var result = 0
        for (i in a.indices) {
            result = result or (a[i].code xor b[i].code)
        }
        return result == 0
    }
}
