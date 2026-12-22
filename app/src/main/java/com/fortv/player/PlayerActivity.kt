package com.fortv.player

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.ui.AspectRatioFrameLayout
import com.fortv.player.data.ExternalSubtitle
import com.fortv.player.data.StremioSubtitlesClient
import android.widget.ScrollView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import coil.imageLoader
import coil.request.ImageRequest
import com.fortv.player.data.XtreamApi
import okhttp3.Request

class PlayerActivity : ComponentActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var introOverlay: FrameLayout
    private lateinit var introStatusText: TextView
    private lateinit var loadingBox: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var titleText: TextView
    private lateinit var trackBtn: Button
    private lateinit var nextEpBtn: Button
    private lateinit var nextBanner: LinearLayout
    private lateinit var nextBannerText: TextView
    private lateinit var errorBox: LinearLayout
    private lateinit var errorText: TextView
    private lateinit var retryBtn: Button

    private var primaryUrl: String = ""
    private var fallbackUrls: List<String> = emptyList()
    private var nextEpisodeUrls: MutableList<String> = mutableListOf()
    private var nextEpisodeTitles: MutableList<String> = mutableListOf()
    private var allEpisodeUrls: List<String> = emptyList()
    private var allEpisodeTitles: List<String> = emptyList()
    private var allEpisodeKeys: List<String> = emptyList()
    private var currentEpIndex: Int = 0
    private var currentUrl: String = ""
    private var currentTag: String = ""
    private var audioVerifiedForUrl: String = ""
    private var playbackStartAttemptMs: Long = 0L
    private var healthRecordedForUrl: String = ""
    private var retriedDefaultForUrl: String = ""
    private var isPeriodicSaveScheduled: Boolean = false
    private var sourceHintLatino: Boolean = false
    private var sourceTagForHealth: String = ""
    private var audioAlertBanner: TextView? = null
    private val hideAudioBannerRunnable = Runnable {
        audioAlertBanner?.visibility = View.GONE
    }
    private val periodicSaveRunnable = object : Runnable {
        override fun run() {
            val exo = player
            if (exo != null && exo.isPlaying) {
                saveCurrentProgress()
            }
            mainHandler.postDelayed(this, 25_000L)
        }
    }
    private var episodesPillBtn: Button? = null
    private var nextEpPillBtn: Button? = null
    private var historyKey: String = ""
    private var historyTitle: String = ""
    private var historyImage: String = ""
    private var backdropUrl: String = ""
    private var logoUrl: String = ""
    private var overviewText: String = ""
    private var mediaTypeLabel: String = "Película"
    private var startPositionMs: Long = 0L
    private var qualityLabels: List<String> = emptyList()
    private var qualityUrls: List<String> = emptyList()
    private var activeQualityIndex: Int = 0
    private var imdbId: String = ""
    private var contentType: String = "movie"
    private var externalSubs: List<ExternalSubtitle> = emptyList()
    private var activeExternalSub: ExternalSubtitle? = null
    private var playbackSpeed: Float = 1.0f
    private var resizeModeIdx: Int = 0
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var qualityBtn: Button
    private lateinit var scaleBtn: Button
    private lateinit var speedBtn: Button
    private var hasRenderedFirstFrame = false
    private var fallbackIndex = 0
    private var useOkHttp = true
    private var nextCountdown = 5
    private val mainHandler = Handler(Looper.getMainLooper())
    private val slowLoadRunnable = Runnable {
        if (player?.playbackState != Player.STATE_READY) {
            val msg = "El servidor tarda en responder...\n(Verificá que no haya otra reproducción abierta)"
            statusText.text = msg
            introStatusText.text = "El servidor tarda en responder..."
        }
    }
    private val nextCountdownRunnable = object : Runnable {
        override fun run() {
            if (nextEpisodeUrls.isEmpty()) {
                nextBanner.visibility = View.GONE
                return
            }
            if (nextCountdown <= 0) {
                playNextEpisode()
            } else {
                val nextTitle = nextEpisodeTitles.firstOrNull().orEmpty()
                nextBannerText.text = "Siguiente episodio en ${nextCountdown}s: $nextTitle"
                nextCountdown -= 1
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    companion object {
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_URL = "extra_url"
        private const val EXTRA_FALLBACK_URL = "extra_fallback_url"
        private const val EXTRA_NEXT_URLS = "extra_next_urls"
        private const val EXTRA_NEXT_TITLES = "extra_next_titles"
        private const val EXTRA_ALL_EP_URLS = "extra_all_ep_urls"
        private const val EXTRA_ALL_EP_TITLES = "extra_all_ep_titles"
        private const val EXTRA_ALL_EP_KEYS = "extra_all_ep_keys"
        private const val EXTRA_SOURCE_HINT_LATINO = "extra_source_hint_latino"
        private const val EXTRA_CURRENT_EP_IDX = "extra_current_ep_idx"
        private const val EXTRA_HISTORY_KEY = "extra_history_key"
        private const val EXTRA_IMAGE_URL = "extra_image_url"
        private const val EXTRA_BACKDROP_URL = "extra_backdrop_url"
        private const val EXTRA_LOGO_URL = "extra_logo_url"
        private const val EXTRA_OVERVIEW = "extra_overview"
        private const val EXTRA_MEDIA_TYPE = "extra_media_type"
        private const val EXTRA_START_POS = "extra_start_pos"
        private const val EXTRA_QUALITY_LABELS = "extra_quality_labels"
        private const val EXTRA_QUALITY_URLS = "extra_quality_urls"
        private const val EXTRA_IMDB_ID = "extra_imdb_id"
        private const val EXTRA_CONTENT_TYPE = "extra_content_type"

        @Volatile
        private var lastPrewarmedUrl: String = ""

        fun prewarmUrl(url: String) {
            if (url.isBlank() || url == lastPrewarmedUrl) return
            lastPrewarmedUrl = url
            Thread {
                runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .head()
                        .header("User-Agent", "IPTVSmartersPlayer")
                        .build()
                    XtreamApi.httpClient.newCall(req).execute().use { /* keep-alive pool warmed */ }
                }
            }.apply {
                isDaemon = true
                start()
            }
        }

        fun launch(
            context: Context,
            title: String,
            url: String,
            fallbackUrl: String? = null,
            extraFallbacks: List<String> = emptyList(),
            nextUrls: List<String> = emptyList(),
            nextTitles: List<String> = emptyList(),
            historyKey: String = "",
            imageUrl: String = "",
            backdropUrl: String = "",
            logoUrl: String = "",
            overview: String = "",
            mediaTypeLabel: String = "Película",
            startPositionMs: Long = 0L,
            qualityLabels: List<String> = emptyList(),
            qualityUrls: List<String> = emptyList(),
            imdbId: String = "",
            contentType: String = "movie",
            allEpisodeUrls: List<String> = emptyList(),
            allEpisodeTitles: List<String> = emptyList(),
            allEpisodeKeys: List<String> = emptyList(),
            currentEpIndex: Int = 0,
            sourceHintLatino: Boolean = false
        ) {
            val allFallbacks = ArrayList<String>()
            if (!fallbackUrl.isNullOrBlank()) allFallbacks.add(fallbackUrl)
            extraFallbacks.forEach { if (it.isNotBlank() && it != url && !allFallbacks.contains(it)) allFallbacks.add(it) }
            val intent = Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_URL, url)
                putStringArrayListExtra(EXTRA_FALLBACK_URL, allFallbacks)
                putStringArrayListExtra(EXTRA_NEXT_URLS, ArrayList(nextUrls))
                putStringArrayListExtra(EXTRA_NEXT_TITLES, ArrayList(nextTitles))
                putExtra(EXTRA_HISTORY_KEY, historyKey)
                putExtra(EXTRA_IMAGE_URL, imageUrl)
                putExtra(EXTRA_BACKDROP_URL, backdropUrl.ifBlank { imageUrl })
                putExtra(EXTRA_LOGO_URL, logoUrl)
                putExtra(EXTRA_OVERVIEW, overview)
                putExtra(EXTRA_MEDIA_TYPE, mediaTypeLabel)
                putExtra(EXTRA_START_POS, startPositionMs)
                putStringArrayListExtra(EXTRA_QUALITY_LABELS, ArrayList(qualityLabels))
                putStringArrayListExtra(EXTRA_QUALITY_URLS, ArrayList(qualityUrls))
                putExtra(EXTRA_IMDB_ID, imdbId)
                putExtra(EXTRA_CONTENT_TYPE, contentType)
                putStringArrayListExtra(EXTRA_ALL_EP_URLS, ArrayList(allEpisodeUrls))
                putStringArrayListExtra(EXTRA_ALL_EP_TITLES, ArrayList(allEpisodeTitles))
                putStringArrayListExtra(EXTRA_ALL_EP_KEYS, ArrayList(allEpisodeKeys))
                putExtra(EXTRA_CURRENT_EP_IDX, currentEpIndex)
                putExtra(EXTRA_SOURCE_HINT_LATINO, sourceHintLatino)
            }
            context.startActivity(intent)
        }
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        v.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun focusDrawable(
        normalBg: Int,
        normalStroke: Int,
        focusedBg: Int = 0xFF4C1D95.toInt(),
        focusedStroke: Int = 0xFFE6BD70.toInt(),
        radiusDp: Int = 12
    ): android.graphics.drawable.StateListDrawable {
        val r = dp(radiusDp).toFloat()
        val focused = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = r
            setColor(focusedBg)
            setStroke(dp(3), focusedStroke)
        }
        val normal = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = r
            setColor(normalBg)
            setStroke(dp(1), normalStroke)
        }
        return android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(android.R.attr.state_pressed), focused)
            addState(intArrayOf(), normal)
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        com.fortv.player.data.PrefsManager(this).markReturningFromPlayer(true)

        primaryUrl = intent.getStringExtra(EXTRA_URL) ?: ""
        fallbackUrls = intent.getStringArrayListExtra(EXTRA_FALLBACK_URL) ?: emptyList()
        nextEpisodeUrls = (intent.getStringArrayListExtra(EXTRA_NEXT_URLS) ?: arrayListOf()).toMutableList()
        nextEpisodeTitles = (intent.getStringArrayListExtra(EXTRA_NEXT_TITLES) ?: arrayListOf()).toMutableList()
        val rawAllUrls = intent.getStringArrayListExtra(EXTRA_ALL_EP_URLS) ?: arrayListOf()
        val rawAllTitles = intent.getStringArrayListExtra(EXTRA_ALL_EP_TITLES) ?: arrayListOf()
        val rawAllKeys = intent.getStringArrayListExtra(EXTRA_ALL_EP_KEYS) ?: arrayListOf()
        if (rawAllUrls.isNotEmpty()) {
            allEpisodeUrls = rawAllUrls
            allEpisodeTitles = rawAllTitles
            allEpisodeKeys = rawAllKeys
            currentEpIndex = intent.getIntExtra(EXTRA_CURRENT_EP_IDX, 0).coerceIn(0, rawAllUrls.lastIndex)
        } else if (nextEpisodeUrls.isNotEmpty()) {
            allEpisodeUrls = listOf(primaryUrl) + nextEpisodeUrls
            allEpisodeTitles = listOf(historyTitle) + nextEpisodeTitles
            allEpisodeKeys = listOf(historyKey)
            currentEpIndex = 0
        }
        val mediaLabelRaw = intent.getStringExtra(EXTRA_MEDIA_TYPE).orEmpty()
        val mlLow = mediaLabelRaw.lowercase()
        sourceHintLatino = intent.getBooleanExtra(EXTRA_SOURCE_HINT_LATINO, false) ||
            "latino" in mlLow || "latinobrid" in mlLow || "latinobox" in mlLow || "addon latam" in mlLow
        sourceTagForHealth = mediaLabelRaw.split("·").getOrNull(1)?.trim().orEmpty().ifBlank { "direct" }
        historyKey = intent.getStringExtra(EXTRA_HISTORY_KEY) ?: ""
        historyTitle = intent.getStringExtra(EXTRA_TITLE) ?: ""
        historyImage = intent.getStringExtra(EXTRA_IMAGE_URL) ?: ""
        backdropUrl = intent.getStringExtra(EXTRA_BACKDROP_URL) ?: historyImage
        logoUrl = intent.getStringExtra(EXTRA_LOGO_URL) ?: ""
        overviewText = intent.getStringExtra(EXTRA_OVERVIEW) ?: ""
        mediaTypeLabel = intent.getStringExtra(EXTRA_MEDIA_TYPE) ?: "Película"
        startPositionMs = intent.getLongExtra(EXTRA_START_POS, 0L)
        qualityLabels = intent.getStringArrayListExtra(EXTRA_QUALITY_LABELS) ?: emptyList()
        qualityUrls = intent.getStringArrayListExtra(EXTRA_QUALITY_URLS) ?: emptyList()
        if (qualityUrls.isEmpty() && primaryUrl.isNotBlank()) {
            val synthesized = (listOf(primaryUrl) + fallbackUrls).filter { it.isNotBlank() && !it.startsWith("addons://", ignoreCase = true) }.distinct()
            if (synthesized.isNotEmpty()) {
                qualityUrls = synthesized
                qualityLabels = synthesized.mapIndexed { i, _ -> if (i == 0) "Fuente principal" else "Alternativa ${i + 1}" }
            }
        }
        activeQualityIndex = qualityUrls.indexOf(primaryUrl).coerceAtLeast(0)
        imdbId = intent.getStringExtra(EXTRA_IMDB_ID) ?: ""
        contentType = intent.getStringExtra(EXTRA_CONTENT_TYPE) ?: "movie"

        setContentView(createContentView())
        titleText.text = historyTitle
        nextEpBtn.visibility = if (nextEpisodeUrls.isNotEmpty()) View.VISIBLE else View.GONE

        if (imdbId.startsWith("tt")) {
            uiScope.launch {
                externalSubs = StremioSubtitlesClient.fetchSubtitles(contentType, imdbId)
            }
        }

        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showExitDialog()
            }
        })

        initPlayer(primaryUrl)
    }

    private fun playNextEpisode() {
        mainHandler.removeCallbacks(nextCountdownRunnable)
        nextBanner.visibility = View.GONE
        if (nextEpisodeUrls.isEmpty()) return
        // Save outgoing episode BEFORE overwriting historyKey / primaryUrl / historyTitle
        saveCurrentProgress()
        val nextUrl = nextEpisodeUrls.removeAt(0)
        val nextTitle = if (nextEpisodeTitles.isNotEmpty()) nextEpisodeTitles.removeAt(0) else historyTitle
        if (allEpisodeUrls.isNotEmpty() && currentEpIndex + 1 < allEpisodeUrls.size) {
            currentEpIndex += 1
        }
        allEpisodeKeys.getOrNull(currentEpIndex)?.takeIf { it.isNotBlank() }?.let { historyKey = it }
        primaryUrl = nextUrl
        historyTitle = nextTitle
        titleText.text = nextTitle
        startPositionMs = 0L
        fallbackIndex = 0
        fallbackUrls = emptyList()
        hasRenderedFirstFrame = false
        audioVerifiedForUrl = ""
        introStatusText.text = "Cargando siguiente episodio..."
        introOverlay.alpha = 1f
        introOverlay.visibility = View.VISIBLE
        nextEpBtn.visibility = if (nextEpisodeUrls.isNotEmpty()) View.VISIBLE else View.GONE
        nextEpPillBtn?.visibility = if (nextEpisodeUrls.isNotEmpty()) View.VISIBLE else View.GONE
        episodesPillBtn?.visibility = if (allEpisodeUrls.size > 1) View.VISIBLE else View.GONE
        releasePlayer(saveProgress = false)
        if (primaryUrl.startsWith("addon://")) {
            resolveAndPlayAddonEpisode(primaryUrl.removePrefix("addon://"), nextTitle)
        } else {
            initPlayer(primaryUrl)
        }
    }

    private fun resolveAndPlayAddonEpisode(stremioId: String, epTitle: String) {
        introStatusText.text = "Buscando fuentes para $epTitle..."
        introOverlay.alpha = 1f
        introOverlay.visibility = View.VISIBLE
        statusText.text = "Buscando enlaces en Addons..."
        loadingBox.visibility = View.VISIBLE
        Thread {
            try {
                val pm = com.fortv.player.data.PrefsManager(this@PlayerActivity)
                val addons = pm.getAddons()
                val healthJson = pm.getSourceHealthJson()
                val streams = kotlinx.coroutines.runBlocking {
                    com.fortv.player.data.StremioAddonClient.fetchStreams(addons, "series", stremioId)
                }
                val ranked = streams
                    .filter { it.url.startsWith("http://") || it.url.startsWith("https://") }
                    .sortedByDescending { st ->
                        com.fortv.player.data.StremioAddonClient.scoreStream(
                            st,
                            pm.getSourceHealthBonusFrom(healthJson, st.addonName, st.url)
                        )
                    }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (ranked.isEmpty()) {
                        loadingBox.visibility = View.GONE
                        introOverlay.visibility = View.GONE
                        errorText.text = "No se encontraron fuentes para $epTitle"
                        errorBox.visibility = View.VISIBLE
                        return@runOnUiThread
                    }
                    val best = ranked.first()
                    val urls = ranked.map { it.url }.distinct()
                    val labels = ranked.distinctBy { it.url }.map { "${it.addonName} · ${it.title.take(40)}" }
                    qualityUrls = urls
                    qualityLabels = labels
                    fallbackUrls = urls.drop(1).take(6)
                    fallbackIndex = 0
                    sourceHintLatino = com.fortv.player.data.StremioAddonClient.isExplicitLatino(best)
                    primaryUrl = best.url
                    currentUrl = best.url
                    initPlayer(primaryUrl)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    loadingBox.visibility = View.GONE
                    introOverlay.visibility = View.GONE
                    errorText.text = "Error buscando $epTitle: ${e.message ?: "red"}"
                    errorBox.visibility = View.VISIBLE
                }
            }
        }.start()
    }

    private fun playEpisodeAt(idx: Int) {
        if (idx !in allEpisodeUrls.indices) return
        mainHandler.removeCallbacks(nextCountdownRunnable)
        nextBanner.visibility = View.GONE
        // Save outgoing episode BEFORE overwriting historyKey / primaryUrl / historyTitle
        saveCurrentProgress()
        currentEpIndex = idx
        allEpisodeKeys.getOrNull(idx)?.takeIf { it.isNotBlank() }?.let { historyKey = it }
        primaryUrl = allEpisodeUrls[idx]
        historyTitle = allEpisodeTitles.getOrElse(idx) { "Episodio ${idx + 1}" }
        titleText.text = historyTitle
        nextEpisodeUrls = if (idx + 1 < allEpisodeUrls.size) allEpisodeUrls.subList(idx + 1, allEpisodeUrls.size).toMutableList() else mutableListOf()
        nextEpisodeTitles = if (idx + 1 < allEpisodeTitles.size) allEpisodeTitles.subList(idx + 1, allEpisodeTitles.size).toMutableList() else mutableListOf()
        startPositionMs = 0L
        fallbackIndex = 0
        fallbackUrls = emptyList()
        hasRenderedFirstFrame = false
        audioVerifiedForUrl = ""
        introStatusText.text = "Cargando $historyTitle..."
        introOverlay.alpha = 1f
        introOverlay.visibility = View.VISIBLE
        nextEpBtn.visibility = if (nextEpisodeUrls.isNotEmpty()) View.VISIBLE else View.GONE
        nextEpPillBtn?.visibility = if (nextEpisodeUrls.isNotEmpty()) View.VISIBLE else View.GONE
        releasePlayer(saveProgress = false)
        if (primaryUrl.startsWith("addon://")) {
            resolveAndPlayAddonEpisode(primaryUrl.removePrefix("addon://"), historyTitle)
        } else {
            initPlayer(primaryUrl)
        }
    }

    private fun showEpisodesDialog() {
        if (allEpisodeUrls.size <= 1) return
        val dialog = AlertDialog.Builder(this).create()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xF5160D20.toInt())
                setStroke(dp(1), 0x88B94AFF.toInt())
            }
        }
        container.addView(TextView(this).apply {
            text = "Episodios (${allEpisodeUrls.size})"
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(10))
        })
        val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var firstFocus: View? = null
        allEpisodeUrls.forEachIndexed { idx, _ ->
            val label = allEpisodeTitles.getOrElse(idx) { "Episodio ${idx + 1}" }
            val isCurrent = idx == currentEpIndex
            val itemView = TextView(this).apply {
                text = if (isCurrent) "▶  $label" else label
                setTextColor(if (isCurrent) 0xFFE6BD70.toInt() else Color.WHITE)
                textSize = 13f
                typeface = if (isCurrent) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                isFocusable = true
                isFocusableInTouchMode = true
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                background = focusDrawable(
                    normalBg = if (isCurrent) 0xFF35105B.toInt() else 0xFF231636.toInt(),
                    normalStroke = if (isCurrent) 0xFFE6BD70.toInt() else 0x33FFFFFF,
                    radiusDp = 10
                )
                setOnClickListener {
                    dialog.dismiss()
                    if (idx != currentEpIndex) playEpisodeAt(idx)
                }
            }
            if (isCurrent || firstFocus == null) firstFocus = itemView
            listBox.addView(itemView)
        }
        val scroll = android.widget.ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(290)
            )
            addView(listBox)
        }
        container.addView(scroll)
        container.addView(Button(this).apply {
            text = "Cerrar"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = focusDrawable(0xFF2B1B40.toInt(), 0x55FFFFFF, radiusDp = 10)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
                gravity = Gravity.END
            }
            setOnClickListener { dialog.dismiss() }
        })
        dialog.setView(container)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dialog.show()
        firstFocus?.requestFocus()
    }

    private fun formatLanguageName(rawLang: String?, rawLabel: String?): String {
        val code = rawLang?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val labelLower = rawLabel?.trim()?.lowercase(Locale.ROOT).orEmpty()

        return when {
            code.startsWith("es-419") || code.startsWith("es-mx") || code.startsWith("es-ar") ||
                code.startsWith("es-co") || code.startsWith("es-cl") || code.startsWith("es-pe") ||
                code == "lat" || labelLower.contains("latino") || labelLower.contains("latin") ->
                "Español (Latino)"
            code.startsWith("es-es") || labelLower.contains("castellano") ||
                labelLower.contains("españa") || labelLower.contains("spain") ->
                "Español (España)"
            code == "es" || code == "spa" || labelLower.contains("español") || labelLower.contains("spanish") ->
                "Español"
            code == "en" || code == "eng" || code.startsWith("en-") ||
                labelLower.contains("english") || labelLower.contains("inglés") || labelLower.contains("ingles") ->
                "Inglés"
            code == "pt-br" || labelLower.contains("brasil") || labelLower.contains("brazil") ->
                "Portugués (Brasil)"
            code == "pt" || code == "por" || code.startsWith("pt-") ||
                labelLower.contains("portugu") ->
                "Portugués"
            code == "fr" || code == "fra" || code == "fre" || code.startsWith("fr-") -> "Francés"
            code == "it" || code == "ita" || code.startsWith("it-") -> "Italiano"
            code == "de" || code == "deu" || code == "ger" || code.startsWith("de-") -> "Alemán"
            code == "ja" || code == "jpn" -> "Japonés"
            code == "ko" || code == "kor" -> "Coreano"
            code == "zh" || code == "chi" || code == "zho" || code.startsWith("zh-") -> "Chino"
            code == "ru" || code == "rus" -> "Ruso"
            code.isNotBlank() && code != "und" -> {
                val loc = Locale.forLanguageTag(code.replace('_', '-'))
                val display = loc.getDisplayLanguage(Locale("es", "AR"))
                if (display.isNotBlank() && !display.equals(code, ignoreCase = true)) {
                    display.replaceFirstChar { it.titlecase(Locale("es", "AR")) }
                } else {
                    code.uppercase(Locale.ROOT)
                }
            }
            else -> "Idioma sin especificar"
        }
    }

    private fun formatTrackDisplayName(format: Format, isAudio: Boolean, index: Int): String {
        val langName = formatLanguageName(format.language, format.label)
        val labelRaw = format.label?.trim().orEmpty()
        val labelLower = labelRaw.lowercase(Locale.ROOT)
        val tags = mutableListOf<String>()

        if (!isAudio) {
            if ((format.selectionFlags and C.SELECTION_FLAG_FORCED) != 0 ||
                labelLower.contains("forced") || labelLower.contains("forzado")
            ) {
                tags.add("Forzados")
            }
            if ((format.roleFlags and C.ROLE_FLAG_CAPTION) != 0 ||
                labelLower.contains("sdh") || labelLower.contains("cc") ||
                labelLower.contains("sordos")
            ) {
                tags.add("SDH")
            }
        } else {
            when (format.channelCount) {
                8 -> tags.add("7.1")
                6 -> tags.add("5.1")
                2 -> tags.add("Estéreo")
            }
            if (labelLower.contains("atmos")) tags.add("Atmos")
            when (format.sampleMimeType) {
                "audio/eac3-joc" -> if (!tags.contains("Atmos")) tags.add("EAC3 Atmos")
                "audio/eac3" -> tags.add("EAC3")
                "audio/ac3" -> tags.add("AC3")
                "audio/true-hd" -> tags.add("TrueHD")
                "audio/vnd.dts", "audio/vnd.dts.hd" -> tags.add("DTS")
                "audio/mp4a-latm" -> tags.add("AAC")
            }
        }

        val suffix = if (tags.isNotEmpty()) " (${tags.joinToString(" ")})" else ""
        val fallbackNum = if (langName == "Idioma sin especificar") " #$index" else ""
        return "$langName$fallbackNum$suffix"
    }

    private fun showTrackSelectorDialog() {
        val exo = player ?: return
        val groups = exo.currentTracks.groups
        val labels = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()

        // Audio tracks
        var audioIdx = 1
        for (g in groups) {
            if (g.type == C.TRACK_TYPE_AUDIO) {
                for (i in 0 until g.length) {
                    val f = g.getTrackFormat(i)
                    val display = formatTrackDisplayName(f, isAudio = true, index = audioIdx++)
                    val selected = if (g.isTrackSelected(i)) " ✓" else ""
                    labels.add("Audio: $display$selected")
                    actions.add {
                        exo.trackSelectionParameters = exo.trackSelectionParameters
                            .buildUpon()
                            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                            .build()
                    }
                }
            }
        }

        // Subtitle tracks
        val subDisabled = exo.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
        labels.add("Subtítulos: Desactivados${if (subDisabled) " ✓" else ""}")
        actions.add {
            exo.trackSelectionParameters = exo.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
        }
        var subIdx = 1
        for (g in groups) {
            if (g.type == C.TRACK_TYPE_TEXT) {
                for (i in 0 until g.length) {
                    val f = g.getTrackFormat(i)
                    val display = formatTrackDisplayName(f, isAudio = false, index = subIdx++)
                    val selected = if (!subDisabled && g.isTrackSelected(i)) " ✓" else ""
                    labels.add("Subtítulo: $display$selected")
                    actions.add {
                        exo.trackSelectionParameters = exo.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                            .build()
                    }
                }
            }
        }

        val audioItems = mutableListOf<Triple<String, Boolean, () -> Unit>>()
        val subItems = mutableListOf<Triple<String, Boolean, () -> Unit>>()

        var aIdx = 1
        for (g in groups) {
            if (g.type == C.TRACK_TYPE_AUDIO) {
                for (i in 0 until g.length) {
                    val f = g.getTrackFormat(i)
                    val display = formatTrackDisplayName(f, isAudio = true, index = aIdx++)
                    val selected = g.isTrackSelected(i)
                    audioItems.add(Triple(display, selected) {
                        exo.trackSelectionParameters = exo.trackSelectionParameters
                            .buildUpon()
                            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                            .build()
                    })
                }
            }
        }

        val noSubSelected = subDisabled && activeExternalSub == null
        subItems.add(Triple("Desactivados", noSubSelected) {
            val pos = exo.currentPosition
            if (activeExternalSub != null) {
                activeExternalSub = null
                startPositionMs = pos
                releasePlayer()
                initPlayer(primaryUrl)
            } else {
                exo.trackSelectionParameters = exo.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            }
        })

        var sIdx = 1
        for (g in groups) {
            if (g.type == C.TRACK_TYPE_TEXT) {
                for (i in 0 until g.length) {
                    val f = g.getTrackFormat(i)
                    val display = formatTrackDisplayName(f, isAudio = false, index = sIdx++)
                    val selected = !subDisabled && activeExternalSub == null && g.isTrackSelected(i)
                    subItems.add(Triple(display, selected) {
                        exo.trackSelectionParameters = exo.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                            .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                            .build()
                    })
                }
            }
        }

        externalSubs.forEach { ext ->
            val selected = activeExternalSub?.id == ext.id
            subItems.add(Triple("${ext.label} (Online)", selected) {
                activeExternalSub = ext
                startPositionMs = exo.currentPosition
                releasePlayer()
                initPlayer(primaryUrl)
            })
        }

        val dialog = AlertDialog.Builder(this).create()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xF5160D20.toInt())
                setStroke(dp(1), 0x88B94AFF.toInt())
            }
        }

        val header = TextView(this).apply {
            text = "Audio y Subtítulos"
            setTextColor(Color.WHITE)
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(12))
        }
        container.addView(header)

        val cols = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        fun buildColumn(title: String, items: List<Triple<String, Boolean, () -> Unit>>, isEmptyHint: String): LinearLayout {
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(dp(4), 0, dp(4), 0)
            }
            col.addView(TextView(this).apply {
                text = title
                setTextColor(0xFFC084FC.toInt())
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(6), 0, 0, dp(8))
            })
            val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            if (items.isEmpty()) {
                listBox.addView(TextView(this).apply {
                    text = isEmptyHint
                    setTextColor(0xFF9CA3AF.toInt())
                    textSize = 12f
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                })
            } else {
                items.forEach { (label, sel, act) ->
                    val itemBtn = TextView(this).apply {
                        text = if (sel) "✓  $label" else label
                        setTextColor(if (sel) Color.WHITE else 0xFFD1D5DB.toInt())
                        textSize = 13f
                        isFocusable = true
                        setPadding(dp(12), dp(9), dp(12), dp(9))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(6) }
                        background = focusDrawable(
                            normalBg = if (sel) 0xFF35105B.toInt() else 0xFF231636.toInt(),
                            normalStroke = if (sel) 0xFFB94AFF.toInt() else 0x33FFFFFF,
                            radiusDp = 10
                        )
                        setOnClickListener {
                            act()
                            dialog.dismiss()
                        }
                    }
                    listBox.addView(itemBtn)
                }
            }
            val scroll = ScrollView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(220)
                )
                addView(listBox)
            }
            col.addView(scroll)
            return col
        }

        cols.addView(buildColumn("AUDIO", audioItems, "Única pista disponible"))
        cols.addView(buildColumn("SUBTÍTULOS", subItems, "Sin subtítulos disponibles"))
        container.addView(cols)

        val closeBtn = Button(this).apply {
            text = "Cerrar"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(0xFF35105B.toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.END
                topMargin = dp(10)
            }
            setOnClickListener { dialog.dismiss() }
        }
        container.addView(closeBtn)

        dialog.setView(container)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        container.post { container.requestFocus(View.FOCUS_DOWN) }
    }

    private fun showQualityDialog() {
        if (qualityUrls.isEmpty()) return
        val exo = player
        val dialog = AlertDialog.Builder(this).create()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xF5160D20.toInt())
                setStroke(dp(1), 0x88B94AFF.toInt())
            }
        }
        container.addView(TextView(this).apply {
            text = "Calidad y fuente (${qualityUrls.size})"
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(10))
        })
        val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        qualityUrls.forEachIndexed { idx, qUrl ->
            val label = qualityLabels.getOrElse(idx) { "Opción #${idx + 1}" }
            val sel = idx == activeQualityIndex
            listBox.addView(TextView(this).apply {
                text = if (sel) "★  $label" else label
                setTextColor(if (sel) Color.WHITE else 0xFFD1D5DB.toInt())
                textSize = 13f
                isFocusable = true
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
                background = focusDrawable(
                    normalBg = if (sel) 0xFF35105B.toInt() else 0xFF231636.toInt(),
                    normalStroke = if (sel) 0xFFB94AFF.toInt() else 0x33FFFFFF,
                    radiusDp = 10
                )
                setOnClickListener {
                    dialog.dismiss()
                    if (idx != activeQualityIndex) {
                        activeQualityIndex = idx
                        primaryUrl = qUrl
                    useOkHttp = true
                        startPositionMs = (exo?.currentPosition ?: startPositionMs)
                        fallbackIndex = 0
                        hasRenderedFirstFrame = false
                        introStatusText.text = "Cambiando calidad..."
                        introOverlay.alpha = 1f
                        introOverlay.visibility = View.VISIBLE
                        releasePlayer()
                        initPlayer(primaryUrl)
                    }
                }
            })
        }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(250)
            )
            addView(listBox)
        }
        container.addView(scroll)
        container.addView(Button(this).apply {
            text = "Cerrar"
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(0xFF35105B.toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.END
                topMargin = dp(8)
            }
            setOnClickListener { dialog.dismiss() }
        })
        dialog.setView(container)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        container.post { container.requestFocus(View.FOCUS_DOWN) }
    }

    private fun showExitDialog() {
        val exo = player
        if (exo == null) {
            finish()
            return
        }
        saveCurrentProgress()
        val dialog = AlertDialog.Builder(this).create()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(16))
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xF5160D20.toInt())
                setStroke(dp(1), 0x88B94AFF.toInt())
            }
        }
        container.addView(TextView(this).apply {
            text = "¿Lo dejamos aquí?"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        })
        container.addView(TextView(this).apply {
            text = "Tu progreso quedará guardado."
            setTextColor(0xFFCBD5E1.toInt())
            textSize = 13f
            setPadding(0, dp(4), 0, dp(14))
        })
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun mkBtn(txt: String, bg: Int, fg: Int, onClick: () -> Unit): Button = Button(this).apply {
            text = txt
            textSize = 12f
            isAllCaps = false
            isFocusable = true
            setTextColor(fg)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
            background = focusDrawable(
                normalBg = bg,
                normalStroke = 0x55FFFFFF,
                focusedBg = bg,
                focusedStroke = 0xFFE6BD70.toInt(),
                radiusDp = 10
            )
            setOnClickListener {
                dialog.dismiss()
                onClick()
            }
        }
        row.addView(mkBtn("Seguir viendo", Color.WHITE, 0xFF09070D.toInt()) {})
        row.addView(mkBtn("Reiniciar", 0xFF231636.toInt(), Color.WHITE) {
            exo.seekTo(0L)
            exo.playWhenReady = true
        })
        row.addView(mkBtn("Salir", 0xFFA91F38.toInt(), Color.WHITE) { finish() })
        container.addView(row)
        dialog.setView(container)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        container.post { container.requestFocus(View.FOCUS_DOWN) }
    }

    @OptIn(UnstableApi::class)
    private fun createContentView(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF09070D.toInt())
        }

        playerView = PlayerView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            useController = true
            controllerShowTimeoutMs = 3500
            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
            isFocusable = true
            findViewById<androidx.media3.ui.DefaultTimeBar>(androidx.media3.ui.R.id.exo_progress)?.apply {
                setPlayedColor(0xFFB94AFF.toInt())
                setScrubberColor(0xFFE6BD70.toInt())
                setBufferedColor(0x668125C9.toInt())
                setUnplayedColor(0x33F5F1FA.toInt())
            }
        }
        root.addView(playerView)

        loadingBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            visibility = View.GONE
        }
        loadingBox.addView(ProgressBar(this).apply {
            indeterminateTintList = android.content.res.ColorStateList.valueOf(0xFFB94AFF.toInt())
        })
        statusText = TextView(this).apply {
            text = "Cargando video..."
            setTextColor(0xFFE8E0F5.toInt())
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(8), dp(16), 0)
        }
        loadingBox.addView(statusText)
        root.addView(loadingBox)

        // Fylmo-style cinematic intro loading overlay
        introOverlay = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(0xFF09070D.toInt())
            visibility = View.VISIBLE
        }

        if (backdropUrl.isNotBlank()) {
            val bgImage = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                alpha = 0.72f
            }
            introOverlay.addView(bgImage)
            imageLoader.enqueue(
                ImageRequest.Builder(this)
                    .data(backdropUrl)
                    .size(960, 540)
                    .crossfade(false)
                    .target(bgImage)
                    .build()
            )
        }

        introOverlay.addView(View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xF509070D.toInt(), 0xCC09070D.toInt(), 0x3309070D.toInt())
            )
        })

        introOverlay.addView(View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(0xF509070D.toInt(), 0x6609070D.toInt(), 0x1109070D.toInt())
            )
        })

        val brandBadge = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                setColor(0x99160D20.toInt())
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), 0x66B94AFF.toInt())
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                topMargin = dp(22)
                marginEnd = dp(26)
            }
        }
        brandBadge.addView(ImageView(this).apply {
            setImageResource(R.drawable.sabri_avatar)
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) }
            scaleType = ImageView.ScaleType.CENTER_CROP
        })
        brandBadge.addView(TextView(this).apply {
            text = "Sabri Player"
            setTextColor(0xFFF5F1FA.toInt())
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
        })
        introOverlay.addView(brandBadge)

        val infoStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                dp(460),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.START
            ).apply {
                marginStart = dp(42)
                bottomMargin = dp(40)
            }
        }

        if (logoUrl.isNotBlank()) {
            val logoView = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(260), dp(78)).apply { bottomMargin = dp(8) }
                scaleType = ImageView.ScaleType.FIT_START
                adjustViewBounds = true
            }
            infoStack.addView(logoView)
            imageLoader.enqueue(
                ImageRequest.Builder(this)
                    .data(logoUrl)
                    .size(520, 160)
                    .crossfade(false)
                    .target(logoView)
                    .build()
            )
        } else {
            infoStack.addView(TextView(this).apply {
                text = historyTitle
                setTextColor(0xFFF5F1FA.toInt())
                textSize = 26f
                typeface = Typeface.DEFAULT_BOLD
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, 0, 0, dp(6))
            })
        }

        infoStack.addView(TextView(this).apply {
            text = mediaTypeLabel
            setTextColor(0xFFE6BD70.toInt())
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 0, 0, dp(8))
        })

        if (overviewText.isNotBlank()) {
            infoStack.addView(TextView(this).apply {
                text = overviewText
                setTextColor(0xFFDCD3EB.toInt())
                textSize = 13f
                setLineSpacing(dp(2).toFloat(), 1f)
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, 0, 0, dp(16))
            })
        }

        val prepRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        prepRow.addView(ProgressBar(this, null, android.R.attr.progressBarStyleSmall).apply {
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(10) }
            indeterminateTintList = android.content.res.ColorStateList.valueOf(0xFFB94AFF.toInt())
        })
        introStatusText = TextView(this).apply {
            text = "Preparando reproducción"
            setTextColor(0xFFF5F1FA.toInt())
            textSize = 14f
        }
        prepRow.addView(introStatusText)
        infoStack.addView(prepRow)
        introOverlay.addView(infoStack)
        root.addView(introOverlay)

        // Auto-next episode countdown banner
        nextBanner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                setColor(0xEE160D20.toInt())
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), 0xFFB94AFF.toInt())
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                marginEnd = dp(24)
                bottomMargin = dp(64)
            }
            visibility = View.GONE
        }
        nextBannerText = TextView(this).apply {
            setTextColor(0xFFF5F1FA.toInt())
            textSize = 14f
            setPadding(0, 0, dp(12), 0)
        }
        nextBanner.addView(nextBannerText)
        nextBanner.addView(Button(this).apply {
            text = "Ver ya"
            isFocusable = true
            setOnClickListener { playNextEpisode() }
        })
        nextBanner.addView(Button(this).apply {
            text = "Cancelar"
            isFocusable = true
            setOnClickListener {
                mainHandler.removeCallbacks(nextCountdownRunnable)
                nextBanner.visibility = View.GONE
            }
        })
        root.addView(nextBanner)

        // Error box
        errorBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(22), dp(28), dp(22))
            background = GradientDrawable().apply {
                setColor(0xEE160D20.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), 0x88B94AFF.toInt())
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            visibility = View.GONE
        }

        errorText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(16))
        }
        errorBox.addView(errorText)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        retryBtn = Button(this).apply {
            text = "Reintentar"
            isFocusable = true
            setOnClickListener {
                fallbackIndex = 0
                useOkHttp = true
                hasRenderedFirstFrame = false
                errorBox.visibility = View.GONE
                introStatusText.text = "Reconectando..."
                introOverlay.alpha = 1f
                introOverlay.visibility = View.VISIBLE
                releasePlayer()
                initPlayer(primaryUrl)
            }
        }
        btnRow.addView(retryBtn)
        if (qualityUrls.isNotEmpty()) {
            btnRow.addView(Button(this).apply {
                text = "Fuentes (${qualityUrls.size})"
                isFocusable = true
                setOnClickListener {
                    errorBox.visibility = View.GONE
                    showQualityDialog()
                }
            })
        }
        btnRow.addView(Button(this).apply {
            text = "Volver"
            isFocusable = true
            setOnClickListener { showExitDialog() }
        })
        errorBox.addView(btnRow)
        root.addView(errorBox)

        // Top bar with Back, Title, Audio/Subtitles & Next Episode
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(10))
            setBackgroundColor(0x5509070D)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }
        topBar.addView(ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_revert)
            isFocusable = true
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = focusDrawable(0x44160D20, 0x33FFFFFF, radiusDp = 20)
            setColorFilter(Color.WHITE)
            setOnClickListener { showExitDialog() }
        })
        titleText = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(10), 0, dp(10), 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        topBar.addView(titleText)

        nextEpBtn = Button(this).apply {
            text = "Siguiente ▶"
            textSize = 12f
            isFocusable = true
            setTextColor(0xFF09070D.toInt())
            setBackgroundColor(0xFFE6BD70.toInt())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) }
            visibility = View.GONE
            setOnClickListener { playNextEpisode() }
        }
        topBar.addView(nextEpBtn)
        root.addView(topBar)

        trackBtn = Button(this).apply {
            text = "Audio y Subtítulos"
            textSize = 12f
            isAllCaps = false
            isFocusable = true
            setTextColor(0xFFF5F1FA.toInt())
            setPadding(dp(14), dp(6), dp(14), dp(6))
            minHeight = 0
            minimumHeight = 0
            background = focusDrawable(0xCC160D20.toInt(), 0x88B94AFF.toInt(), radiusDp = 18)
            setOnClickListener {
                playerView.showController()
                showTrackSelectorDialog()
            }
        }

        val basicControls = playerView.findViewById<android.view.ViewGroup>(androidx.media3.ui.R.id.exo_basic_controls)
        var fallbackBottomBar: LinearLayout? = null
        if (basicControls != null) {
            trackBtn.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(8)
                marginEnd = dp(8)
            }
            fun makePill(label: String, onTap: () -> Unit): Button = Button(this).apply {
                text = label
                textSize = 11f
                isAllCaps = false
                isFocusable = true
                setTextColor(0xFFF5F1FA.toInt())
                setPadding(dp(11), dp(5), dp(11), dp(5))
                minHeight = 0
                minimumHeight = 0
                minWidth = 0
                minimumWidth = 0
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(6) }
                background = focusDrawable(0xCC160D20.toInt(), 0x88B94AFF.toInt(), radiusDp = 16)
                setOnClickListener {
                    playerView.showController()
                    onTap()
                }
            }
            qualityBtn = makePill("Fuentes") { showQualityDialog() }
            if (qualityUrls.size <= 1) qualityBtn.visibility = View.GONE
            scaleBtn = makePill("Ajustar") {
                val modes = listOf(
                    AspectRatioFrameLayout.RESIZE_MODE_FIT to "Ajustar",
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
                    AspectRatioFrameLayout.RESIZE_MODE_FILL to "Estirar"
                )
                resizeModeIdx = (resizeModeIdx + 1) % modes.size
                playerView.resizeMode = modes[resizeModeIdx].first
                scaleBtn.text = modes[resizeModeIdx].second
            }
            speedBtn = makePill("1x") {
                val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                val nextIdx = (speeds.indexOfFirst { it == playbackSpeed } + 1) % speeds.size
                playbackSpeed = speeds[nextIdx]
                player?.playbackParameters = PlaybackParameters(playbackSpeed)
                speedBtn.text = if (playbackSpeed == 1.0f) "1x" else "${playbackSpeed}x"
            }
            val epListBtn = makePill("Episodios") { showEpisodesDialog() }
            if (allEpisodeUrls.size <= 1) epListBtn.visibility = View.GONE
            episodesPillBtn = epListBtn
            val nextPill = makePill("Siguiente") { playNextEpisode() }
            if (nextEpisodeUrls.isEmpty()) nextPill.visibility = View.GONE
            nextEpPillBtn = nextPill
            basicControls.addView(speedBtn, 0)
            basicControls.addView(scaleBtn, 0)
            basicControls.addView(qualityBtn, 0)
            basicControls.addView(trackBtn, 0)
            basicControls.addView(epListBtn, 0)
            basicControls.addView(nextPill, 0)
        } else {
            val bar = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dp(16), dp(4), dp(16), dp(14))
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM
                )
            }
            bar.addView(trackBtn)
            root.addView(bar)
            fallbackBottomBar = bar
        }

        playerView.setControllerVisibilityListener(
            PlayerView.ControllerVisibilityListener { visibility ->
                topBar.visibility = visibility
                fallbackBottomBar?.visibility = visibility
            }
        )
        topBar.visibility = View.GONE
        fallbackBottomBar?.visibility = View.GONE

        return root
    }

    private fun hideIntroOverlay() {
        if (!hasRenderedFirstFrame) {
            hasRenderedFirstFrame = true
            introOverlay.animate()
                .alpha(0f)
                .setDuration(280)
                .withEndAction { introOverlay.visibility = View.GONE }
                .start()
        } else {
            introOverlay.visibility = View.GONE
        }
    }

    @OptIn(UnstableApi::class)
    private fun resolveTagForUrl(url: String): String {
        val qIdx = qualityUrls.indexOf(url)
        val qTag = if (qIdx >= 0) qualityLabels.getOrNull(qIdx)?.substringBefore(" · ")?.trim().orEmpty() else ""
        return qTag.ifBlank { sourceTagForHealth }.ifBlank { "direct" }
    }

    private fun initPlayer(url: String) {
        currentUrl = url
        currentTag = resolveTagForUrl(url)
        playbackStartAttemptMs = System.currentTimeMillis()
        audioVerifiedForUrl = ""
        healthRecordedForUrl = "" 
        mainHandler.removeCallbacks(slowLoadRunnable)
        mainHandler.removeCallbacks(nextCountdownRunnable)
        mainHandler.postDelayed(slowLoadRunnable, 12_000)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(12_000, 32_000, 800, 1_800)
            .setTargetBufferBytes(24 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(4_000, true)
            .build()

        val dataSourceFactory = if (useOkHttp) {
            OkHttpDataSource.Factory(XtreamApi.httpClient)
                .setUserAgent("IPTVSmartersPlayer")
        } else {
            DefaultHttpDataSource.Factory()
                .setUserAgent("IPTVSmartersPlayer")
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(8_000)
                .setReadTimeoutMs(14_000)
        }

        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .build()
        exo.trackSelectionParameters = exo.trackSelectionParameters
            .buildUpon()
            .setPreferredAudioLanguages("es-419", "es", "spa", "lat")
            .build()

        exo.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                val exo = player ?: return
                mainHandler.post {
                    if (!isFinishing && !isDestroyed && player === exo) {
                        evaluateAudioTracks(exo, tracks)
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> {
                        mainHandler.removeCallbacks(slowLoadRunnable)
                        hideIntroOverlay()
                        loadingBox.visibility = View.GONE
                        errorBox.visibility = View.GONE
                        val exo = player
                        if (exo != null) {
                            if (healthRecordedForUrl != currentUrl) {
                                healthRecordedForUrl = currentUrl
                                val startupMs = if (playbackStartAttemptMs > 0L) System.currentTimeMillis() - playbackStartAttemptMs else 0L
                                com.fortv.player.data.PrefsManager(this@PlayerActivity).recordSourceSuccess(currentTag, currentUrl, startupMs)
                            }
                            evaluateAudioTracks(exo, exo.currentTracks)
                        }
                        if (!isPeriodicSaveScheduled) {
                            isPeriodicSaveScheduled = true
                            mainHandler.postDelayed(periodicSaveRunnable, 25_000L)
                        }
                    }
                    Player.STATE_BUFFERING -> {
                        if (hasRenderedFirstFrame) {
                            statusText.text = "Cargando video..."
                            loadingBox.visibility = View.VISIBLE
                        } else {
                            introStatusText.text = "Preparando reproducción"
                        }
                    }
                    Player.STATE_ENDED -> {
                        saveCurrentProgress(markWatched = true)
                        mainHandler.removeCallbacks(slowLoadRunnable)
                        loadingBox.visibility = View.GONE
                        if (nextEpisodeUrls.isNotEmpty()) {
                            nextCountdown = 5
                            nextBanner.visibility = View.VISIBLE
                            mainHandler.post(nextCountdownRunnable)
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val isHardFailure = error.errorCode in setOf(
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED
                )
                if (useOkHttp && retriedDefaultForUrl != url) {
                    retriedDefaultForUrl = url
                    useOkHttp = false
                    startPositionMs = (player?.currentPosition ?: 0L).takeIf { it > 2_000L } ?: startPositionMs
                    val msg = "Reintentando conexión..."
                    statusText.text = msg
                    introStatusText.text = msg
                    mainHandler.post {
                        if (!isFinishing && !isDestroyed) {
                            releasePlayer(saveProgress = false)
                            initPlayer(url)
                        }
                    }
                    return
                }
                if (isHardFailure) {
                    com.fortv.player.data.PrefsManager(this@PlayerActivity).recordSourceHardFailure(currentTag, currentUrl)
                }
                if (fallbackIndex < fallbackUrls.size) {
                    val nextUrl = fallbackUrls[fallbackIndex++]
                    useOkHttp = true
                    startPositionMs = (player?.currentPosition ?: 0L).takeIf { it > 2_000L } ?: startPositionMs
                    val msg = "Probando servidor alternativo..."
                    statusText.text = msg
                    introStatusText.text = msg
                    mainHandler.post {
                        if (!isFinishing && !isDestroyed) {
                            releasePlayer(saveProgress = false)
                            initPlayer(nextUrl)
                        }
                    }
                    return
                }
                mainHandler.removeCallbacks(slowLoadRunnable)
                introOverlay.visibility = View.GONE
                loadingBox.visibility = View.GONE
                val hint = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                    PlaybackException.ERROR_CODE_DECODING_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
                        "\nProbá otra opción en 1080p o 720p (sin 4K ni Dolby Vision)."
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                        "\nFormato no compatible. Probá otro enlace."
                    else -> ""
                }
                val detail = if (hint.isBlank()) {
                    val c = error.cause
                    if (c != null) "\n${c.javaClass.simpleName}: ${c.message?.take(90).orEmpty()}" else ""
                } else ""
                errorText.text = "No se pudo reproducir el video.$hint\n(${error.errorCodeName})$detail"
                errorBox.visibility = View.VISIBLE
                retryBtn.requestFocus()
            }
        })

        player = exo
        playerView.player = exo
        val mediaBuilder = MediaItem.Builder().setUri(Uri.parse(url))
        activeExternalSub?.let { ext ->
            val mime = when {
                ext.url.contains(".vtt", ignoreCase = true) -> MimeTypes.TEXT_VTT
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            val subCfg = MediaItem.SubtitleConfiguration.Builder(Uri.parse(ext.url))
                .setMimeType(mime)
                .setLanguage(ext.langCode)
                .setLabel(ext.label)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            mediaBuilder.setSubtitleConfigurations(listOf(subCfg))
        }
        exo.setMediaItem(mediaBuilder.build())
        if (playbackSpeed != 1.0f) {
            exo.playbackParameters = PlaybackParameters(playbackSpeed)
        }
        if (startPositionMs > 2_000L) {
            exo.seekTo(startPositionMs)
        }
        exo.prepare()
        exo.playWhenReady = true
    }

    private fun showAudioBanner(message: String) {
        mainHandler.removeCallbacks(hideAudioBannerRunnable)
        val banner = audioAlertBanner ?: TextView(this).apply {
            setTextColor(android.graphics.Color.WHITE)
            textSize = 13f
            setPadding(dp(14), dp(7), dp(14), dp(7))
            isFocusable = false
            isFocusableInTouchMode = false
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.parseColor("#DD1B122A"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1).coerceAtLeast(1), android.graphics.Color.parseColor("#F5C451"))
            }
            val lp = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.TOP or android.view.Gravity.END
            ).apply {
                topMargin = dp(18)
                rightMargin = dp(18)
            }
            setOnClickListener {
                visibility = View.GONE
                showQualityDialog()
            }
            (playerView.parent as? FrameLayout)?.addView(this, lp)
            audioAlertBanner = this
        }
        banner.text = message
        banner.visibility = View.VISIBLE
        mainHandler.postDelayed(hideAudioBannerRunnable, 8_000L)
    }

    private fun evaluateAudioTracks(exo: ExoPlayer, tracks: androidx.media3.common.Tracks) {
        if (audioVerifiedForUrl == currentUrl) return
        val audioGroups = tracks.groups.filter { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO }
        if (audioGroups.isEmpty()) return

        val langs = mutableListOf<String>()
        var hasLat = false
        var hasEs = false
        var hasUnd = false
        var latLang: String? = null
        var esLang: String? = null

        for (g in audioGroups) {
            for (i in 0 until g.length) {
                val fmt = g.getTrackFormat(i)
                val lang = (fmt.language ?: "").trim().lowercase()
                val label = (fmt.label ?: "").trim().lowercase()
                langs += lang
                val isLat = lang == "es-419" || lang == "lat" || "latin" in label || "latam" in label
                val isEs = lang.startsWith("es") || lang == "spa" || "español" in label || "espanol" in label || "spanish" in label || "castellano" in label
                if (isLat) {
                    hasLat = true
                    if (latLang == null && lang.isNotBlank()) latLang = lang
                } else if (isEs) {
                    hasEs = true
                    if (esLang == null && lang.isNotBlank()) esLang = lang
                } else if (lang.isBlank() || lang == "und") {
                    hasUnd = true
                }
            }
        }

        audioVerifiedForUrl = currentUrl
        if (hasLat || hasEs) {
            val preferred = latLang ?: esLang ?: "es"
            runCatching {
                exo.trackSelectionParameters = exo.trackSelectionParameters
                    .buildUpon()
                    .setPreferredAudioLanguage(preferred)
                    .build()
            }
            return
        }

        // Only auto-skip when: source is NOT marked Latino, NO "und" track exists, and fallbacks remain
        val allExplicitNonEs = langs.isNotEmpty() && !hasUnd
        if (!sourceHintLatino && allExplicitNonEs && fallbackIndex < fallbackUrls.size) {
            val nextUrl = fallbackUrls[fallbackIndex++]
            useOkHttp = true
            startPositionMs = (player?.currentPosition ?: 0L).takeIf { it > 2_000L } ?: startPositionMs
            showAudioBanner("Sin audio latino · probando otra fuente...")
            mainHandler.post {
                if (!isFinishing && !isDestroyed) {
                    releasePlayer(saveProgress = false)
                    initPlayer(nextUrl)
                }
            }
        } else {
            showAudioBanner("Audio sin confirmar · Abrí Calidad/Fuentes")
        }
    }

    private fun saveCurrentProgress(markWatched: Boolean = false) {
        val exo = player ?: return
        if (historyKey.isBlank() || primaryUrl.isBlank()) return
        val rawDur = exo.duration
        val dur = if (rawDur == androidx.media3.common.C.TIME_UNSET || rawDur < 0L) 0L else rawDur
        val pos = exo.currentPosition.coerceAtLeast(0L)
        val activeUrl = currentUrl.ifBlank { primaryUrl }
        if (markWatched || (dur > 0L && pos >= (dur * 95L) / 100L)) {
            com.fortv.player.data.PrefsManager(this).saveWatchProgress(
                com.fortv.player.data.WatchHistoryItem(
                    key = historyKey,
                    title = historyTitle,
                    url = activeUrl,
                    imageUrl = historyImage,
                    positionMs = dur,
                    durationMs = dur,
                    updatedAt = System.currentTimeMillis()
                )
            )
            return
        }
        if (pos >= 3000L) {
            com.fortv.player.data.PrefsManager(this).saveWatchProgress(
                com.fortv.player.data.WatchHistoryItem(
                    key = historyKey,
                    title = historyTitle,
                    url = activeUrl,
                    imageUrl = historyImage,
                    positionMs = pos,
                    durationMs = dur,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun releasePlayer(saveProgress: Boolean = true) {
        if (saveProgress) saveCurrentProgress()
        mainHandler.removeCallbacks(slowLoadRunnable)
        mainHandler.removeCallbacks(nextCountdownRunnable)
        mainHandler.removeCallbacks(periodicSaveRunnable)
        isPeriodicSaveScheduled = false
        mainHandler.removeCallbacks(hideAudioBannerRunnable)
        playerView.player = null
        player?.release()
        player = null
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    override fun onDestroy() {
        uiScope.cancel()
        super.onDestroy()
        releasePlayer()
    }
}
