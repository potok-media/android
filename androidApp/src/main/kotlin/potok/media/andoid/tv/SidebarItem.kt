package potok.media.andoid.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import org.jetbrains.compose.resources.painterResource
import potok_android.shared.generated.resources.Res
import potok_android.shared.generated.resources.ic_bookmark
import potok_android.shared.generated.resources.ic_home
import potok_android.shared.generated.resources.ic_search
import potok_android.shared.generated.resources.ic_settings
import potok_android.shared.generated.resources.ic_star
import potok_android.shared.generated.resources.ic_user
import potok.media.andoid.tv.theme.PotokTheme

@Composable
fun SidebarIcon(name: String, tint: Color, modifier: Modifier = Modifier) {
    when (name) {
        "search" -> Icon(painter = painterResource(Res.drawable.ic_search), contentDescription = null, tint = tint, modifier = modifier)
        "profile" -> Icon(painter = painterResource(Res.drawable.ic_user), contentDescription = null, tint = tint, modifier = modifier)
        "home" -> Icon(painter = painterResource(Res.drawable.ic_home), contentDescription = null, tint = tint, modifier = modifier)
        "settings" -> Icon(painter = painterResource(Res.drawable.ic_settings), contentDescription = null, tint = tint, modifier = modifier)
        "planned" -> Icon(painter = painterResource(Res.drawable.ic_bookmark), contentDescription = null, tint = tint, modifier = modifier)
        "favorites" -> Icon(painter = painterResource(Res.drawable.ic_star), contentDescription = null, tint = tint, modifier = modifier)
        "server", "play", "calendar", "clock" -> {
            Canvas(modifier = modifier.size(16.dp)) {
                val w = size.width
                val h = size.height
                val strokeWidth = 1.5f.dp.toPx()
                when (name) {
                    "server" -> {
                        drawOval(tint, topLeft = Offset(w * 0.2f, h * 0.15f), size = Size(w * 0.6f, h * 0.25f), style = Stroke(width = strokeWidth))
                        drawLine(tint, start = Offset(w * 0.2f, h * 0.275f), end = Offset(w * 0.2f, h * 0.525f), strokeWidth = strokeWidth)
                        drawLine(tint, start = Offset(w * 0.8f, h * 0.275f), end = Offset(w * 0.8f, h * 0.525f), strokeWidth = strokeWidth)
                        drawArc(tint, startAngle = 0f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.2f, h * 0.4f), size = Size(w * 0.6f, h * 0.25f), style = Stroke(width = strokeWidth))
                        
                        drawLine(tint, start = Offset(w * 0.2f, h * 0.525f), end = Offset(w * 0.2f, h * 0.775f), strokeWidth = strokeWidth)
                        drawLine(tint, start = Offset(w * 0.8f, h * 0.525f), end = Offset(w * 0.8f, h * 0.775f), strokeWidth = strokeWidth)
                        drawArc(tint, startAngle = 0f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.2f, h * 0.65f), size = Size(w * 0.6f, h * 0.25f), style = Stroke(width = strokeWidth))
                    }
                    "play" -> {
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(w * 0.28f, h * 0.22f)
                            lineTo(w * 0.78f, h * 0.5f)
                            lineTo(w * 0.28f, h * 0.78f)
                            close()
                        }
                        drawPath(path, color = tint, style = Stroke(width = strokeWidth))
                    }
                    "calendar" -> {
                        drawRect(tint, topLeft = Offset(w * 0.18f, h * 0.28f), size = Size(w * 0.64f, h * 0.54f), style = Stroke(width = strokeWidth))
                        drawLine(tint, start = Offset(w * 0.32f, h * 0.18f), end = Offset(w * 0.32f, h * 0.32f), strokeWidth = strokeWidth)
                        drawLine(tint, start = Offset(w * 0.68f, h * 0.18f), end = Offset(w * 0.68f, h * 0.32f), strokeWidth = strokeWidth)
                        drawLine(tint, start = Offset(w * 0.18f, h * 0.46f), end = Offset(w * 0.82f, h * 0.46f), strokeWidth = strokeWidth)
                    }
                    "clock" -> {
                        drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = strokeWidth))
                        drawLine(tint, start = Offset(w * 0.5f, h * 0.5f), end = Offset(w * 0.5f, h * 0.25f), strokeWidth = strokeWidth)
                        drawLine(tint, start = Offset(w * 0.5f, h * 0.5f), end = Offset(w * 0.68f, h * 0.5f), strokeWidth = strokeWidth)
                    }
                }
            }
        }
        else -> {
            LucideIcon(iconName = name, contentDescription = null, tint = tint, modifier = modifier.size(16.dp))
        }
    }
}

@Composable
fun SidebarItem(
    iconName: String,
    label: String,
    isSelected: Boolean,
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    val displayLabel = remember(label) {
        if (label.length > 20) {
            label.take(17) + "..."
        } else {
            label
        }
    }

    val backgroundColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.bgSurfaceHighest
            isSelected -> PotokTheme.colors.bgSurfaceHigh
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val indicatorColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.accent
            isSelected -> PotokTheme.colors.accent.copy(alpha = 0.7f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.accent
            isSelected -> PotokTheme.colors.accent
            else -> PotokTheme.colors.textSecondary
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.textPrimary
            isSelected -> PotokTheme.colors.textPrimary
            else -> PotokTheme.colors.textSecondary
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = 150)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        // Left indicator hugging the edge
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(
                    color = indicatorColor,
                    shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 2.dp, bottomEnd = 2.dp)
                )
        )
        
        Spacer(modifier = Modifier.width(9.dp))

        SidebarIcon(
            name = iconName,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        if (isExpanded) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = displayLabel,
                color = textColor,
                fontSize = 13.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.graphicsLayer { alpha = textAlpha }
            )
        }
    }
}

@Composable
fun SidebarSearchBox(
    isExpanded: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    val backgroundColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.bgSurfaceHighest
            isSelected -> PotokTheme.colors.bgSurfaceHigh
            else -> PotokTheme.colors.bgSurface
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.accent
            isSelected -> PotokTheme.colors.accent
            else -> PotokTheme.colors.textSecondary
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.textPrimary
            else -> PotokTheme.colors.textSecondary
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.accent
            isSelected -> PotokTheme.colors.accent.copy(alpha = 0.5f)
            else -> PotokTheme.colors.bgSurfaceHigh
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = 150)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isExpanded) Arrangement.Start else Arrangement.Center
    ) {
        Icon(
            painter = painterResource(Res.drawable.ic_search),
            contentDescription = "Поиск",
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        if (isExpanded) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Поиск...",
                color = textColor,
                fontSize = 12.sp,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.graphicsLayer { alpha = textAlpha }
            )
        }
    }
}
