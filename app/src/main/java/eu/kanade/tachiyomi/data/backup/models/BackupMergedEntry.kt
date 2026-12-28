package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** One entry merged into another; idea from Komikku's BackupMergedMangaReference. */
@Serializable
data class BackupMergedEntry(
    @ProtoNumber(1) val isManga: Boolean = true,
    @ProtoNumber(2) val primarySource: Long = 0,
    @ProtoNumber(3) val primaryUrl: String = "",
    @ProtoNumber(4) val source: Long = 0,
    @ProtoNumber(5) val url: String = "",
    // KMK -->
    @ProtoNumber(6) val sourceFlags: Int = 0,
    @ProtoNumber(7) val dedupeMode: Int = 0,
    // KMK <--
)
