package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Royal Parlor & Emerald Baize Palette
val EmeraldDeep = Color(0xFF07251B)
val EmeraldTable = Color(0xFF0B3B2B)
val EmeraldSurface = Color(0xFF104936)
val EmeraldCardSurface = Color(0xFF134E3A)
val EmeraldHighlight = Color(0xFF1D6B51)

val AntiqueGold = Color(0xFFD4AF37)
val BrightGold = Color(0xFFF3D578)
val GoldDark = Color(0xFF9C7B16)
val GoldContainer = Color(0xFF3E310B)

val IvoryCard = Color(0xFFFCF8EE)
val IvoryWarm = Color(0xFFF5EFE0)
val CreamBackground = Color(0xFFF7F4EC)
val SlateBorder = Color(0xFFD6CEBD)

val CrimsonSuit = Color(0xFFC62828)
val CrimsonAccent = Color(0xFFE53935)
val CrimsonContainer = Color(0xFF4A1315)
val ObsidianSuit = Color(0xFF151922)

val TeamAGold = Color(0xFFE6BE53)
val TeamBRuby = Color(0xFFEF6C6C)

val TextOnDark = Color(0xFFF6F2E9)
val TextMutedOnDark = Color(0xFFB7C9C1)
val TextOnLight = Color(0xFF141D19)
val TextMutedOnLight = Color(0xFF53635C)

val StatusConnectedGreen = Color(0xFF34D399)
val StatusAiSlate = Color(0xFF8FAEA2)

// Midnight Navy Felt
val FeltNavyDeep = Color(0xFF0A162B)
val FeltNavyTable = Color(0xFF102444)
val FeltNavySurface = Color(0xFF173461)
val FeltNavyHighlight = Color(0xFF254D8A)

// Crimson Velvet Felt
val FeltBurgundyDeep = Color(0xFF2A090F)
val FeltBurgundyTable = Color(0xFF47101A)
val FeltBurgundySurface = Color(0xFF611825)
val FeltBurgundyHighlight = Color(0xFF852436)

// Obsidian Slate Felt
val FeltSlateDeep = Color(0xFF101318)
val FeltSlateTable = Color(0xFF1B2029)
val FeltSlateSurface = Color(0xFF262D38)
val FeltSlateHighlight = Color(0xFF3A4454)

// Card Back Accent Tokens
val CardBackCrimsonDeep = Color(0xFF4F0E19)
val CardBackCrimsonSurface = Color(0xFF7A192A)
val CardBackSapphireDeep = Color(0xFF0C1C3A)
val CardBackSapphireSurface = Color(0xFF163263)
val CardBackObsidianDeep = Color(0xFF14171D)
val CardBackObsidianSurface = Color(0xFF242A34)

data class FeltPalette(
    val deep: Color,
    val table: Color,
    val surface: Color,
    val highlight: Color,
    val railAccent: Color
)

fun com.example.game.TableFeltTheme.toPalette(): FeltPalette = when (this) {
    com.example.game.TableFeltTheme.EMERALD_BAIZE -> FeltPalette(
        deep = EmeraldDeep,
        table = EmeraldTable,
        surface = EmeraldSurface,
        highlight = EmeraldHighlight,
        railAccent = AntiqueGold
    )
    com.example.game.TableFeltTheme.MIDNIGHT_NAVY -> FeltPalette(
        deep = FeltNavyDeep,
        table = FeltNavyTable,
        surface = FeltNavySurface,
        highlight = FeltNavyHighlight,
        railAccent = BrightGold
    )
    com.example.game.TableFeltTheme.CRIMSON_VELVET -> FeltPalette(
        deep = FeltBurgundyDeep,
        table = FeltBurgundyTable,
        surface = FeltBurgundySurface,
        highlight = FeltBurgundyHighlight,
        railAccent = AntiqueGold
    )
    com.example.game.TableFeltTheme.OBSIDIAN_SLATE -> FeltPalette(
        deep = FeltSlateDeep,
        table = FeltSlateTable,
        surface = FeltSlateSurface,
        highlight = FeltSlateHighlight,
        railAccent = BrightGold
    )
}

data class CardBackPalette(
    val deep: Color,
    val surface: Color,
    val border: Color,
    val pattern: Color,
    val emblemFill: Color,
    val emblemText: Color
)

