package eu.kanade.presentation.browse

// SY -->

/** Extensions whose site has a built-in source in this app. */
private val REDUNDANT_EXTENSIONS = setOf("eu.kanade.tachiyomi.extension.all.ehentai")

fun isRedundantExtension(pkgName: String): Boolean = pkgName in REDUNDANT_EXTENSIONS
// SY <--
