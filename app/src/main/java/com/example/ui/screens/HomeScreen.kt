package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.R
import com.example.data.PlayerStatEntity
import com.example.game.MatchConfig
import com.example.game.RuleSet
import com.example.ui.components.AvatarBadge
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldTable
import com.example.ui.theme.TextMutedOnDark
import com.example.ui.theme.TextOnDark

@Composable
fun HomeScreen(
    config: MatchConfig,
    topStat: PlayerStatEntity?,
    onQuickPlay29: () -> Unit,
    onQuickPlay32: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenGameLobby: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenRules: () -> Unit
) {
    Scaffold(
        containerColor = EmeraldDeep,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(EmeraldDeep, EmeraldTable, EmeraldDeep)
                    )
                )
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    // Header bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Wanderlust29",
                                style = MaterialTheme.typography.headlineMedium,
                                color = BrightGold
                            )
                            Text(
                                text = stringResource(R.string.tagline_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMutedOnDark
                            )
                        }
                        Surface(
                            onClick = onOpenSetup,
                            shape = RoundedCornerShape(50),
                            color = EmeraldCardSurface,
                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("profile_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AvatarBadge(
                                    avatarId = config.avatarId,
                                    displayName = config.playerName,
                                    size = 24.dp,
                                    borderColor = BrightGold
                                )
                                Text(
                                    text = config.playerName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextOnDark
                                )
                            }
                        }
                    }
                }

                item {
                    // Hero Banner Card
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.65f)),
                        colors = CardDefaults.cardColors(containerColor = EmeraldSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val context = LocalContext.current
                        val heroBitmap by produceState<ImageBitmap?>(initialValue = null, context) {
                            value = withContext(Dispatchers.IO) {
                                runCatching {
                                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    BitmapFactory.decodeResource(context.resources, R.drawable.img_felt_hero, bounds)
                                    var sampleSize = 1
                                    while (bounds.outWidth / sampleSize > 1280) {
                                        sampleSize *= 2
                                    }
                                    val opts = BitmapFactory.Options().apply {
                                        inSampleSize = sampleSize
                                        inPreferredConfig = Bitmap.Config.RGB_565
                                    }
                                    BitmapFactory.decodeResource(context.resources, R.drawable.img_felt_hero, opts)
                                        ?.asImageBitmap()
                                }.getOrNull()
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                        ) {
                            val bmp = heroBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = stringResource(R.string.cd_hero_banner),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.15f),
                                                EmeraldDeep.copy(alpha = 0.92f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = AntiqueGold.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, AntiqueGold)
                                ) {
                                    Text(
                                        text = "4P STANDARD 29  •  6P EXPANDED 32",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrightGold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "Two-Stage Bidding & Hidden Trump",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextOnDark
                                )
                                Text(
                                    text = "Play solo vs smart AI, compete online with global leaderboards, or link friends via Bluetooth & Wi-Fi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMutedOnDark
                                )
                            }
                        }
                    }
                }

                if (topStat != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = EmeraldCardSurface,
                            border = BorderStroke(1.dp, EmeraldHighlight)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatMini("MATCHES", "${topStat.matchesPlayed}")
                                StatMini("WINS", "${topStat.matchesWon}")
                                StatMini("BEST BID", if (topStat.highestBidWon > 0) "${topStat.highestBidWon}" else "--")
                                StatMini("STREAK", "${topStat.currentStreak}")
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Quick Start vs AI",
                        style = MaterialTheme.typography.titleMedium,
                        color = BrightGold
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickModeCard(
                            title = "4-Player 29",
                            subtitle = "32 cards · 4+4 deal\nJ(3) 9(2) A(1) 10(1)",
                            badge = "CLASSIC",
                            icon = Icons.Filled.Style,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_play_29_button"),
                            onClick = onQuickPlay29
                        )
                        QuickModeCard(
                            title = "6-Player 32",
                            subtitle = "36 cards · 4+2 deal\n8 = +1 pt below 10",
                            badge = "EXPANDED",
                            icon = Icons.Filled.Groups,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_play_32_button"),
                            onClick = onQuickPlay32
                        )
                    }
                }

                item {
                    Text(
                        text = "Multiplayer & Progression",
                        style = MaterialTheme.typography.titleMedium,
                        color = BrightGold
                    )
                }

                item {
                    MenuActionTile(
                        title = stringResource(R.string.home_online_game_lobby),
                        subtitle = "Pick 4-Player 29 or 6-Player 32 & join live online matches",
                        icon = Icons.Filled.Public,
                        highlight = true,
                        modifier = Modifier.testTag("game_lobby_button"),
                        onClick = onOpenGameLobby
                    )
                }

                item {
                    MenuActionTile(
                        title = stringResource(R.string.home_local_multiplayer),
                        subtitle = "Host or join a 4P / 6P table offline with friends",
                        icon = Icons.Filled.Wifi,
                        secondaryIcon = Icons.Filled.BluetoothConnected,
                        modifier = Modifier.testTag("local_multiplayer_button"),
                        onClick = onOpenMultiplayer
                    )
                }

                item {
                    MenuActionTile(
                        title = stringResource(R.string.home_custom_match),
                        subtitle = "Rules, audio, card back (${config.cardBackDesign.label}) & felt (${config.tableFeltTheme.label})",
                        icon = Icons.Filled.Tune,
                        modifier = Modifier.testTag("custom_setup_button"),
                        onClick = onOpenSetup
                    )
                }

                item {
                    MenuActionTile(
                        title = stringResource(R.string.home_online_leaderboards),
                        subtitle = "Cloud matchmaking, Google Sign-In & global leaderboards",
                        icon = Icons.Filled.EmojiEvents,
                        modifier = Modifier.testTag("leaderboard_button"),
                        onClick = onOpenLeaderboard
                    )
                }

                item {
                    MenuActionTile(
                        title = stringResource(R.string.home_rules_guide),
                        subtitle = "Card rankings, 29 vs 32 scoring & 4+2 bidding rules",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        modifier = Modifier.testTag("rules_guide_button"),
                        onClick = onOpenRules
                    )
                }

                item { Spacer(modifier = Modifier.height(12.dp)) }
            }
        }
    }
}

@Composable
private fun QuickModeCard(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
        border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(AntiqueGold.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = BrightGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = BrightGold,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextOnDark
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextMutedOnDark
            )
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AntiqueGold,
                    contentColor = EmeraldDeep
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Play Now", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun MenuActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    secondaryIcon: ImageVector? = null,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) EmeraldSurface else EmeraldCardSurface
        ),
        border = BorderStroke(
            width = if (highlight) 1.5.dp else 1.dp,
            color = if (highlight) AntiqueGold else EmeraldHighlight
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AntiqueGold.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = BrightGold
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextOnDark
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMutedOnDark
                )
            }
            if (secondaryIcon != null) {
                Icon(
                    imageVector = secondaryIcon,
                    contentDescription = null,
                    tint = AntiqueGold,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun StatMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = BrightGold,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMutedOnDark
        )
    }
}
