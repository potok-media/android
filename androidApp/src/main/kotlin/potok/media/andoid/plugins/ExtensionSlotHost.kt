package potok.media.andoid.plugins

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

@Composable
fun ExtensionSlotHost(
    slotName: String,
    pluginManager: PluginManager,
    modifier: Modifier = Modifier,
    props: JsonObject = JsonObject(emptyMap()),
    contributionId: String? = null
) {
    val contributions = remember(pluginManager.activeSlots[slotName], contributionId) {
        val all = pluginManager.activeSlots[slotName] ?: emptyList()
        if (contributionId != null) {
            all.filter { it.slotId.equals(contributionId, ignoreCase = true) }
        } else {
            all
        }
    }
    val registeredSlotIds = remember(pluginManager.slotIdToSlotName.size, contributionId) {
        val allIds = pluginManager.slotIdToSlotName.filterValues { it == slotName }.keys.toList()
        if (contributionId != null) {
            allIds.filter { it.equals(contributionId, ignoreCase = true) }
        } else {
            allIds
        }
    }
    val coroutineScope = rememberCoroutineScope()

    android.util.Log.d("ExtensionSlotHost", "Render: slotName='$slotName', contributionId=$contributionId, registeredSlotIds=$registeredSlotIds, contributions=${contributions.size}, activeSlots keys=${pluginManager.activeSlots.keys}")

    // Whenever the list of registered slot IDs, properties, or engine availability change, trigger render requests to JS
    LaunchedEffect(registeredSlotIds, props, pluginManager.pluginEngine) {
        android.util.Log.d("ExtensionSlotHost", "LaunchedEffect triggered: slotName='$slotName', registeredSlotIds=$registeredSlotIds, engine=${pluginManager.pluginEngine != null}")
        val propsStr = props.toString()
        registeredSlotIds.forEach { slotId ->
            pluginManager.pluginEngine?.let { engine ->
                coroutineScope.launch {
                    android.util.Log.d("ExtensionSlotHost", "Triggering slot render: slotId='$slotId'")
                    engine.triggerSlotRender(slotId, propsStr)
                }
            }
        }
    }

    if (contributions.isNotEmpty()) {
        android.util.Log.d("ExtensionSlotHost", "Rendering ${contributions.size} contributions for slot '$slotName'")
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            contributions.forEach { contribution ->
                ComponentRenderer(
                    schema = contribution.layout,
                    pluginId = contribution.pluginId,
                    pluginManager = pluginManager,
                    onEvent = { callbackId, eventDataJson ->
                        android.util.Log.d("ExtensionSlotHost", "onEvent: callbackId='$callbackId', slotName='$slotName'")
                        coroutineScope.launch {
                            pluginManager.pluginEngine?.triggerUIEvent(callbackId, eventDataJson)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    isSidebarExpanded = !props.getBoolean("isCollapsed", false)
                )
            }
        }
    } else {
        android.util.Log.d("ExtensionSlotHost", "No contributions for slot '$slotName' (contributionId=$contributionId)")
    }
}
