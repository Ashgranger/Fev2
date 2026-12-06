package com.ashgranger.fevro.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashgranger.fevro.R
import com.ashgranger.fevro.ui.theme.LocalIsDarkTheme
import com.ashgranger.fevro.ui.theme.ShieldEmerald
import com.ashgranger.fevro.ui.theme.WarningAmber

/**
 * Floating pill shown gracefully while browsing when the device loses internet
 * (without wiping out an already-loaded page) and briefly when connectivity returns.
 */
@Composable
fun NetworkStatusBanner(
    visible: Boolean,
    isOnline: Boolean,
    transportLabel: String,
    savedReadingCount: Int,
    slideFromTop: Boolean,
    onOpenNetworkSettings: () -> Unit,
    onOpenReadingList: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent by animateColorAsState(
        targetValue = if (isOnline) ShieldEmerald else WarningAmber,
        animationSpec = tween(260),
        label = "network_banner_accent"
    )
    val containerColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.97f)
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
            initialOffsetY = { if (slideFromTop) -it else it }
        ) + fadeIn(tween(180)),
        exit = slideOutVertically(
            animationSpec = tween(180),
            targetOffsetY = { if (slideFromTop) -it else it }
        ) + fadeOut(tween(140)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = containerColor,
            border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.52f else 0.45f)),
            shadowElevation = if (isDark) 6.dp else 4.dp,
            tonalElevation = 2.dp,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .testTag(if (isOnline) "network_back_online_banner" else "network_offline_banner")
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 12.dp,
                    end = if (isOnline) 14.dp else 6.dp,
                    top = 6.dp,
                    bottom = 6.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = if (isDark) 0.20f else 0.14f))
                ) {
                    Icon(
                        imageVector = if (isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                        contentDescription = if (isOnline) "Back online" else "No internet connection",
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Text(
                    text = if (isOnline) {
                        "${stringResource(R.string.offline_banner_reconnected)} • $transportLabel"
                    } else {
                        stringResource(R.string.offline_banner_message)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (!isOnline) {
                    if (savedReadingCount > 0) {
                        TextButton(
                            onClick = onOpenReadingList,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("offline_banner_reading_list_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Saved")
                        }
                    }

                    TextButton(
                        onClick = onOpenNetworkSettings,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("offline_banner_settings_button")
                    ) {
                        Text("Settings")
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("offline_banner_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss offline notice",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
