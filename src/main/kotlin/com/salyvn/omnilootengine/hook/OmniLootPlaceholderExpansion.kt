package com.salyvn.omnilootengine.hook

import com.salyvn.omnilootengine.beam.LootBeamModule
import com.salyvn.omnilootengine.config.LootEngineConfig
import com.salyvn.omnilootengine.pity.PityTrackerModule
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.OfflinePlayer

class OmniLootPlaceholderExpansion(
    private val pluginVersion: String,
    private val config: LootEngineConfig,
    private val pityTracker: PityTrackerModule,
    private val lootBeams: LootBeamModule
) : PlaceholderExpansion() {

    override fun getIdentifier(): String = "omniloot"
    override fun getAuthor(): String = "SalyVn"
    override fun getVersion(): String = pluginVersion
    override fun persist(): Boolean = true

    override fun onRequest(player: OfflinePlayer?, params: String): String? {
        if (params.equals("active_beams", ignoreCase = true)) {
            return lootBeams.activeCount().toString()
        }
        if (params.startsWith("module_", ignoreCase = true)) {
            val moduleKey = params.substring("module_".length).replace('_', '-')
            return if (config.isModuleEnabled(moduleKey)) "enabled" else "disabled"
        }
        if (player == null) return null

        val idx = params.lastIndexOf('_')
        if (idx <= 0 || idx == params.length - 1) return null
        val poolId = params.substring(0, idx)
        val field = params.substring(idx + 1).lowercase()

        val pool = config.poolById(poolId) ?: return null
        val count = pityTracker.counter(player.uniqueId, pool.id)
        return when (field) {
            "count" -> count.toString()
            "chance" -> PityTrackerModule.formatPercent(pool.chanceAt(count))
            "hardpity" -> pool.hardPity.toString()
            else -> null
        }
    }
}
