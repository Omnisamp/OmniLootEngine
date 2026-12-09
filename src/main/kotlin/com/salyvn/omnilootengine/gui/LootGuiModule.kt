package com.salyvn.omnilootengine.gui

import com.salyvn.omnilootengine.OmniLootEnginePlugin
import com.salyvn.omnilootengine.config.ActionButtonSpec
import com.salyvn.omnilootengine.config.LootEngineConfig
import com.salyvn.omnilootengine.pity.PityTrackerModule
import com.salyvn.omnilootengine.util.TextUtil
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack

class LootGuiModule(
    private val plugin: OmniLootEnginePlugin,
    private val config: LootEngineConfig
) : Listener {

    private class PlayerOverviewHolder : InventoryHolder {
        lateinit var backing: Inventory
        override fun getInventory(): Inventory = backing
    }

    private class AdminPanelHolder : InventoryHolder {
        lateinit var backing: Inventory
        override fun getInventory(): Inventory = backing
    }

    fun openPlayerGui(player: Player) {
        val holder = PlayerOverviewHolder()
        val inv = Bukkit.createInventory(holder, config.playerGuiSize, TextUtil.colorize(config.playerGuiTitle))
        holder.backing = inv
        fillBackground(inv)

        val statuses = plugin.pityTracker.statusFor(player.uniqueId)
        for ((index, status) in statuses.withIndex()) {
            val slot = config.playerPoolSlots.getOrNull(index) ?: break
            if (slot !in 0 until inv.size) continue
            val mat = config.parseMaterial(status.pool.iconMaterial, Material.CHEST)
            val basePct = PityTrackerModule.formatPercent(status.pool.baseChance)
            val nextPct = PityTrackerModule.formatPercent(status.nextChance)
            val capStr = if (status.pool.hardPity > 0) status.pool.hardPity.toString() else "None"
            val stateText = if (status.nextIsHardPity) config.statusGuaranteedText else config.statusActiveText
            val lore = config.playerPoolLore.map { line ->
                line.replace("%counter%", status.counter.toString())
                    .replace("%base%", basePct)
                    .replace("%chance%", nextPct)
                    .replace("%hardpity%", capStr)
                    .replace("%status%", stateText)
            }
            inv.setItem(slot, buildItem(mat, status.pool.displayName, lore))
        }

        val tiers = config.orderedTiers
        for ((index, tier) in tiers.withIndex()) {
            val slot = config.playerRaritySlots.getOrNull(index) ?: break
            if (slot !in 0 until inv.size) continue
            val mat = config.parseMaterial(tier.iconMaterial, Material.DIAMOND)
            val beamState = if (tier.showBeam && tier.order >= config.beamMinRarityOrder && config.lootBeamsEnabled) {
                config.stateEnabledText
            } else {
                config.stateDisabledText
            }
            val annState = if (tier.announce && tier.order >= config.announceMinRarityOrder && config.rareAnnouncerEnabled) {
                config.stateEnabledText
            } else {
                config.stateDisabledText
            }
            val lore = config.playerRarityLore.map { line ->
                line.replace("%order%", tier.order.toString())
                    .replace("%beam%", beamState)
                    .replace("%announce%", annState)
            }
            inv.setItem(slot, buildItem(mat, "${tier.color}${tier.display}", lore))
        }

        if (player.hasPermission("omnilootengine.admin")) {
            placeActionButton(inv, config.adminShortcutButton)
        }
        placeActionButton(inv, config.closeButton)

        player.openInventory(inv)
    }

    fun openAdminGui(player: Player) {
        val holder = AdminPanelHolder()
        val inv = Bukkit.createInventory(holder, config.adminGuiSize, TextUtil.colorize(config.adminGuiTitle))
        holder.backing = inv
        fillBackground(inv)

        for ((moduleKey, spec) in config.adminModuleButtons) {
            if (spec.slot !in 0 until inv.size) continue
            val enabled = config.isModuleEnabled(moduleKey)
            val mat = if (enabled) spec.enabledMaterial else spec.disabledMaterial
            val stateText = if (enabled) config.stateEnabledText else config.stateDisabledText
            val discordText = if (config.discordActive()) config.stateEnabledText else config.stateDisabledText
            val lore = spec.lore.map { line ->
                line.replace("%state%", stateText)
                    .replace("%active_beams%", plugin.lootBeams.activeCount().toString())
                    .replace("%pool_count%", config.pityPools.size.toString())
                    .replace("%discord_state%", discordText)
                    .replace("%drop_table_count%", config.entityDropTables.size.toString())
            }
            inv.setItem(spec.slot, buildItem(mat, spec.name, lore))
        }

        placeActionButton(inv, config.adminTestDropButton)
        placeActionButton(inv, config.adminReloadButton)
        placeActionButton(inv, config.adminBackButton)

        player.openInventory(inv)
    }

    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val holder = event.view.topInventory.holder
        if (holder !is PlayerOverviewHolder && holder !is AdminPanelHolder) return
        event.isCancelled = true

        val player = event.whoClicked as? Player ?: return
        if (event.clickedInventory != event.view.topInventory) return
        val slot = event.slot

        if (holder is PlayerOverviewHolder) {
            if (slot == config.closeButton.slot) {
                player.closeInventory()
            } else if (slot == config.adminShortcutButton.slot && player.hasPermission("omnilootengine.admin")) {
                openAdminGui(player)
            }
            return
        }

        if (!player.hasPermission("omnilootengine.admin")) {
            player.closeInventory()
            player.sendMessage(TextUtil.colorize(config.prefix() + config.message("no-permission")))
            return
        }

        for ((moduleKey, spec) in config.adminModuleButtons) {
            if (slot == spec.slot) {
                val next = !config.isModuleEnabled(moduleKey)
                plugin.toggleModule(moduleKey, next)
                val stateText = if (next) config.stateEnabledText else config.stateDisabledText
                val msg = config.prefix() + config.message("module-toggled")
                    .replace("%module%", moduleKey)
                    .replace("%state%", stateText)
                player.sendMessage(TextUtil.colorize(msg))
                openAdminGui(player)
                return
            }
        }

        when (slot) {
            config.adminTestDropButton.slot -> {
                player.closeInventory()
                val topTier = config.orderedTiers.lastOrNull() ?: config.defaultTier()
                plugin.spawnTestRareDrop(player, topTier)
            }
            config.adminReloadButton.slot -> {
                plugin.reload()
                player.sendMessage(TextUtil.colorize(config.prefix() + config.message("reloaded")))
                openAdminGui(player)
            }
            config.adminBackButton.slot -> {
                openPlayerGui(player)
            }
        }
    }

    private fun fillBackground(inv: Inventory) {
        val filler = ItemStack(config.fillerMaterial)
        val meta = filler.itemMeta
        if (meta != null) {
            meta.displayName(Component.empty())
            filler.itemMeta = meta
        }
        for (i in 0 until inv.size) {
            inv.setItem(i, filler)
        }
    }

    private fun placeActionButton(inv: Inventory, spec: ActionButtonSpec) {
        if (spec.slot !in 0 until inv.size) return
        inv.setItem(spec.slot, buildItem(spec.material, spec.name, spec.lore))
    }

    private fun buildItem(material: Material, name: String, lore: List<String>): ItemStack {
        val item = ItemStack(material)
        val meta = item.itemMeta ?: return item
        meta.displayName(TextUtil.guiComponent(name))
        if (lore.isNotEmpty()) {
            meta.lore(TextUtil.guiLore(lore))
        }
        item.itemMeta = meta
        return item
    }
}
