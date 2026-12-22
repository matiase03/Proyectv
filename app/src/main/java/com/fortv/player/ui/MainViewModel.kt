package com.fortv.player.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fortv.player.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HomeTab(val label: String) {
    HOME("Inicio"),
    SEARCH("Buscar"),
    MOVIES("Películas"),
    SERIES("Series"),
    ANIME("Anime"),
    FAVORITES("Favoritos"),
    LIVE("TV Vivo"),
    ACCOUNT("Cuenta")
}

enum class SortOrder(val label: String) {
    RECENT("Recientes"),
    POPULAR("Populares"),
    AZ("A → Z"),
    ORIGINAL("Original")
}

data class HomeSection(
    val category: CategoryItem,
    val items: List<VodMovie>
)

data class MainUiState(
    val isLoggedIn: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val addServerError: String? = null,
    val isAddingServer: Boolean = false,
    val connectedServers: List<ConnectedServer> = emptyList(),
    val activeTab: HomeTab = HomeTab.HOME,
    val searchQuery: String = "",
    val selectedCategoryKey: String = "ALL",
    val sortOrder: SortOrder = SortOrder.RECENT,

    val liveCategories: List<CategoryItem> = emptyList(),
    val liveChannels: List<LiveChannel> = emptyList(),
    val filteredLiveChannels: List<LiveChannel> = emptyList(),

    val vodCategories: List<CategoryItem> = emptyList(),
    val vodMovies: List<VodMovie> = emptyList(),
    val filteredVodMovies: List<VodMovie> = emptyList(),
    val homeSections: List<HomeSection> = emptyList(),

    val seriesCategories: List<CategoryItem> = emptyList(),
    val seriesList: List<SeriesItem> = emptyList(),
    val filteredSeriesList: List<SeriesItem> = emptyList(),

    val selectedMovie: VodMovie? = null,
    val movieDetails: VodDetails? = null,
    val isLoadingMovieDetails: Boolean = false,

    val selectedSeries: SeriesItem? = null,
    val seriesDetails: SeriesDetails? = null,
    val isLoadingSeriesDetails: Boolean = false,
    val heroTmdb: TmdbEnrichment? = null,
    val trendingMovies: List<VodMovie> = emptyList(),
    val trendingSeries: List<SeriesItem> = emptyList(),
    val popularActors: List<TmdbApi.TmdbActor> = emptyList(),
    val favoriteKeys: Set<String> = emptySet(),
    val watchHistory: List<WatchHistoryItem> = emptyList(),
    val globalSearchMovies: List<VodMovie> = emptyList(),
    val globalSearchSeries: List<SeriesItem> = emptyList(),
    val isSearchingGlobal: Boolean = false,
    val isLoadingMore: Boolean = false,
    val searchFilter: String = "ALL"
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PrefsManager(application)
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()
    private var filterJob: Job? = null
    private var globalSearchJob: Job? = null
    private var loadJob: Job? = null
    private val movieCategoryPages = HashMap<String, Int>()
    private val seriesCategoryPages = HashMap<String, Int>()
    private val exhaustedMovieCats = HashSet<String>()
    private val exhaustedSeriesCats = HashSet<String>()
    private var loadMoreJob: Job? = null

    init {
        _uiState.value = _uiState.value.copy(
            favoriteKeys = prefs.getFavorites(),
            watchHistory = prefs.getWatchHistory()
        )
        if (prefs.isAddonsOnlyMode()) {
            _uiState.value = _uiState.value.copy(isLoggedIn = true)
            loadTmdbOnlyCatalog()
        } else {
            val saved = prefs.getServers()
            if (saved.isNotEmpty()) {
                _uiState.value = _uiState.value.copy(isLoggedIn = true)
                bootWithCache(saved)
            }
        }
    }

    fun getDefaultServer(): String = prefs.getDefaultServer()

    fun enterAddonsOnlyMode() {
        prefs.setAddonsOnlyMode(true)
        prefs.setLoggedOutExplicit(false)
        prefs.clearServersOnly()
        CatalogCache.clear(getApplication())
        _uiState.value = _uiState.value.copy(isLoggedIn = true, error = null)
        loadTmdbOnlyCatalog()
    }

    fun loadTmdbOnlyCatalog() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val (mCats, movies) = TmdbApi.fetchTmdbCatalogMovies()
                val (sCats, series) = TmdbApi.fetchTmdbCatalogSeries()
                val actors = TmdbApi.fetchPopularActors()
                val trendingM = movies.filter { it.tmdbRank != Int.MAX_VALUE }.sortedBy { it.tmdbRank }.take(15)
                val trendingS = series.filter { it.tmdbRank != Int.MAX_VALUE }.sortedBy { it.tmdbRank }.take(15)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    vodCategories = mCats,
                    vodMovies = movies,
                    trendingMovies = trendingM,
                    seriesCategories = sCats,
                    seriesList = series,
                    trendingSeries = trendingS,
                    popularActors = actors,
                    homeSections = buildHomeSections(mCats, movies),
                    error = if (movies.isEmpty()) "No se pudo cargar TMDB (verificá TMDB_CODE)." else null
                )
                scheduleFilter(immediate = true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Error cargando catálogo TMDB: ${e.message}"
                )
            }
        }
    }

    private suspend fun authenticateSmart(serverUrl: String, username: String, password: String): XtreamCredentials {
        val trimmed = serverUrl.trim().trimEnd('/')
        val normalized = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val initial = XtreamCredentials(normalized, username.trim(), password)
        return try {
            XtreamApi.authenticate(initial)
            initial
        } catch (e: Exception) {
            val msg = (e.message ?: "").lowercase()
            val isTlsError = e is javax.net.ssl.SSLException ||
                msg.contains("tls") || msg.contains("ssl") || msg.contains("handshake")
            if (isTlsError && normalized.startsWith("https://", true)) {
                val httpCreds = initial.copy(serverUrl = "http://" + normalized.substring(8))
                XtreamApi.authenticate(httpCreds)
                httpCreds
            } else {
                throw e
            }
        }
    }

    fun loginFirstServer(serverUrl: String, username: String, password: String) {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            try {
                val resolvedCreds = authenticateSmart(serverUrl, username, password)
                prefs.setAddonsOnlyMode(false)
                prefs.setLoggedOutExplicit(false)
                val list = listOf(resolvedCreds)
                prefs.saveServers(list)
                _uiState.value = _uiState.value.copy(isLoggedIn = true, error = null)
                loadAllServers(list)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message ?: "Error al conectar con el servidor"
                )
            }
        }
    }

    fun addServer(serverUrl: String, username: String, password: String, onSuccess: () -> Unit) {
        val existing = prefs.getServers()
        _uiState.value = _uiState.value.copy(isAddingServer = true, addServerError = null)
        viewModelScope.launch {
            try {
                val resolvedCreds = authenticateSmart(serverUrl, username, password)
                if (existing.any { it.id == resolvedCreds.id }) {
                    _uiState.value = _uiState.value.copy(
                        isAddingServer = false,
                        addServerError = "Ese servidor y usuario ya están agregados"
                    )
                    return@launch
                }
                prefs.setAddonsOnlyMode(false)
                prefs.setLoggedOutExplicit(false)
                val updated = existing + resolvedCreds
                prefs.saveServers(updated)
                _uiState.value = _uiState.value.copy(isAddingServer = false, addServerError = null)
                onSuccess()
                loadAllServers(updated)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isAddingServer = false,
                    addServerError = e.message ?: "No se pudo conectar al servidor"
                )
            }
        }
    }

    fun clearAddServerError() {
        _uiState.value = _uiState.value.copy(addServerError = null)
    }

    fun removeServer(serverId: String) {
        val updated = prefs.getServers().filterNot { it.id == serverId }
        if (updated.isEmpty()) {
            logout()
        } else {
            prefs.saveServers(updated)
            loadAllServers(updated)
        }
    }

    private fun buildHomeSections(cats: List<CategoryItem>, movies: List<VodMovie>): List<HomeSection> {
        val byCat = HashMap<String, MutableList<VodMovie>>()
        for (m in movies) {
            for (ck in m.allCategoryKeys) {
                byCat.getOrPut(ck) { ArrayList() }.add(m)
            }
        }
        return cats.mapNotNull { cat ->
            val list = byCat[cat.id]?.sortedByDescending { it.added }?.take(15)
            if (!list.isNullOrEmpty()) HomeSection(cat, list) else null
        }.take(12)
    }

    private fun bootWithCache(servers: List<XtreamCredentials>) {
        viewModelScope.launch {
            val cached = CatalogCache.load(getApplication(), servers)
            if (cached != null && cached.vodMovies.isNotEmpty() && cached.seriesList.isNotEmpty()) {
                val sections = withContext(Dispatchers.Default) {
                    buildHomeSections(cached.vodCategories, cached.vodMovies)
                }
                val trendingMov = cached.vodMovies.filter { it.tmdbRank < Int.MAX_VALUE }.sortedBy { it.tmdbRank }.take(25)
                val trendingSer = cached.seriesList.filter { it.tmdbRank < Int.MAX_VALUE }.sortedBy { it.tmdbRank }.take(25)
                _uiState.value = _uiState.value.copy(
                    isLoggedIn = true,
                    isLoading = false,
                    connectedServers = servers.map { ConnectedServer(creds = it) },
                    vodCategories = cached.vodCategories,
                    vodMovies = cached.vodMovies,
                    filteredVodMovies = cached.vodMovies,
                    homeSections = sections,
                    trendingMovies = trendingMov,
                    seriesCategories = cached.seriesCategories,
                    seriesList = cached.seriesList,
                    filteredSeriesList = cached.seriesList,
                    trendingSeries = trendingSer,
                    liveCategories = cached.liveCategories,
                    liveChannels = cached.liveChannels,
                    filteredLiveChannels = cached.liveChannels
                )
                launch {
                    val tmdbMov = async { runCatching { TmdbApi.fetchTrendingMovieMap() }.getOrDefault(emptyMap()) }
                    val tmdbSer = async { runCatching { TmdbApi.fetchTrendingSeriesMap() }.getOrDefault(emptyMap()) }
                    val actors = async { runCatching { TmdbApi.fetchPopularActors() }.getOrDefault(emptyList()) }
                    val mMap = tmdbMov.await()
                    val sMap = tmdbSer.await()
                    val actList = actors.await()
                    val cur = _uiState.value
                    val updMovies = if (mMap.isNotEmpty()) {
                        withContext(Dispatchers.Default) {
                            cur.vodMovies.map { m ->
                                val hit = mMap[CategoryNormalizer.tmdbMatchKey(m.name)]
                                if (hit != null) m.copy(tmdbRank = hit.rank, tmdbRating = hit.rating, tmdbRatingValue = hit.ratingValue, iconUrl = m.iconUrl.ifBlank { hit.posterUrl })
                                else m.copy(tmdbRank = Int.MAX_VALUE)
                            }
                        }
                    } else cur.vodMovies
                    val updSeries = if (sMap.isNotEmpty()) {
                        withContext(Dispatchers.Default) {
                            cur.seriesList.map { s ->
                                val hit = sMap[CategoryNormalizer.tmdbMatchKey(s.name)]
                                if (hit != null) s.copy(tmdbRank = hit.rank, tmdbRating = hit.rating, tmdbRatingValue = hit.ratingValue, coverUrl = s.coverUrl.ifBlank { hit.posterUrl })
                                else s.copy(tmdbRank = Int.MAX_VALUE)
                            }
                        }
                    } else cur.seriesList
                    _uiState.value = _uiState.value.copy(
                        vodMovies = updMovies,
                        trendingMovies = updMovies.filter { it.tmdbRank < Int.MAX_VALUE }.sortedBy { it.tmdbRank }.take(25),
                        seriesList = updSeries,
                        trendingSeries = updSeries.filter { it.tmdbRank < Int.MAX_VALUE }.sortedBy { it.tmdbRank }.take(25),
                        popularActors = actList.ifEmpty { cur.popularActors }
                    )
                    scheduleFilter(immediate = true)
                }
                val ageMs = System.currentTimeMillis() - cached.timestampMs
                if (ageMs > 6 * 3600 * 1000L) {
                    loadAllServers(servers, silent = true)
                }
            } else {
                loadAllServers(servers, silent = false)
            }
        }
    }

    private fun loadAllServers(servers: List<XtreamCredentials>, silent: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = !silent, error = null)

            val serverStates = servers.map { creds ->
                async {
                    try {
                        val t0 = System.currentTimeMillis()
                        val info = XtreamApi.authenticate(creds)
                        val lat = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                        ConnectedServer(creds = creds, userInfo = info, latencyMs = lat)
                    } catch (e: Exception) {
                        ConnectedServer(creds = creds, error = e.message ?: "Error de conexión")
                    }
                }
            }.awaitAll()

            val serverScore = serverStates.associate { st ->
                val active = st.userInfo?.activeCons?.toIntOrNull() ?: 0
                val maxC = st.userInfo?.maxConnections?.toIntOrNull() ?: 1
                val penalty = if (active >= maxC) 100_000L else 0L
                st.creds.id to (st.latencyMs + penalty)
            }
            val activeCreds = serverStates.filter { it.error == null }.map { it.creds }
            val firstErr = serverStates.firstNotNullOfOrNull { it.error }
            _uiState.value = _uiState.value.copy(
                connectedServers = serverStates,
                isLoading = !silent && activeCreds.isNotEmpty(),
                error = if (!silent && activeCreds.isEmpty()) (firstErr ?: "No se pudo conectar al servidor") else null
            )
            if (activeCreds.isEmpty()) return@launch

            fun mergeAndSortCategories(rawCats: List<CategoryItem>): Pair<List<CategoryItem>, Map<String, String>> {
                val rawToMerged = HashMap<String, String>(rawCats.size * 2)
                val mergedByKey = LinkedHashMap<String, CategoryItem>()
                for (c in rawCats) {
                    val cleanName = CategoryNormalizer.cleanDisplayName(c.name)
                    val mKey = CategoryNormalizer.mergedKey(cleanName)
                    rawToMerged[c.uniqueKey] = mKey
                    if (!mergedByKey.containsKey(mKey)) {
                        mergedByKey[mKey] = CategoryItem(id = mKey, name = cleanName, serverId = "merged")
                    }
                }
                val sorted = mergedByKey.values.sortedWith(
                    compareBy<CategoryItem> { CategoryNormalizer.sortPriority(it.name).first }
                        .thenBy { CategoryNormalizer.sortPriority(it.name).second }
                )
                return sorted to rawToMerged
            }

            val tmdbMoviesDef = async { runCatching { TmdbApi.fetchTrendingMovieMap() }.getOrDefault(emptyMap()) }
            val tmdbSeriesDef = async { runCatching { TmdbApi.fetchTrendingSeriesMap() }.getOrDefault(emptyMap()) }
            val actorsDef = async { runCatching { TmdbApi.fetchPopularActors() }.getOrDefault(emptyList()) }

            val tmdbCatalogJob = async {
                val (mCats, movies) = TmdbApi.fetchTmdbCatalogMovies()
                val (sCats, series) = TmdbApi.fetchTmdbCatalogSeries()
                val actors = actorsDef.await()
                val trendingM = movies.filter { it.tmdbRank != Int.MAX_VALUE }.sortedBy { it.tmdbRank }.take(15)
                val trendingS = series.filter { it.tmdbRank != Int.MAX_VALUE }.sortedBy { it.tmdbRank }.take(15)
                _uiState.value = _uiState.value.copy(
                    vodCategories = mCats,
                    vodMovies = movies,
                    filteredVodMovies = movies,
                    trendingMovies = trendingM,
                    homeSections = buildHomeSections(mCats, movies),
                    seriesCategories = sCats,
                    seriesList = series,
                    filteredSeriesList = series,
                    trendingSeries = trendingS,
                    popularActors = actors
                )
            }

            val liveJob = async {
                val rawCats = activeCreds.map { async { runCatching { XtreamApi.getLiveCategories(it) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
                val rawChannels = activeCreds.map { async { runCatching { XtreamApi.getLiveStreams(it) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
                val (cats, channels) = withContext(Dispatchers.Default) {
                    val (mergedCats, keyMap) = mergeAndSortCategories(rawCats)
                    val mappedChannels = rawChannels.map { ch ->
                        val mKey = keyMap[ch.categoryKey] ?: ch.categoryKey
                        ch.copy(mergedCategoryKey = mKey)
                    }
                    mergedCats to mappedChannels
                }
                _uiState.value = _uiState.value.copy(
                    liveCategories = cats,
                    liveChannels = channels,
                    filteredLiveChannels = channels
                )
            }

            try {
                awaitAll(tmdbCatalogJob, liveJob)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Error cargando catálogo: ${e.message}"
                )
            }
            _uiState.value = _uiState.value.copy(isLoading = false)
            scheduleFilter(immediate = true)
            val snap = _uiState.value
            if (snap.vodMovies.isNotEmpty() || snap.seriesList.isNotEmpty()) {
                CatalogCache.save(
                    getApplication(),
                    snap.vodCategories, snap.vodMovies,
                    snap.seriesCategories, snap.seriesList,
                    snap.liveCategories, snap.liveChannels
                )
            }
        }
    }

    fun loadMoreMovies() {
        val state = _uiState.value
        if (state.isLoadingMore || state.searchQuery.isNotBlank() || loadMoreJob?.isActive == true) return
        val catId = if (state.selectedCategoryKey == "ALL") {
            "tmdb_pop"
        } else {
            state.selectedCategoryKey.substringAfter("_", "")
        }
        if (catId.isBlank() || catId in exhaustedMovieCats) return
        val nextPage = (movieCategoryPages[catId] ?: 1) + 1
        if (nextPage > 20) {
            exhaustedMovieCats.add(catId)
            return
        }
        loadMoreJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingMore = true)
            val fetched = TmdbApi.fetchMovieCategoryPage(catId, nextPage)
            movieCategoryPages[catId] = nextPage
            if (fetched.isEmpty()) {
                exhaustedMovieCats.add(catId)
                _uiState.value = _uiState.value.copy(isLoadingMore = false)
                return@launch
            }
            val current = _uiState.value.vodMovies
            val byId = LinkedHashMap<Int, VodMovie>(current.size + fetched.size)
            for (m in current) byId[m.streamId] = m
            for (m in fetched) {
                val existing = byId[m.streamId]
                if (existing != null) {
                    byId[m.streamId] = existing.copy(allCategoryKeys = existing.allCategoryKeys + m.allCategoryKeys)
                } else {
                    byId[m.streamId] = m
                }
            }
            val merged = byId.values.toList()
            _uiState.value = _uiState.value.copy(vodMovies = merged, isLoadingMore = false)
            scheduleFilter(immediate = true)
        }
    }

    fun loadMoreSeries() {
        val state = _uiState.value
        if (state.isLoadingMore || state.searchQuery.isNotBlank() || loadMoreJob?.isActive == true) return
        val catId = if (state.selectedCategoryKey == "ALL") {
            if (state.activeTab == HomeTab.ANIME) "tmdb_anime_pop" else "tmdb_tv_pop"
        } else {
            state.selectedCategoryKey.substringAfter("_", "")
        }
        if (catId.isBlank() || catId in exhaustedSeriesCats) return
        val nextPage = (seriesCategoryPages[catId] ?: 1) + 1
        if (nextPage > 20) {
            exhaustedSeriesCats.add(catId)
            return
        }
        loadMoreJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingMore = true)
            val fetched = TmdbApi.fetchSeriesCategoryPage(catId, nextPage)
            seriesCategoryPages[catId] = nextPage
            if (fetched.isEmpty()) {
                exhaustedSeriesCats.add(catId)
                _uiState.value = _uiState.value.copy(isLoadingMore = false)
                return@launch
            }
            val current = _uiState.value.seriesList
            val byId = LinkedHashMap<Int, SeriesItem>(current.size + fetched.size)
            for (s in current) byId[s.seriesId] = s
            for (s in fetched) {
                val existing = byId[s.seriesId]
                if (existing != null) {
                    byId[s.seriesId] = existing.copy(allCategoryKeys = existing.allCategoryKeys + s.allCategoryKeys)
                } else {
                    byId[s.seriesId] = s
                }
            }
            val merged = byId.values.toList()
            _uiState.value = _uiState.value.copy(seriesList = merged, isLoadingMore = false)
            scheduleFilter(immediate = true)
        }
    }

    fun refresh() {
        if (prefs.isAddonsOnlyMode()) {
            loadTmdbOnlyCatalog()
            return
        }
        val servers = prefs.getServers()
        if (servers.isNotEmpty()) loadAllServers(servers)
    }

    fun selectTab(tab: HomeTab, categoryKey: String = "ALL") {
        _uiState.value = _uiState.value.copy(
            activeTab = tab,
            selectedCategoryKey = categoryKey,
            searchQuery = ""
        )
        scheduleFilter(immediate = true)
    }

    fun toggleFavorite(key: String) {
        val updated = prefs.toggleFavorite(key)
        _uiState.value = _uiState.value.copy(favoriteKeys = updated)
    }

    fun refreshWatchHistory() {
        _uiState.value = _uiState.value.copy(
            watchHistory = prefs.getWatchHistory(),
            favoriteKeys = prefs.getFavorites()
        )
    }

    fun setCategory(categoryKey: String) {
        _uiState.value = _uiState.value.copy(selectedCategoryKey = categoryKey)
        scheduleFilter(immediate = true)
    }

    fun setSortOrder(order: SortOrder) {
        _uiState.value = _uiState.value.copy(sortOrder = order)
        scheduleFilter(immediate = true)
    }

    fun setSearchFilter(filter: String) {
        _uiState.value = _uiState.value.copy(searchFilter = filter)
    }

    fun setSearch(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        scheduleFilter(immediate = false)
        if (_uiState.value.activeTab == HomeTab.SEARCH) {
            runGlobalSearch(query)
        }
    }

    private fun runGlobalSearch(rawQuery: String) {
        globalSearchJob?.cancel()
        val q = rawQuery.trim()
        if (q.length < 2) {
            _uiState.value = _uiState.value.copy(
                globalSearchMovies = emptyList(),
                globalSearchSeries = emptyList(),
                isSearchingGlobal = false
            )
            return
        }
        val norm = SearchUtils.normalize(q)
        val compact = norm.replace(" ", "")
        val s = _uiState.value
        val localMovies = s.vodMovies.filter { it.searchNorm.contains(norm) || it.searchCompact.contains(compact) }.take(30)
        val localSeries = s.seriesList.filter { it.searchNorm.contains(norm) || it.searchCompact.contains(compact) }.take(30)
        _uiState.value = _uiState.value.copy(
            globalSearchMovies = localMovies,
            globalSearchSeries = localSeries,
            isSearchingGlobal = TmdbApi.isEnabled
        )
        if (!TmdbApi.isEnabled) return
        globalSearchJob = viewModelScope.launch {
            delay(320)
            val (tmdbM, tmdbS) = TmdbApi.searchMulti(q)
            val seenM = localMovies.map { it.searchNorm }.toMutableSet()
            val mergedM = localMovies + tmdbM.filter { seenM.add(it.searchNorm) }
            val seenS = localSeries.map { it.searchNorm }.toMutableSet()
            val mergedS = localSeries + tmdbS.filter { seenS.add(it.searchNorm) }
            _uiState.value = _uiState.value.copy(
                globalSearchMovies = mergedM,
                globalSearchSeries = mergedS,
                isSearchingGlobal = false
            )
        }
    }

    private fun scheduleFilter(immediate: Boolean) {
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            if (!immediate) delay(150)
            val s = _uiState.value
            val catKey = s.selectedCategoryKey
            val normQuery = SearchUtils.normalize(s.searchQuery)
            val compactQuery = normQuery.replace(" ", "")

            when (s.activeTab) {
                HomeTab.LIVE -> {
                    val res = withContext(Dispatchers.Default) {
                        s.liveChannels.filter { ch ->
                            (catKey == "ALL" || ch.effectiveCategoryKey == catKey) &&
                                SearchUtils.matches(ch.searchNorm, ch.searchCompact, normQuery, compactQuery)
                        }
                    }
                    _uiState.value = _uiState.value.copy(filteredLiveChannels = res)
                }
                HomeTab.MOVIES -> {
                    val order = s.sortOrder
                    val res = withContext(Dispatchers.Default) {
                        val filtered = s.vodMovies.filter { m ->
                            (catKey == "ALL" || m.effectiveCategoryKey == catKey || catKey in m.allCategoryKeys) &&
                                SearchUtils.matches(m.searchNorm, m.searchCompact, normQuery, compactQuery)
                        }
                        when (order) {
                            SortOrder.RECENT -> filtered.sortedByDescending { it.added }
                            SortOrder.POPULAR -> filtered.sortedWith(compareBy<VodMovie> { it.tmdbRank }.thenByDescending { it.tmdbRatingValue }.thenByDescending { it.ratingValue })
                            SortOrder.AZ -> filtered.sortedBy { it.searchNorm }
                            SortOrder.ORIGINAL -> filtered
                        }
                    }
                    _uiState.value = _uiState.value.copy(filteredVodMovies = res)
                }
                HomeTab.SERIES -> {
                    val order = s.sortOrder
                    val animeKeys = s.seriesCategories
                        .filter { it.uniqueKey.contains("anime", ignoreCase = true) || it.name.contains("anime", ignoreCase = true) }
                        .map { it.uniqueKey }
                        .toSet()
                    val res = withContext(Dispatchers.Default) {
                        val filtered = s.seriesList.filter { item ->
                            val isAnimeItem = item.effectiveCategoryKey in animeKeys ||
                                item.allCategoryKeys.any { it in animeKeys || it.contains("tmdb_anime_", ignoreCase = true) }
                            val matchesTab = if (catKey == "ALL") !isAnimeItem else (item.effectiveCategoryKey == catKey || catKey in item.allCategoryKeys)
                            matchesTab && SearchUtils.matches(item.searchNorm, item.searchCompact, normQuery, compactQuery)
                        }
                        when (order) {
                            SortOrder.RECENT -> filtered.sortedByDescending { it.lastModified }
                            SortOrder.POPULAR -> filtered.sortedWith(compareBy<SeriesItem> { it.tmdbRank }.thenByDescending { it.tmdbRatingValue }.thenByDescending { it.ratingValue })
                            SortOrder.AZ -> filtered.sortedBy { it.searchNorm }
                            SortOrder.ORIGINAL -> filtered
                        }
                    }
                    _uiState.value = _uiState.value.copy(filteredSeriesList = res)
                }
                HomeTab.ANIME -> {
                    val order = s.sortOrder
                    val animeKeys = s.seriesCategories
                        .filter { it.uniqueKey.contains("anime", ignoreCase = true) || it.name.contains("anime", ignoreCase = true) }
                        .map { it.uniqueKey }
                        .toSet()
                    val res = withContext(Dispatchers.Default) {
                        val filtered = s.seriesList.filter { item ->
                            val isAnimeItem = item.effectiveCategoryKey in animeKeys ||
                                item.allCategoryKeys.any { it in animeKeys || it.contains("tmdb_anime_", ignoreCase = true) }
                            isAnimeItem &&
                                (catKey == "ALL" || item.effectiveCategoryKey == catKey || catKey in item.allCategoryKeys) &&
                                SearchUtils.matches(item.searchNorm, item.searchCompact, normQuery, compactQuery)
                        }
                        when (order) {
                            SortOrder.RECENT -> filtered.sortedByDescending { it.lastModified }
                            SortOrder.POPULAR -> filtered.sortedWith(compareBy<SeriesItem> { it.tmdbRank }.thenByDescending { it.tmdbRatingValue }.thenByDescending { it.ratingValue })
                            SortOrder.AZ -> filtered.sortedBy { it.searchNorm }
                            SortOrder.ORIGINAL -> filtered
                        }
                    }
                    _uiState.value = _uiState.value.copy(filteredSeriesList = res)
                }
                else -> Unit
            }
        }
    }

    fun loadHeroTmdb(movie: VodMovie) {
        if (!TmdbApi.isEnabled) return
        viewModelScope.launch {
            val tmdb = runCatching { TmdbApi.enrichMovie(movie.name) }.getOrNull()
            if (tmdb != null) {
                _uiState.value = _uiState.value.copy(heroTmdb = tmdb)
            }
        }
    }

    fun openMovie(movie: VodMovie) {
        _uiState.value = _uiState.value.copy(
            selectedMovie = movie,
            movieDetails = null,
            isLoadingMovieDetails = true
        )
        viewModelScope.launch {
            try {
                val iptvDeferred = async { if (movie.creds.cleanServer == "addons://local") VodDetails() else runCatching { XtreamApi.getVodInfo(movie.creds, movie.streamId) }.getOrDefault(VodDetails()) }
                val tmdbDeferred = async {
                    runCatching {
                        if (movie.creds.cleanServer == "addons://local" && movie.streamId > 0) {
                            TmdbApi.enrichMovieById(movie.streamId) ?: TmdbApi.enrichMovie(movie.name)
                        } else {
                            TmdbApi.enrichMovie(movie.name)
                        }
                    }.getOrNull()
                }
                val iptv = iptvDeferred.await()
                val tmdb = tmdbDeferred.await()
                val merged = if (tmdb != null) {
                    VodDetails(
                        plot = tmdb.overview.ifBlank { iptv.plot },
                        genre = tmdb.genres.ifBlank { iptv.genre },
                        releaseDate = tmdb.year.ifBlank { iptv.releaseDate },
                        duration = tmdb.runtime.ifBlank { iptv.duration },
                        director = tmdb.director.ifBlank { iptv.director },
                        cast = tmdb.cast.ifBlank { iptv.cast },
                        backdropUrl = tmdb.backdropUrl.ifBlank { iptv.backdropUrl },
                        logoUrl = tmdb.logoUrl,
                        trailerUrl = tmdb.trailerUrl,
                        tmdbRating = tmdb.rating,
                        imdbId = tmdb.imdbId
                    )
                } else iptv
                _uiState.value = _uiState.value.copy(
                    movieDetails = merged,
                    isLoadingMovieDetails = false
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(
                    movieDetails = VodDetails(),
                    isLoadingMovieDetails = false
                )
            }
        }
    }

    fun closeMovie() {
        _uiState.value = _uiState.value.copy(selectedMovie = null, movieDetails = null)
    }

    fun openSeries(series: SeriesItem) {
        _uiState.value = _uiState.value.copy(
            selectedSeries = series,
            seriesDetails = null,
            isLoadingSeriesDetails = true
        )
        viewModelScope.launch {
            try {
                if (series.creds.cleanServer == "addons://local") {
                    val tmdbSeries = TmdbApi.fetchTmdbSeriesDetails(series.seriesId)
                    _uiState.value = _uiState.value.copy(seriesDetails = tmdbSeries, isLoadingSeriesDetails = false)
                    return@launch
                }
                val iptvDeferred = async { XtreamApi.getSeriesInfo(series.creds, series.seriesId) }
                val tmdbDeferred = async {
                    runCatching {
                        if (series.creds.cleanServer == "addons://local" && series.seriesId > 0) {
                            TmdbApi.enrichSeriesById(series.seriesId) ?: TmdbApi.enrichSeries(series.name, series.releaseDate)
                        } else {
                            TmdbApi.enrichSeries(series.name, series.releaseDate)
                        }
                    }.getOrNull()
                }
                val iptv = iptvDeferred.await()
                val tmdb = tmdbDeferred.await()
                val merged = if (tmdb != null) {
                    iptv.copy(
                        backdropUrl = tmdb.backdropUrl.ifBlank { iptv.backdropUrl },
                        plot = tmdb.overview.ifBlank { iptv.plot },
                        genre = tmdb.genres.ifBlank { iptv.genre },
                        cast = tmdb.cast.ifBlank { iptv.cast },
                        logoUrl = tmdb.logoUrl,
                        trailerUrl = tmdb.trailerUrl,
                        tmdbRating = tmdb.rating,
                        imdbId = tmdb.imdbId
                    )
                } else iptv
                _uiState.value = _uiState.value.copy(
                    seriesDetails = merged,
                    isLoadingSeriesDetails = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoadingSeriesDetails = false,
                    error = "No se pudieron cargar los episodios: ${e.message}"
                )
            }
        }
    }

    fun closeSeries() {
        _uiState.value = _uiState.value.copy(selectedSeries = null, seriesDetails = null)
    }

    fun logout() {
        loadJob?.cancel()
        filterJob?.cancel()
        prefs.clear()
        CatalogCache.clear(getApplication())
        _uiState.value = MainUiState()
    }
}
