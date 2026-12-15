package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.game.AvatarCatalog
import com.example.game.AvatarEmblem
import com.example.game.AvatarFrameStyle
import com.example.game.AvatarPaletteStyle
import com.example.game.AvatarPattern
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.TextMutedOnDark
import com.example.ui.theme.TextOnDark

@Composable
fun AvatarStudioDialog(
    playerName: String,
    currentAvatarId: String,
    onSelectAvatar: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draftAvatarId by remember(currentAvatarId) {
        mutableStateOf(AvatarCatalog.sanitizeId(currentAvatarId))
    }
    val draftSpec = remember(draftAvatarId, playerName) {
        AvatarCatalog.resolve(draftAvatarId, fallbackSeedName = playerName)
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
            border = BorderStroke(1.5.dp, AntiqueGold),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("avatar_studio_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Player Avatar Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = BrightGold
                )

                // Live Preview Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldDeep,
                    border = BorderStroke(1.dp, EmeraldHighlight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AvatarBadge(
                            avatarId = draftAvatarId,
                            displayName = playerName,
                            size = 72.dp,
                            isActiveTurn = true
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = playerName.ifBlank { "Player" },
                                style = MaterialTheme.typography.titleMedium,
                                color = TextOnDark,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = draftSpec.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrightGold
                            )
                            Text(
                                text = if (draftSpec.isGenerated) {
                                    "Generated · ${draftSpec.pattern.label} · ${draftSpec.frame.label}"
                                } else {
                                    "Classic Parlor Emblem"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMutedOnDark
                            )
                        }
                    }
                }

                // Procedural Unique Avatar Generator + Trait Tuners
                Button(
                    onClick = {
                        draftAvatarId = AvatarCatalog.generateUnique(currentId = draftAvatarId).id
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldSurface,
                        contentColor = BrightGold
                    ),
                    border = BorderStroke(1.2.dp, AntiqueGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("generate_unique_avatar_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("  Generate Unique Avatar", fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TraitCycleButton(
                        label = "Crest: ${draftSpec.emblem.label}",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cycle_avatar_emblem_button"),
                        onClick = {
                            val nextEmblem = AvatarEmblem.entries[
                                (draftSpec.emblem.ordinal + 1) % AvatarEmblem.entries.size
                            ]
                            draftAvatarId = AvatarCatalog.buildGeneratedId(
                                palette = draftSpec.palette,
                                emblem = nextEmblem,
                                pattern = draftSpec.pattern,
                                frame = draftSpec.frame,
                                accentVariant = draftSpec.accentVariant
                            )
                        }
                    )
                    TraitCycleButton(
                        label = "Color: ${draftSpec.palette.label}",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cycle_avatar_palette_button"),
                        onClick = {
                            val nextPalette = AvatarPaletteStyle.entries[
                                (draftSpec.palette.ordinal + 1) % AvatarPaletteStyle.entries.size
                            ]
                            draftAvatarId = AvatarCatalog.buildGeneratedId(
                                palette = nextPalette,
                                emblem = draftSpec.emblem,
                                pattern = draftSpec.pattern,
                                frame = draftSpec.frame,
                                accentVariant = draftSpec.accentVariant
                            )
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TraitCycleButton(
                        label = "Pattern: ${draftSpec.pattern.label}",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cycle_avatar_pattern_button"),
                        onClick = {
                            val nextPattern = AvatarPattern.entries[
                                (draftSpec.pattern.ordinal + 1) % AvatarPattern.entries.size
                            ]
                            draftAvatarId = AvatarCatalog.buildGeneratedId(
                                palette = draftSpec.palette,
                                emblem = draftSpec.emblem,
                                pattern = nextPattern,
                                frame = draftSpec.frame,
                                accentVariant = draftSpec.accentVariant
                            )
                        }
                    )
                    TraitCycleButton(
                        label = "Rim: ${draftSpec.frame.label}",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cycle_avatar_frame_button"),
                        onClick = {
                            val nextFrame = AvatarFrameStyle.entries[
                                (draftSpec.frame.ordinal + 1) % AvatarFrameStyle.entries.size
                            ]
                            draftAvatarId = AvatarCatalog.buildGeneratedId(
                                palette = draftSpec.palette,
                                emblem = draftSpec.emblem,
                                pattern = draftSpec.pattern,
                                frame = nextFrame,
                                accentVariant = draftSpec.accentVariant
                            )
                        }
                    )
                }

                HorizontalDivider(color = EmeraldHighlight)

                Text(
                    text = "Or Choose Classic Parlor Crest",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextOnDark
                )

                val presetRows = remember { AvatarCatalog.presets.chunked(4) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presetRows.forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val selected = draftAvatarId == preset.id
                                Card(
                                    onClick = { draftAvatarId = preset.id },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) EmeraldHighlight else EmeraldDeep
                                    ),
                                    border = BorderStroke(
                                        width = if (selected) 1.6.dp else 1.dp,
                                        color = if (selected) BrightGold else EmeraldHighlight
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("avatar_preset_${preset.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        AvatarBadge(
                                            avatarId = preset.id,
                                            displayName = preset.title,
                                            size = 38.dp,
                                            isActiveTurn = selected
                                        )
                                        Text(
                                            text = preset.title.substringBefore(" "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) BrightGold else TextMutedOnDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", color = TextMutedOnDark)
                    }
                    Button(
                        onClick = {
                            onSelectAvatar(draftAvatarId)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AntiqueGold,
                            contentColor = EmeraldDeep
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_avatar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(" Use Avatar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TraitCycleButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, EmeraldHighlight),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        modifier = modifier.heightIn(min = 44.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Casino,
            contentDescription = null,
            tint = BrightGold,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = " $label",
            style = MaterialTheme.typography.labelSmall,
            color = TextOnDark,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
