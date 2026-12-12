package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import kotlin.math.roundToInt

/**
 * Full-bleed side-profile Orange Toyota Aqua studio stage:
 * - Normal / Headlights OFF: crisp unlit Orange Toyota Aqua on clean reflective studio floor.
 * - Headlights ON (night mode): car dims naturally to night ambient lighting while the
 *   headlamp, bumper DRL/fog lamp, and rear taillight illuminate with a real low-beam cone on the floor.
 */
@Composable
fun CarHeadlightStage(
    headlightsOn: Boolean,
    onCycleHeadlightMode: () -> Unit,
    modifier: Modifier = Modifier,
    compactCentered: Boolean = false
) {
    val context = LocalContext.current
    val carBitmap = remember(context) {
        ImageBitmap.imageResource(context.resources, R.drawable.car_aqua_orange)
    }

    val beamStrength by animateFloatAsState(
        targetValue = if (headlightsOn) 1f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "headlightBeam"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onCycleHeadlightMode
            )
            .testTag("car_headlight_stage")
    ) {
        val w = size.width
        val h = size.height

        // Car aspect ratio from car_aqua_orange.png (1100 x 449)
        val imgAspect = carBitmap.width.toFloat() / carBitmap.height.toFloat()
        val carW = if (compactCentered) {
            (w * 0.85f).coerceAtMost(h * 0.82f * imgAspect)
        } else {
            (w * 0.58f).coerceAtMost(h * 0.72f * imgAspect)
        }
        val carH = carW / imgAspect
        val carLeft = if (compactCentered) (w - carW) * 0.46f else w * 0.365f
        val floorY = if (compactCentered) h * 0.82f else h * 0.855f
        val carTop = floorY - carH * 0.968f

        // Ambient studio background sweep
        if (headlightsOn) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFF97316).copy(alpha = 0.20f),
                        Color(0xFF7C2D12).copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(carLeft + carW * 0.44f, floorY - carH * 0.32f),
                    radius = carW * 0.98f
                )
            )
        } else {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF).copy(alpha = 0.80f),
                        Color.Transparent
                    ),
                    center = Offset(carLeft + carW * 0.50f, floorY - carH * 0.45f),
                    radius = carW * 0.95f
                )
            )
        }

        // Studio floor gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = if (headlightsOn) {
                    listOf(Color.Transparent, Color(0xFF10131A), Color(0xFF06080D))
                } else {
                    listOf(Color.Transparent, Color(0xFFD0DAE6), Color(0xFFBDCAD9))
                },
                startY = floorY - 10f,
                endY = h
            ),
            topLeft = Offset(0f, floorY - 10f),
            size = Size(w, h - (floorY - 10f))
        )

        // Subtle showroom floor horizon hairline
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    (if (headlightsOn) Color(0xFF64748B) else Color(0xFFFFFFFF)).copy(alpha = if (headlightsOn) 0.28f else 0.55f),
                    Color.Transparent
                )
            ),
            start = Offset(0f, floorY),
            end = Offset(w, floorY),
            strokeWidth = 1.5f
        )

        // Warm amber floor glow strip beneath the car
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFB923C).copy(alpha = if (headlightsOn) 0.30f else 0.15f),
                    Color.Transparent
                ),
                center = Offset(carLeft + carW * 0.50f, floorY + 4f),
                radius = carW * 0.62f
            ),
            topLeft = Offset(carLeft - carW * 0.06f, floorY - carH * 0.08f),
            size = Size(carW * 1.15f, carH * 0.28f)
        )

        // Coordinates mapped precisely to the Orange Toyota Aqua image
        val headLampPos = Offset(carLeft + carW * 0.935f, carTop + carH * 0.485f)
        val fogLampPos = Offset(carLeft + carW * 0.955f, carTop + carH * 0.695f)
        val tailLampPos = Offset(carLeft + carW * 0.066f, carTop + carH * 0.370f)

        // Real low-beam cone projected forward onto the road floor when headlights are ON
        if (beamStrength > 0.01f) {
            drawLowBeamCone(
                headLamp = headLampPos,
                fogLamp = fogLampPos,
                floorY = floorY,
                canvasWidth = w,
                canvasHeight = h,
                strength = beamStrength
            )
        }

        // Subtle mirror reflection of wheels & orange body sill on floor
        drawFloorReflection(
            carLeft = carLeft,
            carW = carW,
            carH = carH,
            floorY = floorY,
            headlightsOn = headlightsOn
        )

        // Ground contact shadow under tires
        drawOval(
            color = Color.Black.copy(alpha = if (headlightsOn) 0.80f else 0.30f),
            topLeft = Offset(carLeft + carW * 0.06f, floorY - carH * 0.045f),
            size = Size(carW * 0.88f, carH * 0.11f)
        )

        // Draw the Orange Toyota Aqua PNG (full daylight brightness when OFF; subtle night-dimmed when ON)
        val brightness = 1f - (0.36f * beamStrength)
        val nightMatrix = ColorMatrix(
            floatArrayOf(
                brightness, 0f, 0f, 0f, 0f,
                0f, brightness, 0f, 0f, 0f,
                0f, 0f, brightness * 1.04f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        drawImage(
            image = carBitmap,
            dstOffset = IntOffset(carLeft.roundToInt(), carTop.roundToInt()),
            dstSize = IntSize(carW.roundToInt(), carH.roundToInt()),
            colorFilter = if (beamStrength > 0.01f) ColorFilter.colorMatrix(nightMatrix) else null
        )

        // Glowing headlamp, bumper fog/DRL, and crimson taillight when headlights are ON
        if (beamStrength > 0.01f) {
            drawAquaLampGlows(
                headLamp = headLampPos,
                fogLamp = fogLampPos,
                tailLamp = tailLampPos,
                carW = carW,
                strength = beamStrength
            )
        }
    }
}

