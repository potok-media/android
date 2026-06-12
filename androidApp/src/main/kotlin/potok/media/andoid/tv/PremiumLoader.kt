package potok.media.andoid.tv

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import potok.media.andoid.tv.theme.PotokTheme

/**
 * A premium loading spinner matching the web client.
 * Features two concentric spinning circles:
 * - Outer circle rotates at 1s using a custom cubic-bezier easing.
 * - Inner circle rotates at 1.4s in reverse direction using linear easing.
 */
@Composable
fun PremiumLoader(
    modifier: Modifier = Modifier,
    color: Color = PotokTheme.colors.accent,
    size: Dp = 48.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "PremiumLoaderTransition")

    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = CubicBezierEasing(0.5f, 0f, 0.5f, 1f)),
            repeatMode = RepeatMode.Restart
        ),
        label = "OuterRotation"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "InnerRotation"
    )

    Canvas(
        modifier = modifier.size(size)
    ) {
        val width = this.size.width
        val height = this.size.height
        val minDim = minOf(width, height)
        val center = Offset(width / 2f, height / 2f)

        val outerRadius = minDim / 2f
        val innerRadius = outerRadius * 0.7f

        val outerStrokeWidth = (minDim * 0.05f).coerceIn(1.5f.dp.toPx(), 4.dp.toPx())
        val innerStrokeWidth = (minDim * 0.035f).coerceIn(1.dp.toPx(), 3.dp.toPx())

        // 1. Draw outer background circle
        drawCircle(
            color = Color.White.copy(alpha = 0.05f),
            radius = outerRadius - outerStrokeWidth / 2f,
            center = center,
            style = Stroke(width = outerStrokeWidth)
        )

        // 2. Draw outer active arc
        rotate(outerRotation, pivot = center) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - outerRadius + outerStrokeWidth / 2f, center.y - outerRadius + outerStrokeWidth / 2f),
                size = Size(outerRadius * 2f - outerStrokeWidth, outerRadius * 2f - outerStrokeWidth),
                style = Stroke(width = outerStrokeWidth, cap = StrokeCap.Round)
            )
        }

        // 3. Draw inner background circle
        drawCircle(
            color = Color.White.copy(alpha = 0.03f),
            radius = innerRadius - innerStrokeWidth / 2f,
            center = center,
            style = Stroke(width = innerStrokeWidth)
        )

        // 4. Draw inner active arc
        rotate(innerRotation, pivot = center) {
            drawArc(
                color = color,
                startAngle = 90f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(center.x - innerRadius + innerStrokeWidth / 2f, center.y - innerRadius + innerStrokeWidth / 2f),
                size = Size(innerRadius * 2f - innerStrokeWidth, innerRadius * 2f - innerStrokeWidth),
                style = Stroke(width = innerStrokeWidth, cap = StrokeCap.Round)
            )
        }
    }
}
