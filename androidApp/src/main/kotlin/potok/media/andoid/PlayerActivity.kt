package potok.media.andoid

import android.app.Activity
import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
class PlayerActivity : Activity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null

    private var videoUrl: String = ""
    private var mediaId: Int = 0
    private var mediaType: String = ""
    private var season: Int = 0
    private var episode: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Fullscreen immersive layout
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
        }

        // Initialize AudioManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        // Parse Intent extras
        videoUrl = intent.getStringExtra("video_url") ?: ""
        mediaId = intent.getIntExtra("media_id", 0)
        mediaType = intent.getStringExtra("media_type") ?: "movie"
        season = intent.getIntExtra("season", 0)
        episode = intent.getIntExtra("episode", 0)

        // Programmatic full screen view
        val rootLayout = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.BLACK)
        }

        playerView = PlayerView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            useController = true
            setShowSubtitleButton(true)
        }
        rootLayout.addView(playerView)

        setContentView(rootLayout)

        requestAudioFocus()
        initializePlayer()
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val playbackAttributes = android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MOVIE)
                .build()
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(playbackAttributes)
                .setAcceptsDelayedFocusGain(true)
                .setOnAudioFocusChangeListener { focusChange ->
                    when (focusChange) {
                        AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                            player?.pause()
                        }
                    }
                }
                .build()
            focusRequest?.let { audioManager.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                { focusChange ->
                    if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                        player?.pause()
                    }
                },
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
    }

    private fun initializePlayer() {
        if (videoUrl.isEmpty()) {
            finish()
            return
        }

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")

        val mediaItem = MediaItem.fromUri(Uri.parse(videoUrl))

        // Custom Media3 Audio Attributes
        val media3AudioAttributes = androidx.media3.common.AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(media3AudioAttributes, true)
            .build()
            .apply {
                playWhenReady = true
                if (videoUrl.contains(".m3u8")) {
                    val mediaSource = HlsMediaSource.Factory(httpDataSourceFactory)
                        .createMediaSource(mediaItem)
                    setMediaSource(mediaSource)
                } else {
                    setMediaItem(mediaItem)
                }
                
                // Seek to saved resume position
                val prefs = getSharedPreferences("potok_player_resume", Context.MODE_PRIVATE)
                val resumeKey = "resume:${mediaId}:${season}:${episode}"
                val savedPos = prefs.getLong(resumeKey, 0L)
                if (savedPos > 10000L) {
                    seekTo(savedPos)
                }

                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_ENDED) {
                            savePositionAndFinish()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        android.util.Log.e("PotokPlayer", "Player error: ", error)
                    }
                })
                prepare()
            }

        playerView.player = player
    }

    private fun savePositionAndFinish() {
        player?.let { p ->
            val pos = p.currentPosition
            val dur = p.duration
            val percent = if (dur > 0) (pos * 100 / dur).toInt() else 0
            
            val prefs = getSharedPreferences("potok_player_resume", Context.MODE_PRIVATE)
            val resumeKey = "resume:${mediaId}:${season}:${episode}"
            
            // Only save if we are not at the very end
            if (percent < 95) {
                prefs.edit().putLong(resumeKey, pos).apply()
            } else {
                prefs.edit().remove(resumeKey).apply()
            }
        }
        finish()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        player?.let { p ->
            when (keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_DPAD_CENTER -> {
                    if (p.isPlaying) p.pause() else p.play()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    p.play()
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    p.pause()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    p.seekTo(Math.max(p.currentPosition - 10000, 0))
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    p.seekTo(Math.min(p.currentPosition + 10000, p.duration))
                    return true
                }
                KeyEvent.KEYCODE_BACK -> {
                    savePositionAndFinish()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onPause() {
        super.onPause()
        player?.pause()
    }

    override fun onStop() {
        super.onStop()
        player?.let { p ->
            val pos = p.currentPosition
            val dur = p.duration
            val percent = if (dur > 0) (pos * 100 / dur).toInt() else 0
            val prefs = getSharedPreferences("potok_player_resume", Context.MODE_PRIVATE)
            val resumeKey = "resume:${mediaId}:${season}:${episode}"
            if (percent < 95) {
                prefs.edit().putLong(resumeKey, pos).apply()
            } else {
                prefs.edit().remove(resumeKey).apply()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
        player = null
        
        // Release Audio Focus
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    }
}
