package potok.media.andoid.player

import kotlinx.serialization.Serializable

@Serializable
data class SyncHistoryEntry(
    val tmdbId: String = "",
    val mediaType: String = "",
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val progressSeconds: Long = 0,
    val durationSeconds: Long = 0
)
