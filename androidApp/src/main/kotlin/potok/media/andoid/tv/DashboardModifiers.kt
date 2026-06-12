package potok.media.andoid.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.neonGlow(
    color: Color,
    borderRadius: Dp = 8.dp,
    glowRadius: Dp = 12.dp,
    alpha: Float = 0.5f
): Modifier = this.drawBehind {
    if (color == Color.Transparent || alpha <= 0f) return@drawBehind

    val glowRadiusPx = glowRadius.toPx()
    val borderRadiusPx = borderRadius.toPx()

    drawIntoCanvas { canvas ->
        val paint = android.graphics.Paint().apply {
            this.color = color.copy(alpha = alpha).toArgb()
            this.isAntiAlias = true
            this.maskFilter = android.graphics.BlurMaskFilter(glowRadiusPx, android.graphics.BlurMaskFilter.Blur.OUTER)
        }

        canvas.nativeCanvas.drawRoundRect(
            0f, 0f, size.width, size.height,
            borderRadiusPx, borderRadiusPx,
            paint
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.preventBringIntoView(): Modifier = this.bringIntoViewResponder(
    object : BringIntoViewResponder {
        override fun calculateRectForParent(localRect: Rect): Rect = Rect.Zero
        override suspend fun bringChildIntoView(localRect: () -> Rect?) {
            // Swallow scroll requests from focused children
        }
    }
)

@OptIn(ExperimentalFoundationApi::class)
val CenterFocusedItemSpec = object : BringIntoViewSpec {
    override val scrollAnimationSpec: androidx.compose.animation.core.AnimationSpec<Float>
        get() = androidx.compose.animation.core.tween(
            durationMillis = 85,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        )

    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float
    ): Float {
        val itemCenter = offset + size / 2f
        val containerCenter = containerSize / 2f
        return itemCenter - containerCenter
    }
}

suspend fun LazyListState.smoothScrollToTop(durationMillis: Int = 85) {
    if (firstVisibleItemIndex == 0) {
        val distance = firstVisibleItemScrollOffset.toFloat()
        if (distance > 0f) {
            try {
                animateScrollBy(
                    value = -distance,
                    animationSpec = androidx.compose.animation.core.tween(
                        durationMillis = durationMillis,
                        easing = androidx.compose.animation.core.FastOutSlowInEasing
                    )
                )
            } catch (e: Exception) {
                scrollToItem(0, 0)
            }
        }
    } else {
        try {
            animateScrollToItem(0, 0)
        } catch (e: Exception) {
            try {
                scrollToItem(0, 0)
            } catch (ex: Exception) {
                // ignore
            }
        }
    }
}
