package potok.media.andoid.tv.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class AppTheme(val id: String, val displayName: String) {
    SYSTEM("system", "Системный акцент"),
    NORDIC_FROST("nordicFrost", "Северное сияние"),
    SAGE_MUTED("sageMuted", "Шалфей"),
    GRAPHITE("graphite", "Графит"),
    AMBER_GOLD("amberGold", "Янтарный");

    companion object {
        fun fromId(id: String): AppTheme {
            return values().firstOrNull { it.id == id } ?: SYSTEM
        }
    }
}

data class PotokColors(
    val bgWindow: Color,
    val bgSidebar: Color,
    val bgSurface: Color,
    val bgSurfaceHigh: Color,
    val bgSurfaceHighest: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val textAccent: Color,
    val success: Color = Color(0xFF38A169),
    val warning: Color = Color(0xFFE5A00D),
    val error: Color = Color(0xFFE53E3E)
)

object PotokTheme {
    val colors: PotokColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPotokColors.current
}

val LocalPotokColors = staticCompositionLocalOf {
    PotokColors(
        bgWindow = Color(0xFF0F0F12),
        bgSidebar = Color(0xFF0B0B0D),
        bgSurface = Color(0xFF16161A),
        bgSurfaceHigh = Color(0xFF1E1E24),
        bgSurfaceHighest = Color(0xFF2A2A32),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFFFFFFF).copy(alpha = 0.65f),
        textTertiary = Color(0xFFFFFFFF).copy(alpha = 0.45f),
        accent = Color(0xFF007AFF),
        textAccent = Color(0xFFFFFFFF)
    )
}

@Composable
fun PotokTheme(
    theme: AppTheme,
    content: @Composable () -> Unit
) {
    val potokColors = when (theme) {
        AppTheme.NORDIC_FROST -> PotokColors(
            bgWindow = Color(0xFF0F1218),
            bgSidebar = Color(0xFF0A0C10),
            bgSurface = Color(0xFF181E28),
            bgSurfaceHigh = Color(0xFF202834),
            bgSurfaceHighest = Color(0xFF2C3646),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFFFFFFF).copy(alpha = 0.65f),
            textTertiary = Color(0xFFFFFFFF).copy(alpha = 0.45f),
            accent = Color(0xFFADD8E6),
            textAccent = Color(0xFF141416)
        )
        AppTheme.SAGE_MUTED -> PotokColors(
            bgWindow = Color(0xFF0F110F),
            bgSidebar = Color(0xFF0A0C0A),
            bgSurface = Color(0xFF171B18),
            bgSurfaceHigh = Color(0xFF1F2420),
            bgSurfaceHighest = Color(0xFF2A312B),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFFFFFFF).copy(alpha = 0.65f),
            textTertiary = Color(0xFFFFFFFF).copy(alpha = 0.45f),
            accent = Color(0xFFB4C8B4),
            textAccent = Color(0xFF141416)
        )
        AppTheme.GRAPHITE -> PotokColors(
            bgWindow = Color(0xFF0D0D0F),
            bgSidebar = Color(0xFF0A0A0B),
            bgSurface = Color(0xFF18181A),
            bgSurfaceHigh = Color(0xFF202023),
            bgSurfaceHighest = Color(0xFF2C2C30),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFFFFFFF).copy(alpha = 0.65f),
            textTertiary = Color(0xFFFFFFFF).copy(alpha = 0.45f),
            accent = Color(0xFFFFFFFF),
            textAccent = Color(0xFF141416)
        )
        AppTheme.AMBER_GOLD -> PotokColors(
            bgWindow = Color(0xFF120E0A),
            bgSidebar = Color(0xFF0C0906),
            bgSurface = Color(0xFF1C1610),
            bgSurfaceHigh = Color(0xFF261E16),
            bgSurfaceHighest = Color(0xFF342A1E),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFFFFFFF).copy(alpha = 0.65f),
            textTertiary = Color(0xFFFFFFFF).copy(alpha = 0.45f),
            accent = Color(0xFFE5A00D),
            textAccent = Color(0xFFFFFFFF)
        )
        AppTheme.SYSTEM -> PotokColors(
            bgWindow = Color(0xFF0F0F12),
            bgSidebar = Color(0xFF0B0B0D),
            bgSurface = Color(0xFF16161A),
            bgSurfaceHigh = Color(0xFF1E1E24),
            bgSurfaceHighest = Color(0xFF2A2A32),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFFFFFFF).copy(alpha = 0.65f),
            textTertiary = Color(0xFFFFFFFF).copy(alpha = 0.45f),
            accent = Color(0xFF007AFF),
            textAccent = Color(0xFFFFFFFF)
        )
    }

    CompositionLocalProvider(
        LocalPotokColors provides potokColors,
        content = content
    )
}
