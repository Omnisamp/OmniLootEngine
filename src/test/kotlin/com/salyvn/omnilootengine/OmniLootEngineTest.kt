package com.salyvn.omnilootengine

import com.salyvn.omnilootengine.announce.DiscordWebhookClient
import com.salyvn.omnilootengine.pity.PityPool
import com.salyvn.omnilootengine.pity.PityTrackerModule
import com.salyvn.omnilootengine.rarity.RarityTier
import org.bukkit.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OmniLootEngineTest {

    @Test
    fun pityChanceEscalatesAndClampsAtOne() {
        val pool = PityPool(
            id = "mythic_shard",
            displayName = "Mythic Shard",
            iconMaterial = "NETHER_STAR",
            rarityId = "MYTHIC",
            baseChance = 0.10,
            increment = 0.15,
            hardPity = 10,
            rewardCommands = emptyList(),
            rewardMoney = 0.0,
            rewardItem = null
        )

        assertEquals(0.10, pool.chanceAt(0), 1e-6)
        assertEquals(0.40, pool.chanceAt(2), 1e-6)
        assertEquals(1.00, pool.chanceAt(12), 1e-6)
        assertFalse(pool.isHardPityHit(8))
        assertTrue(pool.isHardPityHit(9))
        assertEquals("12.5", PityTrackerModule.formatPercent(0.125))
        assertEquals("25", PityTrackerModule.formatPercent(0.25))
    }

    @Test
    fun rarityHexColorAndDiscordPayloadEscapeCorrectly() {
        val color = RarityTier.parseHexColor("#ffb028")
        assertEquals(Color.fromRGB(0xFF, 0xB0, 0x28), color)

        val tier = RarityTier(
            id = "LEGENDARY",
            order = 4,
            display = "Legendary",
            color = "<gold>",
            beamColor = color,
            glowColor = color,
            showBeam = true,
            announce = true,
            labelPrefix = "&6&l",
            iconMaterial = "NETHERITE_INGOT"
        )
        assertEquals(0xFFB028, tier.rgbInt())

        val payload = DiscordWebhookClient.buildPayload("Alex", "Blade \"Alpha\"\nMk2", tier, "OmniLootEngine")
        assertTrue(payload.contains("Blade \\\"Alpha\\\"\\nMk2"))
        assertTrue(payload.contains("\"color\":16756776"))
    }
}
