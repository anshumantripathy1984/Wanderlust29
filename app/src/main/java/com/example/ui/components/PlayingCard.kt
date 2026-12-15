package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CardBackDesign
import com.example.game.Rank
import com.example.game.Suit
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrimsonSuit
import com.example.ui.theme.IvoryCard
import com.example.ui.theme.IvoryWarm
import com.example.ui.theme.ObsidianSuit
import com.example.ui.theme.Royal29Theme
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.toPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val LocalCardBackDesign = compositionLocalOf { CardBackDesign.EMERALD_LATTICE }

enum class CardAnimationState {
    IDLE,
    DEALING,
    PLAYED
}

/**
 * Reusable PlayingCard component rendering a playing card from [rank] and [suit]
 * with GPU-accelerated animations when cards are dealt ([CardAnimationState.DEALING])
 * or played onto the table ([CardAnimationState.PLAYED]).
 */
@Composable
fun PlayingCard(
    rank: Rank,
    suit: Suit,
    modifier: Modifier = Modifier,
    faceUp: Boolean = true,
    animationState: CardAnimationState = CardAnimationState.IDLE,
    dealIndex: Int = 0,
    playOriginOffset: Offset = Offset.Zero,
    points: Int? = null,
    width: Dp = 66.dp,
    height: Dp = 96.dp,
    isPlayable: Boolean = false,
    isDimmed: Boolean = false,
    isHighlighted: Boolean = false,
    cardBackDesign: CardBackDesign = LocalCardBackDesign.current,
    onClick: (() -> Unit)? = null
) {
    val density = LocalDensity.current.density
    val cardId = "${rank.shortName}_${suit.code}"

    val animAlpha = remember { Animatable(if (animationState == CardAnimationState.DEALING) 0f else 1f) }
    val animScale = remember {
        Animatable(
            when (animationState) {
                CardAnimationState.DEALING -> 0.65f
                CardAnimationState.PLAYED -> 1.16f
                CardAnimationState.IDLE -> 1f
            }
        )
    }
    val animOffsetX = remember {
        Animatable(
            if (animationState == CardAnimationState.PLAYED) playOriginOffset.x else 0f
        )
    }
    val animOffsetY = remember {
        Animatable(
            when (animationState) {
                CardAnimationState.DEALING -> -96f * density
                CardAnimationState.PLAYED -> playOriginOffset.y
                CardAnimationState.IDLE -> 0f
            }
        )
    }
    val animRotationY = remember {
        Animatable(
            if (animationState == CardAnimationState.DEALING && faceUp) 180f
            else if (!faceUp) 180f
            else 0f
        )
    }
    val animRotationZ = remember {
        Animatable(
            when (animationState) {
                CardAnimationState.DEALING -> -8f
                CardAnimationState.PLAYED -> if (playOriginOffset.x >= 0f) 6f else -6f
                CardAnimationState.IDLE -> 0f
            }
        )
    }

    LaunchedEffect(cardId, animationState) {
        when (animationState) {
            CardAnimationState.DEALING -> {
                animAlpha.snapTo(0f)
                animScale.snapTo(0.65f)
                animOffsetX.snapTo(0f)
                animOffsetY.snapTo(-96f * density)
                animRotationZ.snapTo(-8f)
                animRotationY.snapTo(180f)

                delay((dealIndex.coerceIn(0, 12)) * 55L)

                launch { animAlpha.animateTo(1f, tween(durationMillis = 180)) }
                launch {
                    animScale.animateTo(
                        1f,
                        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                    )
                }
                launch {
                    animOffsetY.animateTo(
                        0f,
                        spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
                launch {
                    animRotationZ.animateTo(
                        0f,
                        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
                if (faceUp) {
                    launch {
                        animRotationY.animateTo(
                            0f,
                            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                }
            }

            CardAnimationState.PLAYED -> {
                animAlpha.snapTo(1f)
                animOffsetX.snapTo(playOriginOffset.x)
                animOffsetY.snapTo(playOriginOffset.y)
                animScale.snapTo(1.16f)
                animRotationZ.snapTo(if (playOriginOffset.x >= 0f) 6f else -6f)
                animRotationY.snapTo(if (faceUp) 0f else 180f)

                launch {
                    animOffsetX.animateTo(
                        0f,
                        spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium)
                    )
                }
                launch {
                    animOffsetY.animateTo(
                        0f,
                        spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMedium)
                    )
                }
                launch {
                    animScale.animateTo(
                        1f,
                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                    )
                }
                launch {
                    animRotationZ.animateTo(
                        0f,
                        spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)
                    )
                }
            }

            CardAnimationState.IDLE -> {
                animAlpha.snapTo(1f)
                animScale.snapTo(1f)
                animOffsetX.snapTo(0f)
                animOffsetY.snapTo(0f)
                animRotationZ.snapTo(0f)
                animRotationY.snapTo(if (faceUp) 0f else 180f)
            }
        }
    }

    LaunchedEffect(faceUp) {
        val targetAngle = if (faceUp) 0f else 180f
        if (animRotationY.targetValue != targetAngle) {
            animRotationY.animateTo(
                targetAngle,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val liftOffset by animateDpAsState(
        targetValue = if (isPlayable || isHighlighted) (-6).dp else 0.dp,
        label = "cardLift"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isHighlighted -> BrightGold
            isPlayable -> AntiqueGold
            else -> SlateBorder
        },
        label = "cardBorder"
    )

    val showingFront = animRotationY.value <= 90f
    val cardDescription = if (showingFront) {
        "${rank.shortName} of ${suit.displayName}"
    } else {
        "Face-down playing card"
    }

    val backPalette = cardBackDesign.toPalette()

    Surface(
        modifier = modifier
            .offset(y = liftOffset)
            .size(width = width, height = height)
            .graphicsLayer {
                alpha = animAlpha.value * (if (isDimmed) 0.52f else 1f)
                scaleX = animScale.value
                scaleY = animScale.value
                translationX = animOffsetX.value
                translationY = animOffsetY.value
                rotationZ = animRotationZ.value
                rotationY = animRotationY.value
                cameraDistance = 12f * density
            }
            .semantics { contentDescription = cardDescription }
            .testTag("card_$cardId")
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(enabled = !isDimmed, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(10.dp),
        color = if (showingFront) IvoryCard else backPalette.surface,
        shadowElevation = if (isPlayable || isHighlighted) 8.dp else 3.dp,
        border = BorderStroke(
            width = if (isPlayable || isHighlighted) 2.dp else 1.2.dp,
            color = if (showingFront) borderColor else backPalette.border.copy(alpha = 0.88f)
        )
    ) {
        if (showingFront) {
            PlayingCardFace(
                rank = rank,
                suit = suit,
                points = points,
                width = width
            )
        } else {
            // Un-mirror the card back during >90deg 3D flip
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f }
            ) {
                PlayingCardBackContent(design = cardBackDesign)
            }
        }
    }
}

@Composable
private fun PlayingCardFace(
    rank: Rank,
    suit: Suit,
    points: Int?,
    width: Dp
) {
    val suitColor = if (suit.isRed) CrimsonSuit else ObsidianSuit
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(IvoryCard, IvoryWarm)))
            .padding(horizontal = 5.dp, vertical = 4.dp)
    ) {
        // Top-left rank & suit
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            Text(
                text = rank.shortName,
                color = suitColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (width < 60.dp) 13.sp else 16.sp,
                lineHeight = 16.sp
            )
            Text(
                text = suit.symbol,
                color = suitColor,
                fontSize = if (width < 60.dp) 12.sp else 14.sp,
                lineHeight = 14.sp
            )
        }

        // Center suit pip
        Text(
            text = suit.symbol,
            color = suitColor.copy(alpha = 0.92f),
            fontSize = if (width < 60.dp) 22.sp else 28.sp,
            modifier = Modifier.align(Alignment.Center)
        )

        // Optional point badge or mirrored rank pip
        if (points != null && points > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(AntiqueGold.copy(alpha = 0.24f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "+$points",
                    color = Color(0xFF6B5000),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            }
        } else {
            Text(
                text = rank.shortName,
                color = suitColor.copy(alpha = 0.65f),
                fontWeight = FontWeight.Bold,
                fontSize = if (width < 60.dp) 10.sp else 11.sp,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
internal fun PlayingCardBackContent(
    design: CardBackDesign = LocalCardBackDesign.current
) {
    val palette = design.toPalette()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(4.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(listOf(palette.surface, palette.deep)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (design) {
                CardBackDesign.EMERALD_LATTICE -> {
                    val step = 10.dp.toPx()
                    var x = 0f
                    while (x <= size.width + size.height) {
                        drawLine(
                            color = palette.pattern,
                            start = Offset(x, 0f),
                            end = Offset(0f, x),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = palette.pattern.copy(alpha = 0.16f),
                            start = Offset(size.width - x, 0f),
                            end = Offset(size.width, x),
                            strokeWidth = 1.dp.toPx()
                        )
                        x += step
                    }
                }
                CardBackDesign.ROYAL_CRIMSON -> {
                    val inset = 3.dp.toPx()
                    drawRoundRect(
                        color = palette.pattern,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val rx = size.width * 0.34f
                    val ry = size.height * 0.34f
                    drawLine(palette.pattern, Offset(cx, cy - ry), Offset(cx + rx, cy), strokeWidth = 1.dp.toPx())
                    drawLine(palette.pattern, Offset(cx + rx, cy), Offset(cx, cy + ry), strokeWidth = 1.dp.toPx())
                    drawLine(palette.pattern, Offset(cx, cy + ry), Offset(cx - rx, cy), strokeWidth = 1.dp.toPx())
                    drawLine(palette.pattern, Offset(cx - rx, cy), Offset(cx, cy - ry), strokeWidth = 1.dp.toPx())
                }
                CardBackDesign.MIDNIGHT_SAPPHIRE -> {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val r1 = minOf(size.width, size.height) * 0.28f
                    val r2 = minOf(size.width, size.height) * 0.44f
                    drawCircle(color = palette.pattern, radius = r1, center = center, style = Stroke(1.dp.toPx()))
                    drawCircle(color = palette.pattern.copy(alpha = 0.22f), radius = r2, center = center, style = Stroke(1.dp.toPx()))
                    drawLine(palette.pattern, Offset(center.x, 3.dp.toPx()), Offset(center.x, size.height - 3.dp.toPx()), strokeWidth = 0.9.dp.toPx())
                    drawLine(palette.pattern, Offset(3.dp.toPx(), center.y), Offset(size.width - 3.dp.toPx(), center.y), strokeWidth = 0.9.dp.toPx())
                }
                CardBackDesign.OBSIDIAN_CROWN -> {
                    val step = 6.dp.toPx()
                    var x = step
                    while (x < size.width) {
                        drawLine(
                            color = palette.pattern,
                            start = Offset(x, 2.dp.toPx()),
                            end = Offset(x, size.height - 2.dp.toPx()),
                            strokeWidth = 0.9.dp.toPx()
                        )
                        x += step
                    }
                    val inset = 2.5.dp.toPx()
                    drawRoundRect(
                        color = palette.border.copy(alpha = 0.55f),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(18.dp)
                .clip(CircleShape)
                .background(palette.emblemFill),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "29",
                color = palette.emblemText,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B3B2B)
@Composable
private fun PlayingCardPreview() {
    Royal29Theme {
        PlayingCard(
            rank = Rank.JACK,
            suit = Suit.SPADES,
            points = 3,
            isPlayable = true,
            modifier = Modifier.padding(12.dp)
        )
    }
}
