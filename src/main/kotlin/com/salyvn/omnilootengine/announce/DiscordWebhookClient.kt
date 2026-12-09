package com.salyvn.omnilootengine.announce

import com.salyvn.omnilootengine.config.LootEngineConfig
import com.salyvn.omnilootengine.rarity.RarityTier
import org.bukkit.Bukkit
import org.bukkit.plugin.java.JavaPlugin
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.atomic.AtomicLong

class DiscordWebhookClient(
    private val plugin: JavaPlugin,
    private val config: LootEngineConfig
) {

    private val http: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build()
    private val lastSendMs = AtomicLong(0L)

    fun send(playerName: String, itemName: String, tier: RarityTier) {
        if (!config.discordActive()) return

        val now = System.currentTimeMillis()
        val minInterval = config.discordMinIntervalMs
        val prev = lastSendMs.get()
        if (minInterval > 0 && now - prev < minInterval) return
        if (!lastSendMs.compareAndSet(prev, now)) return

        val url = config.discordWebhookUrl()
        if (url.isBlank()) return
        val payload = buildPayload(playerName, itemName, tier, config.discordUsername)

        Bukkit.getAsyncScheduler().runNow(plugin) { _ ->
            try {
                val request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build()
                val response = http.send(request, HttpResponse.BodyHandlers.discarding())
                val code = response.statusCode()
                if (code !in 200..299) {
                    plugin.logger.warning("Discord webhook returned HTTP $code.")
                }
            } catch (ex: Exception) {
                plugin.logger.warning("Discord webhook send failed: ${ex.javaClass.simpleName}.")
            }
        }
    }

    companion object {
        fun buildPayload(playerName: String, itemName: String, tier: RarityTier, username: String): String {
            val title = jsonEscape("$playerName found a ${tier.display} item!")
            val desc = jsonEscape(itemName)
            val tierField = jsonEscape(tier.display)
            val safeUser = jsonEscape(username)
            val safePlayer = jsonEscape(playerName)
            val rgb = tier.rgbInt()
            return """{"username":"$safeUser","embeds":[{"title":"$title","description":"$desc","color":$rgb,"fields":[{"name":"Tier","value":"$tierField","inline":true},{"name":"Player","value":"$safePlayer","inline":true}]}]}"""
        }

        fun jsonEscape(input: String): String {
            val sb = StringBuilder(input.length + 8)
            for (c in input) {
                when (c) {
                    '\\' -> sb.append("\\\\")
                    '"' -> sb.append("\\\"")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    else -> if (c < ' ') sb.append(String.format("\\u%04x", c.code)) else sb.append(c)
                }
            }
            return sb.toString()
        }
    }
}
