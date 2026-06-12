package potok.media.andoid.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import org.jetbrains.compose.resources.painterResource
import potok.media.andoid.tv.theme.PotokTheme
import potok.media.andoid.tv.theme.AppTheme
import potok_android.shared.generated.resources.Res
import potok_android.shared.generated.resources.ic_eye

@Composable
fun SettingsIcon(name: String, tint: Color, modifier: Modifier = Modifier) {
    if (name == "eye") {
        Icon(
            painter = painterResource(Res.drawable.ic_eye),
            contentDescription = null,
            tint = tint,
            modifier = modifier
        )
        return
    }
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        when (name) {
            "tune" -> {
                val strokeWidth = 2.dp.toPx()
                val radius = 3.dp.toPx()
                drawLine(tint, start = Offset(w * 0.25f, h * 0.2f), end = Offset(w * 0.25f, h * 0.8f), strokeWidth = strokeWidth)
                drawCircle(tint, radius = radius, center = Offset(w * 0.25f, h * 0.45f))
                
                drawLine(tint, start = Offset(w * 0.5f, h * 0.2f), end = Offset(w * 0.5f, h * 0.8f), strokeWidth = strokeWidth)
                drawCircle(tint, radius = radius, center = Offset(w * 0.5f, h * 0.65f))
                
                drawLine(tint, start = Offset(w * 0.75f, h * 0.2f), end = Offset(w * 0.75f, h * 0.8f), strokeWidth = strokeWidth)
                drawCircle(tint, radius = radius, center = Offset(w * 0.75f, h * 0.35f))
            }
            "globe" -> {
                val strokeWidth = 2.dp.toPx()
                drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = strokeWidth))
                drawLine(tint, start = Offset(w * 0.12f, h * 0.5f), end = Offset(w * 0.88f, h * 0.5f), strokeWidth = strokeWidth)
                drawOval(tint, topLeft = Offset(w * 0.32f, h * 0.12f), size = Size(w * 0.36f, h * 0.76f), style = Stroke(width = strokeWidth))
            }
            "puzzle" -> {
                val strokeWidth = 2.dp.toPx()
                val sizeBox = w * 0.55f
                val startX = w * 0.2f
                val startY = w * 0.25f
                drawRect(tint, topLeft = Offset(startX, startY), size = Size(sizeBox, sizeBox), style = Stroke(width = strokeWidth))
                drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.475f, h * 0.25f))
                drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.75f, h * 0.525f))
            }
            "console" -> {
                val strokeWidth = 2.5.dp.toPx()
                drawLine(tint, start = Offset(w * 0.2f, h * 0.28f), end = Offset(w * 0.45f, h * 0.48f), strokeWidth = strokeWidth)
                drawLine(tint, start = Offset(w * 0.45f, h * 0.48f), end = Offset(w * 0.2f, h * 0.68f), strokeWidth = strokeWidth)
                drawLine(tint, start = Offset(w * 0.52f, h * 0.68f), end = Offset(w * 0.82f, h * 0.68f), strokeWidth = strokeWidth)
            }
        }
    }
}

@Composable
fun SettingsRow(
    label: String,
    value: String,
    valueColor: Color = Color.Unspecified
) {
    val resolvedColor = if (valueColor == Color.Unspecified) PotokTheme.colors.textSecondary else valueColor
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PotokTheme.colors.bgSurface, RoundedCornerShape(8.dp))
            .border(1.dp, PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(8.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = PotokTheme.colors.textSecondary, fontSize = 16.sp)
        Text(text = value, color = resolvedColor, fontSize = 16.sp)
    }
}

