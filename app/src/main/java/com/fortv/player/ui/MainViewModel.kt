package com.fortv.player.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fortv.player.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

    val vodCategories: List<CategoryItem> = emptyList(),
    val vodMovies: List<VodMovie> = emptyList(),
    val vodGroups: List<VodGroup> = emptyList(),

    val seriesCategories: List<CategoryItem> = emptyList(),
    val seriesList: List<SeriesItem> = emptyList(),

    val selectedMovieGroup: VodGroup? = null,
    val selectedVariant: VodMovie? = null,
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
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            val results = servers.map { creds ->
                async {
                    try {
                        val infoDef = async { XtreamApi.authenticate(creds) }
                        val liveCatsDef = async { XtreamApi.getLiveCategories(creds) }
                        val liveStreamsDef = async { XtreamApi.getLiveStreams(creds) }
                        val vodCatsDef = async { XtreamApi.getVodCategories(creds) }
                        val vodStreamsDef = async { XtreamApi.getVodStreams(creds) }
                        val seriesCatsDef = async { XtreamApi.getSeriesCategories(creds) }
                        val seriesListDef = async { XtreamApi.getSeries(creds) }

                        ServerLoadResult(
                            server = ConnectedServer(creds = creds, userInfo = infoDef.await()),
                            liveCats = liveCatsDef.await(),
                            liveStreams = liveStreamsDef.await(),
                            vodCats = vodCatsDef.await(),
                            vodStreams = vodStreamsDef.await(),
                            seriesCats = seriesCatsDef.await(),
                            seriesList = seriesListDef.await()
                        )
                    } catch (e: Exception) {
                        ServerLoadResult(
                            server = ConnectedServer(creds = creds, error = e.message ?: "Error de conexión")
                        )
                    }
                }
            }.awaitAll()

            val allVod = results.flatMap { it.vodStreams }
            val grouped = withContext(Dispatchers.Default) {
                CatalogUtils.groupMovies(allVod)
            }

            _uiState.value = _uiState.value.copy(
                isLoading = false,
                connectedServers = results.map { it.server },
                liveCategories = results.flatMap { it.liveCats },
                liveChannels = results.flatMap { it.liveStreams },
                vodCategories = results.flatMap { it.vodCats },
                vodMovies = allVod,
                vodGroups = grouped,
                seriesCategories = results.flatMap { it.seriesCats },
                seriesList = results.flatMap { it.seriesList }
            )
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
    }

    fun setCategory(categoryKey: String) {
        _uiState.value = _uiState.value.copy(selectedCategoryKey = categoryKey)
    }

    fun setSearch(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun openMovieGroup(group: VodGroup) {
        val firstVariant = group.variants.firstOrNull() ?: return
        _uiState.value = _uiState.value.copy(
            selectedMovieGroup = group,
            selectedVariant = firstVariant,
            movieDetails = null,
            isLoadingMovieDetails = true
        )
        fetchMovieDetails(firstVariant)
    }

    fun selectMovieVariant(variant: VodMovie) {
        _uiState.value = _uiState.value.copy(
            selectedVariant = variant,
            isLoadingMovieDetails = true
        )
        fetchMovieDetails(variant)
    }

    private fun fetchMovieDetails(movie: VodMovie) {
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
        _uiState.value = _uiState.value.copy(
            selectedMovieGroup = null,
            selectedVariant = null,
            movieDetails = null
        )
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
        prefs.clear()
        _uiState.value = MainUiState()
    }

    private data class ServerLoadResult(
        val server: ConnectedServer,
        val liveCats: List<CategoryItem> = emptyList(),
        val liveStreams: List<LiveChannel> = emptyList(),
        val vodCats: List<CategoryItem> = emptyList(),
        val vodStreams: List<VodMovie> = emptyList(),
        val seriesCats: List<CategoryItem> = emptyList(),
        val seriesList: List<SeriesItem> = emptyList()
    )
}
