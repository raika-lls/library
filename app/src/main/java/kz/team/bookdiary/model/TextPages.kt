package kz.team.bookdiary.model

/** Текст в UTF-8, а если это не он, то в кодировке Windows-1251. */
fun decodeText(bytes: ByteArray): String = try {
    Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
} catch (e: java.nio.charset.CharacterCodingException) {
    String(bytes, charset("windows-1251"))
}

/** Разделы, отделённые двумя пустыми строками, начинаются с новой страницы. */
fun bookPages(text: String): List<String> = text.split("\n\n\n").filter { it.isNotBlank() }
    .flatMap { splitPages(it) }.ifEmpty { listOf("Файл пустой") }

/** Делит текст на страницы примерно по size символов, не разрывая слова. */
fun splitPages(text: String, size: Int = 1200): List<String> {
    val pages = mutableListOf<String>()
    var start = 0
    while (start < text.length) {
        var end = minOf(start + size, text.length)
        if (end < text.length) {
            val space = text.lastIndexOfAny(charArrayOf(' ', '\n'), end)
            if (space > start) end = space
        }
        pages += text.substring(start, end).trim()
        start = end
    }
    return pages.ifEmpty { listOf("Файл пустой") }
}
