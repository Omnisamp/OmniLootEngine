# OmniLootEngine

Modular RPG loot engine for Paper 1.21+ and Folia servers. Consolidates rarity light beams, bad-luck pity protection, rare drop announcements, entity drop tables, and an in-game GUI into one lightweight plugin.

## Modules

Every module can be enabled or disabled independently in `config.yml` or toggled live from `/omniloot admin`:

- **Loot Beams (`loot-beams`)**: Spawns colored `BlockDisplay` vertical columns and floating `TextDisplay` item labels above qualifying rare drops. Dispatches entity work on the item's region thread and cleans up on pickup, merge, despawn, or shutdown.
- **Pity Tracker (`pity-tracker`)**: Per-player, per-pool bad-luck protection (`effective = base + increment * streak`) with optional hard-pity guarantees, atomic YAML persistence, Vault/command/item rewards, optional MythicMobs death triggers, and PlaceholderAPI placeholders.
- **Rare Announcer (`rare-announcer`)**: Broadcasts high-rarity MMOItems or fallback-classified drops with hoverable item tooltips in chat, titles, actionbars, anti-spam cooldowns, and optional async Discord webhook embeds.
- **Drop Tables (`drop-tables`)**: Configurable per-entity drop tables that tag custom drops with rarity metadata and link directly into pity pools.
- **Unified Chest GUI**: Player overview (`/omniloot`) displaying personal pity streaks and rarity tier rules, plus an operator panel (`/omniloot admin`) for 1-click module toggles, live test drops, and config reloads.

## Requirements

- Paper, Purpur, or Folia 1.21+
- Java 21
- Optional soft dependencies: `MMOItems`, `MythicLib`, `MythicMobs`, `Vault`, `PlaceholderAPI`

## Commands & Permissions

| Command | Description | Permission |
| --- | --- | --- |
| `/omniloot` | Open personal Pity & Rarity Rates GUI | `omnilootengine.use` |
| `/omniloot status [player]` | View pity counters in chat | `omnilootengine.use` / `omnilootengine.admin` |
| `/omniloot admin` | Open Operator Control Panel GUI | `omnilootengine.admin` |
| `/omniloot toggle <module>` | Enable or disable a module live | `omnilootengine.admin` |
| `/omniloot roll <player> <pool>` | Run a pity attempt for a player | `omnilootengine.admin` |
| `/omniloot reset <player> [pool]` | Reset a player's pity counters | `omnilootengine.admin` |
| `/omniloot test [tier]` | Spawn a test rare drop with beam and announce | `omnilootengine.admin` |
| `/omniloot reload` | Hot-reload `config.yml` | `omnilootengine.admin` |

Aliases: `/oloot`, `/lootengine`, `/pity`.

## PlaceholderAPI (`omniloot`)

- `%omniloot_<pool>_count%` - Current failed-attempt streak for the pool
- `%omniloot_<pool>_chance%` - Next effective success chance percentage
- `%omniloot_<pool>_hardpity%` - Configured hard-pity cap for the pool
- `%omniloot_active_beams%` - Currently tracked loot beams
- `%omniloot_module_<name>%` - Module state (`enabled` or `disabled`)

## Building from Source

```bash
./gradlew test assemble --no-daemon -Dorg.gradle.jvmargs="-Xmx1024m -XX:MaxMetaspaceSize=384m"
```

The shaded plugin JAR is output to `build/libs/OmniLootEngine-1.0.0.jar`.

## License

MIT License. See [LICENSE](LICENSE).