@Composable
fun TvSettingsBackButton(
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val backgroundColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.accent else Color.Transparent,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val contentColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.textAccent else PotokTheme.colors.textPrimary,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )

    Row(
        modifier = Modifier
            .wrapContentWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(1.dp, if (isFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(8.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = "← Назад", color = contentColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun TvSettingsParentItem(
    title: String,
    isActive: Boolean,
    iconName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit = {}
) {
    var isFocused by remember { mutableStateOf(false) }
    val backgroundColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.bgSurfaceHighest
            isActive -> PotokTheme.colors.bgSurfaceHigh
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val indicatorColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.accent
            isActive -> PotokTheme.colors.accent.copy(alpha = 0.7f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.accent
            isActive -> PotokTheme.colors.accent
            else -> PotokTheme.colors.textSecondary
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.textPrimary
            isActive -> PotokTheme.colors.textPrimary
            else -> PotokTheme.colors.textSecondary
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.accent.copy(alpha = 0.3f)
            isActive -> PotokTheme.colors.accent.copy(alpha = 0.15f)
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(
                1.dp,
                borderColor,
                RoundedCornerShape(8.dp)
            )
            .onFocusChanged { 
                isFocused = it.isFocused 
                if (it.isFocused) {
                    onFocus()
                }
            }
            .clickable { onClick() }
            .padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        // Left indicator hugging the edge
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(
                    color = indicatorColor,
                    shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 3.dp, bottomEnd = 3.dp)
                )
        )
        
        Spacer(modifier = Modifier.width(8.dp))

        SettingsIcon(
            name = iconName,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            color = textColor,
            fontSize = 15.sp,
            fontWeight = if (isActive || isFocused) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
fun TvSettingsClickableRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val backgroundColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.bgSurfaceHighest else PotokTheme.colors.bgSurface,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val titleColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.textPrimary else PotokTheme.colors.textPrimary,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val subtitleColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.textTertiary else PotokTheme.colors.textTertiary,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(1.dp, if (isFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(8.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = titleColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, color = subtitleColor, fontSize = 13.sp)
        }
        Text(
            text = "›",
            color = if (isFocused) PotokTheme.colors.accent else PotokTheme.colors.textTertiary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
fun TvSettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val backgroundColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.bgSurfaceHighest else PotokTheme.colors.bgSurface,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val textColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.textPrimary else PotokTheme.colors.textPrimary,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(1.dp, if (isFocused) PotokTheme.colors.accent else PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(8.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = PotokTheme.colors.accent,
                uncheckedColor = PotokTheme.colors.textSecondary,
                checkmarkColor = PotokTheme.colors.textAccent
            ),
            modifier = Modifier.focusProperties { canFocus = false }
        )
    }
}

@Composable
fun TvSettingsThemeCard(
    themeName: String,
    isSelected: Boolean,
    themeOption: AppTheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    
    val backgroundColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.bgSurfaceHighest
            isSelected -> PotokTheme.colors.bgSurfaceHighest
            else -> PotokTheme.colors.bgSurface
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.textPrimary
            else -> PotokTheme.colors.textPrimary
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

    val dotColor = when (themeOption) {
        AppTheme.NORDIC_FROST -> Color(0xFFADD8E6)
        AppTheme.AMBER_GOLD -> Color(0xFFE5A00D)
        AppTheme.SAGE_MUTED -> Color(0xFFB4C8B4)
        AppTheme.GRAPHITE -> Color(0xFFFFFFFF)
        AppTheme.SYSTEM -> Color(0xFF007AFF)
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(8.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = themeName,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun TvSettingsSelectableRow(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val backgroundColor by animateColorAsState(
        targetValue = when {
            isFocused -> PotokTheme.colors.bgSurfaceHighest
            isSelected -> PotokTheme.colors.bgSurfaceHighest
            else -> PotokTheme.colors.bgSurface
        },
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val titleColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.textPrimary else PotokTheme.colors.textPrimary,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )
    val subtitleColor by animateColorAsState(
        targetValue = if (isFocused) PotokTheme.colors.textTertiary else PotokTheme.colors.textTertiary,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(1.dp, if (isFocused) PotokTheme.colors.accent else if (isSelected) PotokTheme.colors.accent.copy(alpha = 0.5f) else PotokTheme.colors.bgSurfaceHigh, RoundedCornerShape(8.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = titleColor, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, color = subtitleColor, fontSize = 13.sp)
            }
        }
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(PotokTheme.colors.accent)
            )
        }
    }
}

