package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CardBackDesign
import com.example.game.PlayingCard as CardModel
import com.example.game.RuleSet
import com.example.game.Suit
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.CrimsonSuit
import com.example.ui.theme.IvoryCard
import com.example.ui.theme.ObsidianSuit
import com.example.ui.theme.toPalette

@Composable
fun PlayingCardView(
    card: CardModel,
    ruleSet: RuleSet,
    modifier: Modifier = Modifier,
    width: Dp = 66.dp,
    height: Dp = 96.dp,
    isPlayable: Boolean = false,
    isDimmed: Boolean = false,
    isHighlighted: Boolean = false,
    showPointBadge: Boolean = true,
    animationState: CardAnimationState = CardAnimationState.IDLE,
    dealIndex: Int = 0,
    playOriginOffset: Offset = Offset.Zero,
    cardBackDesign: CardBackDesign = LocalCardBackDesign.current,
    onClick: (() -> Unit)? = null
) {
    PlayingCard(
        rank = card.rank,
        suit = card.suit,
        modifier = modifier,
        faceUp = true,
        animationState = animationState,
        dealIndex = dealIndex,
        playOriginOffset = playOriginOffset,
        points = if (showPointBadge) card.points(ruleSet) else null,
        width = width,
        height = height,
        isPlayable = isPlayable,
        isDimmed = isDimmed,
        isHighlighted = isHighlighted,
        cardBackDesign = cardBackDesign,
        onClick = onClick
    )
}

@Composable
fun CardBackView(
    modifier: Modifier = Modifier,
    width: Dp = 44.dp,
    height: Dp = 62.dp,
    cardBackDesign: CardBackDesign = LocalCardBackDesign.current
) {
    val palette = cardBackDesign.toPalette()
    Surface(
        modifier = modifier.size(width = width, height = height),
        shape = RoundedCornerShape(8.dp),
        color = palette.surface,
        shadowElevation = 3.dp,
        border = BorderStroke(1.5.dp, palette.border.copy(alpha = 0.88f))
    ) {
        PlayingCardBackContent(design = cardBackDesign)
    }
}

@Composable
fun SuitPill(
    suit: Suit,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    val color = if (suit.isRed) CrimsonSuit else ObsidianSuit
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = IvoryCard,
        border = BorderStroke(1.dp, AntiqueGold)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = suit.symbol,
                color = color,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (label != null) {
                Text(
                    text = label,
                    color = ObsidianSuit,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
