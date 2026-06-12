package potok.media.andoid.plugins

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.cancel
import kotlinx.serialization.json.*
import potok.media.andoid.network.ApiClient

class PluginManager(private val context: Context, private val apiClient: ApiClient) {
    private val prefs = context.getSharedPreferences("potok_plugin_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(Dispatchers.Main)
    private val bundleResolver = JsBundleResolver(apiClient)

    var pluginEngine: PluginEngine? = null
        private set

    var onPlayVideoCallback: ((videoUrl: String, title: String, mediaId: Int, mediaType: String, season: Int?, episode: Int?, playlistJson: String?, audiosJson: String?) -> Unit)? = null
    var onNavigateToCallback: ((to: String, stateJson: String?) -> Unit)? = null

    data class StreamSource(
        val id: String,
        val name: String,
        val supportedTypes: List<String>
    )

    val registeredSources = androidx.compose.runtime.mutableStateListOf<StreamSource>()
    val activeSlots = mutableStateMapOf<String, List<SlotContribution>>()

    data class SlotContribution(
        val pluginId: String,
        val slotId: String,
        val label: String?,
        val icon: String?,
        val layout: UIComponentSchema
    )

    val slotIdToSlotName = androidx.compose.runtime.mutableStateMapOf<String, String>()
    val slotIdToPluginId = androidx.compose.runtime.mutableStateMapOf<String, String>()

    data class RegisteredContribution(
        val pluginId: String,
        val slotId: String,
        val slotName: String,
        val title: String? = null,
        val hideHeader: Boolean? = null
    )

    val registeredContributions = androidx.compose.runtime.mutableStateListOf<RegisteredContribution>()

    init {
        initEngine()
    }

    private fun initEngine() {
        val engine = PluginEngine(context, apiClient, getManifestConfigDefault = { pluginId, key ->
            val plugin = getInstalledPlugins().find { it.id == pluginId }
            val field = plugin?.manifest?.config?.get(key)
            if (field != null) {
                val def = field.default
                if (def is JsonPrimitive && def.isString) {
                    "\"${def.content}\""
                } else {
                    def.toString()
                }
            } else {
                null
            }
        })
        pluginEngine = engine

        engine.addListener(object : PluginEngine.Listener {
            override fun onRegisterSource(id: String, name: String, supportedTypes: List<String>) {
                scope.launch {
                    registeredSources.removeAll { it.id == id }
                    registeredSources.add(StreamSource(id, name, supportedTypes))
                }
            }

            override fun onRegisterSlotContribution(id: String, slotName: String, pluginId: String?) {
                slotIdToSlotName[id] = slotName
                if (pluginId != null) {
                    slotIdToPluginId[id] = pluginId

                    val plugin = getInstalledPlugins().find { it.id == pluginId }
                    val manifestSlot = plugin?.manifest?.slots?.find { it.id == id }
                    val title = manifestSlot?.title
                    val hideHeader = manifestSlot?.hideHeader

                    registeredContributions.removeAll { it.slotId == id }
                    registeredContributions.add(RegisteredContribution(
                        pluginId = pluginId,
                        slotId = id,
                        slotName = slotName,
                        title = title,
                        hideHeader = hideHeader
                    ))
                }
            }

            override fun onSlotRenderResponse(
                slotId: String,
                label: String?,
                icon: String?,
                layoutJson: String
            ) {
                scope.launch {
                    val slotName = slotIdToSlotName[slotId] ?: "default"
                    try {
                        val layoutSchema = json.decodeFromString<UIComponentSchema>(layoutJson)
                        val pluginId = slotIdToPluginId[slotId] ?: "unknown"

                        val contrib = SlotContribution(
                            pluginId = pluginId,
                            slotId = slotId,
                            label = label,
                            icon = icon,
                            layout = layoutSchema
                        )

                        val currentList = activeSlots[slotName] ?: emptyList()
                        val newList = currentList.toMutableList()
                        newList.removeAll { it.slotId == slotId }
                        newList.add(contrib)
                        activeSlots[slotName] = newList
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            override fun onPlayVideo(playbackJson: String) {
                scope.launch {
                    try {
                        val payload = json.parseToJsonElement(playbackJson).jsonObject
                        val streamUrl = payload["streamUrl"]?.jsonPrimitive?.content ?: ""
                        val title = payload["title"]?.jsonPrimitive?.content ?: "Видео"
                        val mediaId = payload["id"]?.jsonPrimitive?.intOrNull ?: 0
                        val mediaType = payload["mediaType"]?.jsonPrimitive?.content ?: "movie"
                        val season = payload["season"]?.jsonPrimitive?.intOrNull
                        val episode = payload["episode"]?.jsonPrimitive?.intOrNull
                        val playlistJson = payload["playlist"]?.takeIf { it !is JsonNull }?.toString()
                        val audiosJson = payload["audios"]?.takeIf { it !is JsonNull }?.toString()
                        onPlayVideoCallback?.invoke(streamUrl, title, mediaId, mediaType, season, episode, playlistJson, audiosJson)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            override fun onNavigateTo(to: String, stateJson: String?) {
                scope.launch {
                    onNavigateToCallback?.invoke(to, stateJson)
                }
            }
        })

        // Load all active plugins on startup
        scope.launch(Dispatchers.IO) {
            val list = getInstalledPlugins()
            list.forEach { plugin ->
                if (plugin.enabled) {
                    try {
                        loadPluginIntoEngine(plugin)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    fun getInstalledPlugins(): List<RegisteredPlugin> {
        val jsonStr = prefs.getString("plugins_list", null) ?: return emptyList()
        return try {
            json.decodeFromString<List<RegisteredPlugin>>(jsonStr)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun savePlugins(plugins: List<RegisteredPlugin>) {
        val jsonStr = json.encodeToString(kotlinx.serialization.serializer(), plugins)
        prefs.edit().putString("plugins_list", jsonStr).apply()
    }

    suspend fun installPlugin(url: String): RegisteredPlugin = withContext(Dispatchers.IO) {
        val trimmed = url.trim()
        val stripped = trimmed
            .removeSuffix("/manifest.json")
            .removeSuffix("manifest.json")
            .removeSuffix("/")

        var cleanUrl = when {
            stripped.startsWith("http://") || stripped.startsWith("https://") -> stripped
            else -> {
                val code = stripped.lowercase()
                val repoBase = "https://potok-media.github.io/web-plugins"
                when (code) {
                    "torrents" -> "$repoBase/torrents-plugin"
                    "balancer", "online" -> "$repoBase/online-balancer-plugin"
                    "playground" -> "$repoBase/sdk-playground-plugin"
                    "themes", "light" -> "$repoBase/light-themes-plugin"
                    else -> {
                        if (code.endsWith("-plugin")) {
                            "$repoBase/$code"
                        } else {
                            "$repoBase/$code-plugin"
                        }
                    }
                }
            }
        }

        // Convert raw github URLs to jsDelivr CDN (exactly as in the web client)
        if (cleanUrl.contains("raw.githubusercontent.com")) {
            val githubRegex = Regex("""githubusercontent\.com/([^/]+)/([^/]+)/([^/]+)/(.+)$""")
            val match = githubRegex.find(cleanUrl)
            if (match != null) {
                val user = match.groupValues[1]
                val repo = match.groupValues[2]
                val branch = match.groupValues[3]
                val path = match.groupValues[4]
                cleanUrl = "https://cdn.jsdelivr.net/gh/$user/$repo@$branch/$path"
            }
        }

        val manifestUrl = "${cleanUrl.removeSuffix("/")}/manifest.json"
        
        val manifestText = apiClient.client.get(manifestUrl).bodyAsText()
        val manifest = json.decodeFromString<PluginManifest>(manifestText)

        val newPlugin = RegisteredPlugin(
            id = manifest.id,
            url = cleanUrl,
            enabled = true,
            manifest = manifest
        )

        val currentList = getInstalledPlugins().toMutableList()
        currentList.removeAll { it.id == manifest.id }
        currentList.add(newPlugin)
        savePlugins(currentList)

        loadPluginIntoEngine(newPlugin)

        return@withContext newPlugin
    }

    fun togglePlugin(id: String) {
        val currentList = getInstalledPlugins().toMutableList()
        val index = currentList.indexOfFirst { it.id == id }
        if (index != -1) {
            val updated = currentList[index].copy(enabled = !currentList[index].enabled)
            currentList[index] = updated
            savePlugins(currentList)

            // Re-init engine to clean up slot states
            clearSlots()
            initEngine()
        }
    }

    fun deletePlugin(id: String) {
        val currentList = getInstalledPlugins().toMutableList()
        currentList.removeAll { it.id == id }
        savePlugins(currentList)

        clearSlots()
        initEngine()
    }

    private fun clearSlots() {
        activeSlots.clear()
        slotIdToSlotName.clear()
        slotIdToPluginId.clear()
        registeredSources.clear()
        registeredContributions.clear()
        pluginEngine?.close()
    }

    private suspend fun loadPluginIntoEngine(plugin: RegisteredPlugin) {
        val jsCode = try {
            val resolved = bundleResolver.resolveJsBundle("${plugin.url}/", plugin.manifest.entrypoint)
            android.util.Log.d("PluginJSCode", "Resolved JS code for plugin ${plugin.id}:\n$resolved")
            resolved
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
        
        synchronized(slotIdToPluginId) {
            pluginEngine?.let { engine ->
                scope.launch {
                    try {
                        engine.loadPlugin(plugin.id, jsCode)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    fun close() {
        scope.cancel()
        clearSlots()
    }
}
