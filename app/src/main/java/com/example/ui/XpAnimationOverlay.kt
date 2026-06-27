package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GamificationProfile
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Represent a particle in the XP burst firework animation.
 */
private class XpParticle(
    val angle: Double,
    val speed: Float,
    val color: Color,
    val size: Float,
    val rotationSpeed: Float
)

@Composable
fun XpAnimationOverlay(
    xpAmount: Int,
    profile: GamificationProfile,
    onDismiss: () -> Unit
) {
    var isVisible by remember { mutableStateOf(false) }
    
    // Auto dismiss after a short delay
    LaunchedEffect(xpAmount) {
        isVisible = true
        delay(2200) // Keep the celebration visible for 2.2 seconds
        isVisible = false
        delay(300)  // wait for fade out animation
        onDismiss()
    }

    // Scale animation for the central badge
    val scaleAnim by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.3f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "scale"
    )

    // Alpha animation for the overlay background
    val alphaAnim by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "alpha"
    )

    // Rotation and translation animations for fireworks/sparks
    val particleProgress by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 2000, easing = LinearOutSlowInEasing),
        label = "particles"
    )

    // Generate random particles once
    val particles = remember(xpAmount) {
        List(35) {
            val angle = Random.nextDouble(0.0, 2 * Math.PI)
            val speed = Random.nextFloat() * 250f + 100f
            val size = Random.nextFloat() * 14f + 6f
            val rotationSpeed = Random.nextFloat() * 360f - 180f
            val color = when (Random.nextInt(4)) {
                0 -> Color(0xFFFFD700) // Gold
                1 -> Color(0xFF10B981) // Emerald Green
                2 -> Color(0xFF8B5CF6) // Lavender Purple
                else -> Color(0xFFF59E0B) // Amber
            }
            XpParticle(angle, speed, color, size, rotationSpeed)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = alphaAnim }
            .background(Color.Black.copy(alpha = 0.75f))
            .clickable { isVisible = false }, // dismiss on click
        contentAlignment = Alignment.Center
    ) {
        // Particle canvas for sparkles bursting out from the center
        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val center = Offset(size.width / 2, size.height / 2)
            particles.forEach { p ->
                val dist = p.speed * particleProgress
                val x = center.x + (cos(p.angle) * dist).toFloat()
                // Apply a slight gravity effect dragging them down as they progress
                val y = center.y + (sin(p.angle) * dist).toFloat() + (80f * particleProgress * particleProgress)
                
                // Fade out particles towards the end of the animation
                val pAlpha = (1f - particleProgress).coerceIn(0f, 1f)
                
                drawCircle(
                    color = p.color,
                    radius = p.size * (1f - particleProgress * 0.5f),
                    center = Offset(x, y),
                    alpha = pAlpha
                )
            }
        }

        // Central celebration card
        Column(
            modifier = Modifier
                .scale(scaleAnim)
                .widthIn(max = 320.dp)
                .padding(24.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF232533),
                            Color(0xFF151622)
                        )
                    )
                )
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF8B5CF6).copy(alpha = 0.15f),
                            Color.Transparent
                        )
                    )
                )
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Shiny rotating/glowing icon badge
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFFD700),
                                Color(0xFF8B5CF6)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(36.dp)
                        .graphicsLayer {
                            rotationZ = particleProgress * 360f
                        }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Large beautifully styled "+XP" indicator
            Text(
                text = "+$xpAmount XP",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 40.sp,
                    fontFamily = FontFamily.Monospace,
                    shadow = Shadow(
                        color = Color(0xFFFFD700).copy(alpha = 0.6f),
                        blurRadius = 12f,
                        offset = Offset(0f, 4f)
                    )
                ),
                color = Color(0xFFFFD700),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Cheerful status subtitle
            Text(
                text = when {
                    xpAmount >= 50 -> "Великолепное достижение!"
                    xpAmount >= 20 -> "Отличная работа!"
                    else -> "Опыт получен!"
                },
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            // XP level state and modern progress bar within the overlay
            val nextLevelXp = profile.level * 100
            val progressPercent = (profile.currentXp.toFloat() / nextLevelXp).coerceIn(0f, 1f)
            
            // Animated progress filling up
            val animatedProgress by animateFloatAsState(
                targetValue = progressPercent,
                animationSpec = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                label = "xpProgressBar"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Уровень ${profile.level}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White.copy(alpha = 0.7f),
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "${profile.currentXp} / $nextLevelXp XP",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.White.copy(alpha = 0.7f),
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Custom glowing progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.White.copy(alpha = 0.1f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF8B5CF6),
                                    Color(0xFFFFD700)
                                )
                            )
                        )
                )
            }
        }
    }
}
