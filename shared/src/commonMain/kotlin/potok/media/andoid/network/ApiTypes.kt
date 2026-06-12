package potok.media.andoid.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class WatchedEpisode(
    val season: Int,
    val number: Int
)

@Serializable
data class WatchProgress(
    val completed: Int = 0,
    val aired: Int = 0,
    val percentage: Double = 0.0,
    val lastEpisodeTitle: String? = null,
    val lastSeason: Int? = null,
    val lastEpisode: Int? = null,
    val nextEpisodeTitle: String? = null,
    val nextSeason: Int? = null,
    val nextEpisode: Int? = null,
    val watchedEpisodes: List<WatchedEpisode> = emptyList()
) {
    val effectivePercentage: Double
        get() = if (percentage > 0.0) percentage
        else if (aired > 0) (completed.toDouble() / aired.toDouble()) * 100.0
        else 0.0
}

@Serializable
data class MediaCard(
    val id: Int,
    val title: String,
    val originalTitle: String? = null,
    val englishTitle: String? = null,
    val subtitle: String? = null,
    val badgeText: String? = null,
    val posterSrc: String? = null,
    val backdropSrc: String? = null,
    val logoSrc: String? = null,
    val studioLogoSrc: String? = null,
    val mediaType: String, // "movie" or "tv"
    val overview: String? = null,
    val genres: String? = null,
    val ageRating: String? = null,
    val tmdbRating: Double? = null,
    val imdbRating: Double? = null,
    val kpRating: Double? = null,
    val numberOfSeasons: Int? = null,
    val kpId: String? = null,
    val imdbId: String? = null,
    val airDateTime: String? = null,
    val cast: List<CastMember>? = null,
    val progress: WatchProgress? = null,
    val isInWatchlist: Boolean? = null,
    val isFavorite: Boolean? = null,
    val nextEpisodeNumber: Int? = null,
    val nextEpisodeSeason: Int? = null
)

@Serializable
data class CastMember(
    val name: String? = null,
    @SerialName("Name")
    val nameCapitalized: String? = null,
    val character: String? = null,
    @SerialName("Character")
    val characterCapitalized: String? = null,
    val role: String? = null,
    val profileSrc: String? = null,
    @SerialName("ProfileSrc")
    val profileSrcCapitalized: String? = null,
    val imageSrc: String? = null
)

@Serializable
data class HeroItem(
    val id: Int,
    val card: MediaCard,
    val backdropSrc: String? = null
)

@Serializable
data class HomeRow(
    val id: String,
    val title: String,
    val items: List<MediaCard> = emptyList()
)

@Serializable
data class HomeResponse(
    val hero: List<HeroItem> = emptyList(),
    val rows: List<HomeRow> = emptyList()
)

@Serializable
data class TvEpisode(
    val id: Int = 0,
    val name: String = "",
    val overview: String? = null,
    val episodeNumber: Int = 0,
    val seasonNumber: Int = 0,
    val airDate: String? = null,
    val stillPath: String? = null,
    val still_path: String? = null
)

@Serializable
data class TvSeason(
    val id: Int,
    val name: String,
    val seasonNumber: Int,
    val episodes: List<TvEpisode> = emptyList()
)

@Serializable
data class StreamTag(
    val kind: String,
    val value: String
)

@Serializable
data class StreamUIItem(
    val id: String,
    val title: String,
    val tracker: String? = null,
    val sizeBytes: Long? = null,
    val sizeLabel: String? = null,
    val seeders: Int? = null,
    val leechers: Int? = null,
    val publishDate: String? = null,
    val tags: List<StreamTag> = emptyList(),
    val url: String? = null,
    val magnet: String? = null,
    val hash: String? = null,
    val rawJson: String? = null
)

@Serializable
data class PotokUser(
    val id: String? = null,
    val username: String,
    val syncStrategy: String,
    val traktAccessToken: String? = null
)

@Serializable
data class TraktProfile(
    val avatarUrl: String? = null,
    val name: String? = null,
    val username: String,
    val isVip: Boolean = false,
    val moviesWatched: Int,
    val episodesWatched: Int,
    val totalWatchMinutes: Int,
    val ratingsCount: Int
)

@Serializable
data class DeviceCodeResponse(
    val device_code: String,
    val user_code: String,
    val verification_url: String,
    val expires_in: Int,
    val interval: Int
)

@Serializable
data class AuthRequest(
    val username: String,
    val password: String? = null
)

@Serializable
data class AuthResponse(
    val token: String,
    val user: PotokUser
)

@Serializable
data class UserListEntry(
    val tmdbId: String,
    val mediaType: String,
    val addedAt: String? = null
)

@Serializable
data class UserHistoryEntry(
    val tmdbId: String,
    val mediaType: String,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val progressSeconds: Int,
    val durationSeconds: Int,
    val lastWatchedAt: String? = null
)

@Serializable
data class BatchDetailsRequest(
    val items: List<BatchItem>
)

@Serializable
data class BatchItem(
    val tmdbId: Int,
    val mediaType: String
)
