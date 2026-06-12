package potok.media.andoid.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import potok.media.andoid.plugins.PluginManager
import potok.media.andoid.plugins.RegisteredPlugin

import potok.media.andoid.tv.theme.PotokTheme

@Composable
fun ExtensionManagerScreen(
    pluginManager: PluginManager,
    onBack: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var pluginsList by remember { mutableStateOf(pluginManager.getInstalledPlugins()) }
    var newPluginUrl by remember { mutableStateOf("") }
    var isInstalling by remember { mutableStateOf(false) }
    var installError by remember { mutableStateOf<String?>(null) }

    fun refreshList() {
        pluginsList = pluginManager.getInstalledPlugins()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PotokTheme.colors.bgWindow)
            .padding(48.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Управление плагинами",
                        fontSize = 24.sp,
                        color = PotokTheme.colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Устанавливайте и управляйте расширениями Potok",
                        fontSize = 14.sp,
                        color = PotokTheme.colors.textSecondary
                    )
                }

                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.colors(
                        containerColor = PotokTheme.colors.bgSurfaceHigh,
                        contentColor = PotokTheme.colors.textPrimary,
                        focusedContainerColor = PotokTheme.colors.accent,
                        focusedContentColor = PotokTheme.colors.textAccent
                    )
                ) {
                    Text("← Назад")
                }
            }

            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                // Left Column: Install new plugin
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PotokTheme.colors.bgSurface)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Установить плагин",
                        fontSize = 18.sp,
                        color = PotokTheme.colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    TvOutlinedTextField(
                        value = newPluginUrl,
                        onValueChange = { newPluginUrl = it },
                        placeholder = "http://example.com/plugin-url",
                        imeAction = ImeAction.Done,
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    )

                    if (isInstalling) {
                        PremiumLoader(color = PotokTheme.colors.accent, size = 24.dp)
                    } else {
                        Button(
                            onClick = {
                                if (newPluginUrl.isNotEmpty()) {
                                    isInstalling = true
                                    installError = null
                                    coroutineScope.launch {
                                        try {
                                            pluginManager.installPlugin(newPluginUrl)
                                            newPluginUrl = ""
                                            refreshList()
                                        } catch (e: Exception) {
                                            installError = e.message ?: "Ошибка установки"
                                        } finally {
                                            isInstalling = false
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.colors(
                                containerColor = PotokTheme.colors.bgSurfaceHigh,
                                contentColor = PotokTheme.colors.textPrimary,
                                focusedContainerColor = PotokTheme.colors.accent,
                                focusedContentColor = PotokTheme.colors.textAccent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Установить", fontWeight = FontWeight.Bold)
                        }
                    }

                    installError?.let {
                        Text(text = it, color = PotokTheme.colors.error, fontSize = 12.sp)
                    }
                }

                // Right Column: List of plugins
                Column(
                    modifier = Modifier
                        .weight(1.5f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PotokTheme.colors.bgSurface)
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Установленные плагины (${pluginsList.size})",
                        fontSize = 18.sp,
                        color = PotokTheme.colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    if (pluginsList.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Нет установленных плагинов", color = PotokTheme.colors.textSecondary)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(pluginsList) { plugin ->
                                PluginItemRow(
                                    plugin = plugin,
                                    onToggle = {
                                        pluginManager.togglePlugin(plugin.id)
                                        refreshList()
                                    },
                                    onDelete = {
                                        pluginManager.deletePlugin(plugin.id)
                                        refreshList()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PluginItemRow(
    plugin: RegisteredPlugin,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(PotokTheme.colors.bgSurfaceHigh)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = plugin.manifest.name,
                color = PotokTheme.colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "ID: ${plugin.id} | v${plugin.manifest.version ?: "1.0.0"}",
                color = PotokTheme.colors.textSecondary,
                fontSize = 12.sp
            )
            plugin.manifest.description?.let {
                Text(
                    text = it,
                    color = PotokTheme.colors.textTertiary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onToggle,
                colors = ButtonDefaults.colors(
                    containerColor = if (plugin.enabled) PotokTheme.colors.success.copy(alpha = 0.2f) else PotokTheme.colors.bgSurface,
                    contentColor = if (plugin.enabled) PotokTheme.colors.success else PotokTheme.colors.textSecondary,
                    focusedContainerColor = if (plugin.enabled) PotokTheme.colors.success else PotokTheme.colors.accent,
                    focusedContentColor = if (plugin.enabled) PotokTheme.colors.textAccent else PotokTheme.colors.textAccent
                ),
                modifier = Modifier.height(32.dp)
            ) {
                Text(text = if (plugin.enabled) "Активен" else "Выключен", fontSize = 11.sp)
            }

            Button(
                onClick = onDelete,
                colors = ButtonDefaults.colors(
                    containerColor = PotokTheme.colors.error.copy(alpha = 0.2f),
                    contentColor = PotokTheme.colors.error,
                    focusedContainerColor = PotokTheme.colors.error,
                    focusedContentColor = PotokTheme.colors.textPrimary
                ),
                modifier = Modifier.height(32.dp)
            ) {
                Text("Удалить", fontSize = 11.sp)
            }
        }
    }
}
