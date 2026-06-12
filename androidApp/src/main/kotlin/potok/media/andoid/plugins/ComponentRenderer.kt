package potok.media.andoid.plugins

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import potok.media.andoid.network.*
import potok.media.andoid.tv.MovieCard
import potok.media.andoid.tv.HeroBanner
import potok.media.andoid.tv.CastSection
import potok.media.andoid.tv.EpisodeCard
import potok.media.andoid.tv.LucideIcon
import potok.media.andoid.tv.theme.PotokTheme
import potok.media.andoid.tv.PremiumLoader
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.BorderStroke

@Serializable
data class UIComponentSchema(
    val type: String,
    val id: String,
    val props: JsonObject = JsonObject(emptyMap()),
    val children: List<UIComponentSchema>? = null,
    val events: Map<String, String>? = null
)

@Serializable
data class PluginStreamAudio(
    val id: String,
    val name: String,
    val url: String
)

@Serializable
data class PluginStreamEpisode(
    val id: String,
    val season: Int,
    val episode: Int,
    val title: String,
    val stillPath: String? = null,
    val airDate: String? = null,
    val url: String,
    val audios: List<PluginStreamAudio> = emptyList()
)

// Extension helpers for JsonObject querying
fun JsonObject.getString(key: String, default: String = ""): String =
    this[key]?.jsonPrimitive?.content ?: default

fun JsonObject.getStringOrNull(key: String): String? {
    val element = this[key] ?: return null
    if (element is JsonNull) return null
    return element.jsonPrimitive.contentOrNull
}

fun JsonObject.getInt(key: String, default: Int = 0): Int =
    this[key]?.jsonPrimitive?.intOrNull ?: default

fun JsonObject.getBoolean(key: String, default: Boolean = false): Boolean =
    this[key]?.jsonPrimitive?.booleanOrNull ?: default

fun JsonObject.getDouble(key: String, default: Double = 0.0): Double =
    this[key]?.jsonPrimitive?.doubleOrNull ?: default

fun Modifier.applyLayoutProps(schema: UIComponentSchema): Modifier {
    var modifier = this
    
    // Width
    val width = schema.props.getStringOrNull("width")
    if (width != null) {
        modifier = when {
            width == "100%" -> modifier.fillMaxWidth()
            width == "auto" -> modifier.wrapContentWidth()
            width.endsWith("px") -> {
                val px = width.removeSuffix("px").toFloatOrNull() ?: 0f
                modifier.width(px.dp)
            }
            width.endsWith("rem") -> {
                val rem = width.removeSuffix("rem").toFloatOrNull() ?: 0f
                modifier.width((rem * 16f).dp)
            }
            else -> {
                val dpVal = width.toFloatOrNull()
                if (dpVal != null) modifier.width(dpVal.dp) else modifier
            }
        }
    }
    
    // Height
    val height = schema.props.getStringOrNull("height")
    if (height != null) {
        modifier = when {
            height == "100%" -> modifier.fillMaxHeight()
            height == "auto" -> modifier.wrapContentHeight()
            height.endsWith("px") -> {
                val px = height.removeSuffix("px").toFloatOrNull() ?: 0f
                modifier.height(px.dp)
            }
            height.endsWith("rem") -> {
                val rem = height.removeSuffix("rem").toFloatOrNull() ?: 0f
                modifier.height((rem * 16f).dp)
            }
            else -> {
                val dpVal = height.toFloatOrNull()
                if (dpVal != null) modifier.height(dpVal.dp) else modifier
            }
        }
    }

    // Padding
    val paddingEl = schema.props["padding"]
    if (paddingEl != null) {
        if (paddingEl is JsonPrimitive) {
            val p = paddingEl.intOrNull
            if (p != null) {
                modifier = modifier.padding(p.dp)
            }
        }
    }

    // Margin
    val marginEl = schema.props["margin"]
    if (marginEl != null) {
        if (marginEl is JsonPrimitive) {
            val m = marginEl.intOrNull
            if (m != null) {
                modifier = modifier.padding(m.dp)
            }
        }
    }

    return modifier
}