fun com.example.game.CardBackDesign.toPalette(): CardBackPalette = when (this) {
    com.example.game.CardBackDesign.EMERALD_LATTICE -> CardBackPalette(
        deep = EmeraldDeep,
        surface = EmeraldTable,
        border = AntiqueGold,
        pattern = AntiqueGold.copy(alpha = 0.28f),
        emblemFill = AntiqueGold.copy(alpha = 0.22f),
        emblemText = BrightGold
    )
    com.example.game.CardBackDesign.ROYAL_CRIMSON -> CardBackPalette(
        deep = CardBackCrimsonDeep,
        surface = CardBackCrimsonSurface,
        border = BrightGold,
        pattern = BrightGold.copy(alpha = 0.30f),
        emblemFill = AntiqueGold.copy(alpha = 0.25f),
        emblemText = IvoryCard
    )
    com.example.game.CardBackDesign.MIDNIGHT_SAPPHIRE -> CardBackPalette(
        deep = CardBackSapphireDeep,
        surface = CardBackSapphireSurface,
        border = BrightGold,
        pattern = BrightGold.copy(alpha = 0.30f),
        emblemFill = BrightGold.copy(alpha = 0.20f),
        emblemText = BrightGold
    )
    com.example.game.CardBackDesign.OBSIDIAN_CROWN -> CardBackPalette(
        deep = CardBackObsidianDeep,
        surface = CardBackObsidianSurface,
        border = AntiqueGold,
        pattern = AntiqueGold.copy(alpha = 0.34f),
        emblemFill = AntiqueGold.copy(alpha = 0.24f),
        emblemText = BrightGold
    )
}

// Avatar Crest Jewel Tones
val AvatarPlumInner = Color(0xFF4F2366)
val AvatarPlumOuter = Color(0xFF240B33)
val AvatarTealInner = Color(0xFF14616B)
val AvatarTealOuter = Color(0xFF082B33)
val AvatarCopperInner = Color(0xFF7A351E)
val AvatarCopperOuter = Color(0xFF381308)
val AvatarGoldInner = Color(0xFF5A4512)
val AvatarGoldOuter = Color(0xFF291E05)

data class AvatarColorTokens(
    val bgInner: Color,
    val bgOuter: Color,
    val rim: Color,
    val primaryInk: Color,
    val secondaryAccent: Color
)

fun com.example.game.AvatarPaletteStyle.toColors(): AvatarColorTokens = when (this) {
    com.example.game.AvatarPaletteStyle.ROYAL_EMERALD -> AvatarColorTokens(
        bgInner = EmeraldHighlight,
        bgOuter = EmeraldDeep,
        rim = AntiqueGold,
        primaryInk = BrightGold,
        secondaryAccent = IvoryCard
    )
    com.example.game.AvatarPaletteStyle.CRIMSON_VELVET -> AvatarColorTokens(
        bgInner = FeltBurgundyHighlight,
        bgOuter = FeltBurgundyDeep,
        rim = BrightGold,
        primaryInk = IvoryCard,
        secondaryAccent = AntiqueGold
    )
    com.example.game.AvatarPaletteStyle.MIDNIGHT_SAPPHIRE -> AvatarColorTokens(
        bgInner = FeltNavyHighlight,
        bgOuter = FeltNavyDeep,
        rim = BrightGold,
        primaryInk = IvoryCard,
        secondaryAccent = BrightGold
    )
    com.example.game.AvatarPaletteStyle.ANTIQUE_GOLD -> AvatarColorTokens(
        bgInner = AvatarGoldInner,
        bgOuter = AvatarGoldOuter,
        rim = BrightGold,
        primaryInk = BrightGold,
        secondaryAccent = IvoryCard
    )
    com.example.game.AvatarPaletteStyle.IMPERIAL_PLUM -> AvatarColorTokens(
        bgInner = AvatarPlumInner,
        bgOuter = AvatarPlumOuter,
        rim = BrightGold,
        primaryInk = IvoryCard,
        secondaryAccent = AntiqueGold
    )
    com.example.game.AvatarPaletteStyle.TEAL_COMPASS -> AvatarColorTokens(
        bgInner = AvatarTealInner,
        bgOuter = AvatarTealOuter,
        rim = AntiqueGold,
        primaryInk = IvoryCard,
        secondaryAccent = BrightGold
    )
    com.example.game.AvatarPaletteStyle.COPPER_EMBER -> AvatarColorTokens(
        bgInner = AvatarCopperInner,
        bgOuter = AvatarCopperOuter,
        rim = BrightGold,
        primaryInk = IvoryCard,
        secondaryAccent = BrightGold
    )
    com.example.game.AvatarPaletteStyle.OBSIDIAN_ONYX -> AvatarColorTokens(
        bgInner = FeltSlateHighlight,
        bgOuter = FeltSlateDeep,
        rim = AntiqueGold,
        primaryInk = BrightGold,
        secondaryAccent = CrimsonAccent
    )
}

