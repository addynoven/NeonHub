package mihon.core.archive

/**
 * Passwords offered to libarchive when reading. The app sets [provider] at startup.
 * libarchive tries each one, and ignores them for archives that are not encrypted.
 */
object ArchivePassphrases {
    @Volatile
    var provider: () -> List<ByteArray> = { emptyList() }
}
