package com.salyvn.omnilootengine.beam

import com.salyvn.omnilootengine.config.LootEngineConfig
import com.salyvn.omnilootengine.rarity.RarityResolver
import com.salyvn.omnilootengine.rarity.RarityTier
import com.salyvn.omnilootengine.util.TextUtil
import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import org.bukkit.Bukkit
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.BlockDisplay
import org.bukkit.entity.Display
import org.bukkit.entity.Item
import org.bukkit.entity.TextDisplay
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityPickupItemEvent
import org.bukkit.event.entity.ItemDespawnEvent
import org.bukkit.event.entity.ItemMergeEvent
import org.bukkit.event.entity.ItemSpawnEvent
import org.bukkit.event.player.PlayerAttemptPickupItemEvent
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.util.Transformation
import org.joml.Quaternionf
import org.joml.Vector3f
import java.lang.ref.WeakReference
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

class LootBeamModule(
    private val plugin: JavaPlugin,
    private val config: LootEngineConfig,
    private val resolver: RarityResolver
) : Listener {

    private val beams = ConcurrentHashMap<UUID, BeamHandle>()
    private val markerKey = NamespacedKey(plugin, "loot_beam")
    private val columnBlock = Material.WHITE_STAINED_GLASS.createBlockData()

    private class BeamHandle(
        val itemId: UUID,
        @Volatile var blockDisplay: WeakReference<BlockDisplay>? = null,
        @Volatile var labelDisplay: WeakReference<TextDisplay>? = null,
        val pulseTask: AtomicReference<ScheduledTask?> = AtomicReference(null)
    )

    fun activeCount(): Int = beams.size

    fun spawnBeam(item: Item, tier: RarityTier) {
        if (!config.lootBeamsEnabled) return
        val itemId = item.uniqueId
        val handle = BeamHandle(itemId)
        if (beams.putIfAbsent(itemId, handle) != null) return

        item.scheduler.run(plugin, { _ ->
            if (!item.isValid || !config.lootBeamsEnabled) {
                beams.remove(itemId)
                return@run
            }
            val world = item.world
            val base = item.location.clone().add(0.0, config.beamBaseOffset, 0.0)

            if (tier.showBeam) {
                val display = world.spawn(base, BlockDisplay::class.java) { d ->
                    d.block = columnBlock
                    d.isGlowing = true
                    d.glowColorOverride = tier.beamColor
                    d.brightness = Display.Brightness(15, 15)
                    d.viewRange = 1.5f
                    d.transformation = columnTransform(config.beamHeight)
                    tagDisplay(d)
                }
                handle.blockDisplay = WeakReference(display)
                if (config.pulseEnabled) {
                    startPulse(handle, display)
                }
            }

            if (config.showNameLabel) {
                val labelLoc = item.location.clone().add(0.0, config.labelOffset, 0.0)
                val label = world.spawn(labelLoc, TextDisplay::class.java) { t ->
                    t.text(TextUtil.colorize(tier.labelPrefix + itemName(item)))
                    t.billboard = Display.Billboard.CENTER
                    t.isGlowing = true
                    t.glowColorOverride = tier.glowColor
                    t.brightness = Display.Brightness(15, 15)
                    t.isSeeThrough = false
                    t.isDefaultBackground = false
                    t.backgroundColor = Color.fromARGB(0, 0, 0, 0)
                    t.viewRange = 1.5f
                    tagDisplay(t)
                }
                handle.labelDisplay = WeakReference(label)
            }
        }, null)
    }

    fun removeBeam(itemId: UUID) {
        val handle = beams.remove(itemId) ?: return
        handle.pulseTask.get()?.cancel()
        removeDisplay(handle.blockDisplay?.get())
        removeDisplay(handle.labelDisplay?.get())
    }

    fun removeAll() {
        val ids = beams.keys.toList()
        for (id in ids) removeBeam(id)
    }

    fun sweepOrphans() {
        for (world in Bukkit.getWorlds()) {
            for (chunk in world.loadedChunks) {
                val cx = chunk.x
                val cz = chunk.z
                Bukkit.getRegionScheduler().execute(plugin, world, cx, cz) {
                    if (!world.isChunkLoaded(cx, cz)) return@execute
                    for (entity in world.getChunkAt(cx, cz).entities) {
                        if (entity is Display && isBeamDisplay(entity) && entity.isValid) {
                            entity.remove()
                        }
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onItemSpawn(event: ItemSpawnEvent) {
        if (!config.lootBeamsEnabled) return
        val item = event.entity
        val tier = resolver.resolveForBeam(item.itemStack) ?: return
        spawnBeam(item, tier)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onItemDespawn(event: ItemDespawnEvent) {
        removeBeam(event.entity.uniqueId)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onPlayerAttemptPickup(event: PlayerAttemptPickupItemEvent) {
        removeBeam(event.item.uniqueId)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onEntityPickup(event: EntityPickupItemEvent) {
        removeBeam(event.item.uniqueId)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onMerge(event: ItemMergeEvent) {
        removeBeam(event.entity.uniqueId)
    }

    private fun removeDisplay(display: Display?) {
        if (display == null) return
        if (plugin.isEnabled) {
            display.scheduler.run(plugin, { _ ->
                if (display.isValid) display.remove()
            }, null)
        } else {
            runCatching { if (display.isValid) display.remove() }
        }
    }

    private fun startPulse(handle: BeamHandle, display: BlockDisplay) {
        val period = config.pulsePeriodTicks
        var expanded = false
        val task = display.scheduler.runAtFixedRate(plugin, { scheduled ->
            if (!display.isValid || !beams.containsKey(handle.itemId) || !config.lootBeamsEnabled) {
                scheduled.cancel()
                return@runAtFixedRate
            }
            val factor = if (expanded) 1.0 else 1.14
            expanded = !expanded
            display.interpolationDelay = 0
            display.interpolationDuration = (period / 2).toInt().coerceAtLeast(1)
            display.transformation = columnTransform(config.beamHeight * factor)
        }, null, period, period)
        handle.pulseTask.set(task)
    }

    private fun columnTransform(height: Double): Transformation {
        val w = 0.16f
        val h = height.toFloat()
        val translation = Vector3f(-w / 2f, 0f, -w / 2f)
        val scale = Vector3f(w, h, w)
        return Transformation(translation, Quaternionf(), scale, Quaternionf())
    }

    private fun itemName(item: Item): String {
        val stack = item.itemStack
        val meta = stack.itemMeta
        if (meta != null && meta.hasDisplayName()) {
            val dn = meta.displayName()
            if (dn != null) return TextUtil.plain(dn)
        }
        return stack.type.name.split('_').joinToString(" ") { part ->
            part.lowercase().replaceFirstChar { it.uppercase() }
        }
    }

    private fun tagDisplay(display: Display) {
        display.persistentDataContainer.set(markerKey, PersistentDataType.BYTE, 1)
    }

    private fun isBeamDisplay(display: Display): Boolean =
        display.persistentDataContainer.has(markerKey, PersistentDataType.BYTE)
}
