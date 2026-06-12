package potok.media.andoid.plugins

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class PluginConfigField(
    val type: String,
    val default: JsonElement,
    val label: String,
    val dependsOn: String? = null
)

@Serializable
data class PluginSlot(
    val id: String,
    val slotName: String,
    val title: String? = null,
    val hideHeader: Boolean? = null
)

@Serializable
data class PluginManifest(
    val id: String,
    val name: String,
    val entrypoint: String,
    val description: String? = null,
    val version: String? = null,
    val category: String? = null,
    val permissions: List<String> = emptyList(),
    val config: Map<String, PluginConfigField> = emptyMap(),
    val slots: List<PluginSlot> = emptyList()
)

@Serializable
data class RegisteredPlugin(
    val id: String,
    val url: String,
    val enabled: Boolean,
    val manifest: PluginManifest
)
