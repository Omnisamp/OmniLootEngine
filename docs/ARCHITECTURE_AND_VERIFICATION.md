# OmniLootEngine - Architecture, Provenance, and Verification

## Development Provenance

Consolidates four RPG loot mechanics designed and run on our OmniSMP server since June-July 2026 (`OmniDrop`, `OmniLootBeam`, `OmniLootPity`, `OmniRareAnnounce`) into one unified Paper/Folia plugin.

## Module Architecture

Independent toggleable modules under `com.salyvn.omnilootengine.*`: `beam` (rarity particle pillars), `pity` (hard-pity escalation tracker), `announce` (hoverable rare broadcasts & async webhook client), `drop` (weighted drop tables), and `gui` (player pity viewer + admin control panel).

## Concurrency, Folia Safety, and Persistence

Folia-supported (`folia-supported: true`), region-safe item entity tracking, atomic player pity storage, and asynchronous off-thread HTTP dispatch for optional Discord webhooks.

## Project Icon Asset

The project icon (`assets/icon_3d.png`) is a deterministic 3D orthographic isometric render created in Blender 5.0.1 (`BLENDER_EEVEE`, `Closest` nearest-neighbor pixel filtering) using standard Minecraft 1.21.4 block and extruded 3D item geometry. Zero generative AI image models were used.

## Automated Testing and Live Verification

Verified with JUnit 5 domain suites (`OmniLootEngineTest`, `LootPityAndDropDomainTest`), `./gradlew test shadowJar`, strict bytecode audit (0 Folia/I/O errors), and full 06:01 live Paper 1.21.4 + MMOItems + MythicMobs walkthrough.

- Public Source Repository: https://github.com/Omnisamp/OmniLootEngine
- 3D Blender Icon Asset: https://github.com/Omnisamp/OmniLootEngine/blob/main/assets/icon_3d.png
- Live Paper 1.21.4 Gameplay Walkthrough: https://omnisamp.github.io/omni-media/videos/omnilootengine_showcase.mp4?v=4
