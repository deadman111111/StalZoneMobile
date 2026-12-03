package ru.stalzone.server.exbo

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Шифрует токен EXBO перед записью в базу (AES-256-GCM).
 * Ключ берётся из переменной окружения TOKEN_ENCRYPTION_KEY, поэтому копия базы без .env бесполезна.
 */
class TokenCipher(secret: String) {
    private val key = SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(secret.toByteArray()), "AES")
    private val random = SecureRandom()

    /** Шифрует строку; в начало результата записывается случайный вектор (12 байт). */
    fun encrypt(plain: String): ByteArray {
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return iv + cipher.doFinal(plain.toByteArray())
    }

    /**
     * Расшифровывает строку, зашифрованную [encrypt].
     * @throws javax.crypto.AEADBadTagException если ключ другой или данные повреждены
     */
    fun decrypt(data: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, data, 0, IV_BYTES))
        return String(cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES))
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
