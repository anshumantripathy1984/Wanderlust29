package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.AvatarCatalog
import com.example.game.AvatarEmblem
import com.example.game.AvatarFrameStyle
import com.example.game.AvatarPattern
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.StatusAiSlate
import com.example.ui.theme.toColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AvatarBadge(
    avatarId: String,
    displayName: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    borderColor: Color? = null,
    isActiveTurn: Boolean = false,
    isAi: Boolean = false
) {
    val spec = remember(avatarId, displayName) {
        AvatarCatalog.resolve(avatarId, fallbackSeedName = displayName)
    }
    val colors = remember(spec.palette) { spec.palette.toColors() }
    val outerRim = when {
        isActiveTurn -> BrightGold
        borderColor != null -> borderColor
        else -> colors.rim
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = "${displayName.ifBlank { "Player" }} avatar (${spec.title})"
            }
            .testTag("avatar_badge_${spec.id}"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
        ) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.bgInner, colors.bgOuter),
                    center = Offset(center.x - radius * 0.22f, center.y - radius * 0.22f),
                    radius = radius * 1.25f
                ),
                radius = radius,
                center = center
            )

            drawBackdropPattern(
                pattern = spec.pattern,
                center = center,
                radius = radius,
                patternColor = colors.secondaryAccent.copy(alpha = 0.16f)
            )

            drawAvatarEmblem(
                emblem = spec.emblem,
                center = center,
                radius = radius * 0.56f,
                primaryInk = colors.primaryInk,
                secondaryInk = colors.secondaryAccent,
                outlineInk = colors.bgOuter
            )

            drawAvatarFrame(
                frame = spec.frame,
                center = center,
                radius = radius,
                rimColor = outerRim,
                strokeWidth = (radius * 0.10f).coerceIn(1.5f, 4.5f),
                highlight = isActiveTurn
            )
        }

        if (isAi && size >= 24.dp) {
            val aiPillSize = (size * 0.36f).coerceIn(10.dp, 16.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 1.dp, y = (-1).dp)
                    .size(aiPillSize)
                    .clip(CircleShape)
                    .background(EmeraldDeep)
                    .border(1.dp, StatusAiSlate, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.SmartToy,
                    contentDescription = "AI bot",
                    tint = StatusAiSlate,
                    modifier = Modifier.size(aiPillSize * 0.68f)
                )
            }
        }
    }
}

