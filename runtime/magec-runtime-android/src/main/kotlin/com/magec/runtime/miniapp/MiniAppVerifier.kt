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
 * Doble verificación, sin stubs:
 * 1. Integridad: SHA-256 del paquete contra el hash publicado.
 * 2. Autenticidad: firma ECDSA P-256 del paquete contra la clave
 *    pública del store.
 *
 * Cualquier fallo de parseo/verificación devuelve `false` (nunca lanza):
 * un paquete que no se puede verificar no es instalable.
 */
class MiniAppVerifier {

    /**
     * Verifica integridad y autenticidad de un paquete.
     *
     * @param packageBytes contenido del paquete (ZIP).
     * @param expectedHash hash SHA-256 en hex (case-insensitive).
     * @param signatureBase64 firma ECDSA del paquete en Base64.
     * @param publicKeyPem clave pública del store en formato PEM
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

    /** Verifica el hash SHA-256 del paquete. */
    fun verifyHash(packageBytes: ByteArray, expectedHash: String): Boolean {
        val normalizedExpected = expectedHash.trim().lowercase().removePrefix("sha256:")
        val actual = calculateHash(packageBytes)
        return constantTimeEquals(actual, normalizedExpected)
    }

    /** Calcula el hash SHA-256 en hex (minúsculas). */
    fun calculateHash(packageBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(packageBytes).joinToString("") { "%02x".format(it) }
    }

    /**
     * Verifica la firma ECDSA P-256 (o la curva de la clave pública)
     * del paquete. La firma es sobre el contenido del paquete tal cual.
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
