package com.salyvn.omnilootengine

import com.salyvn.omnilootengine.announce.DiscordWebhookClient
import com.salyvn.omnilootengine.announce.RareAnnouncerModule
import com.salyvn.omnilootengine.beam.LootBeamModule
import com.salyvn.omnilootengine.command.OmniLootCommand
import com.salyvn.omnilootengine.config.LootEngineConfig
import com.salyvn.omnilootengine.drops.DropTableModule
import com.salyvn.omnilootengine.gui.LootGuiModule
import com.salyvn.omnilootengine.hook.OmniLootPlaceholderExpansion
import com.salyvn.omnilootengine.pity.PityRewardService
import com.salyvn.omnilootengine.pity.PityTrackerModule
import com.salyvn.omnilootengine.pity.PlayerPityStore
import com.salyvn.omnilootengine.rarity.RarityResolver
import com.salyvn.omnilootengine.rarity.RarityTier
import com.salyvn.omnilootengine.update.UpdateChecker
import com.salyvn.omnilootengine.util.TextUtil
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin

class OmniLootEnginePlugin : JavaPlugin() {

    lateinit var engineConfig: LootEngineConfig
        private set
    lateinit var rarityResolver: RarityResolver
        private set
    lateinit var lootBeams: LootBeamModule
        private set
    lateinit var pityStore: PlayerPityStore
        private set
    lateinit var pityRewardService: PityRewardService
        private set
    lateinit var pityTracker: PityTrackerModule
        private set
    lateinit var discordClient: DiscordWebhookClient
        private set
    lateinit var rareAnnouncer: RareAnnouncerModule
        private set
    lateinit var dropTables: DropTableModule
        private set
    lateinit var guiModule: LootGuiModule
        private set
    lateinit var updateChecker: UpdateChecker
        private set

    private val mmoItemsPresent: Boolean
        get() = server.pluginManager.getPlugin("MMOItems") != null

    override fun onEnable() {
        saveDefaultConfig()
        engineConfig = LootEngineConfig(this)
        engineConfig.load()

        rarityResolver = RarityResolver(this, engineConfig, mmoItemsPresent)
        lootBeams = LootBeamModule(this, engineConfig, rarityResolver)
        pityStore = PlayerPityStore(this)
        pityRewardService = PityRewardService(this, rarityResolver)
        pityTracker = PityTrackerModule(this, engineConfig, pityStore, pityRewardService)
        discordClient = DiscordWebhookClient(this, engineConfig)
        rareAnnouncer = RareAnnouncerModule(this, engineConfig, rarityResolver, discordClient)
        dropTables = DropTableModule(engineConfig, rarityResolver, pityTracker)
        guiModule = LootGuiModule(this, engineConfig)
        updateChecker = UpdateChecker(this, engineConfig)

        lootBeams.sweepOrphans()
        pityTracker.start()

        val pm = server.pluginManager
        pm.registerEvents(lootBeams, this)
        pm.registerEvents(pityTracker, this)
        pm.registerEvents(rareAnnouncer, this)
        pm.registerEvents(dropTables, this)
        pm.registerEvents(guiModule, this)
        pm.registerEvents(updateChecker, this)

        registerPlaceholders()
        OmniLootCommand(this).register()
        updateChecker.checkAsync()

        logger.info(
            "OmniLootEngine v${pluginMeta.version} enabled: " +
                "${engineConfig.orderedTiers.size} tiers, " +
                "${engineConfig.pityPools.size} pity pools, " +
                "${engineConfig.entityDropTables.size} drop tables."
        )
    }

    override fun onDisable() {
        if (::lootBeams.isInitialized) lootBeams.removeAll()
        if (::pityTracker.isInitialized) pityTracker.shutdown()
        logger.info("OmniLootEngine disabled.")
    }

    fun reload() {
        engineConfig.load()
        lootBeams.removeAll()
        pityTracker.reload()
        logger.info("OmniLootEngine reloaded.")
    }

    fun toggleModule(moduleKey: String, enabled: Boolean) {
        engineConfig.setModuleEnabled(moduleKey, enabled)
        if (moduleKey.equals("loot-beams", ignoreCase = true) && !enabled) {
            lootBeams.removeAll()
        }
    }

    fun spawnTestRareDrop(player: Player, tier: RarityTier) {
        val mat = engineConfig.parseMaterial(tier.iconMaterial, Material.NETHER_STAR)
        val item = ItemStack(mat, 1)
        val meta = item.itemMeta
        if (meta != null) {
            val rawName = engineConfig.message("test-item-name", "%color%Test %tier% Relic")
                .replace("%color%", tier.color)
                .replace("%tier%", tier.display)
            meta.displayName(TextUtil.guiComponent(rawName))
            item.itemMeta = meta
        }
        rarityResolver.tagRarity(item, tier.id)

        player.scheduler.run(this, { _ ->
            if (!player.isOnline) return@run
            val dropLoc = player.location.clone().add(player.location.direction.normalize().multiply(1.5))
            val dropped = player.world.dropItem(dropLoc, item)
            rareAnnouncer.markAnnounced(dropped)
            if (engineConfig.lootBeamsEnabled) {
                lootBeams.spawnBeam(dropped, tier)
            }
            if (engineConfig.rareAnnouncerEnabled) {
                rareAnnouncer.announce(player.name, item, tier, bypassCooldown = true)
            }
            val msg = engineConfig.prefix() + engineConfig.message("test-drop-spawned")
                .replace("%tier%", tier.display)
            player.sendMessage(TextUtil.colorize(msg))
        }, null)
    }

    private fun registerPlaceholders() {
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) return
        runCatching {
            OmniLootPlaceholderExpansion(pluginMeta.version, engineConfig, pityTracker, lootBeams).register()
            logger.info("Registered PlaceholderAPI expansion 'omniloot'.")
        }.onFailure {
            logger.warning("Failed to register PlaceholderAPI expansion: ${it.message}")
        }
    }
}
