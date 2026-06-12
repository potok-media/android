package potok.media.andoid.plugins

import android.content.Context
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import potok.media.andoid.network.ApiClient
import java.util.concurrent.ConcurrentHashMap

class PluginCallHandler(
    private val context: Context,
    private val apiClient: ApiClient,
    private val getManifestConfigDefault: (pluginId: String, key: String) -> String?,
    private val scope: CoroutineScope,
    private val pendingCallbacks: ConcurrentHashMap<String, CompletableDeferred<String>>,
    private val activeTimers: ConcurrentHashMap<String, Job>,
    private val listeners: List<PluginEngine.Listener>,
    private val resolveJsPromise: (callbackId: String, resultJson: String?, errorMsg: String?) -> Unit,
    private val runJs: (String) -> Unit
) {
    private val prefs = context.getSharedPreferences("potok_plugin_prefs", Context.MODE_PRIVATE)

    fun handleNativeCall(action: String, payloadJson: String, callbackId: String) {
        android.util.Log.d("PluginEngineBridge", "handleNativeCall: action=$action, callbackId=$callbackId, payload=$payloadJson")
        val parser = Json { ignoreUnknownKeys = true }
        val isAsync = action == "http_get" || action == "http_post" || action == "storage_get" || action == "storage_set"

        try {
            val jsonElement = parser.parseToJsonElement(payloadJson)
            val payload = if (jsonElement is JsonObject) jsonElement else JsonObject(emptyMap())
            when (action) {
                "http_get" -> handleHttpGet(payload, callbackId)
                "http_post" -> handleHttpPost(payload, callbackId)
                "storage_get" -> handleStorageGet(payload, callbackId)
                "storage_set" -> handleStorageSet(payload, callbackId)
                "search_success" -> {
                    pendingCallbacks.remove(callbackId)?.complete(payloadJson)
                }
                "search_error" -> {
                    pendingCallbacks.remove(callbackId)?.completeExceptionally(Exception(payloadJson))
                }
                "register_plugin" -> listeners.forEach { it.onRegisterPlugin(payloadJson) }
                "register_source" -> handleRegisterSource(payload)
                "register_slot_contribution" -> handleRegisterSlotContribution(payload)
                "slot_render_response" -> handleSlotRenderResponse(payload)
                "show_hud" -> handleShowHud(payload)
                "play_video" -> listeners.forEach { it.onPlayVideo(payloadJson) }
                "show_episode_selector" -> handleShowEpisodeSelector(payload)
                "navigate_to" -> handleNavigateTo(payload)
                "set_accent_theme" -> listeners.forEach { it.onSetAccentTheme(payload["themeId"]?.jsonPrimitive?.content ?: "") }
                "register_themes" -> listeners.forEach { it.onRegisterThemes(payload["themes"]?.toString() ?: "[]") }
                "set_timeout" -> handleSetTimeout(payload, false)
                "set_interval" -> handleSetTimeout(payload, true)
                "clear_timer" -> {
                    val timerId = payload["id"]?.jsonPrimitive?.content ?: ""
                    if (timerId.isNotEmpty()) activeTimers.remove(timerId)?.cancel()
                }
                "log_debug" -> android.util.Log.d("PluginJS", payload["message"]?.jsonPrimitive?.content ?: payloadJson)
                "log_error" -> android.util.Log.e("PluginJS", payload["message"]?.jsonPrimitive?.content ?: payloadJson)
                "log_warn" -> android.util.Log.w("PluginJS", payload["message"]?.jsonPrimitive?.content ?: payloadJson)
                "log_info" -> android.util.Log.i("PluginJS", payload["message"]?.jsonPrimitive?.content ?: payloadJson)
            }
        } catch (e: Exception) {
            if (isAsync || (callbackId.isNotEmpty() && callbackId != "noop")) {
                scope.launch { resolveJsPromise(callbackId, null, e.message ?: "Unknown native error") }
            }
        }
    }

    private fun handleHttpGet(payload: JsonObject, callbackId: String) {
        scope.launch {
            try {
                val url = payload["url"]?.jsonPrimitive?.content ?: ""
                val pluginId = payload["pluginId"]?.jsonPrimitive?.content ?: ""
                if (pluginId.isNotEmpty()) {
                    val permissions = getPluginPermissions(pluginId)
                    if (!permissions.contains("http-proxy")) {
                        val responseObj = buildJsonObject {
                            put("status", 403)
                            put("data", "")
                            put("error", "Отсутствует разрешение http-proxy в манифесте плагина")
                        }
                        resolveJsPromise(callbackId, responseObj.toString(), null)
                        return@launch
                    }
                }
                val headersObj = payload["headers"]?.jsonObject
                val resolvedUrl = resolveUrl(url)
                android.util.Log.d("PluginEngineBridge", "http_get request: url=$url, resolvedUrl=$resolvedUrl")
                val response = apiClient.client.get(resolvedUrl) {
                    headersObj?.forEach { (key, value) -> header(key, value.jsonPrimitive.content) }
                }
                val text = response.bodyAsText()
                val responseObj = buildJsonObject {
                    put("status", response.status.value)
                    put("data", text)
                }
                resolveJsPromise(callbackId, responseObj.toString(), null)
            } catch (e: Exception) {
                android.util.Log.e("PluginEngineBridge", "http_get failed: error=${e.message}", e)
                val responseObj = buildJsonObject {
                    put("status", 500)
                    put("data", "")
                    put("error", e.message ?: "HTTP GET failed")
                }
                resolveJsPromise(callbackId, responseObj.toString(), null)
            }
        }
    }

    private fun handleHttpPost(payload: JsonObject, callbackId: String) {
        scope.launch {
            try {
                val url = payload["url"]?.jsonPrimitive?.content ?: ""
                val pluginId = payload["pluginId"]?.jsonPrimitive?.content ?: ""
                if (pluginId.isNotEmpty()) {
                    val permissions = getPluginPermissions(pluginId)
                    if (!permissions.contains("http-proxy")) {
                        val responseObj = buildJsonObject {
                            put("status", 403)
                            put("data", "")
                            put("error", "Отсутствует разрешение http-proxy в манифесте плагина")
                        }
                        resolveJsPromise(callbackId, responseObj.toString(), null)
                        return@launch
                    }
                }
                val bodyObj = payload["body"]
                val headersObj = payload["headers"]?.jsonObject
                val bodyStr = when {
                    bodyObj == null -> ""
                    bodyObj is JsonPrimitive -> bodyObj.content
                    else -> bodyObj.toString()
                }
                val resolvedUrl = resolveUrl(url)
                android.util.Log.d("PluginEngineBridge", "http_post request: url=$url, resolvedUrl=$resolvedUrl")
                val response = apiClient.client.post(resolvedUrl) {
                    headersObj?.forEach { (key, value) -> header(key, value.jsonPrimitive.content) }
                    setBody(bodyStr)
                    contentType(ContentType.Application.Json)
                }
                val text = response.bodyAsText()
                val responseObj = buildJsonObject {
                    put("status", response.status.value)
                    put("data", text)
                }
                resolveJsPromise(callbackId, responseObj.toString(), null)
            } catch (e: Exception) {
                android.util.Log.e("PluginEngineBridge", "http_post failed: error=${e.message}", e)
                val responseObj = buildJsonObject {
                    put("status", 500)
                    put("data", "")
                    put("error", e.message ?: "HTTP POST failed")
                }
                resolveJsPromise(callbackId, responseObj.toString(), null)
            }
        }
    }

    private fun handleStorageGet(payload: JsonObject, callbackId: String) {
        scope.launch {
            val key = payload["key"]?.jsonPrimitive?.content ?: ""
            val pluginId = payload["pluginId"]?.jsonPrimitive?.content ?: ""
            if (pluginId.isNotEmpty()) {
                val permissions = getPluginPermissions(pluginId)
                if (!permissions.contains("storage")) {
                    resolveJsPromise(callbackId, "null", null)
                    return@launch
                }
            }
            val storageKey = if (pluginId.isNotEmpty()) "potok_plugin:scoped:$pluginId:$key" else "js_storage_$key"
            var value = prefs.getString(storageKey, "") ?: ""
            if ((value.isEmpty() || value == "\"\"") && pluginId.isNotEmpty()) {
                getManifestConfigDefault(pluginId, key)?.let { value = it }
            }
            resolveJsPromise(callbackId, value.ifEmpty { "\"\"" }, null)
        }
    }

    private fun handleStorageSet(payload: JsonObject, callbackId: String) {
        scope.launch {
            val key = payload["key"]?.jsonPrimitive?.content ?: ""
            val pluginId = payload["pluginId"]?.jsonPrimitive?.content ?: ""
            if (pluginId.isNotEmpty()) {
                val permissions = getPluginPermissions(pluginId)
                if (!permissions.contains("storage")) {
                    resolveJsPromise(callbackId, "false", null)
                    return@launch
                }
            }
            val valueObj = payload["value"]
            val valueStr = when {
                valueObj == null -> "null"
                valueObj is JsonPrimitive && valueObj.isString -> valueObj.toString()
                else -> valueObj.toString()
            }
            val storageKey = if (pluginId.isNotEmpty()) "potok_plugin:scoped:$pluginId:$key" else "js_storage_$key"
            prefs.edit().putString(storageKey, valueStr).apply()
            resolveJsPromise(callbackId, "true", null)
        }
    }

    private fun handleRegisterSource(payload: JsonObject) {
        val id = payload["id"]?.jsonPrimitive?.content ?: ""
        val name = payload["name"]?.jsonPrimitive?.content ?: ""
        val types = payload["supportedTypes"]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()
        listeners.forEach { it.onRegisterSource(id, name, types) }
    }

    private fun handleRegisterSlotContribution(payload: JsonObject) {
        val id = payload["id"]?.jsonPrimitive?.content ?: ""
        val slotName = payload["slotName"]?.jsonPrimitive?.content ?: ""
        val pluginId = payload["pluginId"]?.jsonPrimitive?.content
        listeners.forEach { it.onRegisterSlotContribution(id, slotName, pluginId) }
    }

    private fun handleSlotRenderResponse(payload: JsonObject) {
        val slotId = payload["slotId"]?.jsonPrimitive?.content ?: ""
        val label = payload["label"]?.jsonPrimitive?.content
        val icon = payload["icon"]?.jsonPrimitive?.content
        val layout = payload["layout"]?.toString() ?: "{}"
        listeners.forEach { it.onSlotRenderResponse(slotId, label, icon, layout) }
    }

    private fun handleShowHud(payload: JsonObject) {
        val pluginId = payload["pluginId"]?.jsonPrimitive?.content ?: ""
        if (pluginId.isNotEmpty()) {
            val permissions = getPluginPermissions(pluginId)
            if (!permissions.contains("ui-notifications")) {
                return
            }
        }
        val type = payload["type"]?.jsonPrimitive?.content ?: ""
        val message = payload["message"]?.jsonPrimitive?.content ?: ""
        listeners.forEach { it.onShowHUD(type, message) }
    }

    private fun handleShowEpisodeSelector(payload: JsonObject) {
        val scopeId = payload["scopeId"]?.jsonPrimitive?.content ?: ""
        val title = payload["title"]?.jsonPrimitive?.content ?: ""
        val episodes = payload["episodes"]?.toString() ?: "[]"
        val seasons = payload["seasons"]?.toString()
        val seasonsLoading = payload["seasonsLoading"]?.jsonPrimitive?.booleanOrNull ?: false
        listeners.forEach { it.onShowEpisodeSelector(scopeId, title, episodes, seasons, seasonsLoading) }
    }

    private fun handleNavigateTo(payload: JsonObject) {
        val to = payload["to"]?.jsonPrimitive?.content ?: ""
        val state = payload["state"]?.toString()
        android.util.Log.d("PluginEngineBridge", "[handleNavigateTo] to='$to', state='$state', listeners count=${listeners.size}")
        listeners.forEach { it.onNavigateTo(to, state) }
    }

    private fun handleSetTimeout(payload: JsonObject, isInterval: Boolean) {
        val timerId = payload["id"]?.jsonPrimitive?.content ?: ""
        val delayMs = payload["delay"]?.jsonPrimitive?.longOrNull ?: 0L
        if (timerId.isNotEmpty()) {
            val job = scope.launch {
                if (isInterval) {
                    while (isActive) {
                        delay(delayMs)
                        try { runJs("globalThis.triggerTimer($timerId)") } catch (e: Exception) {}
                    }
                } else {
                    delay(delayMs)
                    try { runJs("globalThis.triggerTimer($timerId)") } catch (e: Exception) {}
                }
            }
            activeTimers[timerId] = job
        }
    }

    private fun resolveUrl(url: String): String {
        return if (url.startsWith("/")) {
            val base = apiClient.baseUrl.trim().removeSuffix("/")
            val normalizedBase = if (!base.startsWith("http://") && !base.startsWith("https://")) "http://$base" else base
            normalizedBase + url
        } else {
            url
        }
    }

    private fun getPluginPermissions(pluginId: String): List<String> {
        val jsonStr = prefs.getString("plugins_list", null) ?: return emptyList()
        return try {
            val json = Json { ignoreUnknownKeys = true }
            val array = json.parseToJsonElement(jsonStr).jsonArray
            val pluginObj = array.find { 
                it.jsonObject["id"]?.jsonPrimitive?.content == pluginId 
            }?.jsonObject
            val manifest = pluginObj?.get("manifest")?.jsonObject
            val permissions = manifest?.get("permissions")?.jsonArray?.map { it.jsonPrimitive.content }
            permissions ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
