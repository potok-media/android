package potok.media.andoid.plugins

import android.content.Context
import android.webkit.WebView
import android.webkit.JavascriptInterface
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import potok.media.andoid.network.ApiClient
import potok.media.andoid.network.StreamUIItem
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class PluginEngine(
    private val context: Context,
    private val apiClient: ApiClient,
    private val getManifestConfigDefault: (pluginId: String, key: String) -> String? = { _, _ -> null }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var webView: WebView? = null
    private val pendingCallbacks = ConcurrentHashMap<String, CompletableDeferred<String>>()
    private val activeTimers = ConcurrentHashMap<String, Job>()
    private val listeners = CopyOnWriteArrayList<Listener>()
    private var callHandler: PluginCallHandler? = null

    interface Listener {
        fun onRegisterPlugin(metaJson: String) {}
        fun onRegisterSource(id: String, name: String, supportedTypes: List<String>) {}
        fun onRegisterSlotContribution(id: String, slotName: String, pluginId: String? = null) {}
        fun onSlotRenderResponse(slotId: String, label: String?, icon: String?, layoutJson: String) {}
        fun onShowHUD(type: String, message: String) {}
        fun onPlayVideo(playbackJson: String) {}
        fun onShowEpisodeSelector(scopeId: String, title: String, episodesJson: String, seasonsJson: String?, seasonsLoading: Boolean) {}
        fun onNavigateTo(to: String, stateJson: String?) {}
        fun onSetAccentTheme(themeId: String) {}
        fun onRegisterThemes(themesJson: String) {}
    }

    init {
        scope.launch(Dispatchers.Main) {
            android.util.Log.d("PluginEngineBridge", "init: starting WebView initialization...")
            try {
                val handler = PluginCallHandler(
                    context = context,
                    apiClient = apiClient,
                    getManifestConfigDefault = getManifestConfigDefault,
                    scope = scope,
                    pendingCallbacks = pendingCallbacks,
                    activeTimers = activeTimers,
                    listeners = listeners,
                    resolveJsPromise = { callbackId, resultJson, errorMsg ->
                        resolveJsPromise(callbackId, resultJson, errorMsg)
                    },
                    runJs = { script ->
                        scope.launch(Dispatchers.Main) {
                            webView?.evaluateJavascript(script, null)
                        }
                    }
                )
                callHandler = handler

                val web = WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun callNative(action: String, payloadJson: String, callbackId: String) {
                            handler.handleNativeCall(action, payloadJson, callbackId)
                        }
                    }, "KotlinBridge")
                }
                web.loadUrl("about:blank")
                web.evaluateJavascript(getHelperJs(), null)
                webView = web
                android.util.Log.d("PluginEngineBridge", "init: WebView initialization complete")
            } catch (t: Throwable) {
                android.util.Log.e("PluginEngineBridge", "init: WebView initialization failed!", t)
            }
        }
    }

    fun addListener(listener: Listener) {
        listeners.add(listener)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    suspend fun loadPlugin(pluginId: String, jsCode: String) = withContext(Dispatchers.Main) {
        val preprocessedCode = jsCode
            .replace("import { PotokSDK } from 'potok-sdk';", "")
            .replace("import { PotokSDK } from \"potok-sdk\";", "")
            .replace("import { PotokSDK } from 'potok-sdk'", "")
            .replace("import { PotokSDK } from \"potok-sdk\"", "")

        val wrappedCode = """
            (async function(PotokSDK) {
                $preprocessedCode
            })(globalThis.PotokSDK.createScopedSdk('$pluginId'));
        """.trimIndent()

        val web = webView ?: throw Exception("WebView not initialized")
        try {
            web.evaluateJavascript(wrappedCode, null)
        } catch (e: Exception) {
            android.util.Log.e("PluginEngineBridge", "Failed to evaluate plugin $pluginId: ${e.message}", e)
            throw e
        }
    }

    suspend fun search(
        pluginId: String,
        queryTitle: String,
        mediaType: String,
        tmdbId: Int,
        season: Int? = null,
        episode: Int? = null
    ): List<StreamUIItem> = withContext(Dispatchers.Main) {
        val callbackId = "cb_search_${java.util.UUID.randomUUID()}_${System.currentTimeMillis()}"
        val deferred = CompletableDeferred<String>()
        pendingCallbacks[callbackId] = deferred

        val queryJson = buildJsonObject {
            put("title", queryTitle)
            put("type", mediaType)
            put("tmdbId", tmdbId)
            if (season != null) put("season", season)
            if (episode != null) put("episode", episode)
        }.toString()

        val script = """
            (function() {
                const query = $queryJson;
                const src = globalThis.registeredSources['$pluginId'];
                if (!src) {
                    KotlinBridge.callNative('search_error', 'Plugin source not found: $pluginId', '$callbackId');
                    return;
                }
                src.search(query)
                    .then(res => {
                        const mapped = (res || []).map((s, idx) => globalThis.mapStreamToUI(s, idx));
                        KotlinBridge.callNative('search_success', JSON.stringify(mapped), '$callbackId');
                    })
                    .catch(err => {
                        KotlinBridge.callNative('search_error', err.message || err.toString(), '$callbackId');
                    });
            })();
        """.trimIndent()

        webView?.evaluateJavascript(script, null) ?: throw Exception("WebView not initialized")
        val resultStr = deferred.await()
        val json = Json { ignoreUnknownKeys = true }
        json.decodeFromString<List<StreamUIItem>>(resultStr)
    }

    suspend fun getEpisodes(pluginId: String, streamJson: String, contextJson: String): String = withContext(Dispatchers.Main) {
        val callbackId = "cb_episodes_${java.util.UUID.randomUUID()}_${System.currentTimeMillis()}"
        val deferred = CompletableDeferred<String>()
        pendingCallbacks[callbackId] = deferred

        val script = """
            (function() {
                let stream = $streamJson;
                if (stream && stream.rawJson) {
                    try { stream = JSON.parse(stream.rawJson); } catch(e) {}
                }
                const context = $contextJson;
                const src = globalThis.registeredSources['$pluginId'];
                if (!src || !src.getEpisodes) {
                    KotlinBridge.callNative('search_error', 'Plugin method getEpisodes not found: $pluginId', '$callbackId');
                    return;
                }
                src.getEpisodes(stream, context)
                    .then(res => {
                        KotlinBridge.callNative('search_success', JSON.stringify(res), '$callbackId');
                    })
                    .catch(err => {
                        KotlinBridge.callNative('search_error', err.message || err.toString(), '$callbackId');
                    });
            })();
        """.trimIndent()

        webView?.evaluateJavascript(script, null) ?: throw Exception("WebView not initialized")
        deferred.await()
    }

    suspend fun getPlaybackInfo(pluginId: String, streamJson: String, episodeJson: String?, contextJson: String): String = withContext(Dispatchers.Main) {
        val callbackId = "cb_playback_${java.util.UUID.randomUUID()}_${System.currentTimeMillis()}"
        val deferred = CompletableDeferred<String>()
        pendingCallbacks[callbackId] = deferred

        val epVal = episodeJson ?: "null"
        val script = """
            (function() {
                let stream = $streamJson;
                if (stream && stream.rawJson) {
                    try { stream = JSON.parse(stream.rawJson); } catch(e) {}
                }
                const episode = $epVal;
                const context = $contextJson;
                const src = globalThis.registeredSources['$pluginId'];
                if (!src || !src.getPlaybackInfo) {
                    KotlinBridge.callNative('search_error', 'Plugin method getPlaybackInfo not found: $pluginId', '$callbackId');
                    return;
                }
                src.getPlaybackInfo(stream, episode, context)
                    .then(res => {
                        KotlinBridge.callNative('search_success', JSON.stringify(res), '$callbackId');
                    })
                    .catch(err => {
                        KotlinBridge.callNative('search_error', err.message || err.toString(), '$callbackId');
                    });
            })();
        """.trimIndent()

        webView?.evaluateJavascript(script, null) ?: throw Exception("WebView not initialized")
        deferred.await()
    }

    suspend fun triggerSlotRender(slotId: String, propsJson: String) = withContext(Dispatchers.Main) {
        val base64Props = android.util.Base64.encodeToString(propsJson.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
        webView?.evaluateJavascript("globalThis.triggerSlotRender('$slotId', globalThis.decodeBase64('$base64Props'))", null)
    }

    suspend fun triggerUIEvent(callbackId: String, eventDataJson: String) = withContext(Dispatchers.Main) {
        val base64EventData = android.util.Base64.encodeToString(eventDataJson.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
        webView?.evaluateJavascript("globalThis.triggerUIEvent('$callbackId', globalThis.decodeBase64('$base64EventData'))", null)
    }

    fun close() {
        scope.cancel()
        activeTimers.values.forEach { it.cancel() }
        activeTimers.clear()
        webView?.destroy()
        webView = null
    }

    private fun resolveJsPromise(callbackId: String, resultJson: String?, errorMsg: String?) {
        scope.launch(Dispatchers.Main) {
            val script = if (errorMsg != null) {
                val base64Error = android.util.Base64.encodeToString(errorMsg.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                "globalThis.resolveCallback('$callbackId', null, globalThis.decodeBase64('$base64Error'))"
            } else {
                val result = resultJson ?: ""
                val base64Result = android.util.Base64.encodeToString(result.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                "globalThis.resolveCallback('$callbackId', globalThis.decodeBase64('$base64Result'), null)"
            }
            webView?.evaluateJavascript(script, null)
        }
    }
}
