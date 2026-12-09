package com.salyvn.omnilootengine.config

import com.salyvn.omnilootengine.pity.ItemReward
import com.salyvn.omnilootengine.pity.PityPool
import com.salyvn.omnilootengine.rarity.RarityTier
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.configuration.file.FileConfiguration
import org.bukkit.plugin.java.JavaPlugin

data class DropEntry(
    val material: String,
    val amount: Int,
    val chance: Double,
    val displayName: String?,
    val rarityId: String,
    val pityPoolId: String?
)

data class AdminButtonSpec(
    val slot: Int,
    val enabledMaterial: Material,
    val disabledMaterial: Material,
    val name: String,
    val lore: List<String>
)

data class ActionButtonSpec(
    val slot: Int,
    val material: Material,
    val name: String,
    val lore: List<String>
)

class LootEngineConfig(private val plugin: JavaPlugin) {

    // Module switches
    @Volatile var lootBeamsEnabled: Boolean = true; private set
    @Volatile var pityTrackerEnabled: Boolean = true; private set
    @Volatile var rareAnnouncerEnabled: Boolean = true; private set
    @Volatile var dropTablesEnabled: Boolean = true; private set

    // Update checker
    var updateCheckerEnabled: Boolean = true; private set
    var modrinthSlug: String = "omnilootengine"; private set
    var spigotResourceId: Int = 0; private set
    var notifyOpsOnJoin: Boolean = true; private set

    // Shared rarity settings
    var defaultRarityId: String = "COMMON"; private set
    var useMmoItems: Boolean = true; private set
    var enchantLevelPerStep: Int = 8; private set
    var enchantHeuristicEnabled: Boolean = true; private set
    var enchantThreshold: Int = 15; private set
    var enchantTierId: String = "RARE"; private set

    private val tiers = LinkedHashMap<String, RarityTier>()
    private val fallbackMaterials = HashMap<String, String>()

    // Loot beam settings
    var beamMinRarityOrder: Int = 2; private set
    var showNameLabel: Boolean = true; private set
    var beamHeight: Double = 3.0; private set
    var beamBaseOffset: Double = 0.4; private set
    var labelOffset: Double = 1.2; private set
    var pulseEnabled: Boolean = true; private set
    var pulsePeriodTicks: Long = 30L; private set

    // Pity tracker settings
    var pityAutosaveIntervalTicks: Long = 6000L; private set
    val pityPools = mutableListOf<PityPool>()
    val mythicTriggers = mutableMapOf<String, String>()

    // Rare announcer settings
    var announceMinRarityOrder: Int = 2; private set
    var worldSourceLabel: String = "The World"; private set
    var chatChannelEnabled: Boolean = true; private set
    var titleChannelEnabled: Boolean = true; private set
    var actionbarChannelEnabled: Boolean = true; private set
    var titleFadeInMs: Long = 300L; private set
    var titleStayMs: Long = 2500L; private set
    var titleFadeOutMs: Long = 600L; private set
    var chatTemplate: String = "<gold>%player%</gold> <gray>found</gray> %item% <gray>(</gray>%tier%<gray>)</gray>"; private set
    var titleTemplate: String = "%tier%"; private set
    var subtitleTemplate: String = "<gray>%player% found</gray> %item%"; private set
    var actionbarTemplate: String = "<gray>Rare drop:</gray> %item% <gray>(</gray>%tier%<gray>)</gray>"; private set
    var announceCooldownSeconds: Int = 5; private set
    var discordEnabled: Boolean = false; private set
    private var discordWebhookUrl: String = ""
    var discordUsername: String = "OmniLootEngine"; private set
    var discordMinIntervalMs: Long = 2000L; private set

    // Drop table settings
    val entityDropTables = mutableMapOf<String, List<DropEntry>>()

    // GUI settings
    var fillerMaterial: Material = Material.GRAY_STAINED_GLASS_PANE; private set
    var playerGuiTitle: String = "&8OmniLootEngine - Pity & Rarity Rates"; private set
    var playerGuiSize: Int = 45; private set
    var playerPoolSlots: List<Int> = listOf(10, 11, 12, 13, 14, 15, 16); private set
    var playerRaritySlots: List<Int> = listOf(28, 29, 30, 31, 32, 33, 34); private set
    var playerPoolLore: List<String> = emptyList(); private set
    var playerRarityLore: List<String> = emptyList(); private set
    var statusGuaranteedText: String = "&cGUARANTEED NEXT ROLL"; private set
    var statusActiveText: String = "&aActive"; private set
    var adminShortcutButton: ActionButtonSpec = ActionButtonSpec(40, Material.COMPARATOR, "&6Operator Control Panel", emptyList()); private set
    var closeButton: ActionButtonSpec = ActionButtonSpec(44, Material.BARRIER, "&cClose", emptyList()); private set

