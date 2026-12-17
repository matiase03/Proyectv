package com.fortv.player.data

import java.net.URI

data class XtreamCredentials(
    val serverUrl: String,
    val username: String,
    val password: String
) {
    val cleanServer: String
        get() = serverUrl.trim().trimEnd('/')

    val id: String
        get() = "${cleanServer.lowercase()}|${username.trim()}"

    val hostLabel: String
        get() = try {
            URI(cleanServer).host ?: cleanServer
        } catch (_: Exception) {
            cleanServer
        }
}

data class UserInfo(
    val username: String,
    val status: String,
    val expDate: String,
    val maxConnections: String,
    val activeCons: String
)

data class ConnectedServer(
    val creds: XtreamCredentials,
    val userInfo: UserInfo? = null,
    val error: String? = null,
    val latencyMs: Long = 9999L
)

data class CategoryItem(
    val id: String,
    val name: String,
    val serverId: String
) {
    val uniqueKey: String get() = if (serverId == "merged") id else "${serverId}_$id"
}

data class LiveChannel(
    val streamId: Int,
    val name: String,
    val iconUrl: String,
    val categoryId: String,
    val creds: XtreamCredentials,
    val searchNorm: String = "",
    val searchCompact: String = "",
    val mergedCategoryKey: String = ""
) {
    val categoryKey: String get() = "${creds.id}_$categoryId"
    val effectiveCategoryKey: String get() = mergedCategoryKey.ifEmpty { categoryKey }
    val uniqueKey: String get() = "${creds.id}_$streamId"
}

data class VodMovie(
    val streamId: Int,
    val name: String,
    val iconUrl: String,
    val categoryId: String,
    val rating: String,
    val extension: String,
    val creds: XtreamCredentials,
    val added: Long = 0L,
    val ratingValue: Double = 0.0,
    val searchNorm: String = "",
    val searchCompact: String = "",
    val mergedCategoryKey: String = "",
    val allCategoryKeys: Set<String> = emptySet(),
    val altSources: List<VodMovie> = emptyList(),
    val tmdbRank: Int = Int.MAX_VALUE,
    val tmdbRating: String = "",
    val tmdbRatingValue: Double = 0.0
) {
    val categoryKey: String get() = "${creds.id}_$categoryId"
    val effectiveCategoryKey: String get() = mergedCategoryKey.ifEmpty { categoryKey }
    val uniqueKey: String get() = "${creds.id}_$streamId"
}

data class VodDetails(
    val plot: String = "",
    val genre: String = "",
    val releaseDate: String = "",
    val duration: String = "",
    val director: String = "",
    val cast: String = "",
    val backdropUrl: String = "",
    val logoUrl: String = "",
    val trailerUrl: String = "",
    val tmdbRating: String = "",
    val imdbId: String = ""
)

data class SeriesItem(
    val seriesId: Int,
    val name: String,
    val coverUrl: String,
    val categoryId: String,
    val rating: String,
    val plot: String,
    val genre: String = "",
    val releaseDate: String = "",
    val creds: XtreamCredentials,
    val lastModified: Long = 0L,
    val ratingValue: Double = 0.0,
    val searchNorm: String = "",
    val searchCompact: String = "",
    val mergedCategoryKey: String = "",
    val allCategoryKeys: Set<String> = emptySet(),
    val altSources: List<SeriesItem> = emptyList(),
    val tmdbRank: Int = Int.MAX_VALUE,
    val tmdbRating: String = "",
    val tmdbRatingValue: Double = 0.0
) {
    val categoryKey: String get() = "${creds.id}_$categoryId"
    val effectiveCategoryKey: String get() = mergedCategoryKey.ifEmpty { categoryKey }
    val uniqueKey: String get() = "${creds.id}_$seriesId"
}

data class SeriesDetails(
    val backdropUrl: String = "",
    val plot: String = "",
    val genre: String = "",
    val cast: String = "",
    val logoUrl: String = "",
    val trailerUrl: String = "",
    val tmdbRating: String = "",
    val imdbId: String = "",
    val episodesBySeason: Map<Int, List<EpisodeItem>> = emptyMap()
)

data class EpisodeItem(
    val id: String,
    val episodeNum: Int,
    val title: String,
    val season: Int,
    val extension: String,
    val duration: String,
    val imageUrl: String = "",
    val plot: String = ""
)

data class WatchHistoryItem(
    val key: String,
    val title: String,
    val url: String,
    val imageUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long
)
