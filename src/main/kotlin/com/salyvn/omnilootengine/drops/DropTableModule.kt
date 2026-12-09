package com.salyvn.omnilootengine.drops

import com.salyvn.omnilootengine.config.LootEngineConfig
import com.salyvn.omnilootengine.pity.PityTrackerModule
import com.salyvn.omnilootengine.rarity.RarityResolver
import com.salyvn.omnilootengine.util.TextUtil
import org.bukkit.Material
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDeathEvent
import org.bukkit.inventory.ItemStack
import java.util.concurrent.ThreadLocalRandom

class DropTableModule(
    private val config: LootEngineConfig,
    private val resolver: RarityResolver,
    private val pityTracker: PityTrackerModule
) : Listener {

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onEntityDeath(event: EntityDeathEvent) {
        if (!config.dropTablesEnabled) return
        val entries = config.entityDropTables[event.entityType.name] ?: return
        val killer = event.entity.killer
        val triggeredPools = HashSet<String>()

        for (entry in entries) {
            if (entry.pityPoolId != null && killer != null && triggeredPools.add(entry.pityPoolId)) {
                pityTracker.attemptWithFeedback(killer, entry.pityPoolId)
            }

            if (ThreadLocalRandom.current().nextDouble() > entry.chance) continue
            val material = Material.matchMaterial(entry.material) ?: continue
            val stack = ItemStack(material, entry.amount)
            val meta = stack.itemMeta
            if (meta != null && !entry.displayName.isNullOrBlank()) {
                meta.displayName(TextUtil.guiComponent(entry.displayName))
                stack.itemMeta = meta
            }
            resolver.tagRarity(stack, entry.rarityId)
            event.drops.add(stack)
        }
    }
}
