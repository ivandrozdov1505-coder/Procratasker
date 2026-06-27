package com.example.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random

private enum class ConfettiShape {
    RECTANGLE, CIRCLE, TRIANGLE
}

private class ConfettiParticle(
    var x: Float,
    var y: Float,
    val speedX: Float,
    val speedY: Float,
    val color: Color,
    val size: Float,
    val shape: ConfettiShape,
    val rotationSpeed: Float,
    val driftFrequency: Float,
    val driftAmplitude: Float
) {
    var rotation = Random.nextFloat() * 360f
    var scaleY = 1.0f
    var scaleYSpeed = Random.nextFloat() * 0.1f + 0.05f
}

@Composable
fun ConfettiOverlay(
    onDismiss: () -> Unit
) {
    var isVisible by remember { mutableStateOf(false) }

    // Control automatic fade-out and dismissal
    LaunchedEffect(Unit) {
        isVisible = true
        delay(3200) // Animates for 3.2 seconds
        isVisible = false
        delay(400)  // wait for fade-out animation to complete
        onDismiss()
    }

    val alphaAnim by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 350),
        label = "confettiAlpha"
    )

    // Game/animation loop using ticker
    var timeTicks by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        val startTime = withFrameMillis { it }
        while (true) {
            withFrameMillis { frameTime ->
                timeTicks = frameTime - startTime
            }
        }
    }

    // Generate random confetti particles on initial composition
    val colors = listOf(
        Color(0xFFEC4899), // Pink
        Color(0xFF3B82F6), // Blue
        Color(0xFF10B981), // Emerald
        Color(0xFFF59E0B), // Amber
        Color(0xFF8B5CF6), // Purple
        Color(0xFF06B6D4), // Cyan
        Color(0xFFEF4444)  // Red
    )

    // Remember particles so they are stable across ticks
    val particles = remember {
        List(85) {
            val initialX = Random.nextFloat() // percentage of width (0f to 1f)
            val initialY = Random.nextFloat() * -300f - 50f // above screen
            val speedX = Random.nextFloat() * 80f - 40f
            val speedY = Random.nextFloat() * 200f + 250f // falling down speed
            val size = Random.nextFloat() * dpToPx(12f) + dpToPx(8f)
            val shape = ConfettiShape.values()[Random.nextInt(ConfettiShape.values().size)]
            val rotationSpeed = Random.nextFloat() * 180f - 90f
            val driftFrequency = Random.nextFloat() * 0.005f + 0.002f
            val driftAmplitude = Random.nextFloat() * 2f + 1f

            ConfettiParticle(
                x = initialX,
                y = initialY,
                speedX = speedX,
                speedY = speedY,
                color = colors[Random.nextInt(colors.size)],
                size = size,
                shape = shape,
                rotationSpeed = rotationSpeed,
                driftFrequency = driftFrequency,
                driftAmplitude = driftAmplitude
            )
        }
    }

    // Keep track of previous tick to calculate delta time (dt)
    var lastTime by remember { mutableStateOf(0L) }
    val dt = if (lastTime == 0L) {
        lastTime = timeTicks
        0f
    } else {
        val delta = (timeTicks - lastTime) / 1000f
        lastTime = timeTicks
        delta.coerceIn(0f, 0.1f) // cap dt to prevent huge jumps
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alphaAnim)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasWidth = size.width
            val canvasHeight = size.height

            particles.forEach { p ->
                // Physics update
                p.y += p.speedY * dt
                // Oscillate horizontal drift
                val drift = sin(timeTicks.toFloat() * p.driftFrequency) * p.driftAmplitude * 30f
                val currentX = (p.x * canvasWidth) + p.speedX * dt * 10f + drift

                p.rotation += p.rotationSpeed * dt
                // Update 3D flipping effect
                p.scaleY += p.scaleYSpeed
                if (p.scaleY > 1f || p.scaleY < -1f) {
                    p.scaleYSpeed = -p.scaleYSpeed
                }

                // If a particle falls off the bottom, wrap it to the top so confetti stays continuous
                if (p.y > canvasHeight) {
                    p.y = Random.nextFloat() * -150f - 30f
                    p.x = Random.nextFloat()
                    p.rotation = Random.nextFloat() * 360f
                }

                // Draw each particle with rotation and scale/flip transformations
                drawParticle(
                    particle = p,
                    position = Offset(currentX, p.y),
                    rotation = p.rotation,
                    scaleY = p.scaleY
                )
            }
        }
    }
}

private fun DrawScope.drawParticle(
    particle: ConfettiParticle,
    position: Offset,
    rotation: Float,
    scaleY: Float
) {
    val size = particle.size
    
    rotate(degrees = rotation, pivot = position) {
        scale(scaleX = 1.0f, scaleY = scaleY, pivot = position) {
            when (particle.shape) {
                ConfettiShape.CIRCLE -> {
                    drawCircle(
                        color = particle.color,
                        radius = size / 2,
                        center = position
                    )
                }
                ConfettiShape.RECTANGLE -> {
                    drawRect(
                        color = particle.color,
                        topLeft = Offset(position.x - size / 2, position.y - size / 4),
                        size = Size(size, size / 2)
                    )
                }
                ConfettiShape.TRIANGLE -> {
                    val path = Path().apply {
                        moveTo(position.x, position.y - size / 2)
                        lineTo(position.x - size / 2, position.y + size / 2)
                        lineTo(position.x + size / 2, position.y + size / 2)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = particle.color
                    )
                }
            }
        }
    }
}

// Simple helper to approximate Dp to Px in preview/context-free Canvas
private fun dpToPx(dp: Float = 1f): Float {
    return dp * 2.5f // Default density multiplier approximation
}