    var adminGuiTitle: String = "&8OmniLootEngine - Admin Panel"; private set
    var adminGuiSize: Int = 27; private set
    val adminModuleButtons = LinkedHashMap<String, AdminButtonSpec>()
    var adminTestDropButton: ActionButtonSpec = ActionButtonSpec(15, Material.NETHER_STAR, "&6Spawn Test Rare Drop", emptyList()); private set
    var adminReloadButton: ActionButtonSpec = ActionButtonSpec(16, Material.BOOK, "&bReload Configuration", emptyList()); private set
    var adminBackButton: ActionButtonSpec = ActionButtonSpec(22, Material.ARROW, "&7Back", emptyList()); private set
    var stateEnabledText: String = "&aENABLED"; private set
    var stateDisabledText: String = "&cDISABLED"; private set

    private val messages = HashMap<String, String>()

    val orderedTiers: List<RarityTier> get() = tiers.values.sortedBy { it.order }

    fun load() {
        plugin.reloadConfig()
        val cfg = plugin.config

        lootBeamsEnabled = cfg.getBoolean("modules.loot-beams.enabled", true)
        pityTrackerEnabled = cfg.getBoolean("modules.pity-tracker.enabled", true)
        rareAnnouncerEnabled = cfg.getBoolean("modules.rare-announcer.enabled", true)
        dropTablesEnabled = cfg.getBoolean("modules.drop-tables.enabled", true)

        updateCheckerEnabled = cfg.getBoolean("update-checker.enabled", true)
        modrinthSlug = cfg.getString("update-checker.modrinth-slug", "omnilootengine")!!.trim()
        spigotResourceId = cfg.getInt("update-checker.spigot-resource-id", 0).coerceAtLeast(0)
        notifyOpsOnJoin = cfg.getBoolean("update-checker.notify-ops-on-join", true)

        defaultRarityId = cfg.getString("default-rarity", "COMMON")!!.uppercase()
        useMmoItems = cfg.getBoolean("fallback.use-mmoitems", true)
        enchantLevelPerStep = cfg.getInt("fallback.enchant-level-per-step", 8).coerceAtLeast(0)
        enchantHeuristicEnabled = cfg.getBoolean("fallback.enchant-heuristic.enabled", true)
        enchantThreshold = cfg.getInt("fallback.enchant-heuristic.total-level-threshold", 15).coerceAtLeast(1)
        enchantTierId = cfg.getString("fallback.enchant-heuristic.tier", "RARE")!!.uppercase()

        loadTiers(cfg)
        loadFallbackMaterials(cfg)
        loadBeamSettings(cfg)
        loadPitySettings(cfg)
        loadAnnouncerSettings(cfg)
        loadDropTables(cfg)
        loadGuiSettings(cfg)
        loadMessages(cfg)
    }

    fun isModuleEnabled(moduleKey: String): Boolean = when (moduleKey.lowercase()) {
        "loot-beams" -> lootBeamsEnabled
        "pity-tracker" -> pityTrackerEnabled
        "rare-announcer" -> rareAnnouncerEnabled
        "drop-tables" -> dropTablesEnabled
        else -> false
    }

    fun setModuleEnabled(moduleKey: String, enabled: Boolean): Boolean {
        val key = moduleKey.lowercase()
        when (key) {
            "loot-beams" -> lootBeamsEnabled = enabled
            "pity-tracker" -> pityTrackerEnabled = enabled
            "rare-announcer" -> rareAnnouncerEnabled = enabled
            "drop-tables" -> dropTablesEnabled = enabled
            else -> return false
        }
        plugin.config.set("modules.$key.enabled", enabled)
        plugin.saveConfig()
        return true
    }

    fun tier(id: String): RarityTier? = tiers[id.uppercase()]

    fun defaultTier(): RarityTier = tiers[defaultRarityId] ?: orderedTiers.first()

    fun fallbackMaterialRarity(materialName: String): String? = fallbackMaterials[materialName.uppercase()]

    fun bumpTier(from: RarityTier, steps: Int): RarityTier {
        if (steps <= 0) return from
        val ordered = orderedTiers
        val idx = ordered.indexOfFirst { it.id == from.id }
        if (idx < 0) return from
        return ordered[(idx + steps).coerceAtMost(ordered.size - 1)]
    }