private fun DrawScope.drawLowBeamCone(
    headLamp: Offset,
    fogLamp: Offset,
    floorY: Float,
    canvasWidth: Float,
    canvasHeight: Float,
    strength: Float
) {
    val coneEndX = (canvasWidth * 1.03f).coerceAtLeast(headLamp.x + 180f)
    val coneTopY = headLamp.y - 6f
    val coneBottomY = (floorY + (canvasHeight - floorY) * 0.58f).coerceAtMost(canvasHeight)

    // Main low-beam projection cone
    val beamPath = Path().apply {
        moveTo(headLamp.x, headLamp.y - 6f)
        lineTo(coneEndX, coneTopY + 24f)
        lineTo(coneEndX, coneBottomY)
        lineTo(fogLamp.x - 10f, floorY + 8f)
        close()
    }
    drawPath(
        path = beamPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0xFFFFFFFF).copy(alpha = 0.62f * strength),
                Color(0xFFE0F2FE).copy(alpha = 0.28f * strength),
                Color(0xFF93C5FD).copy(alpha = 0.06f * strength),
                Color.Transparent
            ),
            startX = headLamp.x,
            endX = coneEndX
        )
    )

    // Bright low-beam pool illuminated directly on the floor ahead of the car
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFEF9C3).copy(alpha = 0.38f * strength),
                Color(0xFFBAE6FD).copy(alpha = 0.14f * strength),
                Color.Transparent
            ),
            center = Offset(headLamp.x + (coneEndX - headLamp.x) * 0.30f, floorY + 14f),
            radius = (coneEndX - headLamp.x) * 0.52f
        ),
        topLeft = Offset(headLamp.x - 16f, floorY - 12f),
        size = Size((coneEndX - headLamp.x) * 0.85f, (coneBottomY - floorY + 26f).coerceAtLeast(28f))
    )
}

private fun DrawScope.drawFloorReflection(
    carLeft: Float,
    carW: Float,
    carH: Float,
    floorY: Float,
    headlightsOn: Boolean
) {
    val wheelRadius = carH * 0.21f
    val rearWheelX = carLeft + carW * 0.155f
    val frontWheelX = carLeft + carW * 0.815f
    val reflectAlpha = if (headlightsOn) 0.26f else 0.16f

    listOf(rearWheelX, frontWheelX).forEach { wx ->
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF475569).copy(alpha = reflectAlpha),
                    Color.Transparent
                ),
                startY = floorY + 2f,
                endY = floorY + wheelRadius * 1.1f
            ),
            topLeft = Offset(wx - wheelRadius * 0.85f, floorY + 2f),
            size = Size(wheelRadius * 1.7f, wheelRadius * 1.05f)
        )
    }

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFFEA580C).copy(alpha = if (headlightsOn) 0.18f else 0.14f),
                Color.Transparent
            ),
            startY = floorY + 2f,
            endY = floorY + carH * 0.22f
        ),
        topLeft = Offset(carLeft + carW * 0.24f, floorY + 2f),
        size = Size(carW * 0.48f, carH * 0.20f)
    )
}

private fun DrawScope.drawAquaLampGlows(
    headLamp: Offset,
    fogLamp: Offset,
    tailLamp: Offset,
    carW: Float,
    strength: Float
) {
    val lampRadius = carW * 0.040f

    // Front Headlamp outer xenon flare
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFFFF).copy(alpha = 0.98f * strength),
                Color(0xFFE0F2FE).copy(alpha = 0.62f * strength),
                Color(0xFF60A5FA).copy(alpha = 0.18f * strength),
                Color.Transparent
            ),
            center = headLamp,
            radius = lampRadius * 4.0f
        ),
        radius = lampRadius * 4.0f,
        center = headLamp
    )
    drawOval(
        color = Color.White.copy(alpha = 0.95f * strength),
        topLeft = Offset(headLamp.x - lampRadius * 0.65f, headLamp.y - lampRadius * 0.34f),
        size = Size(lampRadius * 1.3f, lampRadius * 0.68f)
    )

    // Bumper lower fog/DRL lamp subtle glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFBEB).copy(alpha = 0.85f * strength),
                Color(0xFFBAE6FD).copy(alpha = 0.32f * strength),
                Color.Transparent
            ),
            center = fogLamp,
            radius = lampRadius * 1.9f
        ),
        radius = lampRadius * 1.9f,
        center = fogLamp
    )

    // Rear Taillight crimson glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFF4D4D).copy(alpha = 0.90f * strength),
                Color(0xFFEF4444).copy(alpha = 0.38f * strength),
                Color.Transparent
            ),
            center = tailLamp,
            radius = lampRadius * 2.9f
        ),
        radius = lampRadius * 2.9f,
        center = tailLamp
    )
    drawOval(
        color = Color(0xFFFF3B30).copy(alpha = 0.92f * strength),
        topLeft = Offset(tailLamp.x - lampRadius * 0.42f, tailLamp.y - lampRadius * 0.45f),
        size = Size(lampRadius * 0.84f, lampRadius * 0.90f)
    )
}
