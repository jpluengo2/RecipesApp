package com.example.recipes.activities

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.recipes.R
import com.example.recipes.databinding.ActivityVideoPlayerBinding
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.FullscreenListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions

/**
 * Modo «Ver vídeo» integrado dentro de Recipes:
 * Reproduce directamente el vídeo guardado en pantalla limpia (fondo negro, sin comentarios ni
 * distracciones de YouTube), con soporte de pantalla completa horizontal y respaldo automático
 * hacia YouTube si el autor del vídeo deshabilitó la reproducción embebida.
 */
class VideoPlayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_VIDEO_URL = "extra_video_url"
        const val EXTRA_RECIPE_TITLE = "extra_recipe_title"

        private val YOUTUBE_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

        /**
         * Extrae el ID de 11 caracteres de cualquier URL estándar de YouTube:
         * watch?v=, youtu.be/, /shorts/, /embed/, /live/.
         */
        fun extractYouTubeVideoId(rawUrl: String?): String? {
            if (rawUrl.isNullOrBlank()) return null
            val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                rawUrl.trim()
            } else {
                "https://${rawUrl.trim()}"
            }

            return try {
                val uri = Uri.parse(normalized)
                val host = uri.host.orEmpty().lowercase()
                val segments = uri.pathSegments.orEmpty()

                val candidate = when {
                    host == "youtu.be" || host.endsWith(".youtu.be") -> {
                        segments.firstOrNull()
                    }
                    host.contains("youtube.com") || host.contains("youtube-nocookie.com") -> {
                        when {
                            uri.getQueryParameter("v") != null -> uri.getQueryParameter("v")
                            segments.size >= 2 && segments[0].lowercase() in setOf("shorts", "embed", "live", "v") ->
                                segments[1]
                            else -> null
                        }
                    }
                    else -> null
                }

                candidate?.trim()?.takeIf { YOUTUBE_ID_REGEX.matches(it) }
            } catch (_: Exception) {
                null
            }
        }
    }

    private lateinit var binding: ActivityVideoPlayerBinding
    private var isFullscreen = false
    private var exitFullscreenAction: (() -> Unit)? = null
    private var fallbackOpened = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVideoPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val videoUrl = intent.getStringExtra(EXTRA_VIDEO_URL).orEmpty().trim()
        val recipeTitle = intent.getStringExtra(EXTRA_RECIPE_TITLE).orEmpty().trim()
        val videoId = extractYouTubeVideoId(videoUrl)

        if (videoId == null) {
            openExternallyAndFinish(videoUrl)
            return
        }

        binding.tvVideoRecipeTitle.text = recipeTitle.ifEmpty { getString(R.string.section_related_videos) }
        binding.btnCloseVideo.setOnClickListener { finish() }
        binding.btnOpenExternalYoutube.setOnClickListener {
            openExternallyAndFinish(videoUrl)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isFullscreen) {
                    exitFullscreenAction?.invoke()
                } else {
                    finish()
                }
            }
        })

        lifecycle.addObserver(binding.youtubePlayerView)

        binding.youtubePlayerView.addFullscreenListener(object : FullscreenListener {
            override fun onEnterFullscreen(fullscreenView: View, exitFullscreen: () -> Unit) {
                isFullscreen = true
                exitFullscreenAction = exitFullscreen
                binding.normalPlayerContainer.visibility = View.GONE
                binding.fullscreenViewContainer.visibility = View.VISIBLE
                binding.fullscreenViewContainer.removeAllViews()
                binding.fullscreenViewContainer.addView(fullscreenView)
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                setSystemBarsVisible(false)
            }

            override fun onExitFullscreen() {
                isFullscreen = false
                exitFullscreenAction = null
                binding.fullscreenViewContainer.removeAllViews()
                binding.fullscreenViewContainer.visibility = View.GONE
                binding.normalPlayerContainer.visibility = View.VISIBLE
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                setSystemBarsVisible(true)
            }
        })

        val options = IFramePlayerOptions.Builder(applicationContext)
            .controls(1)
            .fullscreen(1)
            .rel(0)
            .ivLoadPolicy(3)
            .build()

        binding.youtubePlayerView.initialize(object : AbstractYouTubePlayerListener() {
            override fun onReady(youTubePlayer: YouTubePlayer) {
                binding.pbVideoLoading.visibility = View.GONE
                youTubePlayer.loadVideo(videoId, 0f)
            }

            override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) {
                binding.pbVideoLoading.visibility = View.GONE
                if (!fallbackOpened && (
                        error == PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER ||
                        error == PlayerConstants.PlayerError.VIDEO_NOT_FOUND
                    )
                ) {
                    fallbackOpened = true
                    Toast.makeText(
                        this@VideoPlayerActivity,
                        R.string.video_embed_restricted,
                        Toast.LENGTH_LONG
                    ).show()
                    openExternallyAndFinish(videoUrl)
                }
            }
        }, options)
    }

    private fun setSystemBarsVisible(visible: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (visible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun openExternallyAndFinish(rawUrl: String) {
        if (rawUrl.isNotBlank()) {
            val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                rawUrl
            } else {
                "https://$rawUrl"
            }
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, R.string.video_no_app_error, Toast.LENGTH_SHORT).show()
            }
        }
        finish()
    }
}
