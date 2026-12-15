package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.R
import com.example.game.AiDifficulty
import com.example.game.AvatarCatalog
import com.example.game.CardBackDesign
import com.example.game.MatchConfig
import com.example.game.Rank
import com.example.game.RuleSet
import com.example.game.Suit
import com.example.game.TableFeltTheme
import com.example.ui.components.AvatarBadge
import com.example.ui.components.AvatarStudioDialog
import com.example.ui.components.CardBackView
import com.example.ui.components.PlayingCard
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldTable
import com.example.ui.theme.TextMutedOnDark
import com.example.ui.theme.TextOnDark
import com.example.ui.theme.toPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchSetupScreen(
    config: MatchConfig,
    onUpdateConfig: ((MatchConfig) -> MatchConfig) -> Unit,
    onStartMatch: () -> Unit,
    onBack: () -> Unit
) {
    var showAvatarStudio by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = EmeraldDeep,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Match Setup",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BrightGold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("setup_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextOnDark
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = EmeraldDeep)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(EmeraldDeep, EmeraldTable)))
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                        border = BorderStroke(1.dp, EmeraldHighlight)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Player Profile & Avatar",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrightGold
                            )
                            val avatarSpec = remember(config.avatarId, config.playerName) {
                                AvatarCatalog.resolve(config.avatarId, fallbackSeedName = config.playerName)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AvatarBadge(
                                    avatarId = config.avatarId,
                                    displayName = config.playerName,
                                    size = 56.dp,
                                    isActiveTurn = true
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = avatarSpec.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextOnDark
                                    )
                                    Text(
                                        text = if (avatarSpec.isGenerated) "Custom Generated Crest" else "Classic Parlor Crest",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMutedOnDark
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showAvatarStudio = true },
                                    border = BorderStroke(1.dp, AntiqueGold),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("setup_customize_avatar_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = BrightGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(" Avatar", color = BrightGold)
                                }
                            }
                            OutlinedTextField(
                                value = config.playerName,
                                onValueChange = { name ->
                                    if (name.length <= 18) {
                                        onUpdateConfig { it.copy(playerName = name) }
                                    }
                                },
                                singleLine = true,
                                placeholder = { Text("Enter display name") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AntiqueGold,
                                    unfocusedBorderColor = EmeraldHighlight,
                                    focusedTextColor = TextOnDark,
                                    unfocusedTextColor = TextOnDark
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_name_input")
                            )
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                        border = BorderStroke(1.dp, EmeraldHighlight)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Rule Set",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrightGold
                            )
                            RuleSet.entries.forEach { rule ->
                                val selected = config.ruleSet == rule
                                Card(
                                    onClick = { onUpdateConfig { it.copy(ruleSet = rule) } },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) EmeraldHighlight else EmeraldDeep
                                    ),
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) AntiqueGold else EmeraldHighlight
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ruleset_${rule.name}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = rule.fullLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) BrightGold else TextOnDark
                                        )
                                        Text(
                                            text = if (rule == RuleSet.STANDARD_29) {
                                                "2 Teams of 2 · 32 cards · 4 dealt -> bid -> 4 dealt -> final bid · Last trick +1"
                                            } else {
                                                "2 Teams of 3 · 36 cards · 4 dealt -> bid -> 2 dealt -> final bid · 8 = 1 pt below Ace & 10"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMutedOnDark
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                        border = BorderStroke(1.dp, EmeraldHighlight)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Target Match Score",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrightGold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                listOf(4, 6, 8).forEach { target ->
                                    val selected = config.targetMatchPoints == target
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onUpdateConfig { it.copy(targetMatchPoints = target) } },
                                        label = { Text("$target Points") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AntiqueGold,
                                            selectedLabelColor = EmeraldDeep,
                                            labelColor = TextOnDark
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pair (Marriage) Bonus",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextOnDark
                                    )
                                    Text(
                                        text = "Holding K + Q of trump at reveal shifts bid target by 4",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMutedOnDark
                                    )
                                }
                                Switch(
                                    checked = config.pairBonusEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateConfig { it.copy(pairBonusEnabled = enabled) }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = EmeraldDeep,
                                        checkedTrackColor = AntiqueGold
                                    )
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Table Sound Effects",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextOnDark
                                    )
                                    Text(
                                        text = "Audio cues for dealing, bids, trump reveals, and tricks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMutedOnDark
                                    )
                                }
                                Switch(
                                    checked = config.soundEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateConfig { it.copy(soundEnabled = enabled) }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = EmeraldDeep,
                                        checkedTrackColor = AntiqueGold
                                    ),
                                    modifier = Modifier.testTag("sound_effects_switch")
                                )
                            }

                            Text(
                                text = "AI Opponent Skill",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextOnDark
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AiDifficulty.entries.forEach { diff ->
                                    val selected = config.aiDifficulty == diff
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onUpdateConfig { it.copy(aiDifficulty = diff) } },
                                        label = { Text(diff.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AntiqueGold,
                                            selectedLabelColor = EmeraldDeep,
                                            labelColor = TextOnDark
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    TableAppearanceSettingsCard(
                        selectedCardBack = config.cardBackDesign,
                        selectedFeltTheme = config.tableFeltTheme,
                        onSelectCardBack = { design ->
                            onUpdateConfig { it.copy(cardBackDesign = design) }
                        },
                        onSelectFeltTheme = { felt ->
                            onUpdateConfig { it.copy(tableFeltTheme = felt) }
                        }
                    )
                }

                item {
                    Button(
                        onClick = onStartMatch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AntiqueGold,
                            contentColor = EmeraldDeep
                        ),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_custom_match_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Text(
                            text = "  Deal ${config.ruleSet.shortTitle} Match",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }

    if (showAvatarStudio) {
        AvatarStudioDialog(
            playerName = config.playerName,
            currentAvatarId = config.avatarId,
            onSelectAvatar = { newId ->
                onUpdateConfig { it.copy(avatarId = newId) }
            },
            onDismiss = { showAvatarStudio = false }
        )
    }
}

@Composable
private fun TableAppearanceSettingsCard(
    selectedCardBack: CardBackDesign,
    selectedFeltTheme: TableFeltTheme,
    onSelectCardBack: (CardBackDesign) -> Unit,
    onSelectFeltTheme: (TableFeltTheme) -> Unit
) {
    val activeFelt = selectedFeltTheme.toPalette()

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
        border = BorderStroke(1.dp, EmeraldHighlight),
        modifier = Modifier.testTag("appearance_settings_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Table & Deck Appearance",
                style = MaterialTheme.typography.titleMedium,
                color = BrightGold
            )

            // Live miniature felt + deck preview
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, activeFelt.railAccent.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(activeFelt.surface, activeFelt.table, activeFelt.deep)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "LIVE TABLE PREVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrightGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = selectedFeltTheme.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextOnDark
                            )
                            Text(
                                text = "${selectedCardBack.label} Deck · ${selectedCardBack.tagline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMutedOnDark
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy((-10).dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CardBackView(
                                width = 44.dp,
                                height = 64.dp,
                                cardBackDesign = selectedCardBack
                            )
                            PlayingCard(
                                rank = Rank.JACK,
                                suit = Suit.SPADES,
                                faceUp = true,
                                width = 44.dp,
                                height = 64.dp,
                                cardBackDesign = selectedCardBack
                            )
                        }
                    }
                }
            }

            Text(
                text = "Card Deck Back",
                style = MaterialTheme.typography.titleSmall,
                color = TextOnDark
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CardBackDesign.entries.forEach { design ->
                    val selected = selectedCardBack == design
                    Card(
                        onClick = { onSelectCardBack(design) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) EmeraldHighlight else EmeraldDeep
                        ),
                        border = BorderStroke(
                            width = if (selected) 1.6.dp else 1.dp,
                            color = if (selected) BrightGold else EmeraldHighlight
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("card_back_${design.name}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CardBackView(
                                width = 40.dp,
                                height = 56.dp,
                                cardBackDesign = design
                            )
                            Text(
                                text = design.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) BrightGold else TextOnDark,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Text(
                text = "Table Felt Color",
                style = MaterialTheme.typography.titleSmall,
                color = TextOnDark
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TableFeltTheme.entries.forEach { theme ->
                    val selected = selectedFeltTheme == theme
                    val palette = theme.toPalette()
                    Card(
                        onClick = { onSelectFeltTheme(theme) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) EmeraldHighlight else EmeraldDeep
                        ),
                        border = BorderStroke(
                            width = if (selected) 1.6.dp else 1.dp,
                            color = if (selected) BrightGold else EmeraldHighlight
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("felt_theme_${theme.name}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(palette.surface, palette.deep)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = androidx.compose.ui.graphics.Color.Transparent,
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) BrightGold else palette.railAccent.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier.size(34.dp)
                                ) {}
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "${theme.label} selected",
                                        tint = BrightGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = theme.label.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) BrightGold else TextOnDark,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
