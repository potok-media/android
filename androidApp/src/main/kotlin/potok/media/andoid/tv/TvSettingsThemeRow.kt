package potok.media.andoid.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import potok.media.andoid.tv.theme.AppTheme
import potok.media.andoid.tv.theme.PotokTheme

@Composable
fun TvSettingsThemeRow(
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
            isSelected -> PotokTheme.colors.accent
            else -> PotokTheme.colors.textPrimary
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
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(
                1.dp,
                when {
                    isFocused -> PotokTheme.colors.accent
                    isSelected -> PotokTheme.colors.accent.copy(alpha = 0.3f)
                    else -> PotokTheme.colors.bgSurfaceHigh
                },
                RoundedCornerShape(8.dp)
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(text = themeName, color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
        if (isSelected) {
            Text(
                text = "✓",
                color = if (isFocused) PotokTheme.colors.textAccent else PotokTheme.colors.accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
