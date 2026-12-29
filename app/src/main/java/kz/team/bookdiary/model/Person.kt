package kz.team.bookdiary.model

/**
 * Локальный или загруженный профиль. Номер телефона другим не показывается.
 * Нөмірмен тіркелген адамға сервер «id-…» түріндегі кілт береді, ол никнейм емес.
 */
data class Person(val id: String, val data: AppData) {
    val nick: String? = id.takeUnless { Auth.isPhone(it) || '-' in it }
    val name: String = data.displayName ?: nick ?: "Оқырман"

    /** По нику и имени ищем по части слова, по номеру — только по полному номеру. */
    fun matches(query: String): Boolean {
        val text = query.trim().removePrefix("@")
        if (text.isEmpty()) return false
        if (Auth.isPhone(text)) return Auth.key(text) == id
        return nick?.contains(text, ignoreCase = true) == true || data.displayName?.contains(text, ignoreCase = true) == true
    }
}
