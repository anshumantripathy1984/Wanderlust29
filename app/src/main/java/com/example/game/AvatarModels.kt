package com.example.game

import kotlin.math.absoluteValue
import kotlin.random.Random

enum class AvatarPaletteStyle(val label: String) {
    ROYAL_EMERALD("Emerald"),
    CRIMSON_VELVET("Crimson"),
    MIDNIGHT_SAPPHIRE("Sapphire"),
    ANTIQUE_GOLD("Auric Gold"),
    IMPERIAL_PLUM("Imperial"),
    TEAL_COMPASS("Oceanic"),
    COPPER_EMBER("Copper"),
    OBSIDIAN_ONYX("Obsidian")
}

enum class AvatarEmblem(val label: String) {
    ROYAL_JACK("Jack"),
    EMERALD_QUEEN("Queen"),
    SOVEREIGN_KING("King"),
    ACE_SPADE("Spade"),
    CRIMSON_HEART("Heart"),
    DIAMOND_COMPASS("Compass"),
    CLUB_CLOVER("Clover"),
    WANDERER_STAR("Wanderer")
}

enum class AvatarPattern(val label: String) {
    DIAMOND_LATTICE("Lattice"),
    STARBURST("Sunburst"),
    CHEVRON("Chevron"),
    CONCENTRIC_RINGS("Orbit"),
    CRISS_CROSS("Pinstripe"),
    HALO_RAYS("Crown Halo")
}

enum class AvatarFrameStyle(val label: String) {
    DOUBLE_BEZEL("Double Rim"),
    DOTTED_GUILD("Guild Beads"),
    COMPASS_NODES("Compass Points"),
    ROYAL_HALO("Royal Ring")
}

data class AvatarPreset(
    val id: String,
    val title: String,
    val spec: AvatarSpec
)

data class AvatarSpec(
    val id: String,
    val title: String,
    val palette: AvatarPaletteStyle,
    val emblem: AvatarEmblem,
    val pattern: AvatarPattern,
    val frame: AvatarFrameStyle,
    val accentVariant: Int = 0,
    val isGenerated: Boolean = false
)

object AvatarCatalog {

    const val DEFAULT_AVATAR_ID = "preset_jack"

    val presets: List<AvatarPreset> = listOf(
        AvatarPreset(
            id = "preset_jack",
            title = "Royal Jack",
            spec = AvatarSpec(
                id = "preset_jack",
                title = "Royal Jack",
                palette = AvatarPaletteStyle.ROYAL_EMERALD,
                emblem = AvatarEmblem.ROYAL_JACK,
                pattern = AvatarPattern.DIAMOND_LATTICE,
                frame = AvatarFrameStyle.DOUBLE_BEZEL,
                accentVariant = 0
            )
        ),
        AvatarPreset(
            id = "preset_queen",
            title = "Velvet Queen",
            spec = AvatarSpec(
                id = "preset_queen",
                title = "Velvet Queen",
                palette = AvatarPaletteStyle.CRIMSON_VELVET,
                emblem = AvatarEmblem.EMERALD_QUEEN,
                pattern = AvatarPattern.HALO_RAYS,
                frame = AvatarFrameStyle.ROYAL_HALO,
                accentVariant = 1
            )
        ),
        AvatarPreset(
            id = "preset_king",
            title = "Sovereign King",
            spec = AvatarSpec(
                id = "preset_king",
                title = "Sovereign King",
                palette = AvatarPaletteStyle.ANTIQUE_GOLD,
                emblem = AvatarEmblem.SOVEREIGN_KING,
                pattern = AvatarPattern.STARBURST,
                frame = AvatarFrameStyle.COMPASS_NODES,
                accentVariant = 2
            )
        ),
        AvatarPreset(
            id = "preset_spade",
            title = "Spade Ace",
            spec = AvatarSpec(
                id = "preset_spade",
                title = "Spade Ace",
                palette = AvatarPaletteStyle.OBSIDIAN_ONYX,
                emblem = AvatarEmblem.ACE_SPADE,
                pattern = AvatarPattern.CRISS_CROSS,
                frame = AvatarFrameStyle.DOUBLE_BEZEL,
                accentVariant = 3
            )
        ),
        AvatarPreset(
            id = "preset_heart",
            title = "Crimson Heart",
            spec = AvatarSpec(
                id = "preset_heart",
                title = "Crimson Heart",
                palette = AvatarPaletteStyle.COPPER_EMBER,
                emblem = AvatarEmblem.CRIMSON_HEART,
                pattern = AvatarPattern.CHEVRON,
                frame = AvatarFrameStyle.DOTTED_GUILD,
                accentVariant = 0
            )
        ),
        AvatarPreset(
            id = "preset_diamond",
            title = "Navigator",
            spec = AvatarSpec(
                id = "preset_diamond",
                title = "Navigator",
                palette = AvatarPaletteStyle.MIDNIGHT_SAPPHIRE,
                emblem = AvatarEmblem.DIAMOND_COMPASS,
                pattern = AvatarPattern.CONCENTRIC_RINGS,
                frame = AvatarFrameStyle.COMPASS_NODES,
                accentVariant = 1
            )
        ),
        AvatarPreset(
            id = "preset_club",
            title = "Clover Tactician",
            spec = AvatarSpec(
                id = "preset_club",
                title = "Clover Tactician",
                palette = AvatarPaletteStyle.TEAL_COMPASS,
                emblem = AvatarEmblem.CLUB_CLOVER,
                pattern = AvatarPattern.DIAMOND_LATTICE,
                frame = AvatarFrameStyle.DOTTED_GUILD,
                accentVariant = 2
            )
        ),
        AvatarPreset(
            id = "preset_wanderer",
            title = "Wanderlust",
            spec = AvatarSpec(
                id = "preset_wanderer",
                title = "Wanderlust",
                palette = AvatarPaletteStyle.IMPERIAL_PLUM,
                emblem = AvatarEmblem.WANDERER_STAR,
                pattern = AvatarPattern.STARBURST,
                frame = AvatarFrameStyle.ROYAL_HALO,
                accentVariant = 3
            )
        )
    )

