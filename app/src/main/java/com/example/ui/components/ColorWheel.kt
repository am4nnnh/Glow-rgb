package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

@Composable
fun InteractiveColorWheel(
    hue: Int,
    saturation: Int,
    brightness: Int,
    isPoweredOn: Boolean,
    onColorChanged: (hue: Int, saturation: Int, commitFinal: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentCallback by rememberUpdatedState(onColorChanged)
    val latestHue by rememberUpdatedState(hue)
    val latestSaturation by rememberUpdatedState(saturation)
    val selectedColor = hsvToComposeColor(hue, saturation, if (isPoweredOn) 1000 else 350)
    val wheelDescription = stringResource(R.string.cd_color_wheel)

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .semantics { contentDescription = wheelDescription }
            .testTag("interactive_color_wheel"),
        contentAlignment = Alignment.Center
    ) {
        val diameter = min(maxWidth.value, maxHeight.value).dp

        Box(modifier = Modifier.size(diameter)) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val result = pointToHueSat(offset, size.width.toFloat(), size.height.toFloat())
                            currentCallback(result.first, result.second, true)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = {
                                currentCallback(latestHue, latestSaturation, true)
                            },
                            onDragCancel = {
                                currentCallback(latestHue, latestSaturation, true)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val result = pointToHueSat(
                                    change.position,
                                    size.width.toFloat(),
                                    size.height.toFloat()
                                )
                                currentCallback(result.first, result.second, false)
                            }
                        )
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerRadius = min(size.width, size.height) / 2f
                val wheelRadius = outerRadius * 0.88f

                // Ambient glow halo reflecting selected color
                val haloAlpha = if (isPoweredOn) (0.14f + 0.24f * (brightness / 1000f)) else 0.04f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(selectedColor.copy(alpha = haloAlpha), Color.Transparent),
                        center = center,
                        radius = outerRadius
                    ),
                    radius = outerRadius,
                    center = center
                )

                // Hue sweep spectrum
                val hueStops = listOf(
                    Color.hsv(0f, 1f, 1f),
                    Color.hsv(60f, 1f, 1f),
                    Color.hsv(120f, 1f, 1f),
                    Color.hsv(180f, 1f, 1f),
                    Color.hsv(240f, 1f, 1f),
                    Color.hsv(300f, 1f, 1f),
                    Color.hsv(360f, 1f, 1f)
                )
                drawCircle(
                    brush = Brush.sweepGradient(colors = hueStops, center = center),
                    radius = wheelRadius,
                    center = center
                )

                // Radial white-to-transparent fill for saturation
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color.White.copy(alpha = 0f)),
                        center = center,
                        radius = wheelRadius
                    ),
                    radius = wheelRadius,
                    center = center
                )

                // Subtle dim overlay when powered off
                if (!isPoweredOn) {
                    drawCircle(
                        color = Color(0x990A0B0F),
                        radius = wheelRadius,
                        center = center
                    )
                }

                // Crisp rim ring
                drawCircle(
                    color = Color(0x44FFFFFF),
                    radius = wheelRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                // Active color reticle indicator
                val angleRad = Math.toRadians(hue.toDouble())
                val satNorm = (saturation / 1000f).coerceIn(0f, 1f)
                val reticleX = center.x + (wheelRadius * satNorm * cos(angleRad)).toFloat()
                val reticleY = center.y + (wheelRadius * satNorm * sin(angleRad)).toFloat()
                val reticleCenter = Offset(reticleX, reticleY)

                drawCircle(
                    color = Color(0xAA000000),
                    radius = 15.dp.toPx(),
                    center = reticleCenter
                )
                drawCircle(
                    color = selectedColor,
                    radius = 11.dp.toPx(),
                    center = reticleCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = 13.dp.toPx(),
                    center = reticleCenter,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }
    }
}

private fun pointToHueSat(position: Offset, width: Float, height: Float): Pair<Int, Int> {
    val cx = width / 2f
    val cy = height / 2f
    val wheelRadius = (min(width, height) / 2f) * 0.88f
    val dx = position.x - cx
    val dy = position.y - cy
    val dist = hypot(dx, dy)
    var angle = atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI
    if (angle < 0) angle += 360.0
    val sat = ((dist / wheelRadius).coerceIn(0f, 1f) * 1000f).toInt()
    return angle.toInt().coerceIn(0, 360) to sat
}
