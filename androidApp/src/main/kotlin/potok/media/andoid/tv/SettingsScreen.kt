package potok.media.andoid.tv

sealed class SettingsScreen {
    object Root : SettingsScreen()
    object General : SettingsScreen()
    object Theme : SettingsScreen()
    object Accessibility : SettingsScreen()
    object PluginsList : SettingsScreen()
    object ManagePlugins : SettingsScreen()
    object ReturnHome : SettingsScreen()
    object Console : SettingsScreen()
    data class PluginConfig(val pluginId: String, val pluginName: String) : SettingsScreen()
}
