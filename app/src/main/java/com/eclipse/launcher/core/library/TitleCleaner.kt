package com.eclipse.launcher.core.library

/**
 * Turns ROM file names into readable titles:
 * "Legend of Zelda, The - Ocarina of Time (USA) (Rev 1).z64" -> "The Legend of Zelda - Ocarina of Time".
 * Region and revision tags are kept separately so they can still be shown or used for matching.
 */
object TitleCleaner {
    private val tag = Regex("""\s*[\(\[][^)\]]*[\)\]]""")
    private val regionWords = listOf("USA", "Europe", "Japan", "World", "En", "Fr", "De", "Es", "It", "Korea", "Asia", "Australia", "Brazil")

    data class Parsed(val title: String, val region: String?, val tags: List<String>)

    fun parse(fileName: String): Parsed {
        val base = fileName.substringBeforeLast('.', fileName)
        val tags = Regex("""[\(\[]([^)\]]*)[\)\]]""").findAll(base).map { it.groupValues[1].trim() }.toList()
        var title = base.replace(tag, "").replace('_', ' ').replace(Regex("\\s+"), " ").trim()
        // "Legend of Zelda, The - Ocarina" -> "The Legend of Zelda - Ocarina"
        val articles = Regex("""^(.*?), (The|A|An)(\s*-.*|:.*)?$""")
        articles.matchEntire(title)?.let { m ->
            title = "${m.groupValues[2]} ${m.groupValues[1]}${m.groupValues[3]}"
        }
        if (title.isEmpty()) title = base
        val region = tags.firstOrNull { t -> regionWords.any { t.split(',').map(String::trim).contains(it) } }
        return Parsed(title, region, tags)
    }

    /** Lower-case key for duplicate detection and search: ignores punctuation, articles and tags. */
    fun key(title: String): String = title.lowercase()
        .replace(Regex("^(the|a|an) "), "")
        .replace(Regex("[^a-z0-9]+"), " ").trim()
}