private fun DrawScope.drawBackdropPattern(
    pattern: AvatarPattern,
    center: Offset,
    radius: Float,
    patternColor: Color
) {
    when (pattern) {
        AvatarPattern.DIAMOND_LATTICE -> {
            val step = (radius * 0.45f).coerceAtLeast(6f)
            for (dx in -2..2) {
                for (dy in -2..2) {
                    val px = center.x + dx * step
                    val py = center.y + dy * step
                    val d = step * 0.36f
                    val path = Path().apply {
                        moveTo(px, py - d)
                        lineTo(px + d, py)
                        lineTo(px, py + d)
                        lineTo(px - d, py)
                        close()
                    }
                    drawPath(path, color = patternColor, style = Stroke(width = 1f))
                }
            }
        }
        AvatarPattern.STARBURST -> {
            val rays = 12
            for (i in 0 until rays) {
                val angle = (i * (360.0 / rays)) * PI / 180.0
                val endX = center.x + cos(angle).toFloat() * radius
                val endY = center.y + sin(angle).toFloat() * radius
                drawLine(
                    color = patternColor,
                    start = center,
                    end = Offset(endX, endY),
                    strokeWidth = (radius * 0.06f).coerceAtLeast(1f)
                )
            }
        }
        AvatarPattern.CHEVRON -> {
            val stroke = (radius * 0.08f).coerceAtLeast(1.2f)
            for (row in -1..1) {
                val y = center.y + row * radius * 0.42f
                val path = Path().apply {
                    moveTo(center.x - radius, y + radius * 0.28f)
                    lineTo(center.x, y - radius * 0.22f)
                    lineTo(center.x + radius, y + radius * 0.28f)
                }
                drawPath(path, color = patternColor, style = Stroke(width = stroke))
            }
        }
        AvatarPattern.CONCENTRIC_RINGS -> {
            drawCircle(
                color = patternColor,
                radius = radius * 0.72f,
                center = center,
                style = Stroke(width = (radius * 0.06f).coerceAtLeast(1f))
            )
            drawCircle(
                color = patternColor,
                radius = radius * 0.46f,
                center = center,
                style = Stroke(width = (radius * 0.05f).coerceAtLeast(1f))
            )
        }
        AvatarPattern.CRISS_CROSS -> {
            val gap = (radius * 0.44f).coerceAtLeast(6f)
            val stroke = (radius * 0.06f).coerceAtLeast(1f)
            for (i in -3..3) {
                val offset = i * gap
                drawLine(
                    color = patternColor,
                    start = Offset(center.x - radius + offset, center.y - radius),
                    end = Offset(center.x + radius + offset, center.y + radius),
                    strokeWidth = stroke
                )
            }
        }
        AvatarPattern.HALO_RAYS -> {
            val stepAngle = 45.0
            for (i in 0 until 8) {
                val angle = (i * stepAngle) * PI / 180.0
                val inner = Offset(
                    center.x + cos(angle).toFloat() * radius * 0.42f,
                    center.y + sin(angle).toFloat() * radius * 0.42f
                )
                val outer = Offset(
                    center.x + cos(angle).toFloat() * radius * 0.9f,
                    center.y + sin(angle).toFloat() * radius * 0.9f
                )
                drawLine(
                    color = patternColor,
                    start = inner,
                    end = outer,
                    strokeWidth = (radius * 0.09f).coerceAtLeast(1.4f),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

private fun DrawScope.drawAvatarEmblem(
    emblem: AvatarEmblem,
    center: Offset,
    radius: Float,
    primaryInk: Color,
    secondaryInk: Color,
    outlineInk: Color
) {
    val outlineStroke = Stroke(width = (radius * 0.14f).coerceAtLeast(1.2f), join = StrokeJoin.Round)
    when (emblem) {
        AvatarEmblem.ROYAL_JACK -> {
            // Plumed Jack crest + stylized diamond shield
            val shield = Path().apply {
                moveTo(center.x, center.y - radius * 0.95f)
                lineTo(center.x + radius * 0.78f, center.y - radius * 0.2f)
                lineTo(center.x + radius * 0.45f, center.y + radius * 0.85f)
                lineTo(center.x, center.y + radius * 1.0f)
                lineTo(center.x - radius * 0.45f, center.y + radius * 0.85f)
                lineTo(center.x - radius * 0.78f, center.y - radius * 0.2f)
                close()
            }
            drawPath(shield, color = primaryInk, style = Fill)
            drawPath(shield, color = outlineInk, style = outlineStroke)
            // Stylized J hook inside shield
            val jHook = Path().apply {
                moveTo(center.x + radius * 0.16f, center.y - radius * 0.44f)
                lineTo(center.x + radius * 0.16f, center.y + radius * 0.26f)
                cubicTo(
                    center.x + radius * 0.16f, center.y + radius * 0.54f,
                    center.x - radius * 0.26f, center.y + radius * 0.54f,
                    center.x - radius * 0.28f, center.y + radius * 0.24f
                )
            }
            drawPath(
                jHook,
                color = outlineInk,
                style = Stroke(width = (radius * 0.26f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
            )
            // Top crown jewel
            drawCircle(
                color = secondaryInk,
                radius = (radius * 0.18f).coerceAtLeast(1.5f),
                center = Offset(center.x, center.y - radius * 0.62f)
            )
        }

        AvatarEmblem.EMERALD_QUEEN -> {
            // Three-petal tiara crown + center gem
            val crown = Path().apply {
                moveTo(center.x - radius * 0.85f, center.y + radius * 0.55f)
                lineTo(center.x - radius * 0.95f, center.y - radius * 0.28f)
                lineTo(center.x - radius * 0.42f, center.y + radius * 0.12f)
                lineTo(center.x, center.y - radius * 0.82f)
                lineTo(center.x + radius * 0.42f, center.y + radius * 0.12f)
                lineTo(center.x + radius * 0.95f, center.y - radius * 0.28f)
                lineTo(center.x + radius * 0.85f, center.y + radius * 0.55f)
                close()
            }
            drawPath(crown, color = primaryInk, style = Fill)
            drawPath(crown, color = outlineInk, style = outlineStroke)
            val gem = Path().apply {
                moveTo(center.x, center.y - radius * 0.12f)
                lineTo(center.x + radius * 0.22f, center.y + radius * 0.15f)
                lineTo(center.x, center.y + radius * 0.42f)
                lineTo(center.x - radius * 0.22f, center.y + radius * 0.15f)
                close()
            }
            drawPath(gem, color = secondaryInk, style = Fill)
        }

        AvatarEmblem.SOVEREIGN_KING -> {
            // Bold 5-point royal crown with base band
            val crown = Path().apply {
                moveTo(center.x - radius * 0.9f, center.y + radius * 0.48f)
                lineTo(center.x - radius * 0.95f, center.y - radius * 0.42f)
                lineTo(center.x - radius * 0.52f, center.y + radius * 0.04f)
                lineTo(center.x - radius * 0.24f, center.y - radius * 0.68f)
                lineTo(center.x, center.y - radius * 0.12f)
                lineTo(center.x + radius * 0.24f, center.y - radius * 0.68f)
                lineTo(center.x + radius * 0.52f, center.y + radius * 0.04f)
                lineTo(center.x + radius * 0.95f, center.y - radius * 0.42f)
                lineTo(center.x + radius * 0.9f, center.y + radius * 0.48f)
                close()
            }
            drawPath(crown, color = primaryInk, style = Fill)
            drawPath(crown, color = outlineInk, style = outlineStroke)
            drawRoundRect(
                color = secondaryInk,
                topLeft = Offset(center.x - radius * 0.85f, center.y + radius * 0.52f),
                size = Size(radius * 1.7f, radius * 0.26f)
            )
        }

        AvatarEmblem.ACE_SPADE -> {
            val spade = Path().apply {
                moveTo(center.x, center.y - radius * 0.95f)
                cubicTo(
                    center.x + radius * 1.1f, center.y - radius * 0.15f,
                    center.x + radius * 0.95f, center.y + radius * 0.62f,
                    center.x + radius * 0.15f, center.y + radius * 0.35f
                )
                lineTo(center.x + radius * 0.34f, center.y + radius * 0.88f)
                lineTo(center.x - radius * 0.34f, center.y + radius * 0.88f)
                lineTo(center.x - radius * 0.15f, center.y + radius * 0.35f)
                cubicTo(
                    center.x - radius * 0.95f, center.y + radius * 0.62f,
                    center.x - radius * 1.1f, center.y - radius * 0.15f,
                    center.x, center.y - radius * 0.95f
                )
                close()
            }
            drawPath(spade, color = primaryInk, style = Fill)
            drawPath(spade, color = outlineInk, style = outlineStroke)
            drawCircle(
                color = secondaryInk,
                radius = (radius * 0.18f).coerceAtLeast(1.4f),
                center = Offset(center.x, center.y - radius * 0.05f)
            )
        }

        AvatarEmblem.CRIMSON_HEART -> {
            val heart = Path().apply {
                moveTo(center.x, center.y + radius * 0.88f)
                cubicTo(
                    center.x - radius * 1.15f, center.y + radius * 0.2f,
                    center.x - radius * 0.98f, center.y - radius * 0.85f,
                    center.x, center.y - radius * 0.32f
                )
                cubicTo(
                    center.x + radius * 0.98f, center.y - radius * 0.85f,
                    center.x + radius * 1.15f, center.y + radius * 0.2f,
                    center.x, center.y + radius * 0.88f
                )
                close()
            }
            drawPath(heart, color = primaryInk, style = Fill)
            drawPath(heart, color = outlineInk, style = outlineStroke)
            drawCircle(
                color = secondaryInk,
                radius = (radius * 0.16f).coerceAtLeast(1.4f),
                center = Offset(center.x - radius * 0.28f, center.y - radius * 0.24f)
            )
        }

        AvatarEmblem.DIAMOND_COMPASS -> {
            val star = Path().apply {
                moveTo(center.x, center.y - radius * 0.98f)
                lineTo(center.x + radius * 0.26f, center.y - radius * 0.26f)
                lineTo(center.x + radius * 0.98f, center.y)
                lineTo(center.x + radius * 0.26f, center.y + radius * 0.26f)
                lineTo(center.x, center.y + radius * 0.98f)
                lineTo(center.x - radius * 0.26f, center.y + radius * 0.26f)
                lineTo(center.x - radius * 0.98f, center.y)
                lineTo(center.x - radius * 0.26f, center.y - radius * 0.26f)
                close()
            }
            drawPath(star, color = primaryInk, style = Fill)
            drawPath(star, color = outlineInk, style = outlineStroke)
            drawCircle(
                color = secondaryInk,
                radius = (radius * 0.20f).coerceAtLeast(1.5f),
                center = center
            )
        }

        AvatarEmblem.CLUB_CLOVER -> {
            val rLobe = radius * 0.40f
            drawCircle(color = primaryInk, radius = rLobe, center = Offset(center.x, center.y - radius * 0.44f))
            drawCircle(color = primaryInk, radius = rLobe, center = Offset(center.x - radius * 0.44f, center.y + radius * 0.14f))
            drawCircle(color = primaryInk, radius = rLobe, center = Offset(center.x + radius * 0.44f, center.y + radius * 0.14f))
            val stem = Path().apply {
                moveTo(center.x, center.y + radius * 0.18f)
                lineTo(center.x + radius * 0.28f, center.y + radius * 0.88f)
                lineTo(center.x - radius * 0.28f, center.y + radius * 0.88f)
                close()
            }
            drawPath(stem, color = primaryInk, style = Fill)
            drawCircle(
                color = secondaryInk,
                radius = (radius * 0.16f).coerceAtLeast(1.4f),
                center = Offset(center.x, center.y + radius * 0.04f)
            )
        }

        AvatarEmblem.WANDERER_STAR -> {
            val points = 8
            val path = Path()
            for (i in 0 until points * 2) {
                val r = if (i % 2 == 0) radius * 0.96f else radius * 0.44f
                val angle = ((i * 180.0 / points) - 90.0) * PI / 180.0
                val x = center.x + cos(angle).toFloat() * r
                val y = center.y + sin(angle).toFloat() * r
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = primaryInk, style = Fill)
            drawPath(path, color = outlineInk, style = outlineStroke)
            drawCircle(
                color = secondaryInk,
                radius = (radius * 0.22f).coerceAtLeast(1.5f),
                center = center
            )
        }
    }
}

private fun DrawScope.drawAvatarFrame(
    frame: AvatarFrameStyle,
    center: Offset,
    radius: Float,
    rimColor: Color,
    strokeWidth: Float,
    highlight: Boolean
) {
    drawCircle(
        color = rimColor,
        radius = radius - strokeWidth * 0.5f,
        center = center,
        style = Stroke(width = if (highlight) strokeWidth * 1.3f else strokeWidth)
    )
    when (frame) {
        AvatarFrameStyle.DOUBLE_BEZEL -> {
            drawCircle(
                color = rimColor.copy(alpha = 0.45f),
                radius = radius - strokeWidth * 1.8f,
                center = center,
                style = Stroke(width = (strokeWidth * 0.45f).coerceAtLeast(1f))
            )
        }
        AvatarFrameStyle.DOTTED_GUILD -> {
            drawCircle(
                color = rimColor.copy(alpha = 0.72f),
                radius = radius - strokeWidth * 1.75f,
                center = center,
                style = Stroke(
                    width = (strokeWidth * 0.65f).coerceAtLeast(1f),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(strokeWidth * 0.8f, strokeWidth * 1.4f))
                )
            )
        }
        AvatarFrameStyle.COMPASS_NODES -> {
            val nodeRadius = (strokeWidth * 0.72f).coerceAtLeast(1.2f)
            val orbit = radius - strokeWidth * 0.55f
            listOf(0.0, 90.0, 180.0, 270.0).forEach { deg ->
                val rad = deg * PI / 180.0
                drawCircle(
                    color = rimColor,
                    radius = nodeRadius,
                    center = Offset(
                        center.x + cos(rad).toFloat() * orbit,
                        center.y + sin(rad).toFloat() * orbit
                    )
                )
            }
        }
        AvatarFrameStyle.ROYAL_HALO -> {
            drawCircle(
                color = rimColor.copy(alpha = 0.35f),
                radius = radius - strokeWidth * 2.1f,
                center = center,
                style = Stroke(width = (strokeWidth * 0.85f).coerceAtLeast(1f))
            )
        }
    }
}
