package com.fortv.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.fortv.player.data.*
import com.fortv.player.ui.HomeTab
import com.fortv.player.ui.MainUiState
import com.fortv.player.ui.MainViewModel

private val NetflixBg = Color(0xFF0A0A0C)
private val NetflixCard = Color(0xFF16161B)
private val NetflixRed = Color(0xFFE50914)

@Composable
private fun Modifier.tvCardFocus(shape: RoundedCornerShape = RoundedCornerShape(8.dp)): Modifier {
    var focused by remember { mutableStateOf(false) }
    return this
        .scale(if (focused) 1.04f else 1f)
        .border(
            width = if (focused) 2.5.dp else 0.dp,
            color = if (focused) Color.White else Color.Transparent,
            shape = shape
        )
        .onFocusChanged { focused = it.isFocused }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = NetflixRed,
                    background = NetflixBg,
                    surface = NetflixCard,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = NetflixBg) {
                    ForTVApp()
                }
            }
        }
    }
}

@Composable
fun ForTVApp(vm: MainViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()

    when {
        !state.isLoggedIn -> {
            LoginScreen(
                defaultServer = vm.getDefaultServer(),
                isLoading = state.isLoading,
                error = state.error,
                onLogin = { s, u, p -> vm.loginFirstServer(s, u, p) }
            )
        }
        state.selectedMovie != null -> {
            MovieDetailScreen(
                movie = state.selectedMovie!!,
                details = state.movieDetails,
                isLoading = state.isLoadingMovieDetails,
                onBack = { vm.closeMovie() }
            )
        }
        state.selectedSeries != null -> {
            SeriesDetailScreen(
                series = state.selectedSeries!!,
                details = state.seriesDetails,
                isLoading = state.isLoadingSeriesDetails,
                onBack = { vm.closeSeries() }
            )
        }
        else -> {
            HomeScreen(state = state, vm = vm)
        }
    }
}

