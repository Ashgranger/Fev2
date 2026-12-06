package com.ashgranger.fevro.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ashgranger.fevro.ui.theme.LocalIsDarkTheme
import com.ashgranger.fevro.ui.theme.MonoCodeStyle
import com.ashgranger.fevro.ui.theme.ShieldEmerald
import com.ashgranger.fevro.ui.theme.WarningAmber
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private enum class HopGamePhase {
    READY,
    PLAYING,
    GAME_OVER
}

private data class SignalObstacle(
    var xNorm: Float,       // 0f..1.25f across canvas width
    val widthNorm: Float,
    val heightNorm: Float,
    val isDouble: Boolean
)

/**
 * Lightweight 60fps Jetpack Compose Canvas runner game ("Fevro Hop") playable
 * while waiting for internet connectivity to return.
 */
@Composable
fun OfflineHopMiniGame(
    onPlayingStateChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val prefs = remember(context) {
        context.getSharedPreferences("fevro_offline_game", Context.MODE_PRIVATE)
    }

    var phase by remember { mutableStateOf(HopGamePhase.READY) }
    var score by remember { mutableIntStateOf(0) }
    var bestScore by remember { mutableIntStateOf(prefs.getInt("hop_best_score", 0)) }

    // Normalized physics coordinates: y = 0 at ground, positive upward (0f..1f)
    var playerY by remember { mutableFloatStateOf(0f) }
    var playerVelocity by remember { mutableFloatStateOf(0f) }
    var jumpsUsed by remember { mutableIntStateOf(0) }
    var distanceAccum by remember { mutableFloatStateOf(0f) }
    var horizonOffset by remember { mutableFloatStateOf(0f) }
    var pulsePhase by remember { mutableFloatStateOf(0f) }
    var spawnCooldown by remember { mutableFloatStateOf(0.85f) }
    val obstacles = remember { mutableStateListOf<SignalObstacle>() }

    LaunchedEffect(phase) {
        onPlayingStateChanged(phase == HopGamePhase.PLAYING)
    }
    DisposableEffect(Unit) {
        onDispose { onPlayingStateChanged(false) }
    }

    fun resetAndStart() {
        obstacles.clear()
        playerY = 0f
        playerVelocity = 2.05f
        jumpsUsed = 1
        distanceAccum = 0f
        score = 0
        spawnCooldown = 0.72f
        phase = HopGamePhase.PLAYING
    }

    fun handleTap() {
        when (phase) {
            HopGamePhase.READY -> resetAndStart()
            HopGamePhase.PLAYING -> {
                if (jumpsUsed < 2) {
                    playerVelocity = if (jumpsUsed == 0) 2.15f else 1.85f
                    jumpsUsed++
                }
            }
            HopGamePhase.GAME_OVER -> resetAndStart()
        }
    }

    // Idle gentle pulse when READY, full 60fps simulation when PLAYING
    LaunchedEffect(phase) {
        var lastNanos = 0L
        while (phase == HopGamePhase.PLAYING || phase == HopGamePhase.READY) {
            withFrameNanos { frameNanos ->
                if (lastNanos == 0L) {
                    lastNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = frameNanos
                pulsePhase += dt * 4.2f

                if (phase == HopGamePhase.READY) {
                    horizonOffset = (horizonOffset + dt * 0.14f) % 1f
                    return@withFrameNanos
                }

                // Progressive speed scaling
                val speed = (0.56f + (score * 0.0016f)).coerceAtMost(1.08f)
                horizonOffset = (horizonOffset + dt * speed * 0.55f) % 1f

                // Gravity & jump arc
                playerVelocity -= 5.8f * dt
                playerY += playerVelocity * dt
                if (playerY <= 0f) {
                    playerY = 0f
                    playerVelocity = 0f
                    jumpsUsed = 0
                }

                // Distance score
                distanceAccum += dt * 24f * (speed / 0.56f)
                val newScore = distanceAccum.toInt()
                if (newScore != score) {
                    score = newScore
                    if (score > bestScore) {
                        bestScore = score
                        prefs.edit().putInt("hop_best_score", bestScore).apply()
                    }
                }

                // Spawn obstacles with fair spacing
                spawnCooldown -= dt
                if (spawnCooldown <= 0f) {
                    val isDouble = score > 35 && Random.nextFloat() < 0.34f
                    val h = if (isDouble) 0.25f else Random.nextFloat() * 0.14f + 0.20f
                    val w = if (isDouble) 0.072f else 0.044f
                    obstacles.add(
                        SignalObstacle(
                            xNorm = 1.12f,
                            widthNorm = w,
                            heightNorm = h,
                            isDouble = isDouble
                        )
                    )
                    val minGap = (0.78f - (speed - 0.56f) * 0.35f).coerceAtLeast(0.56f)
                    spawnCooldown = minGap + Random.nextFloat() * 0.52f
                }

                // Advance obstacles & detect collision
                val playerX = 0.19f
                val playerRadiusX = 0.026f
                val playerRadiusY = 0.07f
                val iter = obstacles.listIterator()
                while (iter.hasNext()) {
                    val obs = iter.next()
                    obs.xNorm -= speed * dt
                    if (obs.xNorm + obs.widthNorm < -0.1f) {
                        iter.remove()
                        continue
                    }
                    // Forgiving hitbox for fun feel
                    val obsCenterX = obs.xNorm + obs.widthNorm * 0.5f
                    val hitX = abs(playerX - obsCenterX) < (playerRadiusX + obs.widthNorm * 0.38f)
                    val hitY = playerY < (obs.heightNorm - playerRadiusY * 0.35f)
                    if (hitX && hitY) {
                        phase = HopGamePhase.GAME_OVER
                        break
                    }
                }
            }
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val skyTop = if (isDark) Color(0xFF0E1526) else Color(0xFFEAF1FB)
    val skyBottom = if (isDark) Color(0xFF172238) else Color(0xFFF7FAFF)
    val groundLine = MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.45f else 0.55f)
    val ridgeColor = primary.copy(alpha = if (isDark) 0.14f else 0.10f)
    val obstacleColor = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
    val sparkGlow = if (isDark) ShieldEmerald else primary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = when (phase) {
                    HopGamePhase.READY -> "Tap the arena to jump (double-tap to double jump)"
                    HopGamePhase.PLAYING -> "Tap to leap over signal barriers"
                    HopGamePhase.GAME_OVER -> "Signal interrupted • Tap arena to try again"
                },
                style = MaterialTheme.typography.labelSmall,
                color = onSurfaceMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "HI $bestScore",
                    style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = onSurfaceMuted
                )
                Text(
                    text = score.toString().padStart(4, '0'),
                    style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold),
                    color = primary
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = skyBottom,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
                .clip(RoundedCornerShape(18.dp))
                .semantics { contentDescription = "Fevro Hop offline mini-game. Tap to jump." }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { handleTap() })
                }
                .testTag("offline_mini_game_canvas")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val groundY = h * 0.80f

                    // Ambient sky gradient
                    drawRect(
                        brush = Brush.verticalGradient(listOf(skyTop, skyBottom))
                    )

                    // Parallax geometric signal wave horizon
                    val wavePath = Path().apply {
                        moveTo(0f, groundY)
                        val steps = 28
                        for (i in 0..steps) {
                            val frac = i / steps.toFloat()
                            val x = frac * w
                            val wave = sin((frac * 6.283f * 1.5f) + horizonOffset * 6.283f).toFloat()
                            val ridgeY = groundY - h * (0.14f + 0.05f * wave)
                            lineTo(x, ridgeY)
                        }
                        lineTo(w, groundY)
                        close()
                    }
                    drawPath(path = wavePath, color = ridgeColor)

                    // Ground rail + scrolling dashes
                    drawLine(
                        color = groundLine,
                        start = Offset(0f, groundY),
                        end = Offset(w, groundY),
                        strokeWidth = 2f
                    )
                    val dashStep = w / 10f
                    val shift = (horizonOffset * w) % dashStep
                    for (i in -1..11) {
                        val dx = i * dashStep - shift
                        drawLine(
                            color = groundLine.copy(alpha = 0.55f),
                            start = Offset(dx, groundY + h * 0.075f),
                            end = Offset(dx + dashStep * 0.42f, groundY + h * 0.075f),
                            strokeWidth = 2f
                        )
                    }

                    // Signal barrier obstacles
                    obstacles.forEach { obs ->
                        val ox = obs.xNorm * w
                        val ow = obs.widthNorm * w
                        val oh = obs.heightNorm * h
                        val oy = groundY - oh
                        if (obs.isDouble) {
                            val pillarW = ow * 0.43f
                            drawRoundRect(
                                color = obstacleColor,
                                topLeft = Offset(ox, oy + oh * 0.14f),
                                size = Size(pillarW, oh * 0.86f),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                            drawRoundRect(
                                color = WarningAmber,
                                topLeft = Offset(ox + ow - pillarW, oy),
                                size = Size(pillarW, oh),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        } else {
                            drawRoundRect(
                                color = obstacleColor,
                                topLeft = Offset(ox, oy),
                                size = Size(ow, oh),
                                cornerRadius = CornerRadius(8f, 8f)
                            )
                            drawCircle(
                                color = WarningAmber.copy(alpha = 0.35f),
                                radius = ow * 0.55f,
                                center = Offset(ox + ow * 0.5f, oy + 6f)
                            )
                        }
                    }

                    // Player Fevro Spark orb
                    val px = w * 0.19f
                    val radius = (h * 0.078f).coerceIn(9f, 15f)
                    val hoverBob = if (phase == HopGamePhase.READY) {
                        sin(pulsePhase).toFloat() * 4f
                    } else 0f
                    val py = groundY - radius - (playerY * h * 0.58f) + hoverBob

                    // Soft shadow on ground
                    val shadowScale = (1f - playerY * 0.65f).coerceIn(0.35f, 1f)
                    drawOval(
                        color = onSurface.copy(alpha = 0.14f * shadowScale),
                        topLeft = Offset(px - radius * 1.05f * shadowScale, groundY - 3f),
                        size = Size(radius * 2.1f * shadowScale, 6f)
                    )

                    // Outer aura
                    drawCircle(
                        color = sparkGlow.copy(alpha = 0.24f),
                        radius = radius * 1.55f,
                        center = Offset(px, py)
                    )
                    // Core orb
                    drawCircle(
                        color = sparkGlow,
                        radius = radius,
                        center = Offset(px, py)
                    )
                    // Inner highlight ring
                    drawCircle(
                        color = Color.White.copy(alpha = 0.78f),
                        radius = radius * 0.45f,
                        center = Offset(px - radius * 0.22f, py - radius * 0.22f),
                        style = Stroke(width = 2.2f)
                    )
                }

                if (phase != HopGamePhase.PLAYING) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = if (phase == HopGamePhase.READY) "Tap to Play" else "Score $score • Tap to Retry",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}