    fun poolById(id: String): PityPool? = pityPools.firstOrNull { it.id.equals(id, ignoreCase = true) }

    fun discordActive(): Boolean = discordEnabled && discordWebhookUrl.isNotBlank()

    fun discordWebhookUrl(): String = discordWebhookUrl

    fun message(key: String, def: String = ""): String = messages[key] ?: def

    fun prefix(): String = messages["prefix"] ?: ""

    private fun loadTiers(cfg: FileConfiguration) {
        tiers.clear()
        val section = cfg.getConfigurationSection("rarities")
        if (section != null) {
            for (key in section.getKeys(false)) {
                val id = key.uppercase()
                val base = "rarities.$key"
                tiers[id] = RarityTier(
                    id = id,
                    order = cfg.getInt("$base.order", 0),
                    display = cfg.getString("$base.display", id.lowercase().replaceFirstChar { it.uppercase() })!!,
                    color = cfg.getString("$base.color", "<white>")!!,
                    beamColor = RarityTier.parseHexColor(cfg.getString("$base.beam-color", "#ffffff")),
                    glowColor = RarityTier.parseHexColor(cfg.getString("$base.glow-color", "#ffffff")),
                    showBeam = cfg.getBoolean("$base.show-beam", true),
                    announce = cfg.getBoolean("$base.announce", true),
                    labelPrefix = cfg.getString("$base.label-prefix", "&f")!!,
                    iconMaterial = cfg.getString("$base.icon", "DIAMOND")!!.uppercase()
                )
            }
        }
        if (tiers.isEmpty()) {
            tiers["COMMON"] = RarityTier("COMMON", 0, "Common", "<gray>", Color.WHITE, Color.WHITE, false, false, "&7", "IRON_NUGGET")
        }
    }

    private fun loadFallbackMaterials(cfg: FileConfiguration) {
        fallbackMaterials.clear()
        val sec = cfg.getConfigurationSection("fallback.materials") ?: return
        for (mat in sec.getKeys(false)) {
            fallbackMaterials[mat.uppercase()] = cfg.getString("fallback.materials.$mat", defaultRarityId)!!.uppercase()
        }
    }

    private fun loadBeamSettings(cfg: FileConfiguration) {
        val minName = cfg.getString("loot-beams.min-rarity", "RARE")!!.uppercase()
        beamMinRarityOrder = tiers[minName]?.order ?: 2
        showNameLabel = cfg.getBoolean("loot-beams.show-name-label", true)
        beamHeight = cfg.getDouble("loot-beams.beam-height", 3.0).coerceIn(0.5, 20.0)
        beamBaseOffset = cfg.getDouble("loot-beams.beam-base-offset", 0.4)
        labelOffset = cfg.getDouble("loot-beams.label-offset", 1.2)
        pulseEnabled = cfg.getBoolean("loot-beams.pulse-enabled", true)
        pulsePeriodTicks = cfg.getLong("loot-beams.pulse-period-ticks", 30L).coerceIn(4L, 200L)
    }

    private fun loadPitySettings(cfg: FileConfiguration) {
        pityAutosaveIntervalTicks = cfg.getLong("pity-tracker.autosave-interval-ticks", 6000L).coerceAtLeast(200L)
        pityPools.clear()
        val poolSection = cfg.getConfigurationSection("pity-tracker.pools")
        if (poolSection != null) {
            for (id in poolSection.getKeys(false)) {
                val base = "pity-tracker.pools.$id"
                val mat = cfg.getString("$base.rewards.item.material")
                val rewardItem = if (!mat.isNullOrBlank()) {
                    ItemReward(mat.uppercase(), cfg.getInt("$base.rewards.item.amount", 1).coerceAtLeast(1))
                } else null
                pityPools.add(
                    PityPool(
                        id = id,
                        displayName = cfg.getString("$base.name", id)!!,
                        iconMaterial = cfg.getString("$base.icon", "CHEST")!!.uppercase(),
                        rarityId = cfg.getString("$base.rarity", "RARE")!!.uppercase(),
                        baseChance = cfg.getDouble("$base.base-chance", 0.05).coerceIn(0.0, 1.0),
                        increment = cfg.getDouble("$base.increment", 0.02).coerceIn(0.0, 1.0),
                        hardPity = cfg.getInt("$base.hard-pity", 0).coerceAtLeast(0),
                        rewardCommands = cfg.getStringList("$base.rewards.commands"),
                        rewardMoney = cfg.getDouble("$base.rewards.money", 0.0).coerceAtLeast(0.0),
                        rewardItem = rewardItem
                    )
                )
            }
        }
        mythicTriggers.clear()
        val trigSection = cfg.getConfigurationSection("pity-tracker.mythic-triggers")
        if (trigSection != null) {
            for (mobId in trigSection.getKeys(false)) {
                val poolId = cfg.getString("pity-tracker.mythic-triggers.$mobId", "") ?: ""
                if (poolId.isNotBlank()) mythicTriggers[mobId.lowercase()] = poolId
            }
        }
    }

