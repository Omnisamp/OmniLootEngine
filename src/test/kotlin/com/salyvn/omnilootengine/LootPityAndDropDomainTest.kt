package com.salyvn.omnilootengine

import com.salyvn.omnilootengine.pity.PityPool
import com.salyvn.omnilootengine.pity.PityTrackerModule
import com.salyvn.omnilootengine.rarity.RarityTier
import org.bukkit.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LootPityAndDropDomainTest {

    @Test
    fun pityEscalationBoundsHoldAcrossZeroAndExtremeCounts() {
        val pool = PityPool(
            id = "legendary_boss_drop",
            displayName = "Legendary Drop",
            iconMaterial = "DIAMOND",
            rarityId = "LEGENDARY",
            baseChance = 0.05,
            increment = 0.05,
            hardPity = 20,
            rewardCommands = emptyList(),
            rewardMoney = 250.0,
            rewardItem = null
        )
        assertEquals(0.05, pool.chanceAt(0), 1e-6)
        assertEquals(0.55, pool.chanceAt(10), 1e-6)
        assertEquals(1.00, pool.chanceAt(20), 1e-6)
        assertEquals(1.00, pool.chanceAt(999), 1e-6)
        assertFalse(pool.isHardPityHit(0))
        assertFalse(pool.isHardPityHit(18))
        assertTrue(pool.isHardPityHit(19))
        assertTrue(pool.isHardPityHit(25))
    }

    @Test
    fun formatPercentHandlesBoundaryValues() {
        assertEquals("0", PityTrackerModule.formatPercent(0.0))
        assertEquals("100", PityTrackerModule.formatPercent(1.0))
        assertEquals("5", PityTrackerModule.formatPercent(0.05))
    }

    @Test
    fun hexColorParsingSupportsStandardPaletteValues() {
        assertEquals(Color.fromRGB(0x00, 0xFF, 0x88), RarityTier.parseHexColor("#00ff88"))
        assertEquals(Color.fromRGB(0xAA, 0x00, 0xFF), RarityTier.parseHexColor("#aa00ff"))
    }
}
