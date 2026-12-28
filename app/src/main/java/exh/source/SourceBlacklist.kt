package exh.source

/** The extension whose sources the built-in E-Hentai sources replace (Komikku's BlacklistedSources). */
private const val EHENTAI_EXTENSION = "eu.kanade.tachiyomi.extension.all.ehentai"

/** Its sources are left out only while the blacklist is on and a built-in source can take its place. */
fun isBlacklistedExtension(pkgName: String, blacklistOn: Boolean, builtInOn: Boolean): Boolean =
    blacklistOn && builtInOn && pkgName == EHENTAI_EXTENSION