    private fun loadAnnouncerSettings(cfg: FileConfiguration) {
        val minName = cfg.getString("rare-announcer.min-rarity", "RARE")!!.uppercase()
        announceMinRarityOrder = tiers[minName]?.order ?: 2
        worldSourceLabel = cfg.getString("rare-announcer.world-source-label", "The World")!!
        chatChannelEnabled = cfg.getBoolean("rare-announcer.channels.chat", true)
        titleChannelEnabled = cfg.getBoolean("rare-announcer.channels.title", true)
        actionbarChannelEnabled = cfg.getBoolean("rare-announcer.channels.actionbar", true)
        titleFadeInMs = cfg.getLong("rare-announcer.title-timing.fade-in-ms", 300L).coerceAtLeast(0L)
        titleStayMs = cfg.getLong("rare-announcer.title-timing.stay-ms", 2500L).coerceAtLeast(0L)
        titleFadeOutMs = cfg.getLong("rare-announcer.title-timing.fade-out-ms", 600L).coerceAtLeast(0L)
        chatTemplate = cfg.getString("rare-announcer.messages.chat", chatTemplate)!!
        titleTemplate = cfg.getString("rare-announcer.messages.title", titleTemplate)!!
        subtitleTemplate = cfg.getString("rare-announcer.messages.subtitle", subtitleTemplate)!!
        actionbarTemplate = cfg.getString("rare-announcer.messages.actionbar", actionbarTemplate)!!
        announceCooldownSeconds = cfg.getInt("rare-announcer.anti-spam.cooldown-seconds", 5).coerceAtLeast(0)
        discordEnabled = cfg.getBoolean("rare-announcer.discord.enabled", false)
        discordWebhookUrl = cfg.getString("rare-announcer.discord.webhook-url", "")!!.trim()
        discordUsername = cfg.getString("rare-announcer.discord.username", "OmniLootEngine")!!
        discordMinIntervalMs = cfg.getLong("rare-announcer.discord.min-interval-ms", 2000L).coerceAtLeast(0L)
    }

