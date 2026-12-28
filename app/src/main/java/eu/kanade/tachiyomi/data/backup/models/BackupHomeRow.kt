package eu.kanade.tachiyomi.data.backup.models

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/** One row of the Home page that the user added, moved or hid. */
@Serializable
data class BackupHomeRow(
    @ProtoNumber(1) val type: String = "",
    @ProtoNumber(2) val source: Long = 0,
    @ProtoNumber(3) val savedSearch: BackupSavedSearch? = null,
    @ProtoNumber(4) val person: String = "",
    /** -1 for a row the user never placed. */
    @ProtoNumber(5) val position: Long = -1,
    @ProtoNumber(6) val hidden: Boolean = false,
)
