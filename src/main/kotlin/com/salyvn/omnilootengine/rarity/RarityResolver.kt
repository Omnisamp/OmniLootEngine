package com.salyvn.omnilootengine.rarity

import com.salyvn.omnilootengine.config.LootEngineConfig
import org.bukkit.NamespacedKey
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.EnchantmentStorageMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.java.JavaPlugin

class RarityResolver(
    plugin: JavaPlugin,
    private val config: LootEngineConfig,
    private val mmoItemsPresent: Boolean
) {

    // MMOItems stores its tier ID in PDC under lowercase namespace/key.
    private val mmoTierKey = NamespacedKey("mmoitems", "mmoitems_tier")
    val engineRarityKey = NamespacedKey(plugin, "rarity")

    fun tagRarity(item: ItemStack, rarityId: String) {
        val meta = item.itemMeta ?: return
        meta.persistentDataContainer.set(engineRarityKey, PersistentDataType.STRING, rarityId.uppercase())
        item.itemMeta = meta
    }

    fun resolveForBeam(item: ItemStack?): RarityTier? {
        if (item == null || item.type.isAir) return null
        val tier = resolveTier(item)
        return if (tier.order >= config.beamMinRarityOrder) tier else null
    }

    fun resolveForAnnounce(item: ItemStack?): RarityTier? {
        if (item == null || item.type.isAir) return null
        val tier = resolveTier(item)
        return if (tier.order >= config.announceMinRarityOrder && tier.announce) tier else null
    }

    fun resolveTier(item: ItemStack): RarityTier {
        val meta = item.itemMeta

        if (meta != null) {
            val tagged = runCatching {
                meta.persistentDataContainer.get(engineRarityKey, PersistentDataType.STRING)
            }.getOrNull()
            if (tagged != null) {
                resolveAlias(tagged)?.let { return it }
            }

            if (mmoItemsPresent && config.useMmoItems) {
                val mmoTier = runCatching {
                    meta.persistentDataContainer.get(mmoTierKey, PersistentDataType.STRING)
                }.getOrNull()
                if (mmoTier != null) {
                    resolveAlias(mmoTier)?.let { return it }
                }
            }
        }

        val matRarity = config.fallbackMaterialRarity(item.type.name)
        if (matRarity != null) {
            config.tier(matRarity)?.let { return it }
        }

        val base = config.defaultTier()
        val totalLevels = totalEnchantLevels(item)
        if (totalLevels > 0) {
            if (config.enchantHeuristicEnabled && totalLevels >= config.enchantThreshold) {
                config.tier(config.enchantTierId)?.let { promoted ->
                    if (promoted.order > base.order) return promoted
                }
            }
            if (config.enchantLevelPerStep > 0) {
                val steps = totalLevels / config.enchantLevelPerStep
                if (steps > 0) return config.bumpTier(base, steps)
            }
        }

        return base
    }

    private fun resolveAlias(rawId: String): RarityTier? {
        val id = rawId.trim().uppercase()
        config.tier(id)?.let { return it }
        val alias = when (id) {
            "MAGIC" -> "UNCOMMON"
            "UNIQUE" -> "EPIC"
            "MYTHICAL" -> "MYTHIC"
            else -> null
        }
        return alias?.let { config.tier(it) }
    }

    private fun totalEnchantLevels(item: ItemStack): Int {
        val meta = item.itemMeta ?: return 0
        var sum = meta.enchants.values.sum()
        if (meta is EnchantmentStorageMeta) {
            sum += meta.storedEnchants.values.sum()
        }
        return sum
    }
}