    private fun loadDropTables(cfg: FileConfiguration) {
        entityDropTables.clear()
        val sec = cfg.getConfigurationSection("drop-tables.entity-drops") ?: return
        for (entityKey in sec.getKeys(false)) {
            val rawList = cfg.getMapList("drop-tables.entity-drops.$entityKey")
            val entries = mutableListOf<DropEntry>()
            for (map in rawList) {
                val mat = map["material"]?.toString()?.uppercase() ?: continue
                val amount = (map["amount"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
                val chance = (map["chance"] as? Number)?.toDouble()?.coerceIn(0.0, 1.0) ?: 1.0
                val displayName = map["display-name"]?.toString()
                val rarity = map["rarity"]?.toString()?.uppercase() ?: "RARE"
                val pityPool = map["pity-pool"]?.toString()?.takeIf { it.isNotBlank() }
                entries.add(DropEntry(mat, amount, chance, displayName, rarity, pityPool))
            }
            if (entries.isNotEmpty()) {
                entityDropTables[entityKey.uppercase()] = entries
            }
        }
    }

    private fun loadGuiSettings(cfg: FileConfiguration) {
        fillerMaterial = parseMaterial(cfg.getString("gui.filler-material"), Material.GRAY_STAINED_GLASS_PANE)
        playerGuiTitle = cfg.getString("gui.player.title", "&8OmniLootEngine - Pity & Rarity Rates")!!
        playerGuiSize = normalizeInvSize(cfg.getInt("gui.player.size", 45))
        playerPoolSlots = cfg.getIntegerList("gui.player.pool-slots").ifEmpty { listOf(10, 11, 12, 13, 14, 15, 16) }
        playerRaritySlots = cfg.getIntegerList("gui.player.rarity-slots").ifEmpty { listOf(28, 29, 30, 31, 32, 33, 34) }
        playerPoolLore = cfg.getStringList("gui.player.pool-lore")
        playerRarityLore = cfg.getStringList("gui.player.rarity-lore")
        statusGuaranteedText = cfg.getString("gui.player.status-guaranteed", "&cGUARANTEED NEXT ROLL")!!
        statusActiveText = cfg.getString("gui.player.status-active", "&aActive")!!
        adminShortcutButton = ActionButtonSpec(
            slot = cfg.getInt("gui.player.admin-shortcut-slot", 40).coerceIn(0, playerGuiSize - 1),
            material = parseMaterial(cfg.getString("gui.player.admin-shortcut-material"), Material.COMPARATOR),
            name = cfg.getString("gui.player.admin-shortcut-name", "&6Operator Control Panel")!!,
            lore = cfg.getStringList("gui.player.admin-shortcut-lore")
        )
        closeButton = ActionButtonSpec(
            slot = cfg.getInt("gui.player.close-slot", 44).coerceIn(0, playerGuiSize - 1),
            material = parseMaterial(cfg.getString("gui.player.close-material"), Material.BARRIER),
            name = cfg.getString("gui.player.close-name", "&cClose")!!,
            lore = emptyList()
        )

        adminGuiTitle = cfg.getString("gui.admin.title", "&8OmniLootEngine - Admin Panel")!!
        adminGuiSize = normalizeInvSize(cfg.getInt("gui.admin.size", 27))
        stateEnabledText = cfg.getString("gui.admin.state-enabled", "&aENABLED")!!
        stateDisabledText = cfg.getString("gui.admin.state-disabled", "&cDISABLED")!!

        adminModuleButtons.clear()
        val defaults = listOf("loot-beams" to 10, "pity-tracker" to 11, "rare-announcer" to 12, "drop-tables" to 13)
        for ((key, defSlot) in defaults) {
            val base = "gui.admin.buttons.$key"
            adminModuleButtons[key] = AdminButtonSpec(
                slot = cfg.getInt("$base.slot", defSlot).coerceIn(0, adminGuiSize - 1),
                enabledMaterial = parseMaterial(cfg.getString("$base.enabled-material"), Material.LIME_DYE),
                disabledMaterial = parseMaterial(cfg.getString("$base.disabled-material"), Material.GRAY_DYE),
                name = cfg.getString("$base.name", "&e$key")!!,
                lore = cfg.getStringList("$base.lore")
            )
        }
        adminTestDropButton = ActionButtonSpec(
            slot = cfg.getInt("gui.admin.buttons.test-drop.slot", 15).coerceIn(0, adminGuiSize - 1),
            material = parseMaterial(cfg.getString("gui.admin.buttons.test-drop.material"), Material.NETHER_STAR),
            name = cfg.getString("gui.admin.buttons.test-drop.name", "&6Spawn Test Rare Drop")!!,
            lore = cfg.getStringList("gui.admin.buttons.test-drop.lore")
        )
        adminReloadButton = ActionButtonSpec(
            slot = cfg.getInt("gui.admin.buttons.reload.slot", 16).coerceIn(0, adminGuiSize - 1),
            material = parseMaterial(cfg.getString("gui.admin.buttons.reload.material"), Material.BOOK),
            name = cfg.getString("gui.admin.buttons.reload.name", "&bReload Configuration")!!,
            lore = cfg.getStringList("gui.admin.buttons.reload.lore")
        )
        adminBackButton = ActionButtonSpec(
            slot = cfg.getInt("gui.admin.buttons.back.slot", 22).coerceIn(0, adminGuiSize - 1),
            material = parseMaterial(cfg.getString("gui.admin.buttons.back.material"), Material.ARROW),
            name = cfg.getString("gui.admin.buttons.back.name", "&7Back")!!,
            lore = emptyList()
        )
    }

    private fun loadMessages(cfg: FileConfiguration) {
        messages.clear()
        val sec = cfg.getConfigurationSection("messages") ?: return
        for (key in sec.getKeys(false)) {
            messages[key] = cfg.getString("messages.$key", "")!!
        }
    }

    private fun normalizeInvSize(raw: Int): Int {
        val clamped = raw.coerceIn(9, 54)
        return ((clamped + 8) / 9) * 9
    }

    fun parseMaterial(name: String?, fallback: Material): Material {
        if (name.isNullOrBlank()) return fallback
        return Material.matchMaterial(name.trim()) ?: fallback
    }
}
