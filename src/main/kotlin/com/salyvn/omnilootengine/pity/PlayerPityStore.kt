package com.salyvn.omnilootengine.pity

import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class PlayerPityData(
    val counters: MutableMap<String, Int>
)

class PlayerPityStore(private val plugin: JavaPlugin) {

    private val cache = ConcurrentHashMap<UUID, PlayerPityData>()
    private val dirty = ConcurrentHashMap.newKeySet<UUID>()
    private val dir = File(plugin.dataFolder, "playerdata").apply { mkdirs() }
    private val saveLock = Any()

    fun get(uuid: UUID): PlayerPityData = cache.computeIfAbsent(uuid) { load(it) }

    fun counter(uuid: UUID, poolId: String): Int = get(uuid).counters[poolId] ?: 0

    fun setCounter(uuid: UUID, poolId: String, value: Int) {
        get(uuid).counters[poolId] = value.coerceAtLeast(0)
        dirty.add(uuid)
    }

    fun increment(uuid: UUID, poolId: String): Int {
        val data = get(uuid)
        val next = (data.counters[poolId] ?: 0) + 1
        data.counters[poolId] = next
        dirty.add(uuid)
        return next
    }

    fun reset(uuid: UUID, poolId: String) {
        val data = get(uuid)
        if (data.counters.remove(poolId) != null) dirty.add(uuid)
    }

    fun resetAll(uuid: UUID) {
        val data = get(uuid)
        if (data.counters.isNotEmpty()) {
            data.counters.clear()
            dirty.add(uuid)
        }
    }

    fun save(uuid: UUID) {
        val state = cache[uuid] ?: return
        val yml = YamlConfiguration()
        for ((poolId, count) in state.counters) {
            yml.set("counters.$poolId", count)
        }
        synchronized(saveLock) {
            runCatching { atomicSave(yml, fileFor(uuid)) }
                .onFailure { plugin.logger.warning("Failed to save pity data for $uuid: ${it.message}") }
        }
    }

    fun saveAll() {
        val toSave = if (dirty.isEmpty()) cache.keys.toList() else dirty.toList()
        for (uuid in toSave) {
            save(uuid)
            dirty.remove(uuid)
        }
    }

    fun pruneMissing(validPoolIds: Set<String>) {
        for (data in cache.values) {
            data.counters.keys.removeAll { it !in validPoolIds }
        }
    }

    private fun fileFor(uuid: UUID): File = File(dir, "$uuid.yml")

    private fun load(uuid: UUID): PlayerPityData {
        val file = fileFor(uuid)
        if (!file.exists()) return PlayerPityData(ConcurrentHashMap())
        val yml = YamlConfiguration.loadConfiguration(file)
        val counters = ConcurrentHashMap<String, Int>()
        val section = yml.getConfigurationSection("counters")
        if (section != null) {
            for (key in section.getKeys(false)) {
                counters[key] = yml.getInt("counters.$key", 0).coerceAtLeast(0)
            }
        }
        return PlayerPityData(counters)
    }

    private fun atomicSave(yml: YamlConfiguration, file: File) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        yml.save(tmp)
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
