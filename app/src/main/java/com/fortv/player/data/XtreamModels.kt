package com.fortv.player.data

data class XtreamCredentials(
    val serverUrl: String,
    val username: String,
    val password: String
) {
    val cleanServer: String
        get() = serverUrl.trim().trimEnd('/')
}

data class UserInfo(
    val username: String,
    val status: String,
    val expDate: String,
    val maxConnections: String,
    val activeCons: String
)

data class CategoryItem(
    val id: String,
    val name: String
)

data class LiveChannel(
    val streamId: Int,
    val name: String,
    val iconUrl: String,
    val categoryId: String
)

data class VodMovie(
    val streamId: Int,
    val name: String,
    val iconUrl: String,
    val categoryId: String,
    val rating: String,
    val extension: String
)

data class VodDetails(
    val plot: String = "",
    val genre: String = "",
    val releaseDate: String = "",
    val duration: String = "",
    val director: String = "",
    val cast: String = "",
    val backdropUrl: String = ""
)

data class SeriesItem(
    val seriesId: Int,
    val name: String,
    val coverUrl: String,
    val categoryId: String,
    val rating: String,
    val plot: String,
    val genre: String = "",
    val releaseDate: String = ""
)

data class SeriesDetails(
    val backdropUrl: String = "",
    val plot: String = "",
    val genre: String = "",
    val cast: String = "",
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
