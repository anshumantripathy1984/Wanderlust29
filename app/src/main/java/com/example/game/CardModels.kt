package com.example.game

enum class Suit(
    val symbol: String,
    val displayName: String,
    val isRed: Boolean,
    val code: String
) {
    SPADES("♠", "Spades", false, "S"),
    HEARTS("♥", "Hearts", true, "H"),
    DIAMONDS("♦", "Diamonds", true, "D"),
    CLUBS("♣", "Clubs", false, "C");

    companion object {
        fun fromCode(code: String): Suit = entries.firstOrNull { it.code == code } ?: SPADES
    }
}

enum class Rank(
    val shortName: String,
    val points29: Int,
    val points32: Int,
    val strength29: Int,
    val strength32: Int
) {
    JACK("J", points29 = 3, points32 = 3, strength29 = 8, strength32 = 9),
    NINE("9", points29 = 2, points32 = 2, strength29 = 7, strength32 = 8),
    ACE("A", points29 = 1, points32 = 1, strength29 = 6, strength32 = 7),
    TEN("10", points29 = 1, points32 = 1, strength29 = 5, strength32 = 6),
    EIGHT("8", points29 = 0, points32 = 1, strength29 = 2, strength32 = 5),
    KING("K", points29 = 0, points32 = 0, strength29 = 4, strength32 = 4),
    QUEEN("Q", points29 = 0, points32 = 0, strength29 = 3, strength32 = 3),
    SEVEN("7", points29 = 0, points32 = 0, strength29 = 1, strength32 = 2),
    FIVE("5", points29 = 0, points32 = 0, strength29 = 0, strength32 = 1);

    fun points(ruleSet: RuleSet): Int = when (ruleSet) {
        RuleSet.STANDARD_29 -> points29
        RuleSet.EXPANDED_32 -> points32
    }

    fun strength(ruleSet: RuleSet): Int = when (ruleSet) {
        RuleSet.STANDARD_29 -> strength29
        RuleSet.EXPANDED_32 -> strength32
    }

    companion object {
        fun fromShortName(shortName: String): Rank =
            entries.firstOrNull { it.shortName == shortName } ?: SEVEN
    }
}

data class PlayingCard(
    val suit: Suit,
    val rank: Rank
) {
    val id: String get() = "${rank.shortName}_${suit.code}"

    fun points(ruleSet: RuleSet): Int = rank.points(ruleSet)
    fun strength(ruleSet: RuleSet): Int = rank.strength(ruleSet)

    companion object {
        fun fromId(id: String): PlayingCard? {
            val parts = id.split("_")
            if (parts.size != 2) return null
            val rank = Rank.entries.firstOrNull { it.shortName == parts[0] } ?: return null
            val suit = Suit.entries.firstOrNull { it.code == parts[1] } ?: return null
            return PlayingCard(suit, rank)
        }

        fun buildDeck(ruleSet: RuleSet): List<PlayingCard> {
            val ranks = when (ruleSet) {
                RuleSet.STANDARD_29 -> listOf(
                    Rank.JACK, Rank.NINE, Rank.ACE, Rank.TEN,
                    Rank.KING, Rank.QUEEN, Rank.EIGHT, Rank.SEVEN
                )
                RuleSet.EXPANDED_32 -> listOf(
                    Rank.JACK, Rank.NINE, Rank.ACE, Rank.TEN,
                    Rank.EIGHT, Rank.KING, Rank.QUEEN, Rank.SEVEN, Rank.FIVE
                )
            }
            return Suit.entries.flatMap { suit ->
                ranks.map { rank -> PlayingCard(suit, rank) }
            }
        }
    }
}

enum class RuleSet(
    val playerCount: Int,
    val cardsPerPlayer: Int,
    val firstDealCount: Int,
    val secondDealCount: Int,
    val maxPoints: Int,
    val minBid: Int,
    val lastTrickBonus: Int,
    val shortTitle: String,
    val fullLabel: String
) {
    STANDARD_29(
        playerCount = 4,
        cardsPerPlayer = 8,
        firstDealCount = 4,
        secondDealCount = 4,
        maxPoints = 29,
        minBid = 16,
        lastTrickBonus = 1,
        shortTitle = "29 · 4 Players",
        fullLabel = "Standard 29 (4 Players · 4+4 Cards)"
    ),
    EXPANDED_32(
        playerCount = 6,
        cardsPerPlayer = 6,
        firstDealCount = 4,
        secondDealCount = 2,
        maxPoints = 32,
        minBid = 20,
        lastTrickBonus = 0,
        shortTitle = "32 · 6 Players",
        fullLabel = "Expanded 32 (6 Players · 4+2 Cards)"
    )
}

enum class AiDifficulty(val label: String) {
    CASUAL("Casual"),
    SHARP("Sharp")
}

enum class ConnectivityMode(val label: String) {
    SOLO_AI("Solo vs AI"),
    WIFI_LAN("Local Wi-Fi"),
    BLUETOOTH("Bluetooth"),
    ONLINE_CLOUD("Online Cloud")
}

enum class CardBackDesign(val label: String, val tagline: String) {
    EMERALD_LATTICE("Emerald", "Gold diamond lattice"),
    ROYAL_CRIMSON("Crimson", "Velvet ruby filigree"),
    MIDNIGHT_SAPPHIRE("Sapphire", "Starlight compass"),
    OBSIDIAN_CROWN("Obsidian", "Charcoal pinstripe")
}

enum class TableFeltTheme(val label: String) {
    EMERALD_BAIZE("Emerald Baize"),
    MIDNIGHT_NAVY("Midnight Navy"),
    CRIMSON_VELVET("Crimson Velvet"),
    OBSIDIAN_SLATE("Obsidian Slate")
}

data class MatchConfig(
    val ruleSet: RuleSet = RuleSet.STANDARD_29,
    val targetMatchPoints: Int = 6,
    val pairBonusEnabled: Boolean = true,
    val aiDifficulty: AiDifficulty = AiDifficulty.SHARP,
    val playerName: String = "You",
    val connectivityMode: ConnectivityMode = ConnectivityMode.SOLO_AI,
    val soundEnabled: Boolean = true,
    val cardBackDesign: CardBackDesign = CardBackDesign.EMERALD_LATTICE,
    val tableFeltTheme: TableFeltTheme = TableFeltTheme.EMERALD_BAIZE,
    val avatarId: String = AvatarCatalog.DEFAULT_AVATAR_ID
)
