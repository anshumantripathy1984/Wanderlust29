package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.AvatarCatalog
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.Royal29Theme
import com.example.ui.theme.TeamAGold
import com.example.ui.theme.TeamBRuby
import com.example.ui.theme.TextMutedOnDark
import com.example.ui.theme.TextOnDark
import androidx.compose.foundation.layout.heightIn

enum class ConnectionStatus(val label: String) {
    CONNECTED("Connected"),
    CONNECTING("Connecting"),
    WAITING("Waiting"),
    AI_BOT("AI Ready"),
    OFFLINE("Offline")
}

@Composable
fun PlayerAvatar(
    username: String,
    connectionStatus: ConnectionStatus,
    modifier: Modifier = Modifier,
    avatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID,
    avatarSize: Dp = 44.dp,
    isHost: Boolean = false,
    isAi: Boolean = false,
    subtitle: String? = null,
    accentColor: Color = AntiqueGold,
    compact: Boolean = false,
    actionLabel: String? = null,
    actionTestTag: String = "player_avatar_action_button",
    onActionClick: (() -> Unit)? = null
) {
    val statusColor = when (connectionStatus) {
        ConnectionStatus.CONNECTED -> com.example.ui.theme.StatusConnectedGreen
        ConnectionStatus.CONNECTING -> BrightGold
        ConnectionStatus.WAITING -> AntiqueGold
        ConnectionStatus.AI_BOT -> com.example.ui.theme.StatusAiSlate
        ConnectionStatus.OFFLINE -> TeamBRuby
    }

    val pulseAlpha = if (connectionStatus == ConnectionStatus.CONNECTING || connectionStatus == ConnectionStatus.WAITING) {
        val transition = rememberInfiniteTransition(label = "status_pulse")
        val animated by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        )
        animated
    } else {
        1f
    }

    val sanitizedTag = rememberSanitizedTag(username)

    if (compact) {
        Column(
            modifier = modifier
                .widthIn(min = 76.dp, max = 104.dp)
                .testTag("player_avatar_$sanitizedTag"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            AvatarCircleWithBadge(
                avatarId = avatarId,
                username = username,
                avatarSize = avatarSize,
                isHost = isHost,
                isAi = isAi,
                isActive = connectionStatus == ConnectionStatus.CONNECTED,
                accentColor = accentColor,
                statusColor = statusColor,
                statusAlpha = pulseAlpha,
                statusDescription = "$username ${connectionStatus.label}"
            )
            Text(
                text = username.ifBlank { "Player" },
                style = MaterialTheme.typography.labelMedium,
                color = TextOnDark,
                fontWeight = if (isHost) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isHost) "Host · ${connectionStatus.label}" else connectionStatus.label,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("player_avatar_$sanitizedTag"),
            shape = RoundedCornerShape(14.dp),
            color = EmeraldDeep.copy(alpha = 0.72f),
            border = BorderStroke(
                width = 1.dp,
                color = if (connectionStatus == ConnectionStatus.CONNECTED) {
                    accentColor.copy(alpha = 0.55f)
                } else {
                    EmeraldHighlight
                }
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AvatarCircleWithBadge(
                        avatarId = avatarId,
                        username = username,
                        avatarSize = avatarSize,
                        isHost = isHost,
                        isAi = isAi,
                        isActive = connectionStatus == ConnectionStatus.CONNECTED,
                        accentColor = accentColor,
                        statusColor = statusColor,
                        statusAlpha = pulseAlpha,
                        statusDescription = "$username ${connectionStatus.label}"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = username.ifBlank { "Player" },
                                style = MaterialTheme.typography.titleSmall,
                                color = TextOnDark,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isHost) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = AntiqueGold.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.65f))
                                ) {
                                    Text(
                                        text = "HOST",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrightGold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMutedOnDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onActionClick != null && !actionLabel.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onActionClick,
                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(actionTestTag)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Brush,
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = " $actionLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrightGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(pulseAlpha)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = connectionStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarCircleWithBadge(
    avatarId: String,
    username: String,
    avatarSize: Dp,
    isHost: Boolean,
    isAi: Boolean,
    isActive: Boolean,
    accentColor: Color,
    statusColor: Color,
    statusAlpha: Float,
    statusDescription: String
) {
    val badgeSize = (avatarSize * 0.30f).coerceIn(11.dp, 16.dp)
    Box(
        modifier = Modifier.size(avatarSize),
        contentAlignment = Alignment.Center
    ) {
        AvatarBadge(
            avatarId = avatarId,
            displayName = username,
            size = avatarSize,
            borderColor = if (isActive) accentColor else EmeraldHighlight,
            isActiveTurn = isHost && isActive,
            isAi = isAi
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(badgeSize)
                .alpha(statusAlpha)
                .clip(CircleShape)
                .background(statusColor)
                .border(2.dp, EmeraldDeep, CircleShape)
                .semantics { contentDescription = statusDescription }
        )
    }
}

private fun rememberSanitizedTag(raw: String): String {
    return raw.trim()
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .ifEmpty { "player" }
}

@Preview(showBackground = true, backgroundColor = 0xFF07251B)
@Composable
private fun PlayerAvatarRowPreview() {
    Royal29Theme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlayerAvatar(
                username = "Anshuman",
                connectionStatus = ConnectionStatus.CONNECTED,
                isHost = true,
                subtitle = "Seat 1 · Team A",
                accentColor = TeamAGold
            )
            PlayerAvatar(
                username = "Meera",
                connectionStatus = ConnectionStatus.CONNECTING,
                subtitle = "Seat 2 · Team B",
                accentColor = TeamBRuby
            )
            PlayerAvatar(
                username = "Kabir (AI)",
                connectionStatus = ConnectionStatus.AI_BOT,
                isAi = true,
                subtitle = "Seat 3 · Auto-fill",
                accentColor = TeamAGold
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF07251B)
@Composable
private fun PlayerAvatarCompactPreview() {
    Royal29Theme {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PlayerAvatar(
                username = "You",
                connectionStatus = ConnectionStatus.CONNECTED,
                isHost = true,
                compact = true,
                accentColor = TeamAGold
            )
            PlayerAvatar(
                username = "Rohan",
                connectionStatus = ConnectionStatus.WAITING,
                compact = true,
                accentColor = TeamBRuby
            )
            PlayerAvatar(
                username = "OfflinePeer",
                connectionStatus = ConnectionStatus.OFFLINE,
                compact = true,
                accentColor = TeamBRuby
            )
        }
    }
}
