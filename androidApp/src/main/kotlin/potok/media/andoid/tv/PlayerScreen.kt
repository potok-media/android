package potok.media.andoid.tv

import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import potok.media.andoid.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.util.concurrent.atomic.AtomicLong

@Composable
fun PlayerScreen(
    videoUrl: String,
    title: String,
    season: Int?,
    episode: Int?,
    playlistJson: String?,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val durationRef = remember { AtomicLong(0L) }

    // Fetch exact stream duration from TorrentGo metadata endpoint
    LaunchedEffect(videoUrl) {
        withContext(Dispatchers.IO) {
            try {
                val uri = android.net.Uri.parse(videoUrl)
                val path = uri.path ?: ""
                val pattern = java.util.regex.Pattern.compile("/(?:stream|torrents)/([a-f0-9]{40})(?:/files)?/(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE)
                val matcher = pattern.matcher(path)
                if (matcher.find()) {
                    val hash = matcher.group(1)?.lowercase() ?: ""
                    val fileIndex = matcher.group(2) ?: ""
                    val portStr = if (uri.port != -1) ":${uri.port}" else ""
                    val origin = "${uri.scheme}://${uri.host}$portStr"
                    val metadataUrl = "$origin/api/torrents/$hash/files/$fileIndex/metadata"

                    val connection = java.net.URL(metadataUrl).openConnection() as java.net.HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 3000
                    connection.readTimeout = 3000
                    if (connection.responseCode == 200) {
                        val text = connection.inputStream.bufferedReader().use { it.readText() }
                        val jsonParser = Json { ignoreUnknownKeys = true }
                        val payload = jsonParser.parseToJsonElement(text).jsonObject
                        val durationVal = payload["duration"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                        if (durationVal > 0.0) {
                            durationRef.set(durationVal.toLong())
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // Initialize ExoPlayer once
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    var seekOffsetState by remember { mutableStateOf(0L) }
    val currentVideoUrl by rememberUpdatedState(videoUrl)
    val currentSeekOffset by rememberUpdatedState(seekOffsetState)

    fun performSeek(positionMs: Long) {
        val needsRemux = checkNeedsRemux(currentVideoUrl)
        if (needsRemux) {
            val seekSec = positionMs / 1000L
            seekOffsetState = seekSec * 1000L
            
            val newUrl = updateUrlStartParam(currentVideoUrl, seekSec)
            android.util.Log.d("PlayerScreen", "Remux seek to $seekSec s, url: $newUrl")
            
            exoPlayer.stop()
            val mediaItem = MediaItem.fromUri(newUrl)
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            exoPlayer.play()
        } else {
            seekOffsetState = 0L
            exoPlayer.seekTo(positionMs)
        }
    }

    // Load media URL on changes or initial composition
    LaunchedEffect(videoUrl) {
        android.util.Log.d("PlayerScreen", "LaunchedEffect: videoUrl = $videoUrl")
        // Reset duration cache
        durationRef.set(0L)

        // Parse starting position
        val uri = android.net.Uri.parse(videoUrl)
        val startParam = uri.getQueryParameter("start")?.toLongOrNull() ?: 0L
        val needsRemux = checkNeedsRemux(videoUrl)
        
        if (needsRemux) {
            seekOffsetState = startParam * 1000L
        } else {
            seekOffsetState = 0L
        }

        // Set source and prepare
        exoPlayer.stop()
        val mediaItem = MediaItem.fromUri(videoUrl)
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()

        if (!needsRemux && startParam > 0L) {
            exoPlayer.seekTo(startParam * 1000L)
        }

        // Fetch exact stream duration from TorrentGo metadata endpoint
        withContext(Dispatchers.IO) {
            try {
                val uri = android.net.Uri.parse(videoUrl)
                val path = uri.path ?: ""
                android.util.Log.d("PlayerScreen", "Parsed uri path: $path")
                val pattern = java.util.regex.Pattern.compile("(?:torrents|stream)/([a-f0-9]{40})(?:/files)?/(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE)
                val matcher = pattern.matcher(path)
                if (matcher.find()) {
                    val hash = matcher.group(1)?.lowercase() ?: ""
                    val fileIndex = matcher.group(2) ?: ""
                    android.util.Log.d("PlayerScreen", "Regex match! hash = $hash, fileIndex = $fileIndex")
                    
                    val scheme = uri.scheme ?: "http"
                    val host = uri.host ?: "127.0.0.1"
                    val portStr = if (uri.port != -1) ":${uri.port}" else ""
                    val origin = "$scheme://$host$portStr"
                    val metadataUrl = "$origin/api/torrents/$hash/files/$fileIndex/metadata"
                    android.util.Log.d("PlayerScreen", "Metadata URL: $metadataUrl")

                    val connection = java.net.URL(metadataUrl).openConnection() as java.net.HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.connectTimeout = 3000
                    connection.readTimeout = 3000
                    val responseCode = connection.responseCode
                    android.util.Log.d("PlayerScreen", "Metadata response code: $responseCode")
                    if (responseCode == 200) {
                        val text = connection.inputStream.bufferedReader().use { it.readText() }
                        val jsonParser = Json { ignoreUnknownKeys = true }
                        val payload = jsonParser.parseToJsonElement(text).jsonObject
                        val durationVal = payload["duration"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                        android.util.Log.d("PlayerScreen", "Parsed duration: $durationVal seconds")
                        if (durationVal > 0.0) {
                            durationRef.set(durationVal.toLong())
                        }
                    } else {
                        android.util.Log.e("PlayerScreen", "Failed to fetch metadata, server returned $responseCode")
                    }
                } else {
                    android.util.Log.e("PlayerScreen", "Regex did NOT match path: $path")
                }
            } catch (e: Exception) {
                android.util.Log.e("PlayerScreen", "Error during metadata request", e)
            }
        }
    }

    // Release player when leaving screen
    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = exoPlayer
                controllerShowTimeoutMs = 5000
                controllerHideOnTouch = true

                // Cache views locally to avoid redundant findViewById traversals in timer callbacks
                val progressView = findViewById<androidx.media3.ui.DefaultTimeBar>(R.id.player_progress)
                val positionView = findViewById<TextView>(R.id.player_position)
                val durationView = findViewById<TextView>(R.id.player_duration)
                val btnMute = findViewById<ImageButton>(R.id.btn_mute)

                // Bind click listeners
                findViewById<ImageButton>(R.id.btn_back)?.setOnClickListener {
                    onBack()
                }

                findViewById<ImageButton>(R.id.btn_audio)?.setOnClickListener {
                    Toast.makeText(ctx, "Аудиодорожки (В разработке)", Toast.LENGTH_SHORT).show()
                }

                findViewById<ImageButton>(R.id.btn_settings)?.setOnClickListener {
                    Toast.makeText(ctx, "Качество и настройки (В разработке)", Toast.LENGTH_SHORT).show()
                }

                btnMute?.setImageResource(
                    if (exoPlayer.volume == 0f) R.drawable.ic_volume_x else R.drawable.ic_audio
                )
                btnMute?.setOnClickListener {
                    exoPlayer.volume = if (exoPlayer.volume > 0f) 0f else 1f
                    btnMute.setImageResource(
                        if (exoPlayer.volume == 0f) R.drawable.ic_volume_x else R.drawable.ic_audio
                    )
                }

                findViewById<ImageButton>(R.id.btn_playlist)?.setOnClickListener {
                    Toast.makeText(ctx, "Плейлист / Серии (В разработке)", Toast.LENGTH_SHORT).show()
                }

                findViewById<ImageButton>(R.id.btn_stats)?.setOnClickListener {
                    Toast.makeText(ctx, "HUD Статистика (В разработке)", Toast.LENGTH_SHORT).show()
                }

                // Custom 10s Skip Buttons (Circles with '10' inside)
                findViewById<ImageButton>(R.id.btn_rew)?.setOnClickListener {
                    val needsRemux = checkNeedsRemux(currentVideoUrl)
                    val currentAbsPos = if (needsRemux) (currentSeekOffset + exoPlayer.currentPosition) else exoPlayer.currentPosition
                    val newPos = Math.max(0L, currentAbsPos - 10000L)
                    performSeek(newPos)
                }
                findViewById<ImageButton>(R.id.btn_ffwd)?.setOnClickListener {
                    val needsRemux = checkNeedsRemux(currentVideoUrl)
                    val currentAbsPos = if (needsRemux) (currentSeekOffset + exoPlayer.currentPosition) else exoPlayer.currentPosition
                    val duration = if (exoPlayer.duration > 0) exoPlayer.duration else (durationRef.get() * 1000)
                    val newPos = if (duration > 0) {
                        Math.min(duration, currentAbsPos + 10000L)
                    } else {
                        currentAbsPos + 10000L
                    }
                    performSeek(newPos)
                }

                // Custom Timeline and Time Updates Runnable
                val updateProgressRunnable = object : Runnable {
                    override fun run() {
                        val pos = exoPlayer.currentPosition
                        val duration = if (exoPlayer.duration > 0) exoPlayer.duration else (durationRef.get() * 1000)

                        val needsRemux = checkNeedsRemux(currentVideoUrl)
                        val absolutePos = if (needsRemux) {
                            currentSeekOffset + pos
                        } else {
                            pos
                        }

                        progressView?.setDuration(duration)
                        progressView?.setPosition(absolutePos)

                        positionView?.text = formatTime(absolutePos / 1000)
                        durationView?.text = formatTime(duration / 1000)

                        postDelayed(this, 500)
                    }
                }

                // Toggle runnable state based on controller visibility to save CPU cycles
                setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility ->
                    if (visibility == View.VISIBLE) {
                        removeCallbacks(updateProgressRunnable)
                        post(updateProgressRunnable)
                    } else {
                        removeCallbacks(updateProgressRunnable)
                    }
                })

                // Initially schedule progress updates
                post(updateProgressRunnable)

                // Clean up callback when detached from window
                addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {}
                    override fun onViewDetachedFromWindow(v: View) {
                        v.removeCallbacks(updateProgressRunnable)
                    }
                })

                // Seek scrub listener
                progressView?.addListener(object : androidx.media3.ui.TimeBar.OnScrubListener {
                    override fun onScrubStart(timeBar: androidx.media3.ui.TimeBar, position: Long) {}
                    override fun onScrubMove(timeBar: androidx.media3.ui.TimeBar, position: Long) {}
                    override fun onScrubStop(timeBar: androidx.media3.ui.TimeBar, position: Long, canceled: Boolean) {
                        if (!canceled) {
                            performSeek(position)
                        }
                    }
                })
            }
        },
        update = { view ->
            // Update texts in Compose cycle to ensure UI is kept up to date dynamically without re-creating player
            view.findViewById<TextView>(R.id.player_video_title)?.text = title
            val subtitleView = view.findViewById<TextView>(R.id.player_video_subtitle)
            if (season != null && episode != null) {
                subtitleView?.text = "Сезон $season • Серия $episode"
                subtitleView?.visibility = View.VISIBLE
            } else {
                subtitleView?.visibility = View.GONE
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

private fun formatTime(seconds: Long): String {
    if (seconds <= 0) return "00:00"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    val pad = { n: Long -> String.format("%02d", n) }
    return if (h > 0) "${pad(h)}:${pad(m)}:${pad(s)}" else "${pad(m)}:${pad(s)}"
}

private fun checkNeedsRemux(url: String): Boolean {
    return try {
        val uri = android.net.Uri.parse(url)
        val path = uri.path ?: ""
        val isStreamServer = path.contains("/stream/") || path.contains("/torrents/")
        val hasRemuxParam = uri.getQueryParameter("remux") == "true" || url.contains("remux=true")
        
        val ext = path.substringAfterLast('.', "").lowercase()
        val isNonNative = ext.isNotEmpty() && ext !in listOf("mp4", "m3u8", "webm", "ogg", "mp3", "wav", "m4a", "mpd", "m4v")
        
        isStreamServer && (isNonNative || hasRemuxParam)
    } catch (e: Exception) {
        false
    }
}

private fun updateUrlStartParam(url: String, startSec: Long): String {
    return try {
        val uri = android.net.Uri.parse(url)
        val builder = uri.buildUpon()
        builder.clearQuery()
        
        for (paramName in uri.queryParameterNames) {
            if (paramName != "start" && paramName != "remux") {
                for (value in uri.getQueryParameters(paramName)) {
                    builder.appendQueryParameter(paramName, value)
                }
            }
        }
        
        builder.appendQueryParameter("remux", "true")
        builder.appendQueryParameter("start", startSec.toString())
        builder.build().toString()
    } catch (e: Exception) {
        url
    }
}


