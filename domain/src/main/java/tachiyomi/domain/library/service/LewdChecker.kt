package tachiyomi.domain.library.service

/**
 * Guesses whether a library entry is adult content from its tags and its source's name. Adapted from
 * TachiyomiSY's LewdMangaChecker (via Komikku/Anikku); it works on plain values so manga, novels and anime
 * share it.
 */
object LewdChecker {

    fun isLewd(sourceName: String?, genres: List<String>?): Boolean {
        return (sourceName != null && isHentaiSource(sourceName)) || genres.orEmpty().any(::isHentaiTag)
    }

    private fun isHentaiTag(tag: String): Boolean {
        // "Young Adult" is an age group and "Adult Cast" is about the characters' age: neither is adult content.
        val checked = NOT_LEWD.fold(tag) { rest, phrase -> rest.replace(phrase, "", ignoreCase = true) }
        return HENTAI_TAGS.any { checked.contains(it, ignoreCase = true) }
    }

    private fun isHentaiSource(source: String): Boolean {
        return HENTAI_SOURCES.any { source.contains(it, ignoreCase = true) }
    }

    private val NOT_LEWD = listOf("young adult", "young-adult", "adult cast")

    private val HENTAI_TAGS = listOf(
        "hentai",
        "adult",
        "smut",
        "lewd",
        "nsfw",
        "erotica",
        "pornographic",
        "mature",
        "18+",
    )

    private val HENTAI_SOURCES = listOf(
        "allporncomic",
        "hentai cafe",
        "hentai2read",
        "hentaifox",
        "hentainexus",
        "manhwahentai.me",
        "milftoon",
        "myhentaicomics",
        "myhentaigallery",
        "ninehentai",
        "pururin",
        "simply hentai",
        "tsumino",
        "8muses",
        "hbrowse",
        "nhentai",
        "erofus",
        "luscious",
        "doujins",
        "multporn",
        "vcp",
        "vmp",
        "hentai",
    )
}
