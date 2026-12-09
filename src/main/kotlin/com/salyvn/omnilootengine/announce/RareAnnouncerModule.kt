package com.salyvn.omnilootengine.announce

import com.salyvn.omnilootengine.config.LootEngineConfig
import com.salyvn.omnilootengine.rarity.RarityResolver
import com.salyvn.omnilootengine.rarity.RarityTier
import com.salyvn.omnilootengine.util.TextUtil
import net.kyori.adventure.text.Component
import net.kyori.adventure.title.Title
import org.bukkit.Bukkit
import org.bukkit.NamespacedKey
import org.bukkit.entity.Item
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDeathEvent
import org.bukkit.event.entity.ItemSpawnEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.java.JavaPlugin
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

class RareAnnouncerModule(
    private val plugin: JavaPlugin,
    private val config: LootEngineConfig,
    private val resolver: RarityResolver,
    private val discord: DiscordWebhookClient
) : Listener {

    private val cooldowns = ConcurrentHashMap<String, Long>()
    private val announcedKey = NamespacedKey(plugin, "announced")

    fun announce(finderName: String, item: ItemStack, tier: RarityTier, bypassCooldown: Boolean = false): Boolean {
        if (!config.rareAnnouncerEnabled) return false
        if (tier.order < config.announceMinRarityOrder) return false
        if (!tier.announce) return false
        if (!bypassCooldown && isOnCooldown(finderName, item, tier)) return false

        val itemComponent = item.displayName()
        val tierComponent = TextUtil.colorize("${tier.color}${tier.display}")

        if (config.chatChannelEnabled) {
            val chat = renderTemplate(config.chatTemplate, finderName, itemComponent, tierComponent)
            Bukkit.getServer().sendMessage(chat)
        }

        if (config.titleChannelEnabled) {
            val titleMain = renderTemplate(config.titleTemplate, finderName, itemComponent, tierComponent)
            val subtitle = renderTemplate(config.subtitleTemplate, finderName, itemComponent, tierComponent)
            val title = Title.title(
                titleMain,
                subtitle,
                Title.Times.times(
                    Duration.ofMillis(config.titleFadeInMs),
                    Duration.ofMillis(config.titleStayMs),
                    Duration.ofMillis(config.titleFadeOutMs)
                )
            )
            for (player in Bukkit.getOnlinePlayers()) {
                player.showTitle(title)
            }
        }

        if (config.actionbarChannelEnabled) {
            val bar = renderTemplate(config.actionbarTemplate, finderName, itemComponent, tierComponent)
            for (player in Bukkit.getOnlinePlayers()) {
                player.sendActionBar(bar)
            }
        }

        discord.send(finderName, plainItemName(item), tier)
        return true
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onEntityDeath(event: EntityDeathEvent) {
        if (!config.rareAnnouncerEnabled) return
        val killer = event.entity.killer
        val finder = killer?.name ?: config.worldSourceLabel
        for (drop in event.drops) {
            val tier = resolver.resolveForAnnounce(drop) ?: continue
            announce(finder, drop, tier)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onItemSpawn(event: ItemSpawnEvent) {
        if (!config.rareAnnouncerEnabled) return
        val entity = event.entity
        if (isAnnounced(entity)) return
        val stack = entity.itemStack
        val tier = resolver.resolveForAnnounce(stack) ?: return
        if (announce(config.worldSourceLabel, stack, tier)) {
            markAnnounced(entity)
        }
    }

    fun markAnnounced(entity: Item) {
        runCatching {
            entity.persistentDataContainer.set(announcedKey, PersistentDataType.BYTE, 1)
        }
    }

    private fun isAnnounced(entity: Item): Boolean = runCatching {
        entity.persistentDataContainer.has(announcedKey, PersistentDataType.BYTE)
    }.getOrDefault(false)

    private fun isOnCooldown(finderName: String, item: ItemStack, tier: RarityTier): Boolean {
        val seconds = config.announceCooldownSeconds
        if (seconds <= 0) return false
        val key = "$finderName|${item.type.name}|${tier.id}"
        val now = System.currentTimeMillis()
        val expiry = cooldowns[key]
        if (expiry != null && expiry > now) return true
        cooldowns[key] = now + seconds * 1000L
        if (cooldowns.size >= 256) {
            cooldowns.entries.removeIf { it.value <= now }
        }
        return false
    }

    private fun renderTemplate(
        template: String,
        finderName: String,
        itemComponent: Component,
        tierComponent: Component
    ): Component {
        val withPlayer = template.replace("%player%", finderName)
        var result = Component.empty()
        val itemParts = withPlayer.split("%item%")
        for ((i, itemPart) in itemParts.withIndex()) {
            val tierParts = itemPart.split("%tier%")
            for ((j, seg) in tierParts.withIndex()) {
                if (seg.isNotEmpty()) result = result.append(TextUtil.colorize(seg))
                if (j < tierParts.size - 1) result = result.append(tierComponent)
            }
            if (i < itemParts.size - 1) result = result.append(itemComponent)
        }
        return result
    }

    private fun plainItemName(item: ItemStack): String {
        val meta = item.itemMeta
        if (meta != null && meta.hasDisplayName()) {
            val custom = meta.displayName()
            if (custom != null) {
                val text = TextUtil.plain(custom)
                if (text.isNotBlank()) return text
            }
        }
        return item.type.name.split('_').joinToString(" ") { part ->
            part.lowercase().replaceFirstChar { it.uppercase() }
        }
    }
}
