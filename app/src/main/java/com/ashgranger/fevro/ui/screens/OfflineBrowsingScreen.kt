package com.ashgranger.fevro.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashgranger.fevro.R
import com.ashgranger.fevro.data.ReadingListEntity
import com.ashgranger.fevro.ui.components.OfflineHopMiniGame
import com.ashgranger.fevro.ui.theme.LocalIsDarkTheme
import com.ashgranger.fevro.ui.theme.MonoCodeStyle
import com.ashgranger.fevro.ui.theme.ShieldEmerald
import com.ashgranger.fevro.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen, atmospheric offline browsing experience shown when a tab cannot
 * reach the internet. Adapts seamlessly to Light, Dark, AMOLED, and Incognito themes,
 * offers native Android Network Settings access, surfaces saved offline Reading List
 * articles, and includes the playable Fevro Hop mini-game.
 */
@Composable
fun OfflineBrowsingScreen(
    url: String,
    displayHost: String,
    isOnline: Boolean,
    transportLabel: String,
    readingList: List<ReadingListEntity>,
    onRetry: () -> Unit,
    onOpenNetworkSettings: () -> Unit,
    onGoHome: () -> Unit,
    onOpenReadingList: () -> Unit,
    onOpenOfflineArticle: (ReadingListEntity) -> Unit,
    onGameActiveChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val primary = MaterialTheme.colorScheme.primary
    val bgColor = MaterialTheme.colorScheme.background

    var isCheckingConnection by remember { mutableStateOf(false) }
    var isGameExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(isCheckingConnection) {
        if (isCheckingConnection) {
            delay(950)
            isCheckingConnection = false
        }
    }

    val accentGlowColor by animateColorAsState(
        targetValue = when {
            isOnline -> ShieldEmerald
            isCheckingConnection -> primary
            else -> if (isDark) Color(0xFF60A5FA) else primary
        },
        animationSpec = tween(350),
        label = "offline_accent_glow"
    )

    val cardSurface = if (isDark) {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    }

    val offlinePreviewArticles = remember(readingList) {
        readingList.take(3)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                // Atmospheric radial aura behind the signal beacon
                val auraCenter = Offset(size.width * 0.5f, size.height * 0.22f)
                val auraRadius = size.minDimension * 0.78f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentGlowColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                            primary.copy(alpha = if (isDark) 0.06f else 0.04f),
                            Color.Transparent
                        ),
                        center = auraCenter,
                        radius = auraRadius
                    ),
                    radius = auraRadius,
                    center = auraCenter
                )
            }
            .testTag("offline_browsing_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(Modifier.height(4.dp))

                // 1. Live Signal Beacon Animated Canvas
                OfflineSignalBeacon(
                    isOnline = isOnline,
                    isChecking = isCheckingConnection,
                    accentColor = accentGlowColor
                )

                // 2. Live Status Pill
                val statusDotColor = when {
                    isOnline -> ShieldEmerald
                    isCheckingConnection -> primary
                    else -> WarningAmber
                }
                val statusText = when {
                    isOnline -> "${stringResource(R.string.offline_status_reconnected)} ($transportLabel)"
                    isCheckingConnection -> stringResource(R.string.offline_status_checking)
                    else -> stringResource(R.string.offline_status_waiting)
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusDotColor.copy(alpha = if (isDark) 0.16f else 0.12f),
                    border = BorderStroke(1.dp, statusDotColor.copy(alpha = 0.38f)),
                    modifier = Modifier.testTag("offline_status_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isCheckingConnection) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = primary,
                                modifier = Modifier.size(12.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 3. Headline, Calm Description & Queued URL Pill
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = if (isOnline) "Connection restored" else stringResource(R.string.offline_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (isOnline) {
                            "Your internet is back. Tap below to finish loading this page."
                        } else {
                            stringResource(R.string.offline_subtitle)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // Queued target host pill
                if (url.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                if (displayHost.isNotBlank()) {
                                    Text(
                                        text = displayHost,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = url,
                                    style = MonoCodeStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 4. Primary & Secondary Actions (48dp+ touch targets)
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            isCheckingConnection = true
                            onRetry()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = if (isOnline) {
                            ButtonDefaults.buttonColors(
                                containerColor = ShieldEmerald,
                                contentColor = Color.White
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("offline_retry_button")
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isOnline) {
                                stringResource(R.string.offline_load_page_now)
                            } else {
                                stringResource(R.string.offline_try_again)
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenNetworkSettings,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("offline_network_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SettingsEthernet,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.offline_network_settings),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onGoHome,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("offline_go_home_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.go_home),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 5. Expandable "Fevro Hop" Playable Offline Mini-Game Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = cardSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isGameExpanded) {
                            primary.copy(alpha = 0.42f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    tonalElevation = if (isDark) 2.dp else 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("offline_game_card")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    isGameExpanded = !isGameExpanded
                                    if (!isGameExpanded) onGameActiveChanged(false)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("offline_game_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(primary.copy(alpha = if (isDark) 0.18f else 0.12f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsEsports,
                                    contentDescription = "Play Fevro Hop mini-game",
                                    tint = primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.offline_game_title),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.offline_game_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (isGameExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (isGameExpanded) "Collapse mini-game" else "Expand mini-game",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(
                            visible = isGameExpanded,
                            enter = expandVertically(spring()) + fadeIn(tween(180)),
                            exit = shrinkVertically(spring()) + fadeOut(tween(120))
                        ) {
                            OfflineHopMiniGame(
                                onPlayingStateChanged = onGameActiveChanged,
                                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                            )
                        }
                    }
                }

                // 6. Saved Offline Reading List Shelf
                if (offlinePreviewArticles.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cardSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = if (isDark) 2.dp else 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offline_reading_list_shelf")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OfflinePin,
                                        contentDescription = null,
                                        tint = ShieldEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.offline_read_saved_title),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                TextButton(
                                    onClick = onOpenReadingList,
                                    modifier = Modifier.testTag("offline_view_all_reading_list")
                                ) {
                                    Text("View all (${readingList.size})")
                                }
                            }

                            offlinePreviewArticles.forEach { item ->
                                Surface(
                                    onClick = { onOpenOfflineArticle(item) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("offline_saved_article_${item.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(ShieldEmerald.copy(alpha = 0.14f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoStories,
                                                contentDescription = null,
                                                tint = ShieldEmerald,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${item.siteName.ifBlank { "Saved page" }} • ${item.readingMinutes} min read",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = onOpenReadingList,
                        shape = RoundedCornerShape(18.dp),
                        color = cardSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offline_reading_list_tip")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                contentDescription = null,
                                tint = ShieldEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Tip: Save articles to Reading List to read cleanly without internet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun OfflineSignalBeacon(
    isOnline: Boolean,
    isChecking: Boolean,
    accentColor: Color
) {
    val isDark = LocalIsDarkTheme.current
    val infiniteTransition = rememberInfiniteTransition(label = "offline_beacon")
    val waveProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isChecking) 1200 else 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_wave"
    )
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isChecking) 2400 else 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_orbit"
    )
    val medallionScale by animateFloatAsState(
        targetValue = if (isOnline) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f),
        label = "medallion_scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(144.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.48f
            val baseR = size.minDimension * 0.25f

            // Two staggered breathing radar rings
            listOf(waveProgress, (waveProgress + 0.5f) % 1f).forEach { p ->
                val radius = baseR + (maxR - baseR) * p
                val alpha = (1f - p) * (if (isDark) 0.42f else 0.34f)
                drawCircle(
                    color = accentColor.copy(alpha = alpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 2.2f)
                )
            }

            // Subtle static orbit track
            val orbitR = size.minDimension * 0.39f
            drawCircle(
                color = accentColor.copy(alpha = if (isDark) 0.16f else 0.14f),
                radius = orbitR,
                center = center,
                style = Stroke(width = 1.2f)
            )

            // Gently orbiting signal particle
            val rad = Math.toRadians(orbitAngle.toDouble())
            val dotPos = Offset(
                x = center.x + (orbitR * cos(rad)).toFloat(),
                y = center.y + (orbitR * sin(rad)).toFloat()
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.32f),
                radius = 9f,
                center = dotPos
            )
            drawCircle(
                color = accentColor,
                radius = 4.2f,
                center = dotPos
            )
        }

        // Central frosted medallion
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .scale(medallionScale)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isDark) 0.26f else 0.18f),
                            MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.92f else 0.98f)
                        )
                    )
                )
                .border(1.4.dp, accentColor.copy(alpha = 0.52f), CircleShape)
        ) {
            Icon(
                imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                contentDescription = if (isOnline) "Connected to internet" else "No internet connection",
                tint = accentColor,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
