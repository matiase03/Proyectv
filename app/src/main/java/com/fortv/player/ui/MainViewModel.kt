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
    MOVIES("Películas"),
    SERIES("Series"),
    LIVE("TV Vivo"),
    ACCOUNT("Cuenta")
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
    val isLoadingSeriesDetails: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PrefsManager(application)
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()
    private var filterJob: Job? = null
    private var loadJob: Job? = null

    init {
        val saved = prefs.getServers()
        if (saved.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(isLoggedIn = true)
            loadAllServers(saved)
        }
    }

    fun getDefaultServer(): String = prefs.getDefaultServer()

    fun loginFirstServer(serverUrl: String, username: String, password: String) {
        val creds = XtreamCredentials(serverUrl, username, password)
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            try {
                XtreamApi.authenticate(creds)
                val list = listOf(creds)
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
        val creds = XtreamCredentials(serverUrl, username, password)
        val existing = prefs.getServers()
        if (existing.any { it.id == creds.id }) {
            _uiState.value = _uiState.value.copy(addServerError = "Ese servidor y usuario ya están agregados")
            return
        }
        _uiState.value = _uiState.value.copy(isAddingServer = true, addServerError = null)
        viewModelScope.launch {
            try {
                XtreamApi.authenticate(creds)
                val updated = existing + creds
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

    private fun loadAllServers(servers: List<XtreamCredentials>) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            val serverStates = servers.map { creds ->
                async {
                    try {
                        ConnectedServer(creds = creds, userInfo = XtreamApi.authenticate(creds))
                    } catch (e: Exception) {
                        ConnectedServer(creds = creds, error = e.message ?: "Error de conexión")
                    }
                }
            }.awaitAll()

            val activeCreds = serverStates.filter { it.error == null }.map { it.creds }
            _uiState.value = _uiState.value.copy(
                connectedServers = serverStates,
                isLoading = activeCreds.isNotEmpty()
            )
            if (activeCreds.isEmpty()) return@launch

            val vodJob = async {
                val cats = activeCreds.map { async { runCatching { XtreamApi.getVodCategories(it) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
                val movies = activeCreds.map { async { XtreamApi.getVodStreams(it) } }.awaitAll().flatten()
                val sections = withContext(Dispatchers.Default) {
                    val byCat = movies.groupBy { it.categoryKey }
                    cats.mapNotNull { cat ->
                        val list = byCat[cat.uniqueKey]?.take(15)
                        if (!list.isNullOrEmpty()) HomeSection(cat, list) else null
                    }.take(12)
                }
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    vodCategories = cats,
                    vodMovies = movies,
                    filteredVodMovies = movies,
                    homeSections = sections
                )
            }

            val seriesJob = async {
                val cats = activeCreds.map { async { runCatching { XtreamApi.getSeriesCategories(it) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
                val series = activeCreds.map { async { runCatching { XtreamApi.getSeries(it) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
                _uiState.value = _uiState.value.copy(
                    seriesCategories = cats,
                    seriesList = series,
                    filteredSeriesList = series
                )
            }

            val liveJob = async {
                val cats = activeCreds.map { async { runCatching { XtreamApi.getLiveCategories(it) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
                val channels = activeCreds.map { async { runCatching { XtreamApi.getLiveStreams(it) }.getOrDefault(emptyList()) } }.awaitAll().flatten()
                _uiState.value = _uiState.value.copy(
                    liveCategories = cats,
                    liveChannels = channels,
                    filteredLiveChannels = channels
                )
            }

            try {
                awaitAll(vodJob, seriesJob, liveJob)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Error cargando catálogo: ${e.message}"
                )
            }
            _uiState.value = _uiState.value.copy(isLoading = false)
            scheduleFilter(immediate = true)
        }
    }

    fun refresh() {
        val servers = prefs.getServers()
        if (servers.isNotEmpty()) loadAllServers(servers)
    }

    fun selectTab(tab: HomeTab) {
        _uiState.value = _uiState.value.copy(
            activeTab = tab,
            selectedCategoryKey = "ALL",
            searchQuery = ""
        )
        scheduleFilter(immediate = true)
    }

    fun setCategory(categoryKey: String) {
        _uiState.value = _uiState.value.copy(selectedCategoryKey = categoryKey)
        scheduleFilter(immediate = true)
    }

    fun setSearch(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        scheduleFilter(immediate = false)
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
                            (catKey == "ALL" || ch.categoryKey == catKey) &&
                                SearchUtils.matches(ch.searchNorm, ch.searchCompact, normQuery, compactQuery)
                        }
                    }
                    _uiState.value = _uiState.value.copy(filteredLiveChannels = res)
                }
                HomeTab.MOVIES -> {
                    val res = withContext(Dispatchers.Default) {
                        s.vodMovies.filter { m ->
                            (catKey == "ALL" || m.categoryKey == catKey) &&
                                SearchUtils.matches(m.searchNorm, m.searchCompact, normQuery, compactQuery)
                        }
                    }
                    _uiState.value = _uiState.value.copy(filteredVodMovies = res)
                }
                HomeTab.SERIES -> {
                    val res = withContext(Dispatchers.Default) {
                        s.seriesList.filter { item ->
                            (catKey == "ALL" || item.categoryKey == catKey) &&
                                SearchUtils.matches(item.searchNorm, item.searchCompact, normQuery, compactQuery)
                        }
                    }
                    _uiState.value = _uiState.value.copy(filteredSeriesList = res)
                }
                else -> Unit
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
                val details = XtreamApi.getVodInfo(movie.creds, movie.streamId)
                _uiState.value = _uiState.value.copy(
                    movieDetails = details,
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
                val details = XtreamApi.getSeriesInfo(series.creds, series.seriesId)
                _uiState.value = _uiState.value.copy(
                    seriesDetails = details,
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
        _uiState.value = MainUiState()
    }
}