@Composable
fun LoginScreen(
    defaultServer: String,
    isLoading: Boolean,
    error: String?,
    onLogin: (String, String, String) -> Unit
) {
    var server by remember { mutableStateOf(defaultServer) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("FORTV", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, color = NetflixRed, letterSpacing = 3.sp)
        Spacer(Modifier.height(4.dp))
        Text("Películas, Series y TV en vivo al instante", fontSize = 14.sp, color = Color.Gray)
        Spacer(Modifier.height(28.dp))

        OutlinedTextField(
            value = server,
            onValueChange = { server = it },
            label = { Text("Servidor Xtream") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = username,
            onValueChange = { username = it },
            label = { Text("Usuario") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(error, color = Color(0xFFF87171), fontSize = 13.sp)
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { onLogin(server, username, password) },
            enabled = !isLoading && server.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = NetflixRed),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Text("Entrar", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
fun HomeScreen(state: MainUiState, vm: MainViewModel) {
    val context = LocalContext.current

    Scaffold(
        containerColor = NetflixBg,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF111115)) {
                HomeTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        HomeTab.HOME -> Icons.Default.Home
                        HomeTab.MOVIES -> Icons.Default.Movie
                        HomeTab.SERIES -> Icons.Default.Tv
                        HomeTab.LIVE -> Icons.Default.LiveTv
                        HomeTab.ACCOUNT -> Icons.Default.Person
                    }
                    NavigationBarItem(
                        selected = state.activeTab == tab,
                        onClick = { vm.selectTab(tab) },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1, fontSize = 11.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.activeTab != HomeTab.ACCOUNT && state.activeTab != HomeTab.HOME) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { vm.setSearch(it) },
                    placeholder = { Text("Buscar ${state.activeTab.label.lowercase()}...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { vm.setSearch("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            if (state.isLoading && state.activeTab != HomeTab.ACCOUNT) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NetflixRed)
                }
            } else {
                when (state.activeTab) {
                    HomeTab.HOME -> NetflixHomeFeed(state = state, vm = vm)

                    HomeTab.LIVE -> {
                        Column(Modifier.padding(horizontal = 12.dp)) {
                            CategoryBar(
                                categories = state.liveCategories,
                                selectedKey = state.selectedCategoryKey,
                                onSelect = { vm.setCategory(it) }
                            )
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.filteredLiveChannels, key = { it.uniqueKey }) { ch ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .tvCardFocus(RoundedCornerShape(10.dp))
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(NetflixCard)
                                            .clickable {
                                                PlayerActivity.launch(
                                                    context,
                                                    ch.name,
                                                    XtreamApi.liveHlsUrl(ch.creds, ch.streamId),
                                                    XtreamApi.liveTsUrl(ch.creds, ch.streamId)
                                                )
                                            }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = ch.iconUrl,
                                            contentDescription = ch.name,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF23232A)),
                                            contentScale = ContentScale.Fit
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                ch.name,
                                                color = Color.White,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (state.connectedServers.size > 1) {
                                                Text(
                                                    ch.creds.hostLabel,
                                                    color = Color.Gray,
                                                    fontSize = 11.sp,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = NetflixRed)
                                    }
                                }
                            }
                        }
                    }

                    HomeTab.MOVIES -> {
                        Column(Modifier.padding(horizontal = 12.dp)) {
                            CategoryBar(
                                categories = state.vodCategories,
                                selectedKey = state.selectedCategoryKey,
                                onSelect = { vm.setCategory(it) }
                            )
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 112.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.filteredVodMovies, key = { it.uniqueKey }) { movie ->
                                    PosterCard(
                                        title = movie.name,
                                        imageUrl = movie.iconUrl,
                                        rating = movie.rating,
                                        onClick = { vm.openMovie(movie) }
                                    )
                                }
                            }
                        }
                    }

                    HomeTab.SERIES -> {
                        Column(Modifier.padding(horizontal = 12.dp)) {
                            CategoryBar(
                                categories = state.seriesCategories,
                                selectedKey = state.selectedCategoryKey,
                                onSelect = { vm.setCategory(it) }
                            )
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 112.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.filteredSeriesList, key = { it.uniqueKey }) { series ->
                                    PosterCard(
                                        title = series.name,
                                        imageUrl = series.coverUrl,
                                        rating = series.rating,
                                        onClick = { vm.openSeries(series) }
                                    )
                                }
                            }
                        }
                    }

                    HomeTab.ACCOUNT -> {
                        AccountScreen(
                            state = state,
                            onRefresh = { vm.refresh() },
                            onAddServer = { s, u, p, onDone -> vm.addServer(s, u, p, onDone) },
                            onClearAddError = { vm.clearAddServerError() },
                            onRemoveServer = { vm.removeServer(it) },
                            onLogout = { vm.logout() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NetflixHomeFeed(state: MainUiState, vm: MainViewModel) {
    val context = LocalContext.current
    val featuredMovie = remember(state.vodMovies) {
        state.vodMovies.firstOrNull { it.iconUrl.isNotBlank() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (featuredMovie != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                ) {
                    AsyncImage(
                        model = featuredMovie.iconUrl,
                        contentDescription = featuredMovie.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x33000000), Color(0x880A0A0C), NetflixBg)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Text(
                            "DESTACADO",
                            color = NetflixRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            featuredMovie.name,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    PlayerActivity.launch(
                                        context,
                                        featuredMovie.name,
                                        XtreamApi.movieUrl(featuredMovie.creds, featuredMovie.streamId, featuredMovie.extension)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                                Spacer(Modifier.width(4.dp))
                                Text("Reproducir", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { vm.openMovie(featuredMovie) }) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(6.dp))
                                Text("Más info", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        items(state.homeSections, key = { "vod_${it.category.uniqueKey}" }) { section ->
            Column {
                Text(
                    section.category.name,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(section.items, key = { it.uniqueKey }) { movie ->
                        Box(modifier = Modifier.width(120.dp)) {
                            PosterCard(
                                title = movie.name,
                                imageUrl = movie.iconUrl,
                                rating = movie.rating,
                                onClick = { vm.openMovie(movie) }
                            )
                        }
                    }
                }
            }
        }

        if (state.seriesList.isNotEmpty()) {
            item {
                Column {
                    Text(
                        "Series para maratonear",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.seriesList.take(25), key = { it.uniqueKey }) { series ->
                            Box(modifier = Modifier.width(120.dp)) {
                                PosterCard(
                                    title = series.name,
                                    imageUrl = series.coverUrl,
                                    rating = series.rating,
                                    onClick = { vm.openSeries(series) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
fun CategoryBar(
    categories: List<CategoryItem>,
    selectedKey: String,
    onSelect: (String) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 10.dp)
    ) {
        item {
            FilterChip(
                selected = selectedKey == "ALL",
                onClick = { onSelect("ALL") },
                label = { Text("Todas") }
            )
        }
        items(categories, key = { it.uniqueKey }) { cat ->
            FilterChip(
                selected = selectedKey == cat.uniqueKey,
                onClick = { onSelect(cat.uniqueKey) },
                label = { Text(cat.name, maxLines = 1) }
            )
        }
    }
}

@Composable
fun PosterCard(
    title: String,
    imageUrl: String,
    rating: String = "",
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .tvCardFocus(RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(NetflixCard)
            .clickable(onClick = onClick)
    ) {
        Box {
            AsyncImage(
                model = imageUrl,
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(Color(0xFF23232A)),
                contentScale = ContentScale.Crop
            )
            if (rating.isNotBlank() && rating != "0") {
                Text(
                    text = "★ $rating",
                    color = Color(0xFFFACC15),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xAA000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
        Text(
            text = title,
            color = Color.White,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(7.dp)
        )
    }
}

@Composable
fun MovieDetailScreen(
    movie: VodMovie,
    details: VodDetails?,
    isLoading: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val heroImage = details?.backdropUrl?.takeIf { it.isNotBlank() } ?: movie.iconUrl

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NetflixBg)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
        ) {
            AsyncImage(
                model = heroImage,
                contentDescription = movie.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(Color(0x55000000), NetflixBg))
                    )
            )
            IconButton(
                onClick = onBack,
                modifier = Modifier.padding(12.dp).align(Alignment.TopStart)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(movie.name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)

            val metaParts = listOfNotNull(
                details?.releaseDate?.takeIf { it.isNotBlank() },
                details?.duration?.takeIf { it.isNotBlank() },
                movie.rating.takeIf { it.isNotBlank() && it != "0" }?.let { "★ $it" }
            )
            if (metaParts.isNotEmpty()) {
                Text(metaParts.joinToString("  •  "), color = Color.LightGray, fontSize = 13.sp)
            }

            Button(
                onClick = {
                    PlayerActivity.launch(
                        context,
                        movie.name,
                        XtreamApi.movieUrl(movie.creds, movie.streamId, movie.extension)
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                Spacer(Modifier.width(6.dp))
                Text("Reproducir", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = NetflixRed)
            } else if (details != null) {
                if (details.plot.isNotBlank()) {
                    Text(details.plot, color = Color(0xFFD4D4D8), fontSize = 14.sp, lineHeight = 20.sp)
                }
                if (details.genre.isNotBlank()) {
                    Text("Género: ${details.genre}", color = Color.Gray, fontSize = 13.sp)
                }
                if (details.director.isNotBlank()) {
                    Text("Dirección: ${details.director}", color = Color.Gray, fontSize = 13.sp)
                }
                if (details.cast.isNotBlank()) {
                    Text("Elenco: ${details.cast}", color = Color.Gray, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
fun SeriesDetailScreen(
    series: SeriesItem,
    details: SeriesDetails?,
    isLoading: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val episodesBySeason = details?.episodesBySeason.orEmpty()
    val seasons = remember(episodesBySeason) { episodesBySeason.keys.toList() }
    var selectedSeason by remember(seasons) { mutableStateOf(seasons.firstOrNull() ?: 1) }
    val heroImage = details?.backdropUrl?.takeIf { it.isNotBlank() } ?: series.coverUrl

    Column(modifier = Modifier.fillMaxSize().background(NetflixBg)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        ) {
            AsyncImage(
                model = heroImage,
                contentDescription = series.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0x55000000), NetflixBg)))
            )
            IconButton(
                onClick = onBack,
                modifier = Modifier.padding(12.dp).align(Alignment.TopStart)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Text(
                series.name,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
            )
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            val plot = details?.plot?.takeIf { it.isNotBlank() } ?: series.plot
            if (plot.isNotBlank()) {
                Text(plot, color = Color(0xFFD4D4D8), fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NetflixRed)
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seasons) { s ->
                        FilterChip(
                            selected = selectedSeason == s,
                            onClick = { selectedSeason = s },
                            label = { Text("Temporada $s") }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                val episodes = episodesBySeason[selectedSeason].orEmpty()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(episodes, key = { it.id }) { ep ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvCardFocus(RoundedCornerShape(8.dp))
                                .clip(RoundedCornerShape(8.dp))
                                .background(NetflixCard)
                                .clickable {
                                    PlayerActivity.launch(
                                        context,
                                        "${series.name} - T${ep.season}E${ep.episodeNum}",
                                        XtreamApi.seriesUrl(series.creds, ep.id, ep.extension)
                                    )
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (ep.imageUrl.isNotBlank()) {
                                AsyncImage(
                                    model = ep.imageUrl,
                                    contentDescription = ep.title,
                                    modifier = Modifier
                                        .width(105.dp)
                                        .height(62.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFF23232A)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${ep.episodeNum}. ${ep.title}",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ep.duration.isNotBlank()) {
                                    Text(ep.duration, color = Color.Gray, fontSize = 12.sp)
                                }
                                if (ep.plot.isNotBlank()) {
                                    Text(ep.plot, color = Color.LightGray, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountScreen(
    state: MainUiState,
    onRefresh: () -> Unit,
    onAddServer: (String, String, String, () -> Unit) -> Unit,
    onClearAddError: () -> Unit,
    onRemoveServer: (String) -> Unit,
    onLogout: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Servidores y Catálogo", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(
            "Canales: ${state.liveChannels.size} · Películas: ${state.vodMovies.size} · Series: ${state.seriesList.size}",
            color = Color.LightGray,
            fontSize = 13.sp
        )

        LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.connectedServers, key = { it.creds.id }) { srv ->
                Card(colors = CardDefaults.cardColors(containerColor = NetflixCard), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(srv.creds.cleanServer, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("Usuario: ${srv.creds.username}", color = Color.LightGray, fontSize = 12.sp)
                            if (srv.userInfo != null) {
                                Text(
                                    "${srv.userInfo.status} · Conexiones: ${srv.userInfo.activeCons}/${srv.userInfo.maxConnections}",
                                    color = Color(0xFF4ADE80),
                                    fontSize = 12.sp
                                )
                            } else if (srv.error != null) {
                                Text(srv.error, color = Color(0xFFF87171), fontSize = 12.sp)
                            }
                        }
                        IconButton(onClick = { onRemoveServer(srv.creds.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Quitar servidor", tint = Color(0xFFF87171))
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                onClearAddError()
                showAddDialog = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27272A)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text("Agregar otro servidor Xtream", color = Color.White)
        }

        Button(
            onClick = onRefresh,
            colors = ButtonDefaults.buttonColors(containerColor = NetflixRed),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text("Actualizar todo el catálogo", color = Color.White)
        }

        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
            Text("Cerrar todas las sesiones", color = Color(0xFFF87171))
        }
    }

    if (showAddDialog) {
        var newServer by remember { mutableStateOf("http://") }
        var newUser by remember { mutableStateOf("") }
        var newPass by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { if (!state.isAddingServer) showAddDialog = false },
            containerColor = NetflixCard,
            title = { Text("Sumar servidor Xtream", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newServer,
                        onValueChange = { newServer = it },
                        label = { Text("Servidor (ej. http://ejemplo.com:8080)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newUser,
                        onValueChange = { newUser = it },
                        label = { Text("Usuario") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("Contraseña") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (!state.addServerError.isNullOrBlank()) {
                        Text(state.addServerError, color = Color(0xFFF87171), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !state.isAddingServer && newServer.isNotBlank() && newUser.isNotBlank() && newPass.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = NetflixRed),
                    onClick = {
                        onAddServer(newServer, newUser, newPass) {
                            showAddDialog = false
                        }
                    }
                ) {
                    Text(if (state.isAddingServer) "Conectando..." else "Agregar", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !state.isAddingServer,
                    onClick = { showAddDialog = false }
                ) {
                    Text("Cancelar", color = Color.LightGray)
                }
            }
        )
    }
}
