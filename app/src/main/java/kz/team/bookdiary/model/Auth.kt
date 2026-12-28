package kz.team.bookdiary.model

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Регистрация и вход: пароль не хранится, хранится только соль и хеш. */
object Auth {
    data class PasswordRule(val text: String, val ok: Boolean)

    private val common = listOf("password", "qwerty", "123456", "111111", "parol", "пароль")

    /** Номер телефона приводим к виду +7XXXXXXXXXX, никнейм — к нижнему регистру. */
    fun key(login: String): String {
        val text = login.trim()
        if (!isPhone(text)) return text.lowercase()
        val digits = text.filter { it.isDigit() }
        return if (digits.length == 11 && digits.startsWith("8") && !text.startsWith("+")) "+7" + digits.drop(1)
        else "+$digits"
    }

    fun isPhone(login: String) =
        login.any { it.isDigit() } && login.all { it.isDigit() || it in "+ ()-" }

    fun loginError(login: String): String? {
        val text = login.trim()
        return when {
            text.isEmpty() -> "Никнейм немесе телефон нөмірін енгізіңіз"
            isPhone(text) ->
                if (key(text).length - 1 in 11..15) null else "Нөмір толық емес, мысалы: +7 701 123 45 67"
            !text.matches(Regex("[\\p{L}][\\p{L}0-9_.]{2,19}")) ->
                "Никнейм: 3–20 таңба, әріптен басталады; әріп, сан, _ және нүкте болады"
            else -> null
        }
    }

    /** Требования к паролю: экран показывает их списком и отмечает выполненные. */
    fun passwordRules(password: String, login: String): List<PasswordRule> {
        val lower = password.lowercase()
        val name = login.trim().lowercase()
        val digits = name.filter { it.isDigit() }
        val containsLogin = (name.length >= 3 && name in lower) || (isPhone(name) && digits.takeLast(7) in lower)
        return listOf(
            PasswordRule("Кемінде 8 таңба", password.length >= 8),
            PasswordRule("Бас әріп пен кіші әріп", password.any { it.isUpperCase() } && password.any { it.isLowerCase() }),
            PasswordRule("Кемінде бір сан", password.any { it.isDigit() }),
            PasswordRule("Арнайы таңба, мысалы ! ? # _", password.any { !it.isLetterOrDigit() && !it.isWhitespace() }),
            PasswordRule("Бос орынсыз", password.isNotEmpty() && password.none { it.isWhitespace() }),
            PasswordRule(
                "Оңай емес және логиніңіз жоқ",
                password.isNotEmpty() && !containsLogin && common.none { it in lower },
            ),
        )
    }

    fun checkRegistration(login: String, password: String, repeat: String): String? =
        loginError(login)
            ?: passwordRules(password, login).firstOrNull { !it.ok }?.let { "Құпиясөз жарамайды: ${it.text.lowercase()}" }
            ?: if (password != repeat) "Құпиясөздер сәйкес емес" else null

    /** При входе требования не проверяются: у старых аккаунтов пароли могли быть короче. */
    fun checkLogin(login: String, password: String): String? =
        if (login.isBlank() || password.isEmpty()) "Логин мен құпиясөзді енгізіңіз" else null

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
