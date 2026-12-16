package com.fortv.player

import android.content.Context
import android.content.Intent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.fortv.player.data.XtreamApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView

class PlayerActivity : ComponentActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var loadingBox: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var titleText: TextView
    private lateinit var errorBox: LinearLayout
    private lateinit var errorText: TextView
    private lateinit var retryBtn: Button

    private var primaryUrl: String = ""
    private var fallbackUrls: List<String> = emptyList()
    private var fallbackIndex = 0
    private var useOkHttp = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val slowLoadRunnable = Runnable {
        if (player?.playbackState != Player.STATE_READY) {
            statusText.text = "El servidor tarda en responder...\n(Verificá que no haya otra reproducción abierta)"
        }
    }

    companion object {
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_URL = "extra_url"
        private const val EXTRA_FALLBACK_URL = "extra_fallback_url"

        fun launch(context: Context, title: String, url: String, fallbackUrl: String? = null, extraFallbacks: List<String> = emptyList()) {
            val allFallbacks = ArrayList<String>()
            if (!fallbackUrl.isNullOrBlank()) allFallbacks.add(fallbackUrl)
            extraFallbacks.forEach { if (it.isNotBlank() && it != url && !allFallbacks.contains(it)) allFallbacks.add(it) }
            val intent = Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_URL, url)
                putStringArrayListExtra(EXTRA_FALLBACK_URL, allFallbacks)
            }
            context.startActivity(intent)
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(createContentView())

        primaryUrl = intent.getStringExtra(EXTRA_URL) ?: ""
        fallbackUrls = intent.getStringArrayListExtra(EXTRA_FALLBACK_URL) ?: emptyList()
        titleText.text = intent.getStringExtra(EXTRA_TITLE) ?: ""

        initPlayer(primaryUrl)
    }

    @OptIn(UnstableApi::class)
    private fun createContentView(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(0xFF000000.toInt())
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
            visibility = View.VISIBLE
        }
        loadingBox.addView(ProgressBar(this))

        statusText = TextView(this).apply {
            text = "Conectando al servidor..."
            setTextColor(0xFFCCCCCC.toInt())
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(24, 16, 24, 0)
        }
        loadingBox.addView(statusText)
        root.addView(loadingBox)

        errorBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 36, 48, 36)
            setBackgroundColor(0xDD141418.toInt())
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            visibility = View.GONE
        }

        errorText = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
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
                useOkHttp = false
                errorBox.visibility = View.GONE
                statusText.text = "Reconectando..."
                loadingBox.visibility = View.VISIBLE
                releasePlayer()
                initPlayer(primaryUrl)
            }
        }
        btnRow.addView(retryBtn)

        val exitBtn = Button(this).apply {
            text = "Volver"
            isFocusable = true
            setOnClickListener { finish() }
        }
        btnRow.addView(exitBtn)

        errorBox.addView(btnRow)
        root.addView(errorBox)

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 24, 24, 16)
            setBackgroundColor(0x66000000)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }

        val backBtn = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_revert)
            setBackgroundColor(0x00000000)
            setColorFilter(0xFFFFFFFF.toInt())
            setOnClickListener { finish() }
        }
        topBar.addView(backBtn)

        titleText = TextView(this).apply {
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 16f
            setPadding(20, 0, 0, 0)
        }
        topBar.addView(titleText)

        root.addView(topBar)
        return root
    }

    @OptIn(UnstableApi::class)
    private fun initPlayer(url: String) {
        mainHandler.removeCallbacks(slowLoadRunnable)
        mainHandler.postDelayed(slowLoadRunnable, 12_000)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 45_000, 500, 1_500)
            .setBackBuffer(5_000, true)
            .build()

        val dataSourceFactory = if (useOkHttp) {
            OkHttpDataSource.Factory(XtreamApi.httpClient)
                .setUserAgent("IPTVSmartersPlayer")
        } else {
            DefaultHttpDataSource.Factory()
                .setUserAgent("IPTVSmartersPlayer")
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(8_000)
                .setReadTimeoutMs(12_000)
        }

        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .build()

        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> {
                        mainHandler.removeCallbacks(slowLoadRunnable)
                        loadingBox.visibility = View.GONE
                        errorBox.visibility = View.GONE
                    }
                    Player.STATE_BUFFERING -> {
                        statusText.text = "Cargando video..."
                        loadingBox.visibility = View.VISIBLE
                    }
                    Player.STATE_ENDED -> {
                        mainHandler.removeCallbacks(slowLoadRunnable)
                        loadingBox.visibility = View.GONE
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                mainHandler.removeCallbacks(slowLoadRunnable)
                if (!useOkHttp) {
                    useOkHttp = true
                    statusText.text = "Reintentando conexión..."
                    releasePlayer()
                    initPlayer(url)
                } else if (fallbackIndex < fallbackUrls.size) {
                    val nextUrl = fallbackUrls[fallbackIndex++]
                    useOkHttp = false
                    statusText.text = "Probando servidor alternativo..."
                    releasePlayer()
                    initPlayer(nextUrl)
                } else {
                    loadingBox.visibility = View.GONE
                    val detail = error.cause?.message?.take(120) ?: error.errorCodeName
                    errorText.text = "No se pudo reproducir\n(${error.errorCodeName}: $detail)"
                    errorBox.visibility = View.VISIBLE
                    retryBtn.requestFocus()
                }
            }
        })

        playerView.player = exo
        playerView.requestFocus()
        exo.setMediaItem(MediaItem.fromUri(url))
        exo.prepare()
        exo.playWhenReady = true
        player = exo
    }

    private fun releasePlayer() {
        mainHandler.removeCallbacks(slowLoadRunnable)
        player?.release()
        player = null
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }

    override fun onDestroy() {
        super.onDestroy()
        releasePlayer()
    }
}
