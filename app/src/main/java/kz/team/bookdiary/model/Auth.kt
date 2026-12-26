package kz.team.bookdiary.model

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Регистрация и вход: пароль не хранится, хранится только соль и хеш. */
object Auth {
    /** Возвращает текст ошибки или null, если всё в порядке. */
    fun check(name: String, password: String, repeat: String? = null): String? = when {
        name.trim().length < 3 -> "Имя должно быть не короче 3 символов"
        password.length < 6 -> "Пароль должен быть не короче 6 символов"
        repeat != null && repeat != password -> "Пароли не совпадают"
        else -> null
    }

    fun key(name: String) = name.trim().lowercase()

    fun hash(password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return "${salt.hex()}:${derive(password, salt).hex()}"
    }

    fun verify(password: String, stored: String): Boolean {
        val (salt, hash) = stored.split(":").takeIf { it.size == 2 } ?: return false
        return MessageDigest.isEqual(derive(password, salt.bytes()), hash.bytes())
    }

    private fun derive(password: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, 20_000, 256)).encoded

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
    private fun String.bytes() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
