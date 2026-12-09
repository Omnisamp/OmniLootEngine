package com.salyvn.omnilootengine.pity

import com.salyvn.omnilootengine.config.LootEngineConfig
import com.salyvn.omnilootengine.util.TextUtil
import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.TimeUnit

class PityTrackerModule(
    private val plugin: JavaPlugin,
    private val config: LootEngineConfig,
    private val store: PlayerPityStore,
    private val rewardService: PityRewardService
) : Listener {

    private var autosaveTask: ScheduledTask? = null

    fun start() {
        val periodSeconds = (config.pityAutosaveIntervalTicks / 20L).coerceAtLeast(10L)
        autosaveTask = Bukkit.getAsyncScheduler().runAtFixedRate(
            plugin,
            { _ -> store.saveAll() },
            periodSeconds,
            periodSeconds,
            TimeUnit.SECONDS
        )
        registerMythicMobsHook()
    }

    fun shutdown() {
        autosaveTask?.cancel()
        autosaveTask = null
        store.saveAll()
    }

    fun reload() {
        store.pruneMissing(config.pityPools.map { it.id }.toSet())
    }

    fun attempt(player: Player, poolId: String): RollResult? {
        if (!config.pityTrackerEnabled) return null
        val pool = config.poolById(poolId) ?: return null
        val uuid = player.uniqueId
        val counterBefore = store.counter(uuid, pool.id)
        val chance = pool.chanceAt(counterBefore)
        val hardHit = pool.isHardPityHit(counterBefore)
        val won = hardHit || ThreadLocalRandom.current().nextDouble() < chance

        val counterAfter: Int
        if (won) {
            store.reset(uuid, pool.id)
            counterAfter = 0
            grantWin(player, pool)
        } else {
            counterAfter = store.increment(uuid, pool.id)
        }

        return RollResult(pool, won, counterBefore, counterAfter, chance, hardHit)
    }

    fun attemptWithFeedback(player: Player, poolId: String): RollResult? {
        if (!config.pityTrackerEnabled) return null
        val result = attempt(player, poolId) ?: return null
        if (!result.won) {
            val raw = config.prefix() + config.message(
                "pity-loss",
                "&7No luck on &e%pool%&7 - streak &f%counter%&7, next chance &a%chance%%&7."
            )
                .replace("%pool%", result.pool.displayName)
                .replace("%counter%", result.counterAfter.toString())
                .replace("%chance%", formatPercent(result.pool.chanceAt(result.counterAfter)))
            player.sendMessage(TextUtil.colorize(raw))
        }
        return result
    }

    fun statusFor(uuid: UUID): List<PoolStatus> =
        config.pityPools.map { pool ->
            val count = store.counter(uuid, pool.id)
            PoolStatus(pool, count, pool.chanceAt(count), pool.isHardPityHit(count))
        }

    fun counter(uuid: UUID, poolId: String): Int = store.counter(uuid, poolId)

    fun resetCounter(uuid: UUID, poolId: String?) {
        if (poolId == null) store.resetAll(uuid) else store.reset(uuid, poolId)
    }

    fun poolExists(poolId: String): Boolean = config.poolById(poolId) != null

    @org.bukkit.event.EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        val uuid = event.player.uniqueId
        Bukkit.getAsyncScheduler().runNow(plugin) { _ ->
            store.save(uuid)
        }
    }

    private fun grantWin(player: Player, pool: PityPool) {
        player.scheduler.run(plugin, { _ ->
            if (!player.isOnline) return@run
            rewardService.grant(player, pool)
            val raw = config.prefix() + config.message(
                "pity-win",
                "&a&lPITY WIN! &fYou earned a reward from &e%pool%&f."
            ).replace("%pool%", pool.displayName)
            player.sendMessage(TextUtil.colorize(raw))
        }, null)
    }

    @Suppress("UNCHECKED_CAST")
    private fun registerMythicMobsHook() {
        if (Bukkit.getPluginManager().getPlugin("MythicMobs") == null) return
        val eventClass = runCatching {
            Class.forName("io.lumine.mythic.bukkit.events.MythicMobDeathEvent") as Class<out Event>
        }.getOrNull() ?: return

        val getKiller = runCatching { eventClass.getMethod("getKiller") }.getOrNull() ?: return
        val getMobType = runCatching { eventClass.getMethod("getMobType") }.getOrNull() ?: return

        Bukkit.getPluginManager().registerEvent(
            eventClass,
            object : Listener {},
            EventPriority.MONITOR,
            { _, event ->
                if (!config.pityTrackerEnabled) return@registerEvent
                val killer = runCatching { getKiller.invoke(event) as? Player }.getOrNull() ?: return@registerEvent
                val mobType = runCatching { getMobType.invoke(event) }.getOrNull() ?: return@registerEvent
                val internalName = runCatching {
                    mobType.javaClass.getMethod("getInternalName").invoke(mobType) as? String
                }.getOrNull()?.lowercase() ?: return@registerEvent
                val poolId = config.mythicTriggers[internalName] ?: return@registerEvent
                attemptWithFeedback(killer, poolId)
            },
            plugin,
            true
        )
        plugin.logger.info("Hooked MythicMobs death events for OmniLootEngine pity triggers.")
    }

    companion object {
        fun formatPercent(chance: Double): String {
            val pct = chance * 100.0
            return if (pct == pct.toLong().toDouble()) pct.toLong().toString()
            else String.format("%.1f", pct)
        }
    }
}
