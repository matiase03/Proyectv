package com.fortv.player.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fortv.player.data.*
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
    val credentials: XtreamCredentials? = null,
    val userInfo: UserInfo? = null,
    val activeTab: HomeTab = HomeTab.HOME,
    val searchQuery: String = "",
    val selectedCategoryId: String = "ALL",

    val liveCategories: List<CategoryItem> = emptyList(),
    val liveChannels: List<LiveChannel> = emptyList(),

    val vodCategories: List<CategoryItem> = emptyList(),
    val vodMovies: List<VodMovie> = emptyList(),

    val seriesCategories: List<CategoryItem> = emptyList(),
    val seriesList: List<SeriesItem> = emptyList(),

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

    init {
        val saved = prefs.getCredentials()
        if (saved != null) {
            login(saved.serverUrl, saved.username, saved.password)
        }
    }

    fun getDefaultServer(): String = prefs.getLastServer()

    fun login(serverUrl: String, username: String, password: String) {
        val creds = XtreamCredentials(serverUrl, username, password)
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            try {
                val userInfo = XtreamApi.authenticate(creds)
                prefs.saveCredentials(creds)
                _uiState.value = _uiState.value.copy(
                    isLoggedIn = true,
                    credentials = creds,
                    userInfo = userInfo,
                    error = null
                )
                loadAllContent(creds)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message ?: "Error al conectar con el servidor"
                )
            }
        }
    }

    private fun loadAllContent(creds: XtreamCredentials) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                val liveCatsDef = async { XtreamApi.getLiveCategories(creds) }
                val liveStreamsDef = async { XtreamApi.getLiveStreams(creds) }
                val vodCatsDef = async { XtreamApi.getVodCategories(creds) }
                val vodStreamsDef = async { XtreamApi.getVodStreams(creds) }
                val seriesCatsDef = async { XtreamApi.getSeriesCategories(creds) }
                val seriesListDef = async { XtreamApi.getSeries(creds) }

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    liveCategories = liveCatsDef.await(),
                    liveChannels = liveStreamsDef.await(),
                    vodCategories = vodCatsDef.await(),
                    vodMovies = vodStreamsDef.await(),
                    seriesCategories = seriesCatsDef.await(),
                    seriesList = seriesListDef.await()
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Error cargando catálogo: ${e.message}"
                )
            }
        }
    }

    fun refresh() {
        _uiState.value.credentials?.let { loadAllContent(it) }
    }

    fun selectTab(tab: HomeTab) {
        _uiState.value = _uiState.value.copy(
            activeTab = tab,
            selectedCategoryId = "ALL",
            searchQuery = ""
        )
    }

    fun setCategory(categoryId: String) {
        _uiState.value = _uiState.value.copy(selectedCategoryId = categoryId)
    }

    fun setSearch(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun openMovie(movie: VodMovie) {
        val creds = _uiState.value.credentials ?: return
        _uiState.value = _uiState.value.copy(
            selectedMovie = movie,
            movieDetails = null,
            isLoadingMovieDetails = true
        )
        viewModelScope.launch {
            try {
                val details = XtreamApi.getVodInfo(creds, movie.streamId)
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
        val creds = _uiState.value.credentials ?: return
        _uiState.value = _uiState.value.copy(
            selectedSeries = series,
            seriesDetails = null,
            isLoadingSeriesDetails = true
        )
        viewModelScope.launch {
            try {
                val details = XtreamApi.getSeriesInfo(creds, series.seriesId)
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
}
