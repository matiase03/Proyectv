package com.fortv.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.fortv.player.data.*
import com.fortv.player.ui.HomeTab
import com.fortv.player.ui.MainUiState
import com.fortv.player.ui.MainViewModel

private val NetflixBg = Color(0xFF09090D)
private val NetflixCard = Color(0xFF14131A)
private val NetflixRed = Color(0xFFE11D48)
private val RoseGold = Color(0xFFE5B8B7)

@Composable
private fun Modifier.tvFocusBox(
    shape: RoundedCornerShape = RoundedCornerShape(8.dp),
    focusedBg: Color? = null,
    scaleOnFocus: Float = 1.04f
): Modifier {
    var focused by remember { mutableStateOf(false) }
    val base = if (focused && focusedBg != null) this.background(focusedBg, shape) else this
    return base
        .scale(if (focused) scaleOnFocus else 1f)
        .border(
            width = if (focused) 2.5.dp else 0.dp,
            color = if (focused) Color.White else Color.Transparent,
            shape = shape
        )
        .onFocusChanged { focused = it.isFocused }
}

@Composable
private fun TvActionButton(
    text: String,
    icon: ImageVector? = null,
    containerColor: Color = NetflixRed,
    contentColor: Color = Color.White,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .scale(if (focused) 1.04f else 1f)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) containerColor.copy(alpha = 0.9f) else containerColor)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) Color.White else Color(0x33FFFFFF),
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = contentColor, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
    }
}

@Composable
private fun TvChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused && selected -> NetflixRed
        focused -> Color(0xFF32323D)
        selected -> NetflixRed
        else -> NetflixCard
    }
    Box(
        modifier = Modifier
            .scale(if (focused) 1.05f else 1f)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) Color.White else Color(0x33FFFFFF),
                shape = RoundedCornerShape(20.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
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

    BackHandler(
        enabled = state.isLoggedIn && (
            state.selectedMovie != null ||
            state.selectedSeries != null ||
            state.activeTab != HomeTab.HOME
        )
    ) {
        when {
            state.selectedMovie != null -> vm.closeMovie()
            state.selectedSeries != null -> vm.closeSeries()
            state.activeTab != HomeTab.HOME -> vm.selectTab(HomeTab.HOME)
        }
    }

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

private fun parseXtreamUrlInput(raw: String): Triple<String, String?, String?> {
    val trimmed = raw.trim()
    if (!trimmed.contains("username=", ignoreCase = true) || !trimmed.contains("password=", ignoreCase = true)) {
        return Triple(raw, null, null)
    }
    return try {
        val normalized = if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val uri = android.net.Uri.parse(normalized)
        val scheme = uri.scheme ?: "http"
        val host = uri.host
        val port = uri.port
        val user = uri.getQueryParameter("username")
        val pass = uri.getQueryParameter("password")
        if (!host.isNullOrBlank() && !user.isNullOrBlank() && !pass.isNullOrBlank()) {
            val baseServer = if (port != -1) "$scheme://$host:$port" else "$scheme://$host"
            Triple(baseServer, user, pass)
        } else {
            Triple(raw, null, null)
        }
    } catch (_: Exception) {
        Triple(raw, null, null)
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
        Image(
            painter = painterResource(id = R.drawable.sabri_avatar),
            contentDescription = "Sabri",
            modifier = Modifier.size(104.dp).clip(CircleShape).border(2.dp, Brush.linearGradient(listOf(NetflixRed, RoseGold)), CircleShape),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(14.dp))
        Text("SABRI PLAYER", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = NetflixRed, letterSpacing = 2.sp)
        Spacer(Modifier.height(4.dp))
        Text("Películas, Series y TV en vivo al instante", fontSize = 14.sp, color = Color.Gray)
        Spacer(Modifier.height(24.dp))

        Column(modifier = Modifier.widthIn(max = 460.dp)) {
            OutlinedTextField(
                value = server,
                onValueChange = { input ->
                    val (parsedServer, parsedUser, parsedPass) = parseXtreamUrlInput(input)
                    server = parsedServer
                    if (parsedUser != null) username = parsedUser
                    if (parsedPass != null) password = parsedPass
                },
                label = { Text("Servidor Xtream (o link completo)") },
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
            if (isLoading) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NetflixRed)
                }
            } else {
                TvActionButton(
                    text = "Entrar",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        if (server.isNotBlank() && username.isNotBlank() && password.isNotBlank()) {
                            onLogin(server, username, password)
                        }
                    }
                )
            }
        }
    }
}

private fun tabIcon(tab: HomeTab): ImageVector = when (tab) {
    HomeTab.HOME -> Icons.Default.Home
    HomeTab.MOVIES -> Icons.Default.Movie
    HomeTab.SERIES -> Icons.Default.Tv
    HomeTab.LIVE -> Icons.Default.LiveTv
    HomeTab.ACCOUNT -> Icons.Default.Person
}

@Composable
fun TvSidebarMenu(
    activeTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit
) {
    Column(
        modifier = Modifier
            .width(185.dp)
            .fillMaxHeight()
            .background(Color(0xFF101014))
            .padding(vertical = 20.dp, horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.sabri_avatar),
                contentDescription = "Sabri",
                modifier = Modifier.size(38.dp).clip(CircleShape).border(1.5.dp, RoseGold, CircleShape),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "SABRI PLAYER",
                color = NetflixRed,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
        }
        Spacer(Modifier.height(8.dp))

        HomeTab.entries.forEach { tab ->
            var focused by remember { mutableStateOf(false) }
            val selected = activeTab == tab
            val bg = when {
                focused -> NetflixRed
                selected -> Color(0xFF23232D)
                else -> Color.Transparent
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .scale(if (focused) 1.04f else 1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .border(
                                                width = when { focused -> 2.5.dp; selected -> 1.dp; else -> 0.dp },

