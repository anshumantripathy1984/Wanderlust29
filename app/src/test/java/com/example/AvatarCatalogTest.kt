package com.example

import com.example.game.AvatarCatalog
import com.example.game.AvatarEmblem
import com.example.game.AvatarFrameStyle
import com.example.game.AvatarPaletteStyle
import com.example.game.AvatarPattern
import com.example.game.GameEngine
import com.example.game.RuleSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AvatarCatalogTest {

    private val idPattern = Regex("^[a-zA-Z0-9_:-]+$")

    @Test
    fun `presets resolve cleanly and satisfy rule length and regex`() {
        assertEquals(8, AvatarCatalog.presets.size)
        AvatarCatalog.presets.forEach { preset ->
            assertTrue(preset.id.length in 2..32)
            assertTrue(idPattern.matches(preset.id))
            val resolved = AvatarCatalog.resolve(preset.id, fallbackSeedName = "Tester")
            assertEquals(preset.id, resolved.id)
            assertEquals(preset.spec.emblem, resolved.emblem)
            assertEquals(preset.spec.palette, resolved.palette)
        }
    }

    @Test
    fun `generateUnique produces valid distinct generated tokens`() {
        var previous = AvatarCatalog.DEFAULT_AVATAR_ID
        val rng = Random(12345)
        repeat(15) {
            val next = AvatarCatalog.generateUnique(currentId = previous, random = rng)
            assertNotEquals(previous, next.id)
            assertTrue("Generated ID ${next.id} length out of bounds", next.id.length in 2..32)
            assertTrue("Generated ID ${next.id} failed regex", idPattern.matches(next.id))
            assertTrue(next.isGenerated)
            val roundTrip = AvatarCatalog.resolve(next.id, fallbackSeedName = "Alice")
            assertEquals(next.palette, roundTrip.palette)
            assertEquals(next.emblem, roundTrip.emblem)
            assertEquals(next.pattern, roundTrip.pattern)
            assertEquals(next.frame, roundTrip.frame)
            previous = next.id
        }
    }

    @Test
    fun `buildGeneratedId round-trips custom trait combinations`() {
        val id = AvatarCatalog.buildGeneratedId(
            palette = AvatarPaletteStyle.IMPERIAL_PLUM,
            emblem = AvatarEmblem.WANDERER_STAR,
            pattern = AvatarPattern.HALO_RAYS,
            frame = AvatarFrameStyle.COMPASS_NODES,
            accentVariant = 3
        )
        assertTrue(id.length in 2..32)
        assertTrue(idPattern.matches(id))

        val spec = AvatarCatalog.resolve(id)
        assertEquals(AvatarPaletteStyle.IMPERIAL_PLUM, spec.palette)
        assertEquals(AvatarEmblem.WANDERER_STAR, spec.emblem)
        assertEquals(AvatarPattern.HALO_RAYS, spec.pattern)
        assertEquals(AvatarFrameStyle.COMPASS_NODES, spec.frame)
        assertEquals(3, spec.accentVariant)
    }

    @Test
    fun `createSeats assigns player avatar and distinct AI bot avatars`() {
        val customAvatar = AvatarCatalog.buildGeneratedId(
            palette = AvatarPaletteStyle.ANTIQUE_GOLD,
            emblem = AvatarEmblem.SOVEREIGN_KING,
            pattern = AvatarPattern.STARBURST,
            frame = AvatarFrameStyle.ROYAL_HALO
        )
        val seats = GameEngine.createSeats(
            ruleSet = RuleSet.EXPANDED_32,
            localPlayerName = "Anshuman",
            localAvatarId = customAvatar
        )
        assertEquals(6, seats.size)
        assertEquals(customAvatar, seats[0].avatarId)
        val aiAvatars = seats.drop(1).map { it.avatarId }.toSet()
        assertEquals(5, aiAvatars.size)
        assertTrue(aiAvatars.all { idPattern.matches(it) && it.length in 2..32 })
    }
}