    private val botPool = listOf(
        "preset_queen",
        "preset_spade",
        "preset_king",
        "preset_diamond",
        "preset_club",
        "preset_wanderer"
    )

    fun botAvatarFor(seatIndex: Int): String {
        return botPool[seatIndex.absoluteValue % botPool.size]
    }

    fun sanitizeId(raw: String?): String {
        val cleaned = raw?.trim().orEmpty()
            .lowercase()
            .replace(Regex("[^a-z0-9_:-]"), "")
            .take(32)
        return if (cleaned.length >= 2) cleaned else DEFAULT_AVATAR_ID
    }

    fun buildGeneratedId(
        palette: AvatarPaletteStyle,
        emblem: AvatarEmblem,
        pattern: AvatarPattern,
        frame: AvatarFrameStyle,
        accentVariant: Int = 0
    ): String {
        return "gen_${palette.ordinal}_${emblem.ordinal}_${pattern.ordinal}_${frame.ordinal}_${accentVariant.coerceIn(0, 9)}"
    }

    fun generateUnique(
        currentId: String? = null,
        random: Random = Random.Default
    ): AvatarSpec {
        repeat(6) {
            val palette = AvatarPaletteStyle.entries[random.nextInt(AvatarPaletteStyle.entries.size)]
            val emblem = AvatarEmblem.entries[random.nextInt(AvatarEmblem.entries.size)]
            val pattern = AvatarPattern.entries[random.nextInt(AvatarPattern.entries.size)]
            val frame = AvatarFrameStyle.entries[random.nextInt(AvatarFrameStyle.entries.size)]
            val variant = random.nextInt(4)
            val id = buildGeneratedId(palette, emblem, pattern, frame, variant)
            if (id != currentId) {
                return resolve(id)
            }
        }
        val fallback = buildGeneratedId(
            AvatarPaletteStyle.MIDNIGHT_SAPPHIRE,
            AvatarEmblem.WANDERER_STAR,
            AvatarPattern.HALO_RAYS,
            AvatarFrameStyle.COMPASS_NODES,
            random.nextInt(4)
        )
        return resolve(fallback)
    }

    fun resolve(avatarId: String?, fallbackSeedName: String = ""): AvatarSpec {
        val sanitized = sanitizeId(avatarId)
        presets.firstOrNull { it.id == sanitized }?.let { return it.spec }

        if (sanitized.startsWith("gen_")) {
            val parts = sanitized.removePrefix("gen_").split("_")
            if (parts.size >= 4) {
                val pIdx = parts[0].toIntOrNull()?.absoluteValue?.rem(AvatarPaletteStyle.entries.size) ?: 0
                val eIdx = parts[1].toIntOrNull()?.absoluteValue?.rem(AvatarEmblem.entries.size) ?: 0
                val patIdx = parts[2].toIntOrNull()?.absoluteValue?.rem(AvatarPattern.entries.size) ?: 0
                val fIdx = parts[3].toIntOrNull()?.absoluteValue?.rem(AvatarFrameStyle.entries.size) ?: 0
                val variant = parts.getOrNull(4)?.toIntOrNull()?.coerceIn(0, 9) ?: 0
                val palette = AvatarPaletteStyle.entries[pIdx]
                val emblem = AvatarEmblem.entries[eIdx]
                return AvatarSpec(
                    id = sanitized,
                    title = "${palette.label} ${emblem.label}",
                    palette = palette,
                    emblem = emblem,
                    pattern = AvatarPattern.entries[patIdx],
                    frame = AvatarFrameStyle.entries[fIdx],
                    accentVariant = variant,
                    isGenerated = true
                )
            }
        }

        if (fallbackSeedName.isNotBlank()) {
            val hash = fallbackSeedName.hashCode().absoluteValue
            val palette = AvatarPaletteStyle.entries[hash % AvatarPaletteStyle.entries.size]
            val emblem = AvatarEmblem.entries[(hash / 7) % AvatarEmblem.entries.size]
            val pattern = AvatarPattern.entries[(hash / 13) % AvatarPattern.entries.size]
            val frame = AvatarFrameStyle.entries[(hash / 23) % AvatarFrameStyle.entries.size]
            return AvatarSpec(
                id = buildGeneratedId(palette, emblem, pattern, frame, hash % 4),
                title = "${palette.label} ${emblem.label}",
                palette = palette,
                emblem = emblem,
                pattern = pattern,
                frame = frame,
                accentVariant = hash % 4,
                isGenerated = true
            )
        }

        return presets.first().spec
    }
}
