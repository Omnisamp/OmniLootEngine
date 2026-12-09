package com.salyvn.omnilootengine.pity

import com.salyvn.omnilootengine.rarity.RarityResolver
import net.milkbowl.vault.economy.Economy
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin

class PityRewardService(
    private val plugin: JavaPlugin,
    private val resolver: RarityResolver
) {

    private var economy: Economy? = null

    init {
        if (Bukkit.getPluginManager().getPlugin("Vault") != null) {
            val rsp = Bukkit.getServicesManager().getRegistration(Economy::class.java)
            economy = rsp?.provider
            if (economy != null) {
                plugin.logger.info("Hooked Vault economy for OmniLootEngine pity rewards.")
            }
        }
    }

    fun grant(player: Player, pool: PityPool) {
        if (pool.rewardCommands.isNotEmpty()) {
            val commands = pool.rewardCommands.map { it.replace("%player%", player.name).removePrefix("/") }
                .filter { it.isNotBlank() }
            if (commands.isNotEmpty()) {
                Bukkit.getGlobalRegionScheduler().execute(plugin) {
                    val console = Bukkit.getConsoleSender()
                    for (cmd in commands) {
                        Bukkit.dispatchCommand(console, cmd)
                    }
                }
            }
        }

        if (pool.rewardMoney > 0.0) {
            economy?.depositPlayer(player, pool.rewardMoney)
        }

        val itemReward = pool.rewardItem
        if (itemReward != null) {
            val material = Material.matchMaterial(itemReward.material)
            if (material != null) {
                val stack = ItemStack(material, itemReward.amount)
                resolver.tagRarity(stack, pool.rarityId)
                val leftover = player.inventory.addItem(stack)
                for (drop in leftover.values) {
                    player.world.dropItemNaturally(player.location, drop)
                }
            } else {
                plugin.logger.warning("Pity pool '${pool.id}' has invalid reward material '${itemReward.material}'.")
            }
        }
    }
}