@Composable
fun ComponentRenderer(
    schema: UIComponentSchema,
    pluginId: String,
    pluginManager: PluginManager,
    onEvent: (callbackId: String, eventDataJson: String) -> Unit,
    modifier: Modifier = Modifier,
    isSidebarExpanded: Boolean = false
) {
    if (schema.props.getBoolean("visible", true) == false) return

    val json = remember { Json { ignoreUnknownKeys = true } }
    val normalizedType = remember(schema.type) {
        when (schema.type) {
            "StreamRowComponent" -> "StreamRow"
            "EpisodeSelectorPopup" -> "EpisodeSelector"
            "SeasonEpisodes" -> "EpisodesSection"
            else -> schema.type
        }
    }

    val baseModifier = Modifier.applyLayoutProps(schema).then(modifier)

    when (normalizedType) {
        // Layout components
        "VStack" -> {
            val spacing = schema.props.getInt("spacing", 0)
            val alignItems = schema.props.getString("alignItems", "start")
            val justifyContent = schema.props.getString("justifyContent", "start")

            val horizontalAlignment = when (alignItems) {
                "center" -> Alignment.CenterHorizontally
                "end" -> Alignment.End
                else -> Alignment.Start
            }

            val verticalArrangement = when (justifyContent) {
                "center" -> Arrangement.Center
                "end" -> Arrangement.Bottom
                "between" -> Arrangement.SpaceBetween
                "around" -> Arrangement.SpaceAround
                else -> Arrangement.spacedBy(spacing.dp, Alignment.Top)
            }

            Column(
                modifier = baseModifier,
                horizontalAlignment = horizontalAlignment,
                verticalArrangement = verticalArrangement
            ) {
                schema.children?.forEach { child ->
                    val childFlex = child.props["flex"]?.jsonPrimitive?.floatOrNull ?: 0f
                    val childModifier = if (childFlex > 0f) Modifier.weight(childFlex) else Modifier
                    ComponentRenderer(child, pluginId, pluginManager, onEvent, childModifier, isSidebarExpanded)
                }
            }
        }

        "HStack" -> {
            val spacing = schema.props.getInt("spacing", 0)
            val alignItems = schema.props.getString("alignItems", "center")
            val justifyContent = schema.props.getString("justifyContent", "start")

            val verticalAlignment = when (alignItems) {
                "top" -> Alignment.Top
                "bottom" -> Alignment.Bottom
                else -> Alignment.CenterVertically
            }

            val horizontalArrangement = when (justifyContent) {
                "center" -> Arrangement.Center
                "end" -> Arrangement.End
                "between" -> Arrangement.SpaceBetween
                "around" -> Arrangement.SpaceAround
                else -> Arrangement.spacedBy(spacing.dp, Alignment.Start)
            }

            Row(
                modifier = baseModifier,
                verticalAlignment = verticalAlignment,
                horizontalArrangement = horizontalArrangement
            ) {
                schema.children?.forEach { child ->
                    val childFlex = child.props["flex"]?.jsonPrimitive?.floatOrNull ?: 0f
                    val childModifier = if (childFlex > 0f) Modifier.weight(childFlex) else Modifier
                    ComponentRenderer(child, pluginId, pluginManager, onEvent, childModifier, isSidebarExpanded)
                }
            }
        }

        "Grid" -> {
            // Adaptive grid chunked in Rows
            val minWidthStr = schema.props.getString("minWidth", "180px")
            val minWidth = minWidthStr.removeSuffix("px").toFloatOrNull() ?: 180f
            val spacing = schema.props.getInt("spacing", 12)

            val children = schema.children ?: emptyList()
            // Grid cell columns count based on minWidth (TV friendly chunking)
            val cols = 4
            val chunks = children.chunked(cols)

            Column(
                modifier = baseModifier,
                verticalArrangement = Arrangement.spacedBy(spacing.dp)
            ) {
                chunks.forEach { rowChildren ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.dp)
                    ) {
                        rowChildren.forEach { child ->
                            ComponentRenderer(child, pluginId, pluginManager, onEvent, Modifier.weight(1f), isSidebarExpanded)
                        }
                        // Fill empty spaces in grid row
                        if (rowChildren.size < cols) {
                            repeat(cols - rowChildren.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        "Card" -> {
            val title = schema.props.getStringOrNull("title")
            val subtitle = schema.props.getStringOrNull("subtitle")
            val onClickEvent = schema.events?.get("onClick")

            val interactionSource = remember { MutableInteractionSource() }
            val isFocused by interactionSource.collectIsFocusedAsState()

            val scale by animateFloatAsState(
                targetValue = if (isFocused) 1.03f else 1f,
                label = "cardScale"
            )

            val bg = if (isFocused) PotokTheme.colors.bgSurfaceHigh else PotokTheme.colors.bgSurface
            val border = if (isFocused) BorderStroke(1.dp, PotokTheme.colors.accent) else BorderStroke(0.5.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.12f))

            var cardModifier = baseModifier
                .scale(scale)
                .clip(RoundedCornerShape(8.dp))
                .background(bg)
                .border(border.width, border.brush, RoundedCornerShape(8.dp))
            
            if (onClickEvent != null) {
                cardModifier = cardModifier
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) { onEvent(onClickEvent, "{}") }
            }

            Column(modifier = cardModifier.padding(16.dp)) {
                if (title != null || subtitle != null) {
                    Column(modifier = Modifier.padding(bottom = 12.dp)) {
                        if (title != null) {
                            Text(text = title, color = PotokTheme.colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        if (subtitle != null) {
                            Text(text = subtitle, color = PotokTheme.colors.textSecondary, fontSize = 12.sp)
                        }
                    }
                }
                schema.children?.forEach { child ->
                    ComponentRenderer(child, pluginId, pluginManager, onEvent)
                }
            }
        }

        // Standard dynamic components
        "Text" -> {
            val text = schema.props.getString("text", "")
            val variant = schema.props.getString("variant", "primary")
            val size = schema.props.getString("size", "md")
            val bold = schema.props.getBoolean("bold", false)

            val textColor = when (variant) {
                "secondary" -> PotokTheme.colors.textSecondary
                "success" -> PotokTheme.colors.success
                "warning" -> PotokTheme.colors.warning
                "error" -> PotokTheme.colors.error
                else -> PotokTheme.colors.textPrimary
            }

            val fontSize = when (size) {
                "sm" -> 12.sp
                "lg" -> 18.sp
                "xl" -> 24.sp
                else -> 14.sp
            }

            Text(
                text = text,
                color = textColor,
                fontSize = fontSize,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                modifier = baseModifier
            )
        }

        "Heading" -> {
            val text = schema.props.getString("text", "")
            val level = schema.props.getInt("level", 1)

            val fontSize = when (level) {
                1 -> 28.sp
                2 -> 24.sp
                3 -> 20.sp
                else -> 16.sp
            }

            Text(
                text = text,
                color = PotokTheme.colors.textPrimary,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                modifier = baseModifier
            )
        }

        "Badge" -> {
            val text = schema.props.getString("text", "")
            val colorStr = schema.props.getString("color", "info")

            val badgeBgColor = when (colorStr) {
                "success" -> PotokTheme.colors.success.copy(alpha = 0.2f)
                "warning" -> PotokTheme.colors.warning.copy(alpha = 0.2f)
                "error" -> PotokTheme.colors.error.copy(alpha = 0.2f)
                else -> PotokTheme.colors.accent.copy(alpha = 0.2f)
            }
            val badgeTextColor = when (colorStr) {
                "success" -> PotokTheme.colors.success
                "warning" -> PotokTheme.colors.warning
                "error" -> PotokTheme.colors.error
                else -> PotokTheme.colors.accent
            }

            Box(
                modifier = baseModifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(badgeBgColor)
                    .border(0.5.dp, badgeTextColor.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(text = text, color = badgeTextColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        "StatusRow" -> {
            val label = schema.props.getString("label", "")
            val status = schema.props.getString("status", "offline")
            val value = schema.props.getStringOrNull("value")

            val dotColor = when (status) {
                "success" -> PotokTheme.colors.success
                "warning" -> PotokTheme.colors.warning
                else -> PotokTheme.colors.textSecondary
            }

            Row(
                modifier = baseModifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(dotColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = label, color = PotokTheme.colors.textPrimary, fontSize = 14.sp)
                if (value != null) {
                    Spacer(modifier = Modifier.weight(1f))
                    Text(text = value, color = PotokTheme.colors.textSecondary, fontSize = 13.sp)
                }
            }
        }

        "Divider" -> {
            Box(
                modifier = baseModifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(PotokTheme.colors.textPrimary.copy(alpha = 0.12f))
            )
        }

        "Spacer" -> {
            Spacer(modifier = baseModifier)
        }

        "Button" -> {
            val text = schema.props.getString("text", "")
            val variant = schema.props.getString("variant", "secondary")
            val icon = schema.props.getStringOrNull("icon")
            val disabled = schema.props.getBoolean("disabled", false)
            val onClickEvent = schema.events?.get("onClick")
            val isSidebarItem = variant == "sidebar-item"

            if (isSidebarItem) {
                potok.media.andoid.tv.SidebarItem(
                    iconName = icon ?: "server",
                    label = text,
                    isSelected = false,
                    isExpanded = isSidebarExpanded,
                    onClick = { if (onClickEvent != null) onEvent(onClickEvent, "{}") },
                    modifier = baseModifier
                )
            } else {
                val interactionSource = remember { MutableInteractionSource() }
                val isFocused by interactionSource.collectIsFocusedAsState()

                val isWatchPrimary = variant == "watch-primary"
                val isWatchOnline = variant == "watch-online"
                val isWatchButton = isWatchPrimary || isWatchOnline
                val isPrimary = variant == "primary" || isWatchPrimary
                val isDanger = variant == "danger"

                val containerColor = when {
                    isFocused -> PotokTheme.colors.accent
                    isPrimary -> PotokTheme.colors.accent.copy(alpha = 0.3f)
                    isDanger -> PotokTheme.colors.error
                    else -> PotokTheme.colors.bgSurfaceHigh
                }
                val contentColor = when {
                    isFocused -> PotokTheme.colors.textAccent
                    else -> PotokTheme.colors.textPrimary
                }
                val buttonBorder = when {
                    isFocused -> null
                    isPrimary -> BorderStroke(1.dp, PotokTheme.colors.accent.copy(alpha = 0.5f))
                    isDanger -> null
                    else -> BorderStroke(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.08f))
                }

                val scale by animateFloatAsState(
                    targetValue = if (isFocused) 1.05f else 1f,
                    label = "scale"
                )

                val hasHeight = schema.props.containsKey("height")
                val buttonHeight = if (isWatchButton) 48.dp else 36.dp
                val buttonModifier = if (isWatchButton) {
                    val m = baseModifier.fillMaxWidth()
                    if (hasHeight) m.scale(scale) else m.height(buttonHeight).scale(scale)
                } else {
                    if (hasHeight) baseModifier.scale(scale) else baseModifier.height(buttonHeight).scale(scale)
                }

                Button(
                    onClick = { if (onClickEvent != null) onEvent(onClickEvent, "{}") },
                    enabled = !disabled,
                    interactionSource = interactionSource,
                    border = buttonBorder,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = containerColor,
                        contentColor = contentColor,
                        disabledContainerColor = containerColor.copy(alpha = 0.2f),
                        disabledContentColor = contentColor.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = ButtonDefaults.ContentPadding,
                    modifier = buttonModifier
                ) {
                    if (icon != null) {
                        LucideIcon(iconName = icon, contentDescription = null, modifier = Modifier.size(if (isWatchButton) 20.dp else 18.dp), tint = contentColor)
                    }

                    if (icon != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        color = contentColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }

        "Input" -> {
            val label = schema.props.getString("label", "")
            val placeholder = schema.props.getString("placeholder", "")
            val value = schema.props.getString("value", "")
            val onChangeEvent = schema.events?.get("onChange")

            Column(modifier = baseModifier.padding(vertical = 4.dp)) {
                if (label.isNotEmpty()) {
                    Text(text = label, color = PotokTheme.colors.textSecondary, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (onChangeEvent != null) onEvent(onChangeEvent, "\"$it\"") },
                    placeholder = { Text(text = placeholder, color = PotokTheme.colors.textSecondary, fontSize = 14.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PotokTheme.colors.textPrimary,
                        unfocusedTextColor = PotokTheme.colors.textSecondary,
                        focusedBorderColor = PotokTheme.colors.accent,
                        unfocusedBorderColor = PotokTheme.colors.textPrimary.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        "Toggle" -> {
            val label = schema.props.getString("label", "")
            val description = schema.props.getStringOrNull("description")
            val checked = schema.props.getBoolean("checked", false)
            val onChangeEvent = schema.events?.get("onChange")

            val interactionSource = remember { MutableInteractionSource() }
            val isFocused by interactionSource.collectIsFocusedAsState()

            val rowBgColor = if (isFocused) PotokTheme.colors.bgSurfaceHigh else Color.Transparent
            val rowBorderColor = if (isFocused) PotokTheme.colors.accent else Color.Transparent

            Row(
                modifier = baseModifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(rowBgColor)
                    .border(
                        border = BorderStroke(1.dp, rowBorderColor),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null
                    ) {
                        if (onChangeEvent != null) onEvent(onChangeEvent, (!checked).toString())
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = label, color = PotokTheme.colors.textPrimary, fontSize = 14.sp)
                    if (!description.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(text = description, color = PotokTheme.colors.textSecondary, fontSize = 12.sp)
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Switch(
                    checked = checked,
                    onCheckedChange = null, // Disable internal click/focus of Switch, Row handles it!
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PotokTheme.colors.textAccent,
                        checkedTrackColor = PotokTheme.colors.accent,
                        uncheckedThumbColor = PotokTheme.colors.textSecondary,
                        uncheckedTrackColor = PotokTheme.colors.textPrimary.copy(alpha = 0.12f)
                    )
                )
            }
        }

        "Select" -> {
            val label = schema.props.getString("label", "")
            val optionsJson = schema.props["options"]?.jsonArray
            val selected = schema.props["selected"]
            val multiple = schema.props.getBoolean("multiple", false)
            val icon = schema.props.getStringOrNull("icon")
            val onChangeEvent = schema.events?.get("onChange")

            var expanded by remember { mutableStateOf(false) }

            val selectedList = remember(selected) {
                when (selected) {
                    null -> emptyList<String>()
                    is JsonArray -> selected.mapNotNull { it.jsonPrimitive.contentOrNull }
                    is JsonPrimitive -> {
                        val str = selected.content
                        if (str.startsWith("[") && str.endsWith("]")) {
                            try {
                                Json.decodeFromString<List<String>>(str)
                            } catch (e: Exception) {
                                listOf(str)
                            }
                        } else {
                            listOf(str)
                        }
                    }
                    else -> emptyList()
                }
            }

            val isOptionSelected = { valStr: String ->
                selectedList.contains(valStr)
            }

            val triggerText = remember(selectedList, optionsJson, label) {
                val selectedOptions = optionsJson?.mapNotNull { opt ->
                    val optObj = opt.jsonObject
                    val optVal = optObj.getStringOrNull("value")
                    val optLabel = optObj.getStringOrNull("label")
                    if (optVal != null && optLabel != null && selectedList.contains(optVal)) {
                        optLabel
                    } else null
                } ?: emptyList()

                if (selectedOptions.isNotEmpty()) {
                    if (multiple && selectedOptions.size > 2) {
                        "Выбрано: ${selectedOptions.size}"
                    } else {
                        selectedOptions.joinToString(", ")
                    }
                } else {
                    if (label.isNotEmpty()) label else "Выбрать..."
                }
            }

            val selectInteractionSource = remember { MutableInteractionSource() }
            val isSelectFocused by selectInteractionSource.collectIsFocusedAsState()

            val selectContainerColor = if (isSelectFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh
            val selectContentColor = if (isSelectFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
            val selectBorder = if (isSelectFocused) null else BorderStroke(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.08f))

            Button(
                onClick = { expanded = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = selectContainerColor,
                    contentColor = selectContentColor
                ),
                border = selectBorder,
                shape = RoundedCornerShape(8.dp),
                interactionSource = selectInteractionSource,
                modifier = if (schema.props.containsKey("height")) baseModifier else baseModifier.height(36.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (icon != null) {
                        LucideIcon(
                            iconName = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = selectContentColor
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = triggerText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    LucideIcon(
                        iconName = "chevron-down",
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = selectContentColor.copy(alpha = 0.7f)
                    )
                }
            }

            if (expanded) {
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(expanded) {
                    if (expanded) {
                        try {
                            focusRequester.requestFocus()
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }

                Dialog(
                    onDismissRequest = { expanded = false }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { expanded = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .width(360.dp)
                                .wrapContentHeight()
                                .clip(RoundedCornerShape(12.dp))
                                .background(PotokTheme.colors.bgSurfaceHigh)
                                .border(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                .clickable(enabled = false) {}
                                .padding(16.dp)
                        ) {
                            Text(
                                text = if (label.isNotEmpty()) label else "Выберите параметр",
                                color = PotokTheme.colors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            
                            val scrollState = rememberScrollState()
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 300.dp)
                                    .verticalScroll(scrollState)
                            ) {
                                var focusRequesterAssigned = false
                                optionsJson?.forEachIndexed { index, optionEl ->
                                    val optObj = optionEl.jsonObject
                                    val optType = optObj.getStringOrNull("type")
                                    
                                    if (optType == "header") {
                                        val optLabel = optObj.getString("label", "")
                                        Text(
                                            text = optLabel,
                                            color = PotokTheme.colors.textSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 8.dp)
                                        )
                                    } else if (optType == "divider") {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(1.dp)
                                                .background(PotokTheme.colors.textPrimary.copy(alpha = 0.08f))
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                    } else {
                                        val optVal = optObj.getString("value", "")
                                        val optLabel = optObj.getString("label", "")
                                        
                                        val isSelected = isOptionSelected(optVal)
                                        val itemInteractionSource = remember { MutableInteractionSource() }
                                        val isItemFocused by itemInteractionSource.collectIsFocusedAsState()
                                        
                                        val itemBgColor = if (isItemFocused) PotokTheme.colors.accent else Color.Transparent
                                        val itemTextColor = if (isItemFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                                        
                                        val itemModifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(itemBgColor)
                                            .then(
                                                if (!focusRequesterAssigned) {
                                                    focusRequesterAssigned = true
                                                    Modifier.focusRequester(focusRequester)
                                                } else Modifier
                                            )
                                            .clickable(
                                                interactionSource = itemInteractionSource,
                                                indication = null
                                            ) {
                                                if (multiple) {
                                                    val newList = if (isSelected) {
                                                        selectedList.filter { it != optVal }
                                                    } else {
                                                        selectedList + optVal
                                                    }
                                                    val jsonArray = JsonArray(newList.map { JsonPrimitive(it) })
                                                    if (onChangeEvent != null) {
                                                        onEvent(onChangeEvent, jsonArray.toString())
                                                    }
                                                    if (schema.props.getBoolean("closeOnSelect", false)) {
                                                        expanded = false
                                                    }
                                                } else {
                                                    if (onChangeEvent != null) {
                                                        onEvent(onChangeEvent, "\"$optVal\"")
                                                    }
                                                    expanded = false
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)

                                        Row(
                                            modifier = itemModifier,
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = optLabel,
                                                color = itemTextColor,
                                                fontSize = 14.sp
                                            )
                                            if (isSelected) {
                                                LucideIcon(
                                                    iconName = "check",
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = if (isItemFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            
                            val resetLabel = schema.props.getStringOrNull("resetLabel")
                            val resetValue = schema.props["resetValue"]
                            val isResetActive = remember(selectedList, multiple, resetValue) {
                                if (multiple) {
                                    selectedList.isNotEmpty()
                                } else {
                                    val rValStr = resetValue?.jsonPrimitive?.contentOrNull ?: ""
                                    selectedList.firstOrNull() != rValStr
                                }
                            }

                            if (resetLabel != null && isResetActive) {
                                Spacer(modifier = Modifier.height(12.dp))
                                val resetInteractionSource = remember { MutableInteractionSource() }
                                val isResetFocused by resetInteractionSource.collectIsFocusedAsState()
                                
                                Button(
                                    onClick = {
                                        if (onChangeEvent != null && resetValue != null) {
                                            onEvent(onChangeEvent, resetValue.toString())
                                        }
                                        expanded = false
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isResetFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh,
                                        contentColor = if (isResetFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    interactionSource = resetInteractionSource
                                ) {
                                    Text(text = resetLabel, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        "LoadingSpinner" -> {
            val message = schema.props.getString("message", "Loading...")
            Column(
                modifier = baseModifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                PremiumLoader(color = PotokTheme.colors.accent)
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = message, color = PotokTheme.colors.textSecondary, fontSize = 14.sp)
            }
        }

        // Host/Media specific components
        "MediaCard" -> {
            val itemJson = schema.props["item"]?.jsonObject
            val onClickEvent = schema.events?.get("onClick")

            if (itemJson != null) {
                val item = remember(itemJson) { json.decodeFromJsonElement<MediaCard>(itemJson) }
                val widthStr = schema.props.getStringOrNull("width")
                val customWidth = if (widthStr != null) {
                    when {
                        widthStr.endsWith("px") -> (widthStr.removeSuffix("px").toFloatOrNull() ?: 150f).dp
                        widthStr.endsWith("rem") -> ((widthStr.removeSuffix("rem").toFloatOrNull() ?: 9.375f) * 16f).dp
                        else -> (widthStr.toFloatOrNull() ?: 150f).dp
                    }
                } else 150.dp
                MovieCard(
                    item = item,
                    modifier = baseModifier,
                    cardWidth = customWidth,
                    onClick = { if (onClickEvent != null) onEvent(onClickEvent, json.encodeToString(MediaCard.serializer(), item)) },
                    onFocused = {}
                )
            }
        }

        "HeroSpotlight" -> {
            val itemsJson = schema.props["items"]?.jsonArray
            val onPlayEvent = schema.events?.get("onPlay")
            val onDetailsEvent = schema.events?.get("onDetails")

            if (itemsJson != null && itemsJson.isNotEmpty()) {
                val movies = remember(itemsJson) {
                    itemsJson.map {
                        val obj = it.jsonObject
                        if (obj.containsKey("card")) {
                            json.decodeFromJsonElement<MediaCard>(obj["card"]!!)
                        } else {
                            json.decodeFromJsonElement<MediaCard>(obj)
                        }
                    }
                }
                HeroBanner(
                    movies = movies,
                    shouldRequestFocus = false,
                    onFocusRequested = {},
                    onMediaClick = { clickedCard ->
                        if (onPlayEvent != null) {
                            onEvent(onPlayEvent, json.encodeToString(MediaCard.serializer(), clickedCard))
                        } else if (onDetailsEvent != null) {
                            onEvent(onDetailsEvent, json.encodeToString(MediaCard.serializer(), clickedCard))
                        }
                    }
                )
            }
        }

        "EpisodesSection" -> {
            val mediaId = schema.props.getInt("mediaId", 0)
            val numSeasons = schema.props.getInt("numberOfSeasons", 0)
            val onEpisodeClickEvent = schema.events?.get("onEpisodeClick")

            if (mediaId > 0 && numSeasons > 0) {
                var selectedSeason by remember { mutableStateOf(1) }
                var episodes by remember { mutableStateOf<List<TvEpisode>>(emptyList()) }
                var loading by remember { mutableStateOf(false) }

                // Season Selector
                Column(modifier = baseModifier.fillMaxWidth()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        items(numSeasons) { index ->
                            val sNum = index + 1
                            val active = selectedSeason == sNum
                            val interactionSource = remember { MutableInteractionSource() }
                            val isFocused by interactionSource.collectIsFocusedAsState()
                            
                            val containerColor = when {
                                isFocused -> PotokTheme.colors.accent
                                active -> PotokTheme.colors.accent.copy(alpha = 0.25f)
                                else -> PotokTheme.colors.bgSurfaceHigh
                            }
                            val contentColor = when {
                                isFocused -> PotokTheme.colors.textAccent
                                active -> PotokTheme.colors.textPrimary
                                else -> PotokTheme.colors.textSecondary
                            }
                            val buttonBorder = when {
                                isFocused -> null
                                active -> BorderStroke(1.dp, PotokTheme.colors.accent.copy(alpha = 0.5f))
                                else -> BorderStroke(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.08f))
                            }
                            Button(
                                onClick = { selectedSeason = sNum },
                                interactionSource = interactionSource,
                                border = buttonBorder,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = containerColor,
                                    contentColor = contentColor,
                                    disabledContainerColor = containerColor.copy(alpha = 0.2f),
                                    disabledContentColor = contentColor.copy(alpha = 0.5f)
                                )
                            ) {
                                Text("Сезон $sNum")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Dummy episodes listing (In real app, we fetch from API. We can show list / placeholders or fetch via callbacks)
                    Text("Эпизоды сезона $selectedSeason", color = PotokTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }

        "MediaCast" -> {
            val castJson = schema.props["cast"]?.jsonArray
            if (castJson != null) {
                val castList = remember(castJson) {
                    castJson.map { json.decodeFromJsonElement<CastMember>(it) }
                }
                CastSection(castList = castList)
            }
        }

        "MediaRow" -> {
            val title = schema.props.getString("title", "")
            val itemsJson = schema.props["items"]?.jsonArray
            val onCardClickEvent = schema.events?.get("onCardClick")

            if (itemsJson != null) {
                val movies = remember(itemsJson) {
                    itemsJson.map { json.decodeFromJsonElement<MediaCard>(it) }
                }
                Column(modifier = baseModifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Text(text = title, fontSize = 18.sp, color = PotokTheme.colors.textPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp)
                    ) {
                        items(movies, key = { it.id }) { item ->
                            MovieCard(
                                item = item,
                                onClick = { if (onCardClickEvent != null) onEvent(onCardClickEvent, json.encodeToString(MediaCard.serializer(), item)) },
                                onFocused = {}
                            )
                        }
                    }
                }
            }
        }

        "EpisodeCard" -> {
            val epJson = schema.props["episode"]?.jsonObject
            val onClickEvent = schema.events?.get("onClick")

            if (epJson != null) {
                val episode = remember(epJson) { 
                    val sanitized = sanitizeEpisodeJson(epJson)
                    json.decodeFromJsonElement<TvEpisode>(sanitized)
                }
                val widthStr = schema.props.getStringOrNull("width")
                val customWidth = if (widthStr != null) {
                    when {
                        widthStr.endsWith("px") -> (widthStr.removeSuffix("px").toFloatOrNull() ?: 280f).dp
                        widthStr.endsWith("rem") -> ((widthStr.removeSuffix("rem").toFloatOrNull() ?: 17.5f) * 16f).dp
                        else -> (widthStr.toFloatOrNull() ?: 280f).dp
                    }
                } else 280.dp
                EpisodeCard(
                    episode = episode,
                    isSelected = false,
                    onClick = { if (onClickEvent != null) onEvent(onClickEvent, json.encodeToString(TvEpisode.serializer(), episode)) },
                    modifier = baseModifier,
                    cardWidth = customWidth
                )
            }
        }

        "StreamRow" -> {
            val streamJson = schema.props["stream"]?.jsonObject
            val onClickEvent = schema.events?.get("onClick")

            if (streamJson != null) {
                val stream = remember(streamJson) { json.decodeFromJsonElement<StreamUIItem>(streamJson) }
                var isFocused by remember { mutableStateOf(false) }
                val scale by animateFloatAsState(if (isFocused) 1.02f else 1.0f)

                var columnModifier = baseModifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isFocused) PotokTheme.colors.textPrimary.copy(alpha = 0.08f)
                        else PotokTheme.colors.textPrimary.copy(alpha = 0.04f)
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (isFocused) PotokTheme.colors.accent else PotokTheme.colors.textPrimary.copy(alpha = 0.06f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .onFocusChanged { isFocused = it.isFocused }

                if (onClickEvent != null) {
                    columnModifier = columnModifier.clickable {
                        onEvent(onClickEvent, json.encodeToString(StreamUIItem.serializer(), stream))
                    }
                }

                Column(
                    modifier = columnModifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Top Row: Title, tags & Size badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                            Text(
                                text = stream.title,
                                color = if (isFocused) PotokTheme.colors.textPrimary else PotokTheme.colors.textSecondary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (stream.tags.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    stream.tags.forEach { tag ->
                                        Box(
                                            modifier = Modifier
                                                .background(PotokTheme.colors.textPrimary.copy(alpha = 0.1f), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = tag.value.uppercase(),
                                                color = PotokTheme.colors.textSecondary,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val sizeText = stream.sizeLabel
                        if (!sizeText.isNullOrEmpty()) {
                            Box(
                                modifier = Modifier
                                    .background(PotokTheme.colors.textPrimary.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = sizeText,
                                    color = PotokTheme.colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Divider
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(PotokTheme.colors.textPrimary.copy(alpha = 0.08f))
                    )

                    // Bottom Row: Date & Tracker on Left, Seeders & Leechers on Right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val pubDate = stream.publishDate
                            if (!pubDate.isNullOrEmpty()) {
                                Text(
                                    text = formatPubDate(pubDate),
                                    color = PotokTheme.colors.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Text(
                                text = stream.tracker ?: "Unknown",
                                color = PotokTheme.colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text = "Раздают:", color = PotokTheme.colors.textSecondary, fontSize = 12.sp)
                                Text(
                                    text = "${stream.seeders ?: 0}",
                                    color = PotokTheme.colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text = "Скачивают:", color = PotokTheme.colors.textSecondary, fontSize = 12.sp)
                                Text(
                                    text = "${stream.leechers ?: 0}",
                                    color = PotokTheme.colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        "StreamList" -> {
            val streamsJson = schema.props["streams"]?.jsonArray
            val loading = schema.props.getBoolean("loading", false)
            val emptyText = schema.props.getString("emptyText", "Раздачи не найдены")
            val onSelectStreamEvent = schema.events?.get("onSelectStream")

            if (loading) {
                Column(modifier = baseModifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    PremiumLoader(color = PotokTheme.colors.accent)
                }
            } else if (streamsJson == null || streamsJson.isEmpty()) {
                Box(modifier = baseModifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(text = emptyText, color = PotokTheme.colors.textSecondary, fontSize = 14.sp)
                }
            } else {
                val streams = remember(streamsJson) {
                    streamsJson.map { json.decodeFromJsonElement<StreamUIItem>(it) }
                }
                val childSchemas = remember(streams) {
                    streams.map { stream ->
                        UIComponentSchema(
                            type = "StreamRow",
                            id = stream.id,
                            props = JsonObject(mapOf("stream" to json.encodeToJsonElement(StreamUIItem.serializer(), stream))),
                            events = onSelectStreamEvent?.let { mapOf("onClick" to it) }
                        )
                    }
                }
                Column(
                    modifier = baseModifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    childSchemas.forEach { childSchema ->
                        ComponentRenderer(childSchema, pluginId, pluginManager, onEvent)
                    }
                }
            }
        }

        "Markdown" -> {
            val content = schema.props.getString("content", "")
            Text(
                text = content,
                color = PotokTheme.colors.textSecondary,
                fontSize = 14.sp,
                modifier = baseModifier.padding(vertical = 4.dp)
            )
        }

        "SearchBar" -> {
            val placeholder = schema.props.getString("placeholder", "Поиск...")
            val value = schema.props.getString("value", "")
            val onChangeEvent = schema.events?.get("onChange")
            val onClearEvent = schema.events?.get("onClear")

            var isFocused by remember { mutableStateOf(false) }
            val border = if (isFocused) BorderStroke(1.5.dp, PotokTheme.colors.accent) else BorderStroke(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.08f))
            val bg = if (isFocused) PotokTheme.colors.bgSurfaceHigh else PotokTheme.colors.bgSurface

            Row(
                modifier = baseModifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .border(border.width, border.brush, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (onChangeEvent != null) onEvent(onChangeEvent, "\"$it\"") },
                    placeholder = { Text(text = placeholder, color = PotokTheme.colors.textSecondary, fontSize = 14.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = PotokTheme.colors.textPrimary,
                        unfocusedTextColor = PotokTheme.colors.textSecondary,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { isFocused = it.isFocused }
                )
                if (value.isNotEmpty() && onClearEvent != null) {
                    Text(
                        text = "Очистить",
                        color = PotokTheme.colors.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { onEvent(onClearEvent, "{}") }
                    )
                }
            }
        }

        "CodeEditor" -> {
            val label = schema.props.getString("label", "")
            val value = schema.props.getString("value", "")
            val onChangeEvent = schema.events?.get("onChange")
            val readOnly = schema.props.getBoolean("readOnly", false)

            Column(modifier = baseModifier.padding(vertical = 4.dp)) {
                if (label.isNotEmpty()) {
                    Text(text = label, color = PotokTheme.colors.textSecondary, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(PotokTheme.colors.bgSurface)
                        .border(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                        .padding(8.dp)
                ) {
                    if (readOnly) {
                        Text(
                            text = value,
                            color = PotokTheme.colors.accent,
                            fontSize = 13.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                    } else {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { if (onChangeEvent != null) onEvent(onChangeEvent, "\"$it\"") },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = PotokTheme.colors.accent,
                                fontSize = 13.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        "MediaOverview" -> {
            val mediaJson = schema.props["media"]?.jsonObject
            if (mediaJson != null) {
                val media = remember(mediaJson) { json.decodeFromJsonElement<MediaCard>(mediaJson) }
                Column(modifier = baseModifier.padding(16.dp)) {
                    Text(text = media.title, fontSize = 24.sp, color = PotokTheme.colors.textPrimary, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = media.overview ?: "", fontSize = 14.sp, color = PotokTheme.colors.textSecondary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        media.tmdbRating?.let { Text(text = "TMDB: $it", color = PotokTheme.colors.warning, fontWeight = FontWeight.Bold) }
                        media.kpRating?.let { Text(text = "КП: $it", color = PotokTheme.colors.warning, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        "MediaPlayer" -> {
            val playbackJson = schema.props["playback"]?.jsonObject
            if (playbackJson != null) {
                val title = playbackJson.getString("title", "Видео")
                val streamUrl = playbackJson.getString("streamUrl", "")
                
                val mediaId = playbackJson["id"]?.jsonPrimitive?.intOrNull ?: 0
                val mediaType = playbackJson["mediaType"]?.jsonPrimitive?.content ?: "movie"
                val season = playbackJson["season"]?.jsonPrimitive?.intOrNull
                val episode = playbackJson["episode"]?.jsonPrimitive?.intOrNull
                val playlistJson = playbackJson["playlist"]?.takeIf { it !is JsonNull }?.toString()
                val audiosJson = playbackJson["audios"]?.takeIf { it !is JsonNull }?.toString()

                LaunchedEffect(streamUrl) {
                    if (streamUrl.isNotEmpty()) {
                        pluginManager.onPlayVideoCallback?.invoke(streamUrl, title, mediaId, mediaType, season, episode, playlistJson, audiosJson)
                    }
                }

                Box(
                    modifier = baseModifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(PotokTheme.colors.bgSurfaceHigh)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "Запуск плеера: $title", color = PotokTheme.colors.textPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }

        "EpisodeSelector" -> {
            val isOpen = schema.props.getBoolean("isOpen", false)
            val title = schema.props.getString("title", "Выбор серий")
            val episodesJson = schema.props["episodes"]?.jsonArray
            val onPlayEvent = schema.events?.get("onPlay")

            if (isOpen && episodesJson != null && episodesJson.isNotEmpty()) {
                val episodes = remember(episodesJson) {
                    episodesJson.map { json.decodeFromJsonElement<PluginStreamEpisode>(it) }
                }
                Column(
                    modifier = baseModifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(PotokTheme.colors.bgSurface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = title, fontSize = 18.sp, color = PotokTheme.colors.textPrimary, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        episodes.forEach { ep ->
                            var isRowFocused by remember { mutableStateOf(false) }
                            val rowBg = if (isRowFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh
                            val rowText = if (isRowFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                            val rowBorder = if (isRowFocused) null else BorderStroke(1.dp, PotokTheme.colors.textPrimary.copy(alpha = 0.08f))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(rowBg)
                                    .border(rowBorder ?: BorderStroke(0.dp, Color.Transparent), RoundedCornerShape(6.dp))
                                    .onFocusChanged { isRowFocused = it.isFocused }
                                    .focusable()
                                    .clickable {
                                        if (onPlayEvent != null) {
                                            val playPayload = buildJsonObject {
                                                put("episode", json.encodeToJsonElement(PluginStreamEpisode.serializer(), ep))
                                                put("audioId", "")
                                            }
                                            onEvent(onPlayEvent, playPayload.toString())
                                        }
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "Сезон ${ep.season}, Эпизод ${ep.episode}: ${ep.title}", color = rowText, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }

        "StreamSkeletonList" -> {
            Column(
                modifier = baseModifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(PotokTheme.colors.textPrimary.copy(alpha = 0.05f))
                    )
                }
            }
        }

        "ProfileSelector" -> {
            val onSelectProfileEvent = schema.events?.get("onSelectProfile")

            Column(modifier = baseModifier.fillMaxWidth().padding(16.dp)) {
                Text(text = "Выберите профиль подключения", color = PotokTheme.colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(12.dp))
                
                var isProfileFocused by remember { mutableStateOf(false) }
                val profileBg = if (isProfileFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh
                val profileText = if (isProfileFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                val profileStatusText = if (isProfileFocused) PotokTheme.colors.textAccent else PotokTheme.colors.success
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(profileBg)
                        .onFocusChanged { isProfileFocused = it.isFocused }
                        .focusable()
                        .clickable {
                            if (onSelectProfileEvent != null) {
                                onEvent(onSelectProfileEvent, "{\"id\":\"default\"}")
                            }
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Основной сервер (Potok BFF)", color = profileText, fontSize = 14.sp)
                    Spacer(modifier = Modifier.weight(1f))
                    Text(text = "Активен", color = profileStatusText, fontSize = 12.sp)
                }
            }
        }

        "StreamFilterBar" -> {
            val countLabel = schema.props.getString("countLabel", "")
            val onRefreshEvent = schema.events?.get("onRefresh")
            
            Row(
                modifier = baseModifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = countLabel, color = PotokTheme.colors.textSecondary, fontSize = 13.sp)
                if (onRefreshEvent != null) {
                    val refreshInteractionSource = remember { MutableInteractionSource() }
                    val isRefreshFocused by refreshInteractionSource.collectIsFocusedAsState()
                    val refreshBg = if (isRefreshFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh
                    val refreshContent = if (isRefreshFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary
                    Button(
                        onClick = { onEvent(onRefreshEvent, "{}") },
                        interactionSource = refreshInteractionSource,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = refreshBg,
                            contentColor = refreshContent
                        ),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Обновить", fontSize = 12.sp)
                    }
                }
            }
        }

        // Fallback for unhandled tags
        else -> {
            Box(
                modifier = baseModifier
                    .background(PotokTheme.colors.error.copy(alpha = 0.1f))
                    .padding(8.dp)
            ) {
                Text(text = "[Unsupported Dynamic Component: $normalizedType]", color = PotokTheme.colors.error, fontSize = 12.sp)
            }
        }
    }
}

private fun formatPubDate(dateStr: String?): String {
    if (dateStr.isNullOrEmpty()) return ""
    if (dateStr.contains("назад") || dateStr.contains("вчера") || dateStr.contains("сегодня")) {
        return dateStr
    }
    return try {
        val datePart = dateStr.substringBefore("T")
        val parts = datePart.split("-")
        if (parts.size == 3) {
            val year = parts[0].toIntOrNull() ?: return dateStr
            val month = parts[1].toIntOrNull() ?: return dateStr
            val day = parts[2].toIntOrNull() ?: return dateStr
            
            val cal = java.util.Calendar.getInstance()
            val currentYear = cal.get(java.util.Calendar.YEAR)
            val currentMonth = cal.get(java.util.Calendar.MONTH) + 1
            val currentDay = cal.get(java.util.Calendar.DAY_OF_MONTH)
            
            val diffYears = currentYear - year
            val diffMonths = currentMonth - month
            val diffDays = currentDay - day
            
            val totalMonths = diffYears * 12 + diffMonths
            if (totalMonths > 0) {
                if (totalMonths == 1) {
                    "1 месяц назад"
                } else if (totalMonths in 2..4) {
                    "$totalMonths месяца назад"
                } else {
                    "$totalMonths месяцев назад"
                }
            } else if (diffDays > 0) {
                if (diffDays == 1) {
                    "1 день назад"
                } else if (diffDays in 2..4 || (diffDays > 20 && diffDays % 10 in 2..4)) {
                    "$diffDays дня назад"
                } else if (diffDays % 10 == 1 && diffDays != 11) {
                    "$diffDays день назад"
                } else {
                    "$diffDays дней назад"
                }
            } else {
                "сегодня"
            }
        } else {
            dateStr
        }
    } catch (e: Exception) {
        dateStr
    }
}

fun sanitizeEpisodeJson(json: JsonObject): JsonObject {
    return buildJsonObject {
        json.forEach { (key, value) ->
            put(key, value)
        }

        val idEl = json["id"]
        if (idEl == null || idEl is JsonNull) {
            put("id", JsonPrimitive(0))
        } else if (idEl is JsonPrimitive) {
            if (idEl.isString) {
                val parsed = idEl.content.toIntOrNull() ?: idEl.content.hashCode()
                put("id", JsonPrimitive(parsed))
            }
        }

        val epNumEl = json["episodeNumber"] ?: json["episode_number"]
        if (epNumEl == null || epNumEl is JsonNull) {
            put("episodeNumber", JsonPrimitive(0))
        } else if (epNumEl is JsonPrimitive) {
            if (epNumEl.isString) {
                val parsed = epNumEl.content.toIntOrNull() ?: 0
                put("episodeNumber", JsonPrimitive(parsed))
            } else {
                put("episodeNumber", epNumEl)
            }
        }

        val sNumEl = json["seasonNumber"] ?: json["season_number"]
        if (sNumEl == null || sNumEl is JsonNull) {
            put("seasonNumber", JsonPrimitive(0))
        } else if (sNumEl is JsonPrimitive) {
            if (sNumEl.isString) {
                val parsed = sNumEl.content.toIntOrNull() ?: 0
                put("seasonNumber", JsonPrimitive(parsed))
            } else {
                put("seasonNumber", sNumEl)
            }
        }

        if (!json.containsKey("name") || json["name"] is JsonNull) {
            val title = json["title"]?.jsonPrimitive?.contentOrNull ?: ""
            put("name", JsonPrimitive(title))
        }
    }
}

