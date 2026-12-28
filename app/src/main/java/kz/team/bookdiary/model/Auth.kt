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
            text.isEmpty() -> "Введите никнейм или номер телефона"
            isPhone(text) ->
                if (key(text).length - 1 in 11..15) null else "Номер введён не полностью, пример: +7 701 123 45 67"
            !text.matches(Regex("[\\p{L}][\\p{L}0-9_.]{2,19}")) ->
                "Никнейм: 3–20 символов, начинается с буквы; можно буквы, цифры, _ и точку"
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
            PasswordRule("Не меньше 8 символов", password.length >= 8),
            PasswordRule("Заглавная и строчная буквы", password.any { it.isUpperCase() } && password.any { it.isLowerCase() }),
            PasswordRule("Хотя бы одна цифра", password.any { it.isDigit() }),
            PasswordRule("Спецсимвол, например ! ? # _", password.any { !it.isLetterOrDigit() && !it.isWhitespace() }),
            PasswordRule("Без пробелов", password.isNotEmpty() && password.none { it.isWhitespace() }),
            PasswordRule(
                "Не простой и не содержит ваш логин",
                password.isNotEmpty() && !containsLogin && common.none { it in lower },
            ),
        )
    }

    fun checkRegistration(login: String, password: String, repeat: String): String? =
        loginError(login)
            ?: passwordRules(password, login).firstOrNull { !it.ok }?.let { "Пароль не подходит: ${it.text.lowercase()}" }
            ?: if (password != repeat) "Пароли не совпадают" else null

    /** При входе требования не проверяются: у старых аккаунтов пароли могли быть короче. */
    fun checkLogin(login: String, password: String): String? =
        if (login.isBlank() || password.isEmpty()) "Введите логин и пароль" else null

    // Чем больше повторов, тем дольше подбирать пароль по украденному хешу
    private const val ITERATIONS = 120_000
    private const val OLD_ITERATIONS = 20_000

    /** Соль случайная, поэтому у одинаковых паролей хеши разные. Формат: повторы:соль:хеш. */
    fun hash(password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return "$ITERATIONS:${salt.hex()}:${derive(password, salt, ITERATIONS).hex()}"
    }

    /** У старых аккаунтов хеш без числа повторов. */
    fun isOutdated(stored: String): Boolean = !stored.startsWith("$ITERATIONS:")

    fun verify(password: String, stored: String): Boolean {
        val parts = stored.split(":")
        if (parts.size !in 2..3) return false
        val iterations = if (parts.size == 3) parts[0].toIntOrNull() ?: return false else OLD_ITERATIONS
        val (salt, hash) = parts.takeLast(2)
        return MessageDigest.isEqual(derive(password, salt.bytes(), iterations), hash.bytes())
    }

    private fun derive(password: String, salt: ByteArray, iterations: Int): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, 256)).encoded

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
    private fun String.bytes() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
