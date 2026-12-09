package com.salyvn.omnilootengine.command

import com.mojang.brigadier.arguments.StringArgumentType
import com.salyvn.omnilootengine.OmniLootEnginePlugin
import com.salyvn.omnilootengine.pity.PityTrackerModule
import com.salyvn.omnilootengine.util.TextUtil
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class OmniLootCommand(private val plugin: OmniLootEnginePlugin) {

    private val validModules = listOf("loot-beams", "pity-tracker", "rare-announcer", "drop-tables")

    @Suppress("UnstableApiUsage")
    fun register() {
        plugin.lifecycleManager.registerEventHandler(LifecycleEvents.COMMANDS) { event ->
            val root = Commands.literal("omniloot")
                .requires { it.sender.hasPermission("omnilootengine.use") || it.sender.hasPermission("omnilootengine.admin") }
                .executes { ctx ->
                    val sender = ctx.source.sender
                    val player = sender as? Player
                    if (player == null) {
                        sender.sendMessage(TextUtil.colorize(plugin.engineConfig.prefix() + plugin.engineConfig.message("player-only")))
                        return@executes 1
                    }
                    plugin.guiModule.openPlayerGui(player)
                    1
                }
                .then(
                    Commands.literal("admin")
                        .requires { it.sender.hasPermission("omnilootengine.admin") }
                        .executes { ctx ->
                            val player = ctx.source.sender as? Player
                            if (player == null) {
                                ctx.source.sender.sendMessage(TextUtil.colorize(plugin.engineConfig.prefix() + plugin.engineConfig.message("player-only")))
                                return@executes 1
                            }
                            plugin.guiModule.openAdminGui(player)
                            1
                        }
                )
                .then(
                    Commands.literal("status")
                        .executes { ctx ->
                            val player = ctx.source.sender as? Player
                            if (player == null) {
                                ctx.source.sender.sendMessage(TextUtil.colorize(plugin.engineConfig.prefix() + plugin.engineConfig.message("player-only")))
                                return@executes 1
                            }
                            showStatus(player, player)
                            1
                        }
                        .then(
                            Commands.argument("player", StringArgumentType.word())
                                .executes { ctx ->
                                    val sender = ctx.source.sender
                                    val name = StringArgumentType.getString(ctx, "player")
                                    val target = Bukkit.getPlayerExact(name)
                                    if (target == null) {
                                        sendMsg(sender, "player-offline", "%player%" to name)
                                        return@executes 1
                                    }
                                    val isSelf = (sender as? Player)?.uniqueId == target.uniqueId
                                    if (!isSelf && !sender.hasPermission("omnilootengine.admin")) {
                                        sendMsg(sender, "no-permission")
                                        return@executes 1
                                    }
                                    showStatus(sender, target)
                                    1
                                }
                        )
                )
                .then(
                    Commands.literal("roll")
                        .requires { it.sender.hasPermission("omnilootengine.admin") }
                        .then(
                            Commands.argument("player", StringArgumentType.word())
                                .then(
                                    Commands.argument("pool", StringArgumentType.word())
                                        .suggests { _, builder ->
                                            for (p in plugin.engineConfig.pityPools) builder.suggest(p.id)
                                            builder.buildFuture()
                                        }
                                        .executes { ctx ->
                                            val sender = ctx.source.sender
                                            if (!plugin.engineConfig.pityTrackerEnabled) {
                                                sendMsg(sender, "module-disabled", "%module%" to "pity-tracker")
                                                return@executes 1
                                            }
                                            val targetName = StringArgumentType.getString(ctx, "player")
                                            val poolId = StringArgumentType.getString(ctx, "pool")
                                            val target = Bukkit.getPlayerExact(targetName)
                                            if (target == null) {
                                                sendMsg(sender, "player-offline", "%player%" to targetName)
                                                return@executes 1
                                            }
                                            if (!plugin.pityTracker.poolExists(poolId)) {
                                                sendMsg(sender, "unknown-pool", "%pool%" to poolId)
                                                return@executes 1
                                            }
                                            val res = plugin.pityTracker.attemptWithFeedback(target, poolId)
                                            if (res != null) {
                                                val outcome = if (res.won) plugin.engineConfig.message("pity-outcome-win")
                                                else plugin.engineConfig.message("pity-outcome-loss")
                                                sendMsg(
                                                    sender,
                                                    "pity-roll-result",
                                                    "%pool%" to poolId,
                                                    "%player%" to target.name,
                                                    "%outcome%" to outcome,
                                                    "%counter%" to res.counterAfter.toString()
                                                )
                                            }
                                            1
                                        }
                                )
                        )
                )
                .then(
                    Commands.literal("reset")
                        .requires { it.sender.hasPermission("omnilootengine.admin") }
                        .then(
                            Commands.argument("player", StringArgumentType.word())
                                .executes { ctx ->
                                    resetCounters(ctx.source.sender, StringArgumentType.getString(ctx, "player"), null)
                                    1
                                }
                                .then(
                                    Commands.argument("pool", StringArgumentType.word())
                                        .suggests { _, builder ->
                                            for (p in plugin.engineConfig.pityPools) builder.suggest(p.id)
                                            builder.buildFuture()
                                        }
                                        .executes { ctx ->
                                            resetCounters(
                                                ctx.source.sender,
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "pool")
                                            )
                                            1
                                        }
                                )
                        )
                )
                .then(
                    Commands.literal("toggle")
                        .requires { it.sender.hasPermission("omnilootengine.admin") }
                        .then(
                            Commands.argument("module", StringArgumentType.word())
                                .suggests { _, builder ->
                                    for (m in validModules) builder.suggest(m)
                                    builder.buildFuture()
                                }
                                .executes { ctx ->
                                    val sender = ctx.source.sender
                                    val moduleKey = StringArgumentType.getString(ctx, "module").lowercase()
                                    if (moduleKey !in validModules) {
                                        sendMsg(sender, "unknown-module", "%module%" to moduleKey)
                                        return@executes 1
                                    }
                                    val next = !plugin.engineConfig.isModuleEnabled(moduleKey)
                                    plugin.toggleModule(moduleKey, next)
                                    val state = if (next) plugin.engineConfig.stateEnabledText else plugin.engineConfig.stateDisabledText
                                    sendMsg(sender, "module-toggled", "%module%" to moduleKey, "%state%" to state)
                                    1
                                }
                        )
                )
                .then(
                    Commands.literal("test")
                        .requires { it.sender.hasPermission("omnilootengine.admin") }
                        .executes { ctx ->
                            val player = ctx.source.sender as? Player
                            if (player == null) {
                                sendMsg(ctx.source.sender, "player-only")
                                return@executes 1
                            }
                            val top = plugin.engineConfig.orderedTiers.lastOrNull() ?: plugin.engineConfig.defaultTier()
                            plugin.spawnTestRareDrop(player, top)
                            1
                        }
                        .then(
                            Commands.argument("tier", StringArgumentType.word())
                                .suggests { _, builder ->
                                    for (t in plugin.engineConfig.orderedTiers) builder.suggest(t.id)
                                    builder.buildFuture()
                                }
                                .executes { ctx ->
                                    val player = ctx.source.sender as? Player
                                    if (player == null) {
                                        sendMsg(ctx.source.sender, "player-only")
                                        return@executes 1
                                    }
                                    val tierName = StringArgumentType.getString(ctx, "tier")
                                    val tier = plugin.engineConfig.tier(tierName)
                                    if (tier == null) {
                                        sendMsg(player, "unknown-tier", "%tier%" to tierName)
                                        return@executes 1
                                    }
                                    plugin.spawnTestRareDrop(player, tier)
                                    1
                                }
                        )
                )
                .then(
                    Commands.literal("reload")
                        .requires { it.sender.hasPermission("omnilootengine.admin") }
                        .executes { ctx ->
                            plugin.reload()
                            sendMsg(ctx.source.sender, "reloaded")
                            1
                        }
                )
                .build()

            event.registrar().register(root, "OmniLootEngine unified commands", listOf("oloot", "lootengine", "pity"))
        }
    }

    private fun showStatus(sender: CommandSender, target: Player) {
        val statuses = plugin.pityTracker.statusFor(target.uniqueId)
        sendMsg(sender, "pity-status-header", "%player%" to target.name)
        if (statuses.isEmpty()) {
            sendMsg(sender, "pity-status-empty")
            return
        }
        val hardTag = plugin.engineConfig.message("pity-status-hard-tag")
        for (status in statuses) {
            val chancePct = PityTrackerModule.formatPercent(status.nextChance)
            val hard = if (status.nextIsHardPity) hardTag else ""
            val line = plugin.engineConfig.message("pity-status-line")
                .replace("%pool%", status.pool.displayName)
                .replace("%counter%", status.counter.toString())
                .replace("%chance%", chancePct)
                .replace("%hard%", hard)
            sender.sendMessage(TextUtil.colorize(line))
        }
    }

    private fun resetCounters(sender: CommandSender, targetName: String, poolId: String?) {
        val target = Bukkit.getPlayerExact(targetName)
        if (target == null) {
            sendMsg(sender, "player-offline", "%player%" to targetName)
            return
        }
        plugin.pityTracker.resetCounter(target.uniqueId, poolId)
        val scope = poolId ?: "all pools"
        sendMsg(sender, "pity-reset", "%scope%" to scope, "%player%" to target.name)
    }

    private fun sendMsg(sender: CommandSender, key: String, vararg replacements: Pair<String, String>) {
        var text = plugin.engineConfig.prefix() + plugin.engineConfig.message(key)
        for ((k, v) in replacements) {
            text = text.replace(k, v)
        }
        sender.sendMessage(TextUtil.colorize(text))
    }
}
