package eu.kanade.tachiyomi.data.connections.discord

/**
 * Whether the Discord SDK should be loaded on its own: the feature is on and an account is connected.
 * Signing in loads it too, since that is the user asking for it.
 */
internal fun shouldLoadDiscord(
    featureOn: Boolean,
    storedToken: String?,
    storedRefreshToken: String?,
    accounts: List<DiscordAccount>,
): Boolean = featureOn &&
    (
        !storedToken.isNullOrBlank() ||
            !storedRefreshToken.isNullOrBlank() ||
            accounts.any { it.isActive && it.token.isNotBlank() }
        )
