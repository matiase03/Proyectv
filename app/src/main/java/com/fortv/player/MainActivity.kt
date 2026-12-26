package com.fortv.player

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import androidx.annotation.OptIn
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.animation.fadeIn
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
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
import com.fortv.player.ui.SortOrder
import com.fortv.player.ui.MainViewModel

private val NegroProfundo = Color(0xFF07050B)
private val NegroViolaceo = Color(0xFF140C1E)
private val VioletaOscuro = Color(0xFF2E104E)
private val GlassSurface = Color(0x5C1B1129)
private val GlassSurfaceStrong = Color(0xCC120B1D)
private val GlassBorder = Color(0x26FFFFFF)
private val GlassGoldBorder = Color(0x66E6BD70)
private val VioletaPrincipal = Color(0xFF8125C9)
private val VioletaNeon = Color(0xFFB94AFF)
private val MagentaNavidad = Color(0xFFE04BBD)
private val RojoNavideno = Color(0xFFA91F38)
private val DoradoCalido = Color(0xFFE6BD70)
private val BlancoNieve = Color(0xFFF5F1FA)

private val NetflixBg = NegroProfundo
private val NetflixCard = NegroViolaceo
private val NetflixRed = VioletaPrincipal
private val RoseGold = DoradoCalido

@Composable
private fun Modifier.tvFocusBox(
    shape: RoundedCornerShape = RoundedCornerShape(12.dp),
    focusedBg: Color? = null,
    scaleOnFocus: Float = 1.05f
): Modifier {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) scaleOnFocus else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "tvFocusScale"
    )
    val base = if (focused && focusedBg != null) this.background(focusedBg, shape) else this
    return base
        .scale(scale)
        .border(
            width = if (focused) 2.5.dp else 0.dp,
            color = if (focused) VioletaNeon else Color.Transparent,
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
            .scale(if (focused) 1.06f else 1f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) containerColor.copy(alpha = 0.98f) else containerColor)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) DoradoCalido else Color(0x55B94AFF),
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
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
    val bgBrush = when {
        focused && selected -> Brush.horizontalGradient(listOf(VioletaNeon, VioletaPrincipal))
        selected -> Brush.horizontalGradient(listOf(VioletaPrincipal.copy(alpha = 0.92f), VioletaOscuro.copy(alpha = 0.95f)))
        focused -> Brush.horizontalGradient(listOf(Color(0xBB2C1B44), Color(0xBB1E132E)))
        else -> Brush.horizontalGradient(listOf(GlassSurface, Color(0x44120B1C)))
    }
    val borderColor = when {
        focused -> DoradoCalido
        selected -> VioletaNeon.copy(alpha = 0.65f)
        else -> GlassBorder
    }
    Box(
        modifier = Modifier
            .scale(if (focused) 1.07f else 1f)
            .clip(RoundedCornerShape(999.dp))
            .background(bgBrush)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(999.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (focused || selected) Color.White else BlancoNieve.copy(alpha = 0.86f),
            fontSize = 12.sp,
            letterSpacing = 0.2.sp,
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
                    primary = VioletaPrincipal,
                    secondary = DoradoCalido,
                    tertiary = MagentaNavidad,
                    background = NegroProfundo,
                    surface = NegroViolaceo,
                    onBackground = BlancoNieve,
                    onSurface = BlancoNieve
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = NetflixBg) {
                    ForTVApp()
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun SabriIntroOverlay(onFinished: () -> Unit) {
    val context = LocalContext.current
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            val uri = Uri.parse("android.resource://${context.packageName}/${R.raw.sabri_intro_video}")
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
            prepare()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onFinished()
                }
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                onFinished()
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(Unit) {
        delay(11_500L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07040E))
            .clickable(onClick = onFinished)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setKeepContentOnPlayerReset(true)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        Text(
            "Saltar intro",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x66000000))
                .clickable(onClick = onFinished)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun ForTVApp(vm: MainViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isRecentSession = remember { PrefsManager(context).consumeReturningFromPlayer() }
    var showIntro by remember { mutableStateOf(!isRecentSession) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var isUpdating by remember { mutableStateOf(false) }
    var updateProgress by remember { mutableStateOf(0f) }
    var updateError by remember { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        availableUpdate = AppUpdater.checkForUpdate()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshWatchHistory()
                PrefsManager(context).markSessionActive()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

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

    val contextForProfiles = LocalContext.current
    val prefsForProfiles = remember { PrefsManager(contextForProfiles) }
    var profiles by remember { mutableStateOf(prefsForProfiles.getProfiles()) }
    var activeProfileId by remember { mutableStateOf(prefsForProfiles.getActiveProfileId()) }
    var showProfilePicker by remember { mutableStateOf(!isRecentSession) }
    var showPorritoAnim by remember { mutableStateOf(false) }
    var activeGifSplashKey by remember { mutableStateOf<String?>(null) }
    val activeProfile = profiles.firstOrNull { it.id == activeProfileId } ?: profiles.first()

    val homeListState = rememberLazyListState()
    val liveListState = rememberLazyListState()
    val moviesGridState = rememberLazyGridState()
    val seriesGridState = rememberLazyGridState()
    val favoritesGridState = rememberLazyGridState()
    val scrollStates = remember(homeListState, liveListState, moviesGridState, seriesGridState, favoritesGridState) {
        AppScrollStates(homeListState, liveListState, moviesGridState, seriesGridState, favoritesGridState)
    }

    Box(modifier = Modifier.fillMaxSize()) {
    when {
        !state.isLoggedIn -> {
            LoginScreen(
                defaultServer = vm.getDefaultServer(),
                isLoading = state.isLoading,
                error = state.error,
                onLogin = { s, u, p -> vm.loginFirstServer(s, u, p) },
                onEnterAddonsOnly = { vm.enterAddonsOnlyMode() }
            )
        }
        state.selectedMovie != null -> {
            MovieDetailScreen(
                movie = state.selectedMovie!!,
                details = state.movieDetails,
                isLoading = state.isLoadingMovieDetails,
                isFavorite = state.selectedMovie!!.uniqueKey in state.favoriteKeys,
                onToggleFavorite = { vm.toggleFavorite(state.selectedMovie!!.uniqueKey) },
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
        showProfilePicker -> {
            ProfilePickerScreen(
                profiles = profiles,
                backdropUrl = state.trendingMovies.firstOrNull()?.iconUrl.orEmpty(),
                onSelectProfile = { p ->
                    activeProfileId = p.id
                    prefsForProfiles.setActiveProfileId(p.id)
                    prefsForProfiles.markSessionActive()
                    showProfilePicker = false
                    if (p.avatarKey == "porrito") {
                        showPorritoAnim = true
                    } else if (profileAvatarGifRes(p.avatarKey) != null) {
                        activeGifSplashKey = p.avatarKey
                    }
                },
                onAddProfile = { name, avatarKey ->
                    val newId = "p_${System.currentTimeMillis()}"
                    val updated = profiles + PrefsManager.UserProfile(newId, name.trim(), avatarKey)
                    profiles = updated
                    prefsForProfiles.saveProfiles(updated)
                },
                onEditProfile = { id, newName, newAvatarKey ->
                    val updated = profiles.map {
                        if (it.id == id) it.copy(name = newName.trim(), avatarKey = newAvatarKey) else it
                    }
                    profiles = updated
                    prefsForProfiles.saveProfiles(updated)
                },
                onDeleteProfile = { id ->
                    if (profiles.size > 1) {
                        val updated = profiles.filterNot { it.id == id }
                        profiles = updated
                        prefsForProfiles.saveProfiles(updated)
                        if (activeProfileId == id) {
                            activeProfileId = updated.first().id
                            prefsForProfiles.setActiveProfileId(activeProfileId)
                        }
                    }
                }
            )
        }
        else -> {
            HomeScreen(
                state = state,
                vm = vm,
                scrollStates = scrollStates,
                activeProfile = activeProfile,
                onOpenProfiles = { showProfilePicker = true }
            )
        }
    }
    AnimatedVisibility(
        visible = showIntro,
        exit = fadeOut(animationSpec = tween(420))
    ) {
        SabriIntroOverlay(onFinished = { showIntro = false })
    }
    AnimatedVisibility(
        visible = showPorritoAnim,
        enter = fadeIn(animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(420))
    ) {
        PorritoSplashOverlay(onFinished = { showPorritoAnim = false })
    }
    AnimatedVisibility(
        visible = activeGifSplashKey != null,
        enter = fadeIn(animationSpec = tween(200)),
        exit = fadeOut(animationSpec = tween(320))
    ) {
        val gKey = activeGifSplashKey
        if (gKey != null) {
            AvatarGifSplashOverlay(
                avatarKey = gKey,
                onFinished = { activeGifSplashKey = null }
            )
        }
    }

    if (!showIntro && availableUpdate != null) {
        val upd = availableUpdate!!
        AlertDialog(
            onDismissRequest = { if (!isUpdating) availableUpdate = null },
            containerColor = NegroViolaceo,
            titleContentColor = BlancoNieve,
            textContentColor = Color(0xFFDCD3EB),
            title = { Text("Nueva actualización ${upd.tagName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(upd.notes.ifBlank { "Hay una versión más nueva de Sabri Player lista para instalar." }, fontSize = 14.sp)
                    if (isUpdating) {
                        LinearProgressIndicator(
                            progress = { updateProgress },
                            color = VioletaNeon,
                            trackColor = VioletaOscuro,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Descargando ${(updateProgress * 100).toInt()}%...", color = DoradoCalido, fontSize = 12.sp)
                    }
                    if (!updateError.isNullOrBlank()) {
                        Text(updateError!!, color = Color(0xFFF87171), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TvActionButton(
                    text = if (isUpdating) "Descargando..." else "Actualizar",
                    containerColor = VioletaPrincipal,
                    contentColor = BlancoNieve,
                    onClick = {
                        if (!isUpdating) {
                            isUpdating = true
                            updateError = null
                            scope.launch {
                                val res = AppUpdater.downloadAndInstall(context, upd) { p ->
                                    updateProgress = p
                                }
                                isUpdating = false
                                res.onFailure { updateError = "No se pudo descargar: ${it.message}" }
                            }
                        }
                    }
                )
            },
            dismissButton = {
                if (!isUpdating) {
                    TextButton(onClick = { availableUpdate = null }) {
                        Text("Más tarde", color = Color(0xFFB8A9CE))
                    }
                }
            }
        )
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
    onLogin: (String, String, String) -> Unit,
    onEnterAddonsOnly: () -> Unit = {}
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
            painter = painterResource(id = R.drawable.sabri_banner),
            contentDescription = "Sabri Player",
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.5.dp, Brush.linearGradient(listOf(NetflixRed, RoseGold)), RoundedCornerShape(16.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(18.dp))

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
                Spacer(Modifier.height(10.dp))
                TvActionButton(
                    text = "Entrar solo con Addons (TMDB)",
                    icon = Icons.Default.Extension,
                    containerColor = VioletaOscuro,
                    contentColor = BlancoNieve,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onEnterAddonsOnly
                )
            }
        }
    }
}

private fun tabIcon(tab: HomeTab): ImageVector = when (tab) {
    HomeTab.HOME -> Icons.Default.Home
    HomeTab.SEARCH -> Icons.Default.Search
    HomeTab.MOVIES -> Icons.Default.Movie
    HomeTab.SERIES -> Icons.Default.Tv
    HomeTab.ANIME -> Icons.Default.AutoAwesome
    HomeTab.FAVORITES -> Icons.Default.Favorite
    HomeTab.LIVE -> Icons.Default.LiveTv
    HomeTab.ACCOUNT -> Icons.Default.Person
}

@Composable
fun SnowfallOverlay(modifier: Modifier = Modifier) {
    var tick by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(75L)
            tick += 1L
        }
    }
    val confetti = remember {
        val palette = listOf(
            Color(0xFFF5C451), // champagne gold
            Color(0xFFE0B3FF), // soft violet
            Color(0xFFFF7EC8), // festive rose
            Color(0xFFFFF4D2)  // warm spark
        )
        List(16) { i ->
            Triple(
                ((i * 37 + 11) % 100) / 100f,
                ((i * 53 + 7) % 100) / 100f,
                palette[i % palette.size]
            )
        }
    }
    val bursts = remember {
        listOf(
            Triple(0.18f, 0.22f, Color(0xFFF5C451)),
            Triple(0.82f, 0.18f, Color(0xFFC084FC)),
            Triple(0.72f, 0.34f, Color(0xFFFF7EC8)),
            Triple(0.30f, 0.38f, Color(0xFFFFE08A))
        )
    }
    Canvas(modifier = modifier) {
        val t = tick * 0.075f
        // Gentle golden & violet confetti drifting down
        confetti.forEachIndexed { idx, (xBase, yBase, col) ->
            val speed = 0.020f + (idx % 4) * 0.008f
            val yFrac = (yBase + t * speed) % 1f
            val sway = sin((t * 1.5f + idx * 0.9f).toDouble()).toFloat() * 14f
            val x = (xBase * size.width + sway).coerceIn(0f, size.width)
            val y = yFrac * size.height
            val w = 4f + (idx % 3) * 2.2f
            val h = if (idx % 2 == 0) w * 1.6f else w
            drawRect(
                color = col.copy(alpha = 0.22f + (idx % 3) * 0.10f),
                topLeft = Offset(x, y),
                size = androidx.compose.ui.geometry.Size(w, h)
            )
        }
        // Lightweight twinkling firework bursts (no blur, Flow Box friendly)
        bursts.forEachIndexed { idx, (bxFrac, byFrac, col) ->
            val cycle = (t * 0.42f + idx * 0.27f) % 1f
            val radius = 10f + cycle * 44f
            val alpha = ((1f - cycle) * 0.36f).coerceIn(0f, 0.36f)
            val cx = bxFrac * size.width
            val cy = byFrac * size.height
            val rays = 8
            for (r in 0 until rays) {
                val ang = r * (2f * PI.toFloat() / rays) + idx * 0.35f
                val sx = cx + kotlin.math.cos(ang.toDouble()).toFloat() * radius
                val sy = cy + sin(ang.toDouble()).toFloat() * radius
                drawCircle(
                    color = col.copy(alpha = alpha),
                    radius = 2.4f + (1f - cycle) * 1.4f,
                    center = Offset(sx, sy)
                )
            }
            if (cycle < 0.35f) {
                drawCircle(
                    color = Color(0xFFFFF8E1).copy(alpha = (0.35f - cycle)),
                    radius = 4f,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}

@Composable
fun ChristmasLightsGarland(modifier: Modifier = Modifier) {
    var phase by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(180L)
            phase = (phase + 0.35f) % (2f * PI.toFloat())
        }
    }
    val bulbColors = remember { listOf(DoradoCalido, VioletaNeon, Color(0xFFFFF4D2), Color(0xFFFF7EC8)) }
    Canvas(modifier = modifier.fillMaxWidth().height(26.dp)) {
        val path = Path().apply {
            moveTo(0f, 4f)
            quadraticBezierTo(size.width * 0.25f, 18f, size.width * 0.5f, 8f)
            quadraticBezierTo(size.width * 0.75f, 18f, size.width, 4f)
        }
        drawPath(
            path = path,
            color = Color(0xFF3A294E),
            style = Stroke(width = 3f, cap = StrokeCap.Round)
        )
        val count = 9
        for (i in 0 until count) {
            val frac = (i + 0.5f) / count
            val x = frac * size.width
            val y = 6f + sin((frac * PI * 2).toDouble()).toFloat().let { if (it < 0) -it * 8f else it * 8f } + 4f
            val col = bulbColors[i % bulbColors.size]
            val glow = 0.55f + 0.45f * sin((phase + i * 0.8f).toDouble()).toFloat()
            drawCircle(color = col.copy(alpha = glow * 0.32f), radius = 10f, center = Offset(x, y))
            drawCircle(color = col.copy(alpha = 0.65f + glow * 0.35f), radius = 3.8f, center = Offset(x, y))
        }
    }
}

@Composable
fun TopRightStatusPill(modifier: Modifier = Modifier) {
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmtTime = SimpleDateFormat("HH:mm", Locale.getDefault())
        val fmtDate = SimpleDateFormat("EEE, d 'de' MMM", Locale("es", "AR"))
        while (true) {
            val now = Date()
            timeText = fmtTime.format(now)
            dateText = fmtDate.format(now).replaceFirstChar { it.uppercase() }
            delay(30_000L)
        }
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x6609060E))
            .border(0.75.dp, GlassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.End
    ) {
        Text(
            timeText,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp
        )
        Text(
            dateText,
            color = BlancoNieve.copy(alpha = 0.78f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

fun profileAvatarRes(key: String): Int = when (key) {
    "cat" -> R.drawable.avatar_cat
    "dog" -> R.drawable.avatar_dog
    "ghost" -> R.drawable.avatar_ghost
    "dragon" -> R.drawable.avatar_dragon
    "porrito" -> R.drawable.avatar_porrito
    "p3d_01" -> R.drawable.av_p3d_01
    "p3d_02" -> R.drawable.av_p3d_02
    "p3d_03" -> R.drawable.av_p3d_03
    "p3d_04" -> R.drawable.av_p3d_04
    "p3d_05" -> R.drawable.av_p3d_05
    "p3d_06" -> R.drawable.av_p3d_06
    "p3d_07" -> R.drawable.av_p3d_07
    "p3d_08" -> R.drawable.av_p3d_08
    "p3d_09" -> R.drawable.av_p3d_09
    "p3d_10" -> R.drawable.av_p3d_10
    "p3d_11" -> R.drawable.av_p3d_11
    "p3d_12" -> R.drawable.av_p3d_12
    "p3d_13" -> R.drawable.av_p3d_13
    "p3d_14" -> R.drawable.av_p3d_14
    "p3d_15" -> R.drawable.av_p3d_15
    "p3d_16" -> R.drawable.av_p3d_16
    "p3d_17" -> R.drawable.av_p3d_17
    "p3d_18" -> R.drawable.av_p3d_18
    "cute_19" -> R.drawable.av_cute_19
    "cute_20" -> R.drawable.av_cute_20
    "cute_21" -> R.drawable.av_cute_21
    "cute_22" -> R.drawable.av_cute_22
    "cute_23" -> R.drawable.av_cute_23
    "cute_24" -> R.drawable.av_cute_24
    "cute_25" -> R.drawable.av_cute_25
    "cute_26" -> R.drawable.av_cute_26
    "cute_27" -> R.drawable.av_cute_27
    "cute_28" -> R.drawable.av_cute_28
    "cute_29" -> R.drawable.av_cute_29
    "cute_30" -> R.drawable.av_cute_30
    "pack_01" -> R.drawable.av_pack_01
    "pack_02" -> R.drawable.av_pack_02
    "pack_03" -> R.drawable.av_pack_03
    "pack_04" -> R.drawable.av_pack_04
    "pack_05" -> R.drawable.av_pack_05
    "pack_06" -> R.drawable.av_pack_06
    "pack_07" -> R.drawable.av_pack_07
    "pack_08" -> R.drawable.av_pack_08
    "pack_09" -> R.drawable.av_pack_09
    "pack_10" -> R.drawable.av_pack_10
    "pack_11" -> R.drawable.av_pack_11
    "pack_12" -> R.drawable.av_pack_12
    "pack_13" -> R.drawable.av_pack_13
    "pack_14" -> R.drawable.av_pack_14
    "pack_15" -> R.drawable.av_pack_15
    "pack_16" -> R.drawable.av_pack_16
    "pack_17" -> R.drawable.av_pack_17
    "pack_18" -> R.drawable.av_pack_18
    "pack_19" -> R.drawable.av_pack_19
    "pack_20" -> R.drawable.av_pack_20
    "pack_21" -> R.drawable.av_pack_21
    "pack_22" -> R.drawable.av_pack_22
    "pack_23" -> R.drawable.av_pack_23
    "pack_24" -> R.drawable.av_pack_24
    "pack_25" -> R.drawable.av_pack_25
    "pack_26" -> R.drawable.av_pack_26
    "pack_27" -> R.drawable.av_pack_27
    "pack_28" -> R.drawable.av_pack_28
    "pack_29" -> R.drawable.av_pack_29
    "pack_30" -> R.drawable.av_pack_30
    "pack_31" -> R.drawable.av_pack_31
    "pack_32" -> R.drawable.av_pack_32
    "pack_33" -> R.drawable.av_pack_33
    "pack_34" -> R.drawable.av_pack_34
    "pack_35" -> R.drawable.av_pack_35
    "pack_36" -> R.drawable.av_pack_36
    "pack_37" -> R.drawable.av_pack_37
    "pack_38" -> R.drawable.av_pack_38
    "pack_39" -> R.drawable.av_pack_39
    "pack_40" -> R.drawable.av_pack_40
    "pack_41" -> R.drawable.av_pack_41
    "pack_42" -> R.drawable.av_pack_42
    "pack_43" -> R.drawable.av_pack_43
    "pack_44" -> R.drawable.av_pack_44
    "pack_45" -> R.drawable.av_pack_45
    "pack_46" -> R.drawable.av_pack_46
    "pack_47" -> R.drawable.av_pack_47
    "pack_48" -> R.drawable.av_pack_48
    "av_elfo_01" -> R.drawable.av_elfo_01
    "av_elfo_02" -> R.drawable.av_elfo_02
    "av_elfo_03" -> R.drawable.av_elfo_03
    "av_elfo_04" -> R.drawable.av_elfo_04
    "av_elfo_05" -> R.drawable.av_elfo_05
    "av_elfo_06" -> R.drawable.av_elfo_06
    "av_elfo_07" -> R.drawable.av_elfo_07
    "av_elfo_08" -> R.drawable.av_elfo_08
    "av_elfo_09" -> R.drawable.av_elfo_09
    "av_elfo_10" -> R.drawable.av_elfo_10
    "av_elfo_11" -> R.drawable.av_elfo_11
    "av_elfo_12" -> R.drawable.av_elfo_12
    "av_elfo_13" -> R.drawable.av_elfo_13
    "av_elfo_14" -> R.drawable.av_elfo_14
    "av_elfo_15" -> R.drawable.av_elfo_15
    "av_elfo_16" -> R.drawable.av_elfo_16
    "av_pant_01" -> R.drawable.av_pant_01
    "av_pant_02" -> R.drawable.av_pant_02
    "av_pant_03" -> R.drawable.av_pant_03
    "av_pant_04" -> R.drawable.av_pant_04
    "av_pant_05" -> R.drawable.av_pant_05
    "av_pant_06" -> R.drawable.av_pant_06
    "av_arg_01" -> R.drawable.av_arg_01
    "av_arg_02" -> R.drawable.av_arg_02
    "av_arg_03" -> R.drawable.av_arg_03
    "av_arg_04" -> R.drawable.av_arg_04
    "av_arg10_01" -> R.drawable.av_arg10_01
    "av_terr_01" -> R.drawable.av_terr_01
    "av_terr_02" -> R.drawable.av_terr_02
    "av_terr_03" -> R.drawable.av_terr_03
    "av_terr_04" -> R.drawable.av_terr_04
    "av_terr_05" -> R.drawable.av_terr_05
    "av_terr_06" -> R.drawable.av_terr_06
    "av_terr_07" -> R.drawable.av_terr_07
    "av_terr_08" -> R.drawable.av_terr_08
    "av_terr_09" -> R.drawable.av_terr_09
    "av_terr_10" -> R.drawable.av_terr_10
    "av_terr_11" -> R.drawable.av_terr_11
    "av_terr_12" -> R.drawable.av_terr_12
    "av_lol_01" -> R.drawable.av_lol_01
    "av_lol_02" -> R.drawable.av_lol_02
    "av_lol_03" -> R.drawable.av_lol_03
    "av_lol_04" -> R.drawable.av_lol_04
    "av_lol_05" -> R.drawable.av_lol_05
    "av_lol_06" -> R.drawable.av_lol_06
    "av_lol_07" -> R.drawable.av_lol_07
    "av_lol_08" -> R.drawable.av_lol_08
    "av_lol_09" -> R.drawable.av_lol_09
    "av_lol_10" -> R.drawable.av_lol_10
    "av_lol_11" -> R.drawable.av_lol_11
    "av_lol_12" -> R.drawable.av_lol_12
    "av_lol_13" -> R.drawable.av_lol_13
    "av_lol_14" -> R.drawable.av_lol_14
    "av_lol_15" -> R.drawable.av_lol_15
    "av_lol_16" -> R.drawable.av_lol_16
    "av_lol_17" -> R.drawable.av_lol_17
    "av_lol_18" -> R.drawable.av_lol_18
    "av_lol_19" -> R.drawable.av_lol_19
    "av_lol_20" -> R.drawable.av_lol_20
    "av_lol_21" -> R.drawable.av_lol_21
    "av_lol_22" -> R.drawable.av_lol_22
    "av_lol_23" -> R.drawable.av_lol_23
    "av_lol_24" -> R.drawable.av_lol_24
    "av_lol_25" -> R.drawable.av_lol_25
    "av_lol_26" -> R.drawable.av_lol_26
    "av_lol_27" -> R.drawable.av_lol_27
    "av_lol_28" -> R.drawable.av_lol_28
    else -> R.drawable.sabri_avatar
}

fun profileAvatarGifRes(key: String): Int? = when (key) {
    "cute_19" -> R.raw.av_gif_19
    "cute_20" -> R.raw.av_gif_20
    "cute_21" -> R.raw.av_gif_21
    "cute_22" -> R.raw.av_gif_22
    "cute_23" -> R.raw.av_gif_23
    "cute_24" -> R.raw.av_gif_24
    "cute_25" -> R.raw.av_gif_25
    "cute_26" -> R.raw.av_gif_26
    "cute_27" -> R.raw.av_gif_27
    "cute_28" -> R.raw.av_gif_28
    "cute_29" -> R.raw.av_gif_29
    "cute_30" -> R.raw.av_gif_30
    else -> null
}

@Composable
fun ProfileAvatarGifImage(
    gifResId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gifLoader = remember(context) {
        coil.ImageLoader.Builder(context)
            .components {
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    add(coil.decode.ImageDecoderDecoder.Factory())
                } else {
                    add(coil.decode.GifDecoder.Factory())
                }
            }
            .build()
    }
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(gifResId)
            .crossfade(false)
            .build(),
        imageLoader = gifLoader,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Crop
    )
}

@Composable
fun ProfileAvatarImage(
    avatarKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    animateIfAvailable: Boolean = false
) {
    val gifRes = if (animateIfAvailable) profileAvatarGifRes(avatarKey) else null
    when {
        gifRes != null -> ProfileAvatarGifImage(
            gifResId = gifRes,
            contentDescription = contentDescription,
            modifier = modifier
        )
        avatarKey.startsWith("http://") || avatarKey.startsWith("https://") -> AsyncImage(
            model = avatarKey,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
        else -> Image(
            painter = painterResource(id = profileAvatarRes(avatarKey)),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
fun PorritoSplashOverlay(onFinished: () -> Unit) {
    var finished by remember { mutableStateOf(false) }
    val done = remember {
        {
            if (!finished) {
                finished = true
                onFinished()
            }
        }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(11_000L)
        done()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { done() },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                android.widget.VideoView(ctx).apply {
                    setVideoURI(Uri.parse("android.resource://${ctx.packageName}/${R.raw.avatar_porrito_anim}"))
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        start()
                    }
                    setOnCompletionListener { done() }
                    setOnErrorListener { _, _, _ ->
                        done()
                        true
                    }
                }
            }
        )
        Text(
            "Tocá para saltar",
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
        )
    }
}

@Composable
fun AvatarGifSplashOverlay(
    avatarKey: String,
    onFinished: () -> Unit
) {
    val gifRes = profileAvatarGifRes(avatarKey)
    LaunchedEffect(avatarKey) {
        if (gifRes == null) {
            onFinished()
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(2_300L)
        onFinished()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE07050B))
            .clickable { onFinished() },
        contentAlignment = Alignment.Center
    ) {
        if (gifRes != null) {
            ProfileAvatarGifImage(
                gifResId = gifRes,
                contentDescription = avatarKey,
                modifier = Modifier
                    .size(210.dp)
                    .clip(CircleShape)
                    .border(3.5.dp, DoradoCalido, CircleShape)
            )
        }
    }
}

@Composable
fun ProfilePickerScreen(
    profiles: List<PrefsManager.UserProfile>,
    backdropUrl: String,
    onSelectProfile: (PrefsManager.UserProfile) -> Unit,
    onAddProfile: (String, String) -> Unit,
    onEditProfile: (String, String, String) -> Unit,
    onDeleteProfile: (String) -> Unit
) {
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val fmtTime = SimpleDateFormat("HH:mm", Locale.getDefault())
        val fmtDate = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "AR"))
        while (true) {
            val now = Date()
            timeText = fmtTime.format(now)
            dateText = fmtDate.format(now).replaceFirstChar { it.uppercase() }
            delay(30_000L)
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingProfileId by remember { mutableStateOf<String?>(null) }
    var editMode by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var selectedAvatar by remember { mutableStateOf("ghost") }
    val avatarCategories = remember {
        listOf(
            "Clásicos" to listOf(
                "cat" to "Gato",
                "dog" to "Perro",
                "ghost" to "Fantasma",
                "dragon" to "Dragón",
                "porrito" to "Porrito"
            ),
            "Cute y Fantasía" to listOf(
                "cute_19" to "Poción",
                "cute_20" to "Nube",
                "cute_21" to "Dragoncito",
                "cute_22" to "Fantasmita",
                "cute_23" to "Mate",
                "cute_24" to "Cristal",
                "cute_25" to "Cactus",
                "cute_26" to "Medialuna",
                "cute_27" to "Libro",
                "cute_28" to "Planeta",
                "cute_29" to "Pochoclos",
                "cute_30" to "Luna"
            ),
            "Personajes 3D" to listOf(
                "p3d_01" to "Afro",
                "p3d_02" to "Gamer",
                "p3d_03" to "Exploradora",
                "p3d_04" to "Diseñador",
                "p3d_05" to "Gótica",
                "p3d_06" to "Músico",
                "p3d_07" to "Maestro",
                "p3d_08" to "Nébula",
                "p3d_09" to "Acuático",
                "p3d_10" to "Ajolote",
                "p3d_11" to "Escarabajo",
                "p3d_12" to "Peludo",
                "p3d_13" to "Robot",
                "p3d_14" to "Elfo",
                "p3d_15" to "Musgo",
                "p3d_16" to "Volcán",
                "p3d_17" to "Hongo",
                "p3d_18" to "Gato Tux"
            ),
            "Colección 3D" to (1..48).map { i ->
                val num = i.toString().padStart(2, '0')
                "pack_$num" to "#$num"
            },
            "Elfo Oscuro" to listOf(
                "av_elfo_01" to "Explorador",
                "av_elfo_02" to "Pantera",
                "av_elfo_03" to "Rey enano",
                "av_elfo_04" to "Arquera",
                "av_elfo_05" to "Guerrero",
                "av_elfo_06" to "Mediano rubi",
                "av_elfo_07" to "Mercenario",
                "av_elfo_08" to "Asesino",
                "av_elfo_09" to "Maestro",
                "av_elfo_10" to "Matrona",
                "av_elfo_11" to "Archimago",
                "av_elfo_12" to "Mistico",
                "av_elfo_13" to "Gnomo",
                "av_elfo_14" to "Enano",
                "av_elfo_15" to "Aventurera",
                "av_elfo_16" to "Erudito"
            ),
            "Pantano" to listOf(
                "av_pant_01" to "Troll bosque",
                "av_pant_02" to "Burrito",
                "av_pant_03" to "Princesa",
                "av_pant_04" to "Gato",
                "av_pant_05" to "Galletita",
                "av_pant_06" to "Dragoncita"
            ),
            "Argentina" to listOf(
                "av_arg_01" to "Abuela",
                "av_arg_02" to "Senora",
                "av_arg_03" to "Vecina",
                "av_arg_04" to "Tio",
                "av_arg10_01" to "El 10"
            ),
            "Terror Cute" to listOf(
                "av_terr_01" to "Payaso",
                "av_terr_02" to "Campamento",
                "av_terr_03" to "Pesadilla",
                "av_terr_04" to "Fantasma",
                "av_terr_05" to "Muneca",
                "av_terr_06" to "Muneco",
                "av_terr_07" to "Monja",
                "av_terr_08" to "Titere",
                "av_terr_09" to "Conde",
                "av_terr_10" to "Fantasma",
                "av_terr_11" to "Novia",
                "av_terr_12" to "Espiritu"
            ),
            "League of Legends" to listOf(
                "av_lol_01" to "Pistolera",
                "av_lol_02" to "Peleadora",
                "av_lol_03" to "Hechicera",
                "av_lol_04" to "Samurai",
                "av_lol_05" to "Explorador",
                "av_lol_06" to "Maga de luz",
                "av_lol_07" to "Guardian",
                "av_lol_08" to "Ninja",
                "av_lol_09" to "Espiritu",
                "av_lol_10" to "Inventor",
                "av_lol_11" to "Bolita",
                "av_lol_12" to "Brujita",
                "av_lol_13" to "Ojo",
                "av_lol_14" to "Guerrera",
                "av_lol_15" to "Rey",
                "av_lol_16" to "Sanador",
                "av_lol_17" to "Hechicera",
                "av_lol_18" to "Gatito",
                "av_lol_19" to "Centinela",
                "av_lol_20" to "Cordera",
                "av_lol_21" to "Caballero",
                "av_lol_22" to "Inventor",
                "av_lol_23" to "Artillero",
                "av_lol_24" to "Maguito",
                "av_lol_25" to "Tahur",
                "av_lol_26" to "Cachorro",
                "av_lol_27" to "Caminante",
                "av_lol_28" to "Artista"
            )
        )
    }
    var selectedAvatarCat by remember { mutableStateOf("Cute y Fantasía") }
    val avatarChoices = avatarCategories.firstOrNull { it.first == selectedAvatarCat }?.second
        ?: avatarCategories.first().second

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NegroProfundo)
    ) {
        if (backdropUrl.isNotBlank()) {
            val pfCtx = LocalContext.current
            AsyncImage(
                model = ImageRequest.Builder(pfCtx)
                    .data(backdropUrl)
                    .size(720, 405)
                    .crossfade(false)
                    .build(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = 0.42f
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xBB07050B),
                            Color(0x99140B20),
                            Color(0xEE07050B)
                        )
                    )
                )
        )
        SnowfallOverlay(modifier = Modifier.fillMaxSize())

        // Top-left wordmark
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 32.dp, vertical = 26.dp)
        ) {
            Text(
                "Sabri Player",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.6.sp
            )
            Text(
                "TU MUNDO EN UNA PANTALLA",
                color = DoradoCalido.copy(alpha = 0.9f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp
            )
        }

        // Top-right clock + date
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(timeText, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text(dateText, color = BlancoNieve.copy(alpha = 0.8f), fontSize = 12.sp)
        }

        // Center picker
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (editMode) "Tocá un perfil para borrarlo" else "¿Quién está viendo hoy?",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Tu próxima historia empieza aquí.",
                color = BlancoNieve.copy(alpha = 0.78f),
                fontSize = 14.sp
            )
            Spacer(Modifier.height(34.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.Top
            ) {
                profiles.forEach { profile ->
                    var focused by remember(profile.id) { mutableStateOf(false) }
                    val sc by animateFloatAsState(if (focused) 1.12f else 1f, tween(90), label = "pfScale")
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .scale(sc)
                            .onFocusChanged { focused = it.isFocused }
                            .focusable()
                            .clickable {
                                if (editMode) {
                                    editingProfileId = profile.id
                                    newName = profile.name
                                    selectedAvatar = profile.avatarKey
                                    val foundCat = avatarCategories.firstOrNull { (_, items) ->
                                        items.any { it.first == profile.avatarKey }
                                    }?.first
                                    if (foundCat != null) selectedAvatarCat = foundCat
                                    showAddDialog = true
                                } else {
                                    onSelectProfile(profile)
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (focused) 4.dp else 2.dp,
                                    color = when {
                                        editMode && focused -> DoradoCalido
                                        focused -> DoradoCalido
                                        else -> Color(0x55FFFFFF)
                                    },
                                    shape = CircleShape
                                )
                                .background(GlassSurfaceStrong)
                        ) {
                            ProfileAvatarImage(
                                avatarKey = profile.avatarKey,
                                contentDescription = profile.name,
                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (editMode) "✎ ${profile.name}" else profile.name,
                            color = if (focused) Color.White else BlancoNieve.copy(alpha = 0.85f),
                            fontSize = 15.sp,
                            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }

                // + Agregar usuario
                if (profiles.size < 5) {
                    var addFocused by remember { mutableStateOf(false) }
                    val sc by animateFloatAsState(if (addFocused) 1.12f else 1f, tween(90), label = "addPf")
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .scale(sc)
                            .onFocusChanged { addFocused = it.isFocused }
                            .focusable()
                            .clickable {
                                editingProfileId = null
                                newName = ""
                                selectedAvatar = "ghost"
                                showAddDialog = true
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .clip(CircleShape)
                                .background(if (addFocused) Color(0xAA2E104E) else Color(0x55181124))
                                .border(
                                    width = if (addFocused) 3.5.dp else 1.5.dp,
                                    color = if (addFocused) DoradoCalido else Color(0x66FFFFFF),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Light)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Agregar\nusuario",
                            color = if (addFocused) Color.White else BlancoNieve.copy(alpha = 0.85f),
                            fontSize = 14.sp,
                            fontWeight = if (addFocused) FontWeight.Bold else FontWeight.Medium,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            Spacer(Modifier.height(34.dp))
            // Manage profiles pill
            if (profiles.size > 1) {
                var manageFocused by remember { mutableStateOf(false) }
                Text(
                    text = if (editMode) "Listo" else "Administrar perfiles",
                    color = if (manageFocused) Color.White else BlancoNieve.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .scale(if (manageFocused) 1.07f else 1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (manageFocused) Color(0xCC4C1D95) else Color(0x55160D20))
                        .border(
                            width = if (manageFocused) 2.5.dp else 1.dp,
                            color = if (manageFocused) DoradoCalido else GlassBorder,
                            shape = RoundedCornerShape(999.dp)
                        )
                        .onFocusChanged { manageFocused = it.isFocused }
                        .focusable()
                        .clickable { editMode = !editMode }
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        // Bottom-left Christmas + Active pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "¡Feliz Año Nuevo 2027!",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xAA0D0914))
                    .border(1.dp, GlassGoldBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("●", color = Color(0xFF4ADE80), fontSize = 9.sp)
                Text("Activo", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = Color(0xF0120B1C),
            title = {
                Text(
                    if (editingProfileId != null) "Editar perfil" else "Nuevo perfil",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { if (it.length <= 16) newName = it },
                        placeholder = { Text("Nombre (ej. Lucas, Invitado)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        avatarCategories.forEach { (catName, _) ->
                            val isCatSel = selectedAvatarCat == catName
                            Text(
                                text = catName,
                                color = if (isCatSel) NegroProfundo else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (isCatSel) DoradoCalido else Color(0xFF231636))
                                    .border(1.dp, if (isCatSel) DoradoCalido else GlassBorder, RoundedCornerShape(999.dp))
                                    .clickable { selectedAvatarCat = catName }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Text("Elegí un avatar (${avatarChoices.size})", color = DoradoCalido, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        avatarChoices.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { (key, label) ->
                                    val isSel = selectedAvatar == key
                                    var avFocused by remember(key) { mutableStateOf(false) }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .scale(if (avFocused) 1.1f else 1f)
                                            .onFocusChanged { avFocused = it.isFocused }
                                            .focusable()
                                            .clickable { selectedAvatar = key }
                                    ) {
                                        ProfileAvatarImage(
                                            avatarKey = key,
                                            contentDescription = label,
                                            animateIfAvailable = isSel,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(CircleShape)
                                                .border(
                                                    width = if (avFocused || isSel) 3.dp else 1.dp,
                                                    color = if (avFocused) DoradoCalido else if (isSel) VioletaNeon else GlassBorder,
                                                    shape = CircleShape
                                                )
                                        )
                                        Text(label, color = Color.White, fontSize = 10.sp, maxLines = 1)
                                    }
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val editId = editingProfileId
                    if (editId != null && profiles.size > 1) {
                        TextButton(
                            onClick = {
                                onDeleteProfile(editId)
                                editingProfileId = null
                                showAddDialog = false
                                if (profiles.size <= 2) editMode = false
                            }
                        ) {
                            Text("Eliminar", color = Color(0xFFF87171), fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(
                        onClick = {
                            if (newName.isNotBlank()) {
                                if (editId != null) {
                                    onEditProfile(editId, newName.trim(), selectedAvatar)
                                } else {
                                    onAddProfile(newName.trim(), selectedAvatar)
                                }
                                editingProfileId = null
                                showAddDialog = false
                            }
                        }
                    ) {
                        Text("Guardar", color = DoradoCalido, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { editingProfileId = null; showAddDialog = false }) {
                    Text("Cancelar", color = Color.LightGray)
                }
            }
        )
    }
}

@Composable
fun TvSidebarMenu(
    activeTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    activeProfile: PrefsManager.UserProfile,
    onOpenProfiles: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(68.dp)
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xDD07050B), Color(0xCC0F0918), Color(0xDD07050B))
                )
            )
            .border(0.75.dp, GlassBorder)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        var avatarFocused by remember { mutableStateOf(false) }
        ProfileAvatarImage(
            avatarKey = activeProfile.avatarKey,
            contentDescription = activeProfile.name,
            modifier = Modifier
                .size(44.dp)
                .scale(if (avatarFocused) 1.12f else 1f)
                .clip(CircleShape)
                .border(
                    width = if (avatarFocused) 3.dp else 1.5.dp,
                    color = if (avatarFocused) DoradoCalido else GlassGoldBorder,
                    shape = CircleShape
                )
                .onFocusChanged { avatarFocused = it.isFocused }
                .focusable()
                .clickable { onOpenProfiles() }
        )
        Spacer(Modifier.height(6.dp))

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HomeTab.entries.forEach { tab ->
                var focused by remember { mutableStateOf(false) }
                val selected = activeTab == tab
                val scale by animateFloatAsState(if (focused) 1.14f else 1f, tween(80), label = "navIconScale")
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .scale(scale)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            when {
                                focused -> Brush.linearGradient(listOf(VioletaNeon, VioletaPrincipal))
                                selected -> Brush.linearGradient(listOf(VioletaPrincipal.copy(alpha = 0.55f), VioletaOscuro.copy(alpha = 0.7f)))
                                else -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                            }
                        )
                        .border(
                            width = if (focused) 2.5.dp else if (selected) 1.dp else 0.dp,
                            color = when {
                                focused -> DoradoCalido
                                selected -> VioletaNeon.copy(alpha = 0.7f)
                                else -> Color.Transparent
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .clickable { onSelectTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = tab.label,
                        tint = if (focused || selected) Color.White else Color(0xFFA79BB8),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Icon(
            Icons.Default.AcUnit,
            contentDescription = null,
            tint = DoradoCalido.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun PhoneBottomBar(
    activeTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF111115))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        HomeTab.entries.forEach { tab ->
            var focused by remember { mutableStateOf(false) }
            val selected = activeTab == tab
            Column(
                modifier = Modifier
                    .widthIn(min = 60.dp)
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (focused) NetflixRed else if (selected) Color(0xFF23232D) else Color.Transparent)
                    .border(
                        width = if (focused) 2.dp else 0.dp,
                        color = if (focused) Color.White else Color.Transparent,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .onFocusChanged { focused = it.isFocused }
                    .clickable { onSelectTab(tab) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = tabIcon(tab),
                    contentDescription = tab.label,
                    tint = if (focused || selected) Color.White else Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = tab.label,
                    color = if (focused || selected) Color.White else Color.Gray,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
    }
}

data class AppScrollStates(
    val homeList: LazyListState,
    val liveList: LazyListState,
    val moviesGrid: LazyGridState,
    val seriesGrid: LazyGridState,
    val favoritesGrid: LazyGridState
)

@Composable
fun HomeScreen(
    state: MainUiState,
    vm: MainViewModel,
    scrollStates: AppScrollStates,
    activeProfile: PrefsManager.UserProfile,
    onOpenProfiles: () -> Unit
) {
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600

    if (isWideScreen) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(NegroProfundo, Color(0xFF10081A), NegroProfundo)
                    )
                )
        ) {
            TvSidebarMenu(
                activeTab = state.activeTab,
                onSelectTab = { vm.selectTab(it) },
                activeProfile = activeProfile,
                onOpenProfiles = onOpenProfiles
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                VioletaOscuro.copy(alpha = 0.24f),
                                Color.Transparent,
                                Color(0x44000000)
                            )
                        )
                    )
            ) {
                if (state.activeTab == HomeTab.HOME) SnowfallOverlay(modifier = Modifier.fillMaxSize())
                HomeContentArea(state = state, vm = vm, scrollStates = scrollStates)
                TopRightStatusPill(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 14.dp, end = 18.dp)
                )
            }
        }
    } else {
        Scaffold(
            containerColor = NetflixBg,
            bottomBar = { PhoneBottomBar(activeTab = state.activeTab, onSelectTab = { vm.selectTab(it) }) }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                HomeContentArea(state = state, vm = vm, scrollStates = scrollStates)
            }
        }
    }
}

@Composable
fun HomeContentArea(state: MainUiState, vm: MainViewModel, scrollStates: AppScrollStates) {
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.activeTab == HomeTab.LIVE || state.activeTab == HomeTab.SEARCH) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { vm.setSearch(it) },
                placeholder = { Text(if (state.activeTab == HomeTab.SEARCH) "Buscar películas y series..." else "Buscar ${state.activeTab.label.lowercase()}...") },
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
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        if (!state.error.isNullOrBlank() && state.activeTab != HomeTab.ACCOUNT) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    state.error,
                    color = Color(0xFFF87171),
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f)
                )
                TvChip(label = "Reintentar", selected = true, onClick = { vm.refresh() })
            }
        }

        if (state.isLoading && state.activeTab != HomeTab.ACCOUNT) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NetflixRed)
            }
        } else {
            when (state.activeTab) {
                HomeTab.HOME -> NetflixHomeFeed(state = state, vm = vm, listState = scrollStates.homeList)
                HomeTab.SEARCH -> UnifiedSearchScreen(state = state, vm = vm)

                HomeTab.LIVE -> {
                    var liveSource by remember { mutableStateOf("xtream") }
                    var nuviaGenre by remember { mutableStateOf("Todos") }
                    var nuviaChannels by remember { mutableStateOf<List<com.fortv.player.data.NuviaChannel>>(emptyList()) }
                    var nuviaLoading by remember { mutableStateOf(false) }
                    var nuviaError by remember { mutableStateOf<String?>(null) }
                    var nuviaGuide by remember { mutableStateOf<List<com.fortv.player.data.NuviaProgram>>(emptyList()) }
                    var nuviaGuideLoading by remember { mutableStateOf(false) }
                    var nuviaGuideError by remember { mutableStateOf<String?>(null) }
                    var nuviaOpening by remember { mutableStateOf(false) }
                    val nuviaScope = rememberCoroutineScope()

                    fun loadNuviaChannels(genre: String) {
                        nuviaLoading = true
                        nuviaError = null
                        nuviaScope.launch {
                            com.fortv.player.data.NuviaTvClient.fetchChannels(genre)
                                .onSuccess { nuviaChannels = it }
                                .onFailure { nuviaError = it.message ?: "No se pudo cargar Nuvia" }
                            nuviaLoading = false
                        }
                    }

                    fun loadNuviaGuide() {
                        nuviaGuideLoading = true
                        nuviaGuideError = null
                        nuviaScope.launch {
                            com.fortv.player.data.NuviaTvClient.fetchGuide()
                                .onSuccess { nuviaGuide = it }
                                .onFailure { nuviaGuideError = it.message ?: "No se pudo cargar la guía" }
                            nuviaGuideLoading = false
                        }
                    }

                    fun playNuviaChannel(channelId: String, channelName: String, logoUrl: String = "") {
                        if (nuviaOpening || channelId.isBlank()) return
                        nuviaOpening = true
                        nuviaError = null
                        nuviaScope.launch {
                            com.fortv.player.data.NuviaTvClient.fetchStreams(channelId)
                                .onSuccess { streams ->
                                    if (streams.isEmpty()) {
                                        nuviaError = "Este canal no devolvió streams activos."
                                    } else {
                                        val first = streams.first()
                                        val fallbacks = streams.drop(1).map { it.second }
                                        PlayerActivity.launch(
                                            context = context,
                                            title = channelName,
                                            url = first.second,
                                            extraFallbacks = fallbacks,
                                            imageUrl = logoUrl,
                                            mediaTypeLabel = "TV · Nuvia",
                                            qualityLabels = streams.map { "Nuvia · ${it.first}" },
                                            qualityUrls = streams.map { it.second },
                                            sourceHintLatino = true
                                        )
                                    }
                                }
                                .onFailure { nuviaError = it.message ?: "No se pudo abrir el canal" }
                            nuviaOpening = false
                        }
                    }

                    LaunchedEffect(liveSource, nuviaGenre) {
                        if (liveSource == "nuvia") loadNuviaChannels(nuviaGenre)
                        else if (liveSource == "guia" && nuviaGuide.isEmpty()) loadNuviaGuide()
                    }

                    Column(Modifier.padding(horizontal = 14.dp)) {
                        Row(
                            modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TvChip(
                                label = "Xtream",
                                selected = liveSource == "xtream",
                                onClick = { liveSource = "xtream" }
                            )
                            TvChip(
                                label = "Nuvia",
                                selected = liveSource == "nuvia",
                                onClick = { liveSource = "nuvia" }
                            )
                            TvChip(
                                label = "Guía Nuvia",
                                selected = liveSource == "guia",
                                onClick = { liveSource = "guia" }
                            )
                        }

                        if (liveSource == "nuvia") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 4.dp)
                            ) {
                                items(com.fortv.player.data.NuviaTvClient.curatedGenres) { g ->
                                    TvChip(
                                        label = g,
                                        selected = nuviaGenre == g,
                                        onClick = { nuviaGenre = g }
                                    )
                                }
                                item {
                                    TvChip(
                                        label = "Actualizar",
                                        selected = false,
                                        onClick = { loadNuviaChannels(nuviaGenre) }
                                    )
                                }
                            }
                            if (nuviaOpening) {
                                Text("Abriendo canal de Nuvia...", color = DoradoCalido, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
                            }
                            if (nuviaLoading) {
                                Text("Cargando canales de Nuvia...", color = DoradoCalido, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                            } else if (nuviaError != null) {
                                Text(nuviaError!!, color = Color(0xFFF87171), fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                            }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp)
                            ) {
                                items(nuviaChannels, key = { it.id }) { nch ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .tvFocusBox(RoundedCornerShape(10.dp), focusedBg = Color(0xFF282834), scaleOnFocus = 1.02f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(NetflixCard)
                                            .clickable { playNuviaChannel(nch.id, nch.name, nch.logoUrl) }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(nch.logoUrl)
                                                .size(120, 120)
                                                .crossfade(false)
                                                .build(),
                                            contentDescription = nch.name,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF23232A)),
                                            contentScale = ContentScale.Fit
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(nch.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val sub = nch.genres.joinToString(" · ").ifBlank { "Nuvia TV en vivo" }
                                            Text(sub, color = DoradoCalido, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (nch.description.isNotBlank()) {
                                                Text(nch.description, color = Color.LightGray, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (liveSource == "guia") {
                            Row(
                                modifier = Modifier.padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Programación de hoy (Nuvia)", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                TvChip(
                                    label = if (nuviaGuideLoading) "Cargando..." else "Actualizar",
                                    selected = false,
                                    onClick = { if (!nuviaGuideLoading) loadNuviaGuide() }
                                )
                            }
                            if (nuviaGuideError != null) {
                                Text(nuviaGuideError!!, color = Color(0xFFF87171), fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
                            }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp)
                            ) {
                                items(nuviaGuide.size) { idx ->
                                    val p = nuviaGuide[idx]
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .tvFocusBox(RoundedCornerShape(10.dp), focusedBg = Color(0xFF282834), scaleOnFocus = 1.01f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(NetflixCard)
                                            .clickable {
                                                if (p.channelId.startsWith("nuvia:tv:")) {
                                                    playNuviaChannel(p.channelId, p.channelName)
                                                }
                                            }
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(p.channelName, color = DoradoCalido, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            if (p.timeLabel.isNotBlank()) {
                                                Text(p.timeLabel, color = Color.LightGray, fontSize = 11.sp)
                                            }
                                        }
                                        Text(p.title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (p.description.isNotBlank() && p.description != p.title) {
                                            Text(p.description, color = Color.LightGray, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        } else {
                        CategoryBar(
                            categories = state.liveCategories,
                            selectedKey = state.selectedCategoryKey,
                            onSelect = { vm.setCategory(it) }
                        )
                        LazyColumn(
                            state = scrollStates.liveList,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(state.filteredLiveChannels, key = { it.uniqueKey }) { ch ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvFocusBox(RoundedCornerShape(10.dp), focusedBg = Color(0xFF282834), scaleOnFocus = 1.02f)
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
                                        model = ImageRequest.Builder(context)
                                            .data(ch.iconUrl)
                                            .size(120, 120)
                                            .crossfade(false)
                                            .build(),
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
                }

                HomeTab.MOVIES -> {
                    val gridState = scrollStates.moviesGrid
                    LaunchedEffect(gridState, state.selectedCategoryKey, state.filteredVodMovies.size, state.searchQuery) {
                        snapshotFlow {
                            val layout = gridState.layoutInfo
                            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
                            last to layout.totalItemsCount
                        }.collect { (last, total) ->
                            if (total > 0 && last >= total - 8 && state.searchQuery.isBlank()) {
                                vm.loadMoreMovies()
                            }
                        }
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 120.dp),
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
                    ) {
                        item(key = "movies_sort", span = { GridItemSpan(maxLineSpan) }) {
                            SortBar(selected = state.sortOrder, onSelect = { vm.setSortOrder(it) })
                        }
                        item(key = "movies_cats", span = { GridItemSpan(maxLineSpan) }) {
                            CategoryBar(
                                categories = state.vodCategories,
                                selectedKey = state.selectedCategoryKey,
                                onSelect = { vm.setCategory(it) }
                            )
                        }
                        items(state.filteredVodMovies, key = { it.uniqueKey }) { movie ->
                            PosterCard(
                                title = movie.name,
                                imageUrl = movie.iconUrl,
                                rating = movie.tmdbRating.ifBlank { if (TmdbApi.isEnabled) "" else movie.rating },
                                onClick = { vm.openMovie(movie) }
                            )
                        }
                        if (state.searchQuery.isBlank() && state.filteredVodMovies.isNotEmpty()) {
                            item(key = "movies_load_more", span = { GridItemSpan(maxLineSpan) }) {
                                var btnFocused by remember { mutableStateOf(false) }
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (state.isLoadingMore) "Cargando más películas..." else "Cargar más películas",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .scale(if (btnFocused) 1.06f else 1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (btnFocused) Color(0xFF4C1D95) else Color(0xFF231636))
                                            .border(
                                                width = if (btnFocused) 3.dp else 1.dp,
                                                color = if (btnFocused) DoradoCalido else Color(0x44FFFFFF),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .onFocusChanged { btnFocused = it.isFocused }
                                            .focusable()
                                            .clickable { vm.loadMoreMovies() }
                                            .padding(horizontal = 20.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HomeTab.SERIES -> {
                    val gridState = scrollStates.seriesGrid
                    LaunchedEffect(gridState, state.selectedCategoryKey, state.filteredSeriesList.size, state.searchQuery) {
                        snapshotFlow {
                            val layout = gridState.layoutInfo
                            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
                            last to layout.totalItemsCount
                        }.collect { (last, total) ->
                            if (total > 0 && last >= total - 8 && state.searchQuery.isBlank()) {
                                vm.loadMoreSeries()
                            }
                        }
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 120.dp),
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
                    ) {
                        item(key = "series_sort", span = { GridItemSpan(maxLineSpan) }) {
                            SortBar(selected = state.sortOrder, onSelect = { vm.setSortOrder(it) })
                        }
                        item(key = "series_cats", span = { GridItemSpan(maxLineSpan) }) {
                            CategoryBar(
                                categories = state.seriesCategories.filter {
                                    !it.uniqueKey.contains("anime", ignoreCase = true) &&
                                        !it.name.contains("anime", ignoreCase = true)
                                },
                                selectedKey = state.selectedCategoryKey,
                                onSelect = { vm.setCategory(it) }
                            )
                        }
                        items(state.filteredSeriesList, key = { it.uniqueKey }) { series ->
                            PosterCard(
                                title = series.name,
                                imageUrl = series.coverUrl,
                                rating = series.tmdbRating.ifBlank { if (TmdbApi.isEnabled) "" else series.rating },
                                onClick = { vm.openSeries(series) }
                            )
                        }
                        if (state.searchQuery.isBlank() && state.filteredSeriesList.isNotEmpty()) {
                            item(key = "series_load_more", span = { GridItemSpan(maxLineSpan) }) {
                                var btnFocused by remember { mutableStateOf(false) }
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (state.isLoadingMore) "Cargando más series..." else "Cargar más series",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .scale(if (btnFocused) 1.06f else 1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (btnFocused) Color(0xFF4C1D95) else Color(0xFF231636))
                                            .border(
                                                width = if (btnFocused) 3.dp else 1.dp,
                                                color = if (btnFocused) DoradoCalido else Color(0x44FFFFFF),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .onFocusChanged { btnFocused = it.isFocused }
                                            .focusable()
                                            .clickable { vm.loadMoreSeries() }
                                            .padding(horizontal = 20.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HomeTab.ANIME -> {
                    val animeCategories = remember(state.seriesCategories) {
                        state.seriesCategories.filter {
                            it.uniqueKey.contains("anime", ignoreCase = true) ||
                                it.name.contains("anime", ignoreCase = true)
                        }
                    }
                    val gridState = rememberLazyGridState()
                    LaunchedEffect(gridState, state.selectedCategoryKey, state.filteredSeriesList.size, state.searchQuery) {
                        snapshotFlow {
                            val layout = gridState.layoutInfo
                            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
                            last to layout.totalItemsCount
                        }.collect { (last, total) ->
                            if (total > 0 && last >= total - 8 && state.searchQuery.isBlank()) {
                                vm.loadMoreSeries()
                            }
                        }
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 120.dp),
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
                    ) {
                        item(key = "anime_sort", span = { GridItemSpan(maxLineSpan) }) {
                            SortBar(selected = state.sortOrder, onSelect = { vm.setSortOrder(it) })
                        }
                        if (animeCategories.isNotEmpty()) {
                            item(key = "anime_cats", span = { GridItemSpan(maxLineSpan) }) {
                                CategoryBar(
                                    categories = animeCategories,
                                    selectedKey = state.selectedCategoryKey,
                                    onSelect = { vm.setCategory(it) }
                                )
                            }
                        }
                        items(state.filteredSeriesList, key = { "anime_${it.uniqueKey}" }) { series ->
                            PosterCard(
                                title = series.name,
                                imageUrl = series.coverUrl,
                                rating = series.tmdbRating.ifBlank { if (TmdbApi.isEnabled) "" else series.rating },
                                onClick = { vm.openSeries(series) }
                            )
                        }
                        if (state.searchQuery.isBlank()) {
                            item(key = "anime_load_more", span = { GridItemSpan(maxLineSpan) }) {
                                var btnFocused by remember { mutableStateOf(false) }
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (state.isLoadingMore) "Cargando más anime..." else "Cargar más anime",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .scale(if (btnFocused) 1.06f else 1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (btnFocused) Color(0xFF4C1D95) else Color(0xFF231636))
                                            .border(
                                                width = if (btnFocused) 3.dp else 1.dp,
                                                color = if (btnFocused) DoradoCalido else Color(0x44FFFFFF),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .onFocusChanged { btnFocused = it.isFocused }
                                            .focusable()
                                            .clickable { vm.loadMoreSeries() }
                                            .padding(horizontal = 20.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                HomeTab.FAVORITES -> {
                    FavoritesScreen(state = state, vm = vm, gridState = scrollStates.favoritesGrid)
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

@Composable
fun SectionHeader(title: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.verticalGradient(listOf(VioletaNeon, DoradoCalido)))
            )
            Spacer(Modifier.width(10.dp))
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }
        if (actionLabel != null && onAction != null) {
            var actionFocused by remember(title, actionLabel) { mutableStateOf(false) }
            Text(
                text = if (actionLabel.equals("Mezclar", ignoreCase = true)) "🔀 $actionLabel" else actionLabel,
                color = if (actionFocused) Color.White else RoseGold,
                fontSize = 13.sp,
                fontWeight = if (actionFocused) FontWeight.Bold else FontWeight.SemiBold,
                modifier = Modifier
                    .scale(if (actionFocused) 1.08f else 1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (actionFocused) Color(0xFF4C1D95) else Color(0x33231636))
                    .border(
                        width = if (actionFocused) 3.dp else 1.dp,
                        color = if (actionFocused) DoradoCalido else Color(0x33FFFFFF),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .onFocusChanged { actionFocused = it.isFocused }
                    .focusable()
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun PopularActorsRow(actors: List<TmdbApi.TmdbActor>, onActorClick: (TmdbApi.TmdbActor) -> Unit) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text("Actores populares", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(actors, key = { it.id }) { actor ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onActorClick(actor) }
                        .padding(vertical = 4.dp)
                ) {
                    AsyncImage(
                        model = actor.profileUrl,
                        contentDescription = actor.name,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, Color(0xFF3F3F46), CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        actor.name,
                        color = Color(0xFFD4D4D8),
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun Top10PosterCard(rank: Int, title: String, imageUrl: String, rating: String, onClick: () -> Unit) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .width(136.dp)
            .tvFocusBox(RoundedCornerShape(10.dp), focusedBg = Color(0xFF282834))
            .clip(RoundedCornerShape(10.dp))
            .background(NetflixCard)
            .clickable(onClick = onClick)
    ) {
        Box {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(210, 315)
                    .allowHardware(true)
                    .crossfade(false)
                    .build(),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(Color(0xFF23232A)),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD09090D))))
            )
            if (rating.isNotBlank() && rating != "0") {
                Text(
                    text = "★ $rating",
                    color = Color(0xFFFACC15),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xAA000000))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            Text(
                text = "$rank",
                color = Color.White,
                fontSize = 52.sp,
                fontWeight = FontWeight.Black,
                style = LocalTextStyle.current.copy(
                    shadow = Shadow(color = Color.Black, offset = Offset(3f, 3f), blurRadius = 10f)
                ),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 0.dp)
            )
        }
    }
}

@Composable
fun ContinueWatchingCard(item: WatchHistoryItem, onClick: () -> Unit) {
    val progress = if (item.durationMs > 0) (item.positionMs.toFloat() / item.durationMs).coerceIn(0.02f, 1f) else 0.1f
    fun fmt(ms: Long): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }
    Column(
        modifier = Modifier
            .width(208.dp)
            .tvFocusBox(RoundedCornerShape(10.dp), focusedBg = Color(0xFF282834))
            .clip(RoundedCornerShape(10.dp))
            .background(NetflixCard)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(116.dp)) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize().background(Color(0xFF1F1F28)),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0x22000000), Color(0xCC09090D))))
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(Color(0xAA000000))
                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(item.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${fmt(item.positionMs)} / ${fmt(item.durationMs)}", color = Color.LightGray, fontSize = 10.sp)
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(Color(0xFF2E2E38))) {
            Box(modifier = Modifier.fillMaxWidth(progress).fillMaxHeight().background(NetflixRed))
        }
    }
}

@Composable
fun FavoritesScreen(state: MainUiState, vm: MainViewModel, gridState: LazyGridState) {
    val favMovies = remember(state.vodMovies, state.favoriteKeys) {
        state.vodMovies.filter { it.uniqueKey in state.favoriteKeys }
    }
    val favSeries = remember(state.seriesList, state.favoriteKeys) {
        state.seriesList.filter { it.uniqueKey in state.favoriteKeys }
    }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        SectionHeader("Mis Favoritos (${favMovies.size + favSeries.size})")
        if (favMovies.isEmpty() && favSeries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Tocá ♡ Favorito en cualquier peli o serie para guardarla acá.", color = Color.Gray, fontSize = 14.sp)
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 120.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp)
            ) {
                items(favMovies, key = { "fav_m_${it.uniqueKey}" }) { movie ->
                    PosterCard(
                        title = movie.name,
                        imageUrl = movie.iconUrl,
                        rating = movie.tmdbRating.ifBlank { if (TmdbApi.isEnabled) "" else movie.rating },
                        onClick = { vm.openMovie(movie) }
                    )
                }
                items(favSeries, key = { "fav_s_${it.uniqueKey}" }) { series ->
                    PosterCard(
                        title = series.name,
                        imageUrl = series.coverUrl,
                        rating = series.tmdbRating.ifBlank { if (TmdbApi.isEnabled) "" else series.rating },
                        onClick = { vm.openSeries(series) }
                    )
                }
            }
        }
    }
}

@Composable
fun NetflixHomeFeed(state: MainUiState, vm: MainViewModel, listState: LazyListState) {
    val context = LocalContext.current
    val featuredMovie = remember(state.vodMovies, state.trendingMovies) {
        state.trendingMovies.firstOrNull { it.iconUrl.isNotBlank() }
            ?: state.vodMovies.filter { it.iconUrl.isNotBlank() }.maxByOrNull { it.added }
    }
    val recentSeries = remember(state.seriesList) {
        state.seriesList.sortedByDescending { it.lastModified }.take(20)
    }
    val genreCards = remember(state.homeSections) {
        state.homeSections.filter {
            val n = it.category.name.lowercase()
            n.contains("acci") || n.contains("come") || n.contains("terr") || n.contains("dram") || n.contains("anim") || n.contains("infan") || n.contains("cienc") || n.contains("susp")
        }.take(8)
    }
    var xmasSeed by remember { mutableStateOf(0) }
    val randomChristmas = remember(state.vodMovies, state.vodCategories, xmasSeed) {
        val xmasCatKeys = state.vodCategories
            .filter {
                val n = it.name.lowercase()
                n.contains("navidad") || n.contains("christmas") || n.contains("noel")
            }
            .map { it.uniqueKey }
            .toSet()
        state.vodMovies
            .filter { m ->
                val t = m.searchNorm
                m.effectiveCategoryKey in xmasCatKeys ||
                    m.allCategoryKeys.any { it in xmasCatKeys } ||
                    t.contains("navidad") || t.contains("christmas") || t.contains("grinch") ||
                    t.contains("santa claus") || t.contains("pobre angelito") || t.contains("home alone") ||
                    t.contains("klaus") || t.contains("expreso polar") || t.contains("polar express")
            }
            .shuffled()
            .take(15)
    }
    var terrorSeed by remember { mutableStateOf(0) }
    val randomHorror = remember(state.vodMovies, state.vodCategories, terrorSeed) {
        val horrorCatKeys = state.vodCategories
            .filter {
                val n = it.name.lowercase()
                n.contains("terror") || n.contains("horror") || n.contains("miedo") ||
                    n.contains("freddy") || n.contains("jason") || n.contains("chucky") ||
                    n.contains("jigsaw") || n.contains("insidious") || n.contains("jeepers")
            }
            .map { it.uniqueKey }
            .toSet()
        state.vodMovies
            .filter { m -> m.effectiveCategoryKey in horrorCatKeys || m.allCategoryKeys.any { it in horrorCatKeys } }
            .shuffled()
            .take(15)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        if (featuredMovie != null) {
            item {
                LaunchedEffect(featuredMovie.uniqueKey) {
                    vm.loadHeroTmdb(featuredMovie)
                }
                val heroUrl = state.heroTmdb?.backdropUrl?.takeIf { it.isNotBlank() } ?: featuredMovie.iconUrl
                val heroLogo = state.heroTmdb?.logoUrl?.takeIf { it.isNotBlank() }
                val heroOverview = state.heroTmdb?.overview?.takeIf { it.isNotBlank() }.orEmpty()
                val heroMeta = listOfNotNull(
                    (state.heroTmdb?.rating?.takeIf { it.isNotBlank() } ?: featuredMovie.tmdbRating.takeIf { it.isNotBlank() })?.let { "★ $it" },
                    state.heroTmdb?.year?.takeIf { it.isNotBlank() },
                    state.heroTmdb?.runtime?.takeIf { it.isNotBlank() }
                ).joinToString("  •  ")
                val isFav = featuredMovie.uniqueKey in state.favoriteKeys

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(heroUrl)
                            .size(720, 420)
                            .crossfade(false)
                            .build(),
                        contentDescription = featuredMovie.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x2209070D), Color(0x99160D20), NegroProfundo)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(NegroProfundo.copy(alpha = 0.85f), Color.Transparent)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        if (heroLogo != null) {
                            AsyncImage(
                                model = heroLogo,
                                contentDescription = featuredMovie.name,
                                modifier = Modifier.heightIn(max = 68.dp).widthIn(max = 250.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Text(
                                featuredMovie.name,
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (heroMeta.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(heroMeta, color = Color(0xFFFACC15), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (heroOverview.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                heroOverview,
                                color = Color(0xFFE4E4E7),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvActionButton(
                                text = "Reproducir ahora",
                                icon = Icons.Default.PlayArrow,
                                containerColor = VioletaPrincipal,
                                contentColor = BlancoNieve,
                                onClick = {
                                    if (featuredMovie.creds.cleanServer == "addons://local") {
                                        vm.openMovie(featuredMovie)
                                        return@TvActionButton
                                    }
                                    val fallbacks = featuredMovie.altSources.drop(1).map {
                                        XtreamApi.movieUrl(it.creds, it.streamId, it.extension)
                                    }
                                    PlayerActivity.launch(
                                        context,
                                        featuredMovie.name,
                                        XtreamApi.movieUrl(featuredMovie.creds, featuredMovie.streamId, featuredMovie.extension),
                                        extraFallbacks = fallbacks,
                                        historyKey = featuredMovie.uniqueKey,
                                        imageUrl = heroUrl,
                                        backdropUrl = heroUrl,
                                        logoUrl = heroLogo.orEmpty(),
                                        overview = heroOverview,
                                        mediaTypeLabel = "Película"
                                    )
                                }
                            )
                            TvActionButton(
                                text = if (isFav) "En favoritos" else "Favorito",
                                icon = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                containerColor = Color(0xFF22222B),
                                contentColor = if (isFav) NetflixRed else Color.White,
                                onClick = { vm.toggleFavorite(featuredMovie.uniqueKey) }
                            )
                            TvActionButton(
                                text = "Info",
                                icon = Icons.Default.Info,
                                containerColor = Color(0xFF22222B),
                                contentColor = Color.White,
                                onClick = { vm.openMovie(featuredMovie) }
                            )
                        }
                    }
                }
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { TvChip("Inicio", selected = true, onClick = {}) }
                item { TvChip("Películas", selected = false, onClick = { vm.selectTab(HomeTab.MOVIES) }) }
                item { TvChip("Series", selected = false, onClick = { vm.selectTab(HomeTab.SERIES) }) }
                item { TvChip("Anime", selected = false, onClick = { vm.selectTab(HomeTab.ANIME) }) }
                item { TvChip("Favoritos", selected = false, onClick = { vm.selectTab(HomeTab.FAVORITES) }) }
                item { TvChip("TV en Vivo", selected = false, onClick = { vm.selectTab(HomeTab.LIVE) }) }
            }
        }

        if (state.trendingMovies.isNotEmpty()) {
            item {
                Column {
                    SectionHeader("Los 10 del momento", "Ver todo") {
                        vm.selectTab(HomeTab.MOVIES)
                        vm.setSortOrder(SortOrder.POPULAR)
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val top10 = state.trendingMovies.take(10)
                        items(top10.size, key = { idx -> "top10_${top10[idx].uniqueKey}" }) { idx ->
                            val movie = top10[idx]
                            Top10PosterCard(
                                rank = idx + 1,
                                title = movie.name,
                                imageUrl = movie.iconUrl,
                                rating = movie.tmdbRating,
                                onClick = { vm.openMovie(movie) }
                            )
                        }
                    }
                }
            }
        }

        if (state.watchHistory.isNotEmpty()) {
            item {
                Column {
                    SectionHeader("Seguir viendo")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.watchHistory, key = { "hist_${it.key}" }) { item ->
                            ContinueWatchingCard(item = item) {
                                PlayerActivity.launch(
                                    context = context,
                                    title = item.title,
                                    url = item.url,
                                    historyKey = item.key,
                                    imageUrl = item.imageUrl,
                                    startPositionMs = item.positionMs
                                )
                            }
                        }
                    }
                }
            }
        }

        if (genreCards.isNotEmpty()) {
            item {
                Column {
                    SectionHeader("Explora por género", "Ver todo") { vm.selectTab(HomeTab.MOVIES) }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(genreCards, key = { "genre_${it.category.uniqueKey}" }) { sec ->
                            val bgImg = sec.items.firstOrNull { it.iconUrl.isNotBlank() }?.iconUrl.orEmpty()
                            Box(
                                modifier = Modifier
                                    .width(164.dp)
                                    .height(84.dp)
                                    .tvFocusBox(RoundedCornerShape(10.dp), focusedBg = Color(0xFF282834))
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NetflixCard)
                                    .clickable { vm.selectTab(HomeTab.MOVIES, sec.category.uniqueKey) }
                            ) {
                                if (bgImg.isNotBlank()) {
                                    AsyncImage(
                                        model = bgImg,
                                        contentDescription = sec.category.name,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Brush.horizontalGradient(listOf(Color(0xDD09090D), Color(0x5509090D))))
                                )
                                Text(
                                    sec.category.name,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (randomChristmas.isNotEmpty()) {
            item {
                Column {
                    SectionHeader("Especial Año Nuevo · Al azar", "Mezclar") {
                        xmasSeed++
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(randomChristmas, key = { "xmas_${xmasSeed}_${it.uniqueKey}" }) { movie ->
                            Box(Modifier.width(126.dp)) {
                                PosterCard(
                                    title = movie.name,
                                    imageUrl = movie.iconUrl,
                                    rating = movie.tmdbRating.ifBlank { if (TmdbApi.isEnabled) "" else movie.rating },
                                    onClick = { vm.openMovie(movie) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (randomHorror.isNotEmpty()) {
            item {
                Column {
                    SectionHeader("Noche de Terror · Al azar", "Mezclar") {
                        terrorSeed++
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(randomHorror, key = { "hor_${terrorSeed}_${it.uniqueKey}" }) { movie ->
                            Box(Modifier.width(126.dp)) {
                                PosterCard(
                                    title = movie.name,
                                    imageUrl = movie.iconUrl,
                                    rating = movie.tmdbRating.ifBlank { if (TmdbApi.isEnabled) "" else movie.rating },
                                    onClick = { vm.openMovie(movie) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.trendingSeries.isNotEmpty()) {
            item {
                Column {
                    SectionHeader("Tendencias · Series", "Ver todo") {
                        vm.selectTab(HomeTab.SERIES)
                        vm.setSortOrder(SortOrder.POPULAR)
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.trendingSeries, key = { "tr_ser_${it.uniqueKey}" }) { series ->
                            Box(Modifier.width(126.dp)) {
                                PosterCard(
                                    title = series.name,
                                    imageUrl = series.coverUrl,
                                    rating = series.tmdbRating,
                                    onClick = { vm.openSeries(series) }
                                )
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
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(section.items, key = { it.uniqueKey }) { movie ->
                        Box(modifier = Modifier.width(124.dp)) {
                            PosterCard(
                                title = movie.name,
                                imageUrl = movie.iconUrl,
                                rating = movie.tmdbRating.ifBlank { if (TmdbApi.isEnabled) "" else movie.rating },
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
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentSeries, key = { it.uniqueKey }) { series ->
                            Box(modifier = Modifier.width(124.dp)) {
                                PosterCard(
                                    title = series.name,
                                    imageUrl = series.coverUrl,
                                    rating = series.tmdbRating.ifBlank { if (TmdbApi.isEnabled) "" else series.rating },
                                    onClick = { vm.openSeries(series) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SortBar(
    selected: SortOrder,
    onSelect: (SortOrder) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = Modifier.padding(bottom = 4.dp)
    ) {
        items(SortOrder.entries) { order ->
            TvChip(label = order.label, selected = selected == order, onClick = { onSelect(order) })
        }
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
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = Modifier.padding(bottom = 10.dp)
    ) {
        item {
            TvChip(label = "Todas", selected = selectedKey == "ALL", onClick = { onSelect("ALL") })
        }
        items(categories, key = { it.uniqueKey }) { cat ->
            TvChip(label = cat.name, selected = selectedKey == cat.uniqueKey, onClick = { onSelect(cat.uniqueKey) })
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
    val context = LocalContext.current
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .scale(if (focused) 1.06f else 1f)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (focused) Color(0xDD211234) else Color(0x99120B1B)
            )
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) DoradoCalido else GlassBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
    ) {
        Box {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(260, 390)
                    .crossfade(false)
                    .build(),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(Color(0xFF1A1324)),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0A0610))))
            )
            if (rating.isNotBlank() && rating != "0") {
                Text(
                    text = "★ $rating",
                    color = DoradoCalido,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xB809060F))
                        .border(0.75.dp, GlassGoldBorder, RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Text(
            text = title,
            color = if (focused) Color.White else BlancoNieve.copy(alpha = 0.90f),
            fontSize = 12.sp,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            lineHeight = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun UnifiedSearchScreen(
    state: MainUiState,
    vm: MainViewModel
) {
    val q = state.searchQuery.trim()
    val showMovies = state.searchFilter == "ALL" || state.searchFilter == "MOVIES"
    val showSeries = state.searchFilter == "ALL" || state.searchFilter == "SERIES"

    data class SearchResultItem(
        val key: String,
        val title: String,
        val imageUrl: String,
        val rating: String,
        val isSeries: Boolean,
        val movie: VodMovie? = null,
        val series: SeriesItem? = null
    )

    val combined = remember(state.globalSearchMovies, state.globalSearchSeries, state.searchFilter, q) {
        val mItems = if (showMovies) {
            state.globalSearchMovies.map {
                SearchResultItem("m_${it.uniqueKey}", it.name, it.iconUrl, it.tmdbRating.ifBlank { it.rating }, false, movie = it)
            }
        } else emptyList()
        val sItems = if (showSeries) {
            state.globalSearchSeries.map {
                SearchResultItem("s_${it.uniqueKey}", it.name, it.coverUrl, it.tmdbRating.ifBlank { it.rating }, true, series = it)
            }
        } else emptyList()
        mItems + sItems
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            TvChip("Todo", selected = state.searchFilter == "ALL", onClick = { vm.setSearchFilter("ALL") })
            TvChip("Películas", selected = state.searchFilter == "MOVIES", onClick = { vm.setSearchFilter("MOVIES") })
            TvChip("Series", selected = state.searchFilter == "SERIES", onClick = { vm.setSearchFilter("SERIES") })
        }

        val searchCtx = LocalContext.current
        val searchPrefs = remember { PrefsManager(searchCtx) }
        var searchHistory by remember { mutableStateOf(searchPrefs.getSearchHistory()) }

        if (q.length < 2) {
            if (searchHistory.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Búsquedas recientes", color = DoradoCalido, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    TvChip("Limpiar", selected = false, onClick = {
                        searchPrefs.clearSearchHistory()
                        searchHistory = emptyList()
                    })
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    items(searchHistory) { h ->
                        TvChip(label = h, selected = false, onClick = { vm.setSearch(h) })
                    }
                }
            }
            Text(
                "Escribí al menos 2 letras para buscar películas y series juntas (catálogo local + TMDB).",
                color = Color.LightGray,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            if (state.popularActors.isNotEmpty()) {
                Text("Populares", color = RoseGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.trendingMovies.take(10)) { m ->
                        TvChip(m.name, selected = false, onClick = { vm.setSearch(m.name) })
                    }
                }
            }
        } else if (state.isSearchingGlobal && combined.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color(0xFFB94AFF))
                    Spacer(Modifier.height(10.dp))
                    Text("Buscando películas y series...", color = Color.LightGray, fontSize = 13.sp)
                }
            }
        } else if (combined.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sin resultados para «$q».", color = Color.Gray, fontSize = 14.sp)
            }
        } else {
            Text(
                text = "${combined.size} resultados" + if (state.isSearchingGlobal) " (buscando más en TMDB...)" else "",
                color = Color(0xFFC084FC),
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 115.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(combined, key = { it.key }) { item ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(NetflixCard)
                            .clickable {
                                if (item.isSeries) {
                                    item.series?.let { vm.openSeries(it) }
                                } else {
                                    item.movie?.let { vm.openMovie(it) }
                                }
                            }
                            .padding(bottom = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.68f)
                                .background(Color(0xFF1A1026))
                        ) {
                            if (item.imageUrl.isNotBlank()) {
                                AsyncImage(
                                    model = item.imageUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (item.isSeries) Color(0xCC8125C9) else Color(0xCCA91F38))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    if (item.isSeries) "SERIE" else "PELI",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = item.title,
                            color = Color.White,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        if (item.rating.isNotBlank()) {
                            Text(
                                text = "★ ${item.rating}",
                                color = DoradoCalido,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MovieDetailScreen(
    movie: VodMovie,
    details: VodDetails?,
    isLoading: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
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
                .height(250.dp)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(heroImage)
                    .size(720, 405)
                    .crossfade(false)
                    .build(),
                contentDescription = movie.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0x55000000), NetflixBg)))
            )
            Box(
                modifier = Modifier
                    .padding(14.dp)
                    .align(Alignment.TopStart)
                    .tvFocusBox(RoundedCornerShape(24.dp), focusedBg = NetflixRed)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0x99000000))
                    .clickable(onClick = onBack)
                    .padding(10.dp)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
        }

        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val logoUrl = details?.logoUrl?.takeIf { it.isNotBlank() }
            if (logoUrl != null) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = movie.name,
                    modifier = Modifier.heightIn(max = 76.dp).widthIn(max = 280.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text(movie.name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }

            val shownRating = details?.tmdbRating?.takeIf { it.isNotBlank() }
                ?: movie.rating.takeIf { it.isNotBlank() && it != "0" }
            val metaParts = listOfNotNull(
                details?.releaseDate?.takeIf { it.isNotBlank() },
                details?.duration?.takeIf { it.isNotBlank() },
                shownRating?.let { "★ $it" }
            )
            if (metaParts.isNotEmpty()) {
                Text(metaParts.joinToString("  •  "), color = Color.LightGray, fontSize = 13.sp)
            }

            var addonStreams by remember(movie.uniqueKey) { mutableStateOf<List<AddonStream>>(emptyList()) }
            var loadingAddons by remember(movie.uniqueKey) { mutableStateOf(false) }
            var addonsChecked by remember(movie.uniqueKey) { mutableStateOf(false) }
            val imdbId = details?.imdbId.orEmpty()
            LaunchedEffect(movie.uniqueKey, imdbId) {
                if (imdbId.isNotBlank()) {
                    loadingAddons = true
                    addonsChecked = false
                    val addons = PrefsManager(context).getAddons()
                    addonStreams = StremioAddonClient.fetchStreams(addons, "movie", imdbId)
                    loadingAddons = false
                    addonsChecked = true
                }
            }
            val isAddonsOnlyMovie = movie.creds.cleanServer == "addons://local"
            var xtreamSources by remember(movie.uniqueKey) { mutableStateOf<List<VodMovie>>(emptyList()) }
            var xtreamLoading by remember(movie.uniqueKey) { mutableStateOf(false) }
            var xtreamStatus by remember(movie.uniqueKey) { mutableStateOf("") }
            LaunchedEffect(movie.uniqueKey, movie.name, details?.plot) {
                val servers = PrefsManager(context).getSavedServersForLookup()
                if (servers.isEmpty()) {
                    xtreamLoading = false
                    xtreamStatus = "Xtream: sin servidor guardado"
                } else {
                    xtreamLoading = true
                    xtreamStatus = "Xtream: buscando en tu servidor..."
                    val candidates = listOfNotNull(movie.name, movie.name.substringBefore(":").takeIf { it != movie.name })
                    val res = com.fortv.player.data.XtreamVodLookup.findMatches(servers, candidates)
                    xtreamSources = res.matches
                    xtreamStatus = res.status
                    xtreamLoading = false
                }
            }
            var showSourcesDialog by remember(movie.uniqueKey) { mutableStateOf(false) }
            var showNoLatinoDialog by remember(movie.uniqueKey) { mutableStateOf(false) }

            data class PlayCandidate(
                val label: String,
                val url: String,
                val sourceTag: String,
                val score: Int,
                val isLatino: Boolean,
                val isXtream: Boolean,
                val isCam: Boolean
            )
            val allCandidates = remember(addonStreams, xtreamSources) {
                val healthPrefs = PrefsManager(context)
                val healthJson = healthPrefs.getSourceHealthJson()
                val addonCands = addonStreams.map { st ->
                    val s = StremioAddonClient.scoreStream(st, healthPrefs.getSourceHealthBonusFrom(healthJson, st.addonName, st.url))
                    val cleanInfo = "${st.title} — ${st.info}".replace("\n", " ").replace(" · ", " ").trim().take(85)
                    PlayCandidate(
                        label = "${st.addonName} · $cleanInfo",
                        url = st.url,
                        sourceTag = st.addonName,
                        score = s,
                        isLatino = StremioAddonClient.isExplicitLatino(st),
                        isXtream = false,
                        isCam = StremioAddonClient.isCamOrLowQualityRip(st)
                    )
                }
                // Xtream solo como opción manual en Fuentes / Calidad (no pisa a los addons en Play)
                val xtreamCands = xtreamSources.map { src ->
                    val url = XtreamApi.movieUrl(src.creds, src.streamId, src.extension)
                    PlayCandidate(
                        label = "Xtream (Manual) · ${src.creds.hostLabel} · ${src.extension.uppercase()}",
                        url = url,
                        sourceTag = src.creds.hostLabel,
                        score = -999,
                        isLatino = false,
                        isXtream = true,
                        isCam = false
                    )
                }
                (addonCands + xtreamCands).sortedByDescending { it.score }
            }

            val automaticLatinoCandidates = remember(allCandidates) {
                allCandidates.filter { it.isLatino && !it.isXtream && !it.isCam }
                    .sortedByDescending { it.score }
            }

            LaunchedEffect(automaticLatinoCandidates.firstOrNull()?.url) {
                automaticLatinoCandidates.firstOrNull()?.url?.let { PlayerActivity.prewarmUrl(it) }
            }
            val trailerUrl = details?.trailerUrl?.takeIf { it.isNotBlank() }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TvActionButton(
                    text = if (loadingAddons && allCandidates.isEmpty()) "Buscando..." else "Play",
                    icon = Icons.Default.PlayArrow,
                    containerColor = Color.White,
                    contentColor = Color.Black,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val best = automaticLatinoCandidates.firstOrNull()
                        if (best == null) {
                            showNoLatinoDialog = true
                        } else {
                            val fallbacks = automaticLatinoCandidates.drop(1).map { it.url }.distinct().take(6)
                            PlayerActivity.launch(
                                context,
                                movie.name,
                                best.url,
                                extraFallbacks = fallbacks,
                                historyKey = movie.uniqueKey,
                                imageUrl = heroImage,
                                backdropUrl = heroImage,
                                logoUrl = details?.logoUrl.orEmpty(),
                                overview = details?.plot.orEmpty(),
                                mediaTypeLabel = "Película · ${best.sourceTag} · Latino",
                                sourceHintLatino = best.isLatino,
                                qualityLabels = allCandidates.map { it.label },
                                qualityUrls = allCandidates.map { it.url },
                                imdbId = imdbId,
                                contentType = "movie"
                            )
                        }
                    }
                )
                TvActionButton(
                    text = "Fuentes",
                    icon = Icons.Default.Tune,
                    containerColor = Color(0xFF272730),
                    contentColor = Color.White,
                    onClick = { showSourcesDialog = true }
                )
                TvActionButton(
                    text = if (isFavorite) "♥" else "♡",
                    icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    containerColor = Color(0xFF272730),
                    contentColor = if (isFavorite) NetflixRed else Color.White,
                    onClick = onToggleFavorite
                )
                if (trailerUrl != null) {
                    TvActionButton(
                        text = "Tráiler",
                        icon = Icons.Default.Movie,
                        containerColor = Color(0xFF272730),
                        contentColor = Color.White,
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(trailerUrl)))
                            }
                        }
                    )
                }
            }

            if (loadingAddons) {
                Text("Buscando fuentes en latino...", color = DoradoCalido, fontSize = 12.sp)
            } else if (allCandidates.isEmpty() && addonsChecked) {
                Text("No se encontraron enlaces disponibles ($imdbId).", color = Color.Gray, fontSize = 11.sp)
            } else if (automaticLatinoCandidates.isNotEmpty()) {
                val top = automaticLatinoCandidates.first()
                Text(
                    "Play automático: ${top.label}",
                    color = Color(0xFFC084FC),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (allCandidates.isNotEmpty()) {
                Text(
                    "Sin latino declarado · Tocá Play para confirmar o abrí Fuentes",
                    color = DoradoCalido,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (showNoLatinoDialog) {
                AlertDialog(
                    onDismissRequest = { showNoLatinoDialog = false },
                    containerColor = Color(0xF0120B1C),
                    title = {
                        Text("No encontramos latino confirmado", color = Color.White, fontWeight = FontWeight.Bold)
                    },
                    text = {
                        Text(
                            when {
                                loadingAddons || xtreamLoading ->
                                    "Todavía estamos buscando fuentes. Podés revisar la lista completa o esperar unos segundos."
                                allCandidates.isEmpty() ->
                                    "No encontramos fuentes disponibles para esta película."
                                else ->
                                    "No hay una fuente no-CAM marcada como latino. ¿Querés elegir una manualmente o reproducir igual la mejor alternativa?"
                            },
                            color = Color.LightGray
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showNoLatinoDialog = false
                            showSourcesDialog = true
                        }) {
                            Text("Ver todas las fuentes", color = DoradoCalido)
                        }
                    },
                    dismissButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val alt = allCandidates.firstOrNull()
                            if (alt != null) {
                                TextButton(onClick = {
                                    showNoLatinoDialog = false
                                    val fallbacks = allCandidates.filter { it.url != alt.url }.map { it.url }.distinct().take(6)
                                    PlayerActivity.launch(
                                        context,
                                        movie.name,
                                        alt.url,
                                        extraFallbacks = fallbacks,
                                        historyKey = movie.uniqueKey,
                                        imageUrl = heroImage,
                                        backdropUrl = heroImage,
                                        logoUrl = details?.logoUrl.orEmpty(),
                                        overview = details?.plot.orEmpty(),
                                        mediaTypeLabel = "Película · ${alt.sourceTag}",
                                        sourceHintLatino = alt.isLatino,
                                        qualityLabels = allCandidates.map { it.label },
                                        qualityUrls = allCandidates.map { it.url },
                                        imdbId = imdbId,
                                        contentType = "movie"
                                    )
                                }) {
                                    Text("Reproducir igual", color = Color.White)
                                }
                            }
                            TextButton(onClick = { showNoLatinoDialog = false }) {
                                Text("Cancelar", color = Color.LightGray)
                            }
                        }
                    }
                )
            }

            if (showSourcesDialog) {
                AlertDialog(
                    onDismissRequest = { showSourcesDialog = false },
                    containerColor = Color(0xF0120B1C),
                    title = {
                        Text(
                            "Elegir fuente (${allCandidates.size})",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        if (allCandidates.isEmpty()) {
                            Text(
                                if (loadingAddons) "Todavía buscando enlaces..." else "Sin fuentes disponibles.",
                                color = Color.LightGray,
                                fontSize = 13.sp
                            )
                        } else {
                            val shownCandidates = remember(allCandidates) {
                                val addonsTop = allCandidates.filter { it.score > -900 }.take(20)
                                val xtreamManual = allCandidates.filter { it.score <= -900 }
                                addonsTop + xtreamManual
                            }
                            val listScroll = rememberScrollState()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 360.dp)
                                    .verticalScroll(listScroll),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                shownCandidates.forEachIndexed { idx, cand ->
                                    val isBest = cand.url == automaticLatinoCandidates.firstOrNull()?.url
                                    var rowFocused by remember(cand.url, idx) { mutableStateOf(false) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    rowFocused -> Color(0xFF4C1D95)
                                                    isBest -> Color(0xFF35105B)
                                                    else -> Color(0xFF231636)
                                                }
                                            )
                                            .border(
                                                width = if (rowFocused) 3.dp else 1.dp,
                                                color = if (rowFocused) DoradoCalido else if (isBest) Color(0x88B94AFF) else Color(0x22FFFFFF),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .onFocusChanged { rowFocused = it.isFocused }
                                            .focusable()
                                            .clickable {
                                                showSourcesDialog = false
                                                val rest = allCandidates.filter { it.url != cand.url }.map { it.url }.distinct().take(6)
                                                PlayerActivity.launch(
                                                    context,
                                                    movie.name,
                                                    cand.url,
                                                    extraFallbacks = rest,
                                                    historyKey = movie.uniqueKey,
                                                    imageUrl = heroImage,
                                                    backdropUrl = heroImage,
                                                    logoUrl = details?.logoUrl.orEmpty(),
                                                    overview = details?.plot.orEmpty(),
                                                    mediaTypeLabel = "Película · ${cand.sourceTag}",
                                                    sourceHintLatino = cand.isLatino,
                                                    qualityLabels = allCandidates.map { it.label },
                                                    qualityUrls = allCandidates.map { it.url },
                                                    imdbId = imdbId,
                                                    contentType = "movie"
                                                )
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isBest) "★ ${cand.label}" else cand.label,
                                            color = if (cand.score <= -900) DoradoCalido else Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = if (rowFocused || isBest || cand.score <= -900) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                if (xtreamSources.isEmpty() && xtreamStatus.isNotBlank()) {
                                    Text(
                                        text = xtreamStatus,
                                        color = if (xtreamLoading) DoradoCalido else Color(0xFF9E94AD),
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TvActionButton(
                            text = "Cerrar",
                            containerColor = Color(0xFF35105B),
                            onClick = { showSourcesDialog = false }
                        )
                    }
                )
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
    var addonDialogEp by remember { mutableStateOf<EpisodeItem?>(null) }
    var addonDialogStreams by remember { mutableStateOf<List<AddonStream>>(emptyList()) }
    var addonDialogLoading by remember { mutableStateOf(false) }

    LaunchedEffect(addonDialogEp?.id) {
        val ep = addonDialogEp ?: return@LaunchedEffect
        val imdb = details?.imdbId.orEmpty()
        if (imdb.isNotBlank()) {
            addonDialogLoading = true
            val addons = PrefsManager(context).getAddons()
            addonDialogStreams = StremioAddonClient.fetchStreams(addons, "series", "$imdb:${ep.season}:${ep.episodeNum}")
            addonDialogLoading = false
        }
    }

    if (addonDialogEp != null) {
        val ep = addonDialogEp!!
        AlertDialog(
            onDismissRequest = { addonDialogEp = null },
            containerColor = NegroViolaceo,
            titleContentColor = BlancoNieve,
            title = { Text("Addons · T${ep.season}E${ep.episodeNum}", fontWeight = FontWeight.Bold) },
            text = {
                if (addonDialogLoading) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = VioletaNeon)
                        Text("Buscando enlaces en Addons...", color = DoradoCalido, fontSize = 12.sp)
                    }
                } else if (addonDialogStreams.isEmpty()) {
                    Text("No se encontraron enlaces directos en tus addons activos.", color = Color.LightGray, fontSize = 13.sp)
                } else {
                    val epCodeA = String.format(Locale.US, "s%02de%02d", ep.season, ep.episodeNum)
                    val epCodeB = "${ep.season}x${String.format(Locale.US, "%02d", ep.episodeNum)}"
                    val epCodeC = "${ep.season}x${ep.episodeNum}"
                    val ranked = remember(addonDialogStreams, ep.season, ep.episodeNum) {
                        val healthPrefs = PrefsManager(context)
                        val healthJson = healthPrefs.getSourceHealthJson()
                        addonDialogStreams.sortedByDescending { st ->
                            val hay = "${st.title} ${st.info}".lowercase(Locale.ROOT)
                            val epMatch = hay.contains(epCodeA) || hay.contains(epCodeB) || hay.contains(epCodeC)
                            (if (epMatch) 2000 else 0) + StremioAddonClient.scoreStream(st, healthPrefs.getSourceHealthBonusFrom(healthJson, st.addonName, st.url))
                        }.take(20)
                    }
                    val labels = ranked.map { st ->
                        val infoClean = "${st.title} · ${st.info}".replace("\n", " ").trim().take(85)
                        "${st.addonName} · $infoClean"
                    }
                    val urls = ranked.map { it.url }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ranked.forEachIndexed { idx, st ->
                            var rowFocused by remember(st.url, idx) { mutableStateOf(false) }
                            val label = labels[idx]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (rowFocused) Color(0xFF4C1D95) else if (idx == 0) Color(0xFF35105B) else Color(0xFF231636))
                                    .border(
                                        width = if (rowFocused) 3.dp else 1.dp,
                                        color = if (rowFocused) DoradoCalido else if (idx == 0) Color(0x88B94AFF) else Color(0x22FFFFFF),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .onFocusChanged { rowFocused = it.isFocused }
                                    .focusable()
                                    .clickable {
                                        addonDialogEp = null
                                        val rest = urls.filter { it != st.url }.distinct().take(6)
                                        val epImdb = details?.imdbId.orEmpty()
                                        val sortedEps = episodesBySeason.keys.sorted().flatMap { s ->
                                            episodesBySeason[s].orEmpty().sortedBy { it.episodeNum }
                                        }
                                        val curIdx = sortedEps.indexOfFirst { it.id == ep.id }.coerceAtLeast(0)
                                        val remainingAddon = if (epImdb.isNotBlank()) sortedEps.drop(curIdx + 1) else emptyList()
                                        val allAddonUrls = if (epImdb.isNotBlank()) {
                                            sortedEps.mapIndexed { i, item ->
                                                if (i == curIdx) st.url else "addon://$epImdb:${item.season}:${item.episodeNum}"
                                            }
                                        } else emptyList()
                                        val allAddonTitles = sortedEps.map { "${series.name} - T${it.season}E${it.episodeNum}" }
                                        val allAddonKeys = sortedEps.map { "${series.uniqueKey}_ep_${it.id}_addon" }
                                        PlayerActivity.launch(
                                            context,
                                            "${series.name} - T${ep.season}E${ep.episodeNum}",
                                            st.url,
                                            extraFallbacks = rest,
                                            nextUrls = remainingAddon.map { "addon://$epImdb:${it.season}:${it.episodeNum}" },
                                            nextTitles = remainingAddon.map { "${series.name} - T${it.season}E${it.episodeNum}" },
                                            historyKey = "${series.uniqueKey}_ep_${ep.id}_addon",
                                            imageUrl = ep.imageUrl.ifBlank { series.coverUrl },
                                            backdropUrl = details?.backdropUrl?.ifBlank { series.coverUrl } ?: series.coverUrl,
                                            logoUrl = details?.logoUrl.orEmpty(),
                                            overview = details?.plot ?: series.plot,
                                            mediaTypeLabel = "Serie · ${st.addonName}",
                                            sourceHintLatino = StremioAddonClient.isExplicitLatino(st),
                                            qualityLabels = labels,
                                            qualityUrls = urls,
                                            imdbId = epImdb,
                                            contentType = "series",
                                            allEpisodeUrls = allAddonUrls,
                                            allEpisodeTitles = allAddonTitles,
                                            allEpisodeKeys = allAddonKeys,
                                            currentEpIndex = curIdx
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (idx == 0) "★ $label" else label,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (rowFocused || idx == 0) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { addonDialogEp = null }) {
                    Text("Cerrar", color = Color(0xFFB8A9CE))
                }
            }
        )
    }
    val heroImage = details?.backdropUrl?.takeIf { it.isNotBlank() } ?: series.coverUrl

    Column(modifier = Modifier.fillMaxSize().background(NetflixBg)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(heroImage)
                    .size(720, 405)
                    .crossfade(false)
                    .build(),
                contentDescription = series.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0x55000000), NetflixBg)))
            )
            Box(
                modifier = Modifier
                    .padding(14.dp)
                    .align(Alignment.TopStart)
                    .tvFocusBox(RoundedCornerShape(24.dp), focusedBg = NetflixRed)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0x99000000))
                    .clickable(onClick = onBack)
                    .padding(10.dp)
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            val seriesLogo = details?.logoUrl?.takeIf { it.isNotBlank() }
            if (seriesLogo != null) {
                AsyncImage(
                    model = seriesLogo,
                    contentDescription = series.name,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                        .heightIn(max = 68.dp)
                        .widthIn(max = 250.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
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
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            val plot = details?.plot?.takeIf { it.isNotBlank() } ?: series.plot
            if (plot.isNotBlank()) {
                Text(plot, color = Color(0xFFD4D4D8), fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
            }
            val seriesTrailer = details?.trailerUrl?.takeIf { it.isNotBlank() }
            if (seriesTrailer != null) {
                TvChip(
                    label = "▶ Ver tráiler",
                    selected = false,
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(seriesTrailer)))
                        }
                    }
                )
                Spacer(Modifier.height(6.dp))
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NetflixRed)
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                    items(seasons) { s ->
                        TvChip(label = "Temporada $s", selected = selectedSeason == s, onClick = { selectedSeason = s })
                    }
                }
                Spacer(Modifier.height(10.dp))
                val episodes = episodesBySeason[selectedSeason].orEmpty()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(episodes, key = { it.id }) { ep ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NetflixCard)
                                .border(0.75.dp, GlassBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .tvFocusBox(RoundedCornerShape(8.dp), focusedBg = Color(0xFF282834), scaleOnFocus = 1.01f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .focusable()
                                    .clickable {
                                        if (series.creds.cleanServer == "addons://local") {
                                            addonDialogEp = ep
                                            addonDialogLoading = true
                                            addonDialogStreams = emptyList()
                                            return@clickable
                                        }
                                        val allSeasonsEps = episodesBySeason.keys.sorted().flatMap { s ->
                                            episodesBySeason[s].orEmpty().sortedBy { it.episodeNum }
                                        }
                                        val idx = allSeasonsEps.indexOfFirst { it.id == ep.id }.coerceAtLeast(0)
                                        val remaining = allSeasonsEps.drop(idx + 1)
                                        PlayerActivity.launch(
                                            context,
                                            "${series.name} - T${ep.season}E${ep.episodeNum}",
                                            XtreamApi.seriesUrl(series.creds, ep.id, ep.extension),
                                            nextUrls = remaining.map { XtreamApi.seriesUrl(series.creds, it.id, it.extension) },
                                            nextTitles = remaining.map { "${series.name} - T${it.season}E${it.episodeNum}" },
                                            historyKey = "${series.uniqueKey}_ep_${ep.id}",
                                            imageUrl = ep.imageUrl.ifBlank { series.coverUrl },
                                            backdropUrl = details?.backdropUrl?.ifBlank { series.coverUrl } ?: series.coverUrl,
                                            logoUrl = details?.logoUrl.orEmpty(),
                                            overview = plot,
                                            mediaTypeLabel = "Serie",
                                            allEpisodeUrls = allSeasonsEps.map { XtreamApi.seriesUrl(series.creds, it.id, it.extension) },
                                            allEpisodeTitles = allSeasonsEps.map { "${series.name} - T${it.season}E${it.episodeNum}" },
                                            allEpisodeKeys = allSeasonsEps.map { "${series.uniqueKey}_ep_${it.id}" },
                                            currentEpIndex = idx
                                        )
                                    }
                                    .padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (ep.imageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(ep.imageUrl)
                                            .size(210, 124)
                                            .crossfade(false)
                                            .build(),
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
                            if (!details?.imdbId.isNullOrBlank()) {
                                TvChip(
                                    label = "Addons",
                                    selected = false,
                                    onClick = {
                                        addonDialogEp = ep
                                        addonDialogLoading = true
                                        addonDialogStreams = emptyList()
                                    }
                                )
                            }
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
    val ctx = LocalContext.current
    val updScope = rememberCoroutineScope()
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateStatusMsg by remember { mutableStateOf<String?>(null) }
    var manualUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var manualDownloading by remember { mutableStateOf(false) }
    var manualProgress by remember { mutableStateOf(0f) }
    var manualError by remember { mutableStateOf<String?>(null) }
    var serverLatencyMap by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var checkingHealth by remember { mutableStateOf(false) }
    var addonsList by remember { mutableStateOf(PrefsManager(ctx).getAddons()) }
    var showAddAddonDialog by remember { mutableStateOf(false) }
    val prefsMgr = remember(ctx) { PrefsManager(ctx) }
    var torboxKey by remember { mutableStateOf(prefsMgr.getTorBoxApiKey()) }
    var torboxStatus by remember { mutableStateOf<String?>(null) }
    var showTorBoxKeyDialog by remember { mutableStateOf(false) }
    var torboxKeyInput by remember { mutableStateOf("") }
    var showTorBoxCloudDialog by remember { mutableStateOf(false) }
    var showAddMagnetDialog by remember { mutableStateOf(false) }
    var magnetInput by remember { mutableStateOf("") }
    var torboxBusy by remember { mutableStateOf(false) }
    var torboxTorrents by remember { mutableStateOf<List<com.fortv.player.data.TorBoxTorrent>>(emptyList()) }
    var torboxCloudMsg by remember { mutableStateOf<String?>(null) }

    fun refreshTorBoxCloud() {
        if (torboxKey.isBlank()) {
            torboxCloudMsg = "Cargá primero tu API key de TorBox."
            return
        }
        torboxBusy = true
        torboxCloudMsg = "Cargando tu nube TorBox..."
        updScope.launch {
            val res = com.fortv.player.data.TorBoxClient.listMyTorrents(torboxKey)
            res.onSuccess { list ->
                torboxTorrents = list
                torboxCloudMsg = if (list.isEmpty()) "Tu nube está vacía. Pegá un magnet acá o en torbox.app." else null
            }.onFailure { err ->
                torboxCloudMsg = err.message ?: "No se pudo conectar con TorBox"
            }
            torboxBusy = false
        }
    }

    fun runHealthCheck() {
        if (checkingHealth || state.connectedServers.isEmpty()) return
        checkingHealth = true
        updScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val results = mutableMapOf<String, Long>()
            state.connectedServers.forEach { srv ->
                val start = System.currentTimeMillis()
                val ms = runCatching {
                    val req = okhttp3.Request.Builder()
                        .url("${srv.creds.cleanServer}/player_api.php?username=${srv.creds.username}&password=${srv.creds.password}")
                        .head()
                        .build()
                    XtreamApi.httpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful || resp.code in 200..499) System.currentTimeMillis() - start else -1L
                    }
                }.getOrDefault(-1L)
                results[srv.creds.id] = ms
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                serverLatencyMap = results
                checkingHealth = false
            }
        }
    }

    LaunchedEffect(state.connectedServers.size) {
        if (state.connectedServers.isNotEmpty() && serverLatencyMap.isEmpty()) {
            runHealthCheck()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(id = R.drawable.sabri_avatar),
                contentDescription = "Sabri",
                modifier = Modifier.size(56.dp).clip(CircleShape).border(2.dp, Brush.linearGradient(listOf(NetflixRed, RoseGold)), CircleShape),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Sabri Player", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("Servidores y Catálogo · v${BuildConfig.VERSION_NAME}", fontSize = 13.sp, color = RoseGold)
            }
        }
        Text(
            "Canales: ${state.liveChannels.size} · Películas: ${state.vodMovies.size} · Series: ${state.seriesList.size}",
            color = Color.LightGray,
            fontSize = 13.sp
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.connectedServers.forEach { srv ->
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
                            val ms = serverLatencyMap[srv.creds.id]
                            if (ms != null) {
                                val (lbl, col) = when {
                                    ms < 0 -> "● Sin respuesta" to Color(0xFFF87171)
                                    ms < 450 -> "● Rápido · ${ms} ms" to Color(0xFF4ADE80)
                                    ms < 1200 -> "● Normal · ${ms} ms" to DoradoCalido
                                    else -> "● Lento · ${ms} ms" to Color(0xFFF87171)
                                }
                                Text(lbl, color = col, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .tvFocusBox(RoundedCornerShape(8.dp), focusedBg = Color(0xFF3F1D1D))
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onRemoveServer(srv.creds.id) }
                                .padding(8.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Quitar servidor", tint = Color(0xFFF87171))
                        }
                    }
                }
            }
        }

        Text("Addons externos (Stremio / Nuvio)", color = RoseGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        addonsList.forEachIndexed { idx, addon ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(NetflixCard)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(addon.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    if (addon.locked) {
                        Text(
                            "Configurado por sistema • Protegido",
                            color = Color(0xFFC084FC),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(addon.manifestUrl, color = Color.Gray, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (addon.locked) {
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "Protegido",
                        tint = Color(0xFFC084FC),
                        modifier = Modifier.padding(horizontal = 8.dp).size(18.dp)
                    )
                } else {
                    Switch(
                        checked = addon.enabled,
                        onCheckedChange = { checked ->
                            val updated = addonsList.toMutableList().apply { set(idx, addon.copy(enabled = checked)) }
                            addonsList = updated
                            PrefsManager(ctx).saveAddons(updated)
                        }
                    )
                    IconButton(onClick = {
                        val updated = addonsList.filterIndexed { i, _ -> i != idx }
                        addonsList = updated
                        PrefsManager(ctx).saveAddons(updated)
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Quitar addon", tint = Color(0xFFF87171))
                    }
                }
            }
        }
        TvActionButton(
            text = "Agregar addon (manifest.json)",
            icon = Icons.Default.Extension,
            containerColor = Color(0xFF231636),
            modifier = Modifier.fillMaxWidth(),
            onClick = { showAddAddonDialog = true }
        )

        Spacer(Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF171024))
                .border(1.dp, if (torboxKey.isNotBlank()) DoradoCalido.copy(alpha = 0.45f) else Color(0x33FFFFFF), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("TorBox (Nube personal)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
                when {
                    torboxStatus != null -> torboxStatus!!
                    torboxKey.isNotBlank() -> "API key guardada de forma cifrada en este dispositivo."
                    else -> "Opcional: pegá tu API key para ver tu nube o reproducir tus propios magnets."
                },
                color = if (torboxKey.isNotBlank()) DoradoCalido else Color.LightGray,
                fontSize = 12.sp
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvActionButton(
                    text = if (torboxKey.isNotBlank()) "Cambiar key" else "Configurar key",
                    icon = Icons.Default.VpnKey,
                    containerColor = Color(0xFF231636),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        torboxKeyInput = torboxKey
                        showTorBoxKeyDialog = true
                    }
                )
                TvActionButton(
                    text = "Mi nube",
                    icon = Icons.Default.Cloud,
                    containerColor = if (torboxKey.isNotBlank()) VioletaOscuro else Color(0xFF27272A),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        showTorBoxCloudDialog = true
                        refreshTorBoxCloud()
                    }
                )
            }
        }

        if (showTorBoxKeyDialog) {
            AlertDialog(
                onDismissRequest = { showTorBoxKeyDialog = false },
                containerColor = Color(0xF0120B1C),
                title = { Text("API key de TorBox", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Se guarda cifrada localmente (Android Keystore). No se sube a GitHub ni al APK.",
                            color = Color.LightGray,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = torboxKeyInput,
                            onValueChange = { torboxKeyInput = it },
                            singleLine = true,
                            label = { Text("API key") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val cleaned = torboxKeyInput.trim()
                        if (cleaned.isBlank()) {
                            prefsMgr.clearTorBoxApiKey()
                            torboxKey = ""
                            torboxStatus = "Key eliminada"
                            showTorBoxKeyDialog = false
                        } else {
                            val ok = prefsMgr.saveTorBoxApiKey(cleaned)
                            if (ok) {
                                torboxKey = cleaned
                                torboxStatus = "Validando cuenta..."
                                showTorBoxKeyDialog = false
                                updScope.launch {
                                    com.fortv.player.data.TorBoxClient.checkAccount(cleaned)
                                        .onSuccess { info ->
                                            torboxStatus = "Conectado · ${info.planName} (${info.email})"
                                        }
                                        .onFailure { err ->
                                            torboxStatus = "Error: ${err.message ?: "key inválida"}"
                                        }
                                }
                            } else {
                                torboxStatus = "No se pudo cifrar la key en este dispositivo"
                                showTorBoxKeyDialog = false
                            }
                        }
                    }) {
                        Text("Guardar y probar", color = DoradoCalido)
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (torboxKey.isNotBlank()) {
                            TextButton(onClick = {
                                prefsMgr.clearTorBoxApiKey()
                                torboxKey = ""
                                torboxTorrents = emptyList()
                                torboxStatus = "Key eliminada"
                                showTorBoxKeyDialog = false
                            }) {
                                Text("Borrar", color = Color(0xFFF87171))
                            }
                        }
                        TextButton(onClick = { showTorBoxKeyDialog = false }) {
                            Text("Cancelar", color = Color.LightGray)
                        }
                    }
                }
            )
        }

        if (showTorBoxCloudDialog) {
            AlertDialog(
                onDismissRequest = { showTorBoxCloudDialog = false },
                containerColor = Color(0xF0120B1C),
                title = { Text("Mi nube TorBox", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TvChip(
                                label = if (torboxBusy) "Cargando..." else "Actualizar",
                                selected = false,
                                onClick = { if (!torboxBusy) refreshTorBoxCloud() }
                            )
                            TvChip(
                                label = "Pegar magnet",
                                selected = true,
                                onClick = {
                                    magnetInput = ""
                                    showAddMagnetDialog = true
                                }
                            )
                        }
                        if (torboxCloudMsg != null) {
                            Text(torboxCloudMsg!!, color = Color.LightGray, fontSize = 12.sp)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            torboxTorrents.forEach { t ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF1F1630))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        t.name,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val pct = (t.progress * 100).toInt().coerceIn(0, 100)
                                    val sizeTxt = com.fortv.player.data.TorBoxClient.formatSize(t.sizeBytes)
                                    Text(
                                        if (t.ready) "Listo · $sizeTxt" else "${t.state} ($pct%) · $sizeTxt",
                                        color = if (t.ready) DoradoCalido else Color.LightGray,
                                        fontSize = 11.sp
                                    )
                                    if (t.ready && t.files.isNotEmpty()) {
                                        t.files.take(6).forEach { vf ->
                                            val fSize = com.fortv.player.data.TorBoxClient.formatSize(vf.sizeBytes)
                                            TvChip(
                                                label = "▶ ${vf.name.take(36)}${if (fSize.isNotBlank()) " ($fSize)" else ""}",
                                                selected = false,
                                                onClick = {
                                                    torboxBusy = true
                                                    torboxCloudMsg = "Obteniendo enlace..."
                                                    updScope.launch {
                                                        com.fortv.player.data.TorBoxClient.requestDownloadUrl(torboxKey, t.id, vf.id)
                                                            .onSuccess { playUrl ->
                                                                torboxCloudMsg = null
                                                                showTorBoxCloudDialog = false
                                                                PlayerActivity.launch(
                                                                    ctx,
                                                                    vf.name.substringBeforeLast('.'),
                                                                    playUrl,
                                                                    historyKey = "torbox_${t.id}_${vf.id}",
                                                                    mediaTypeLabel = "TorBox · Nube"
                                                                )
                                                            }
                                                            .onFailure { err ->
                                                                torboxCloudMsg = err.message ?: "No se pudo abrir"
                                                            }
                                                        torboxBusy = false
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = {
                                            torboxBusy = true
                                            updScope.launch {
                                                com.fortv.player.data.TorBoxClient.deleteTorrent(torboxKey, t.id)
                                                    .onSuccess { refreshTorBoxCloud() }
                                                    .onFailure { err ->
                                                        torboxCloudMsg = err.message ?: "No se pudo borrar"
                                                        torboxBusy = false
                                                    }
                                            }
                                        }) {
                                            Text("Quitar", color = Color(0xFFF87171), fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showTorBoxCloudDialog = false }) {
                        Text("Cerrar", color = DoradoCalido)
                    }
                }
            )
        }

        if (showAddMagnetDialog) {
            AlertDialog(
                onDismissRequest = { showAddMagnetDialog = false },
                containerColor = Color(0xF0120B1C),
                title = { Text("Agregar magnet a TorBox", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "En la tele te conviene pegarlo desde torbox.app en el celu y tocar Actualizar. Acá podés pegar directo en el teléfono.",
                            color = Color.LightGray,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = magnetInput,
                            onValueChange = { magnetInput = it },
                            label = { Text("magnet:?xt=...") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val mag = magnetInput.trim()
                        showAddMagnetDialog = false
                        torboxBusy = true
                        torboxCloudMsg = "Enviando magnet a TorBox..."
                        updScope.launch {
                            com.fortv.player.data.TorBoxClient.addMagnet(torboxKey, mag)
                                .onSuccess { msg ->
                                    torboxCloudMsg = msg
                                    refreshTorBoxCloud()
                                }
                                .onFailure { err ->
                                    torboxCloudMsg = err.message ?: "No se pudo agregar"
                                    torboxBusy = false
                                }
                        }
                    }) {
                        Text("Agregar", color = DoradoCalido)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddMagnetDialog = false }) {
                        Text("Cancelar", color = Color.LightGray)
                    }
                }
            )
        }

        TvActionButton(
            text = if (checkingHealth) "Midiendo servidores..." else "Probar salud de servidores",
            icon = Icons.Default.Speed,
            containerColor = VioletaOscuro,
            modifier = Modifier.fillMaxWidth(),
            onClick = { runHealthCheck() }
        )

        TvActionButton(
            text = "Agregar otro servidor Xtream",
            icon = Icons.Default.Add,
            containerColor = Color(0xFF27272A),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                onClearAddError()
                showAddDialog = true
            }
        )

        TvActionButton(
            text = "Actualizar todo el catálogo",
            icon = Icons.Default.Refresh,
            containerColor = NetflixRed,
            modifier = Modifier.fillMaxWidth(),
            onClick = onRefresh
        )

        TvActionButton(
            text = if (checkingUpdate) "Buscando..." else "Buscar actualizaciones",
            icon = Icons.Default.SystemUpdate,
            containerColor = VioletaOscuro,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (!checkingUpdate) {
                    checkingUpdate = true
                    updateStatusMsg = null
                    updScope.launch {
                        val res = AppUpdater.checkForUpdateDetailed()
                        checkingUpdate = false
                        res.onSuccess { info ->
                            if (info != null) {
                                manualUpdateInfo = info
                                updateStatusMsg = "Nueva versión disponible: ${info.tagName}"
                            } else {
                                updateStatusMsg = "Ya estás en la última versión (v${BuildConfig.VERSION_NAME})."
                            }
                        }.onFailure { err ->
                            updateStatusMsg = "Error al buscar: ${err.message}"
                        }
                    }
                }
            }
        )
        if (!updateStatusMsg.isNullOrBlank()) {
            Text(updateStatusMsg!!, color = DoradoCalido, fontSize = 12.sp)
        }

        TvActionButton(
            text = "Cerrar todas las sesiones",
            containerColor = Color(0xFF1F1618),
            contentColor = Color(0xFFF87171),
            modifier = Modifier.fillMaxWidth(),
            onClick = onLogout
        )
        Spacer(Modifier.height(24.dp))
    }

    if (manualUpdateInfo != null) {
        val upd = manualUpdateInfo!!
        AlertDialog(
            onDismissRequest = { if (!manualDownloading) manualUpdateInfo = null },
            containerColor = NegroViolaceo,
            titleContentColor = BlancoNieve,
            textContentColor = Color(0xFFDCD3EB),
            title = { Text("Nueva actualización ${upd.tagName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(upd.notes.ifBlank { "Hay una versión más nueva de Sabri Player lista para instalar." }, fontSize = 14.sp)
                    if (manualDownloading) {
                        LinearProgressIndicator(
                            progress = { manualProgress },
                            color = VioletaNeon,
                            trackColor = VioletaOscuro,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Descargando ${(manualProgress * 100).toInt()}%...", color = DoradoCalido, fontSize = 12.sp)
                    }
                    if (!manualError.isNullOrBlank()) {
                        Text(manualError!!, color = Color(0xFFF87171), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TvActionButton(
                    text = if (manualDownloading) "Descargando..." else "Actualizar",
                    containerColor = VioletaPrincipal,
                    contentColor = BlancoNieve,
                    onClick = {
                        if (!manualDownloading) {
                            manualDownloading = true
                            manualError = null
                            updScope.launch {
                                val res = AppUpdater.downloadAndInstall(ctx, upd) { p ->
                                    manualProgress = p
                                }
                                manualDownloading = false
                                res.onFailure { manualError = "No se pudo descargar: ${it.message}" }
                            }
                        }
                    }
                )
            },
            dismissButton = {
                if (!manualDownloading) {
                    TextButton(onClick = { manualUpdateInfo = null }) {
                        Text("Más tarde", color = Color(0xFFB8A9CE))
                    }
                }
            }
        )
    }

    if (showAddAddonDialog) {
        var addonName by remember { mutableStateOf("") }
        var addonUrl by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showAddAddonDialog = false },
            containerColor = NegroViolaceo,
            title = { Text("Agregar Addon Stremio / Nuvio", color = BlancoNieve) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = addonName,
                        onValueChange = { addonName = it },
                        label = { Text("Nombre (ej: LAT-ADD o TorBox)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = addonUrl,
                        onValueChange = { addonUrl = it },
                        label = { Text("URL manifest.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TvActionButton(
                    text = "Guardar",
                    containerColor = VioletaPrincipal,
                    onClick = {
                        val cleanUrl = addonUrl.trim()
                        if (cleanUrl.startsWith("http")) {
                            val normalized = StremioAddonClient.normalizeManifestUrl(cleanUrl)
                            val updated = addonsList + AddonSource(addonName.trim().ifBlank { "Addon" }, normalized, true)
                            addonsList = updated
                            PrefsManager(ctx).saveAddons(updated)
                            showAddAddonDialog = false
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showAddAddonDialog = false }) {
                    Text("Cancelar", color = Color(0xFFB8A9CE))
                }
            }
        )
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
                        onValueChange = { input ->
                            val (parsedServer, parsedUser, parsedPass) = parseXtreamUrlInput(input)
                            newServer = parsedServer
                            if (parsedUser != null) newUser = parsedUser
                            if (parsedPass != null) newPass = parsedPass
                        },
                        label = { Text("Servidor o link completo") },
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
                TvActionButton(
                    text = if (state.isAddingServer) "Conectando..." else "Agregar",
                    onClick = {
                        if (!state.isAddingServer && newServer.isNotBlank() && newUser.isNotBlank() && newPass.isNotBlank()) {
                            onAddServer(newServer, newUser, newPass) {
                                showAddDialog = false
                            }
                        }
                    }
                )
            },
            dismissButton = {
                TvActionButton(
                    text = "Cancelar",
                    containerColor = Color(0xFF27272A),
                    onClick = { if (!state.isAddingServer) showAddDialog = false }
                )
            }
        )
    }
}
