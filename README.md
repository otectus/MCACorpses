# MCA: Corpses

Full compatibility and integration between **Minecraft Comes Alive: Reborn** and **Corpse** (by henkelmax) for Forge 1.20.1.

## Features

- **MCA and native corpses**. MCA villagers, MCA zombie villagers, and characters handled by MCA: Mob Compatibility leave corpses. Each bridged corpse uses the configured MCA or native appearance when its renderer is available.
- **Death loot**. Corpses store the drops approved by Forge and the installed mods, including MCA carried inventory and eligible MCA: Crime equipment and trade stock. Looting updates equipment visible on the body.
- **Empty Corpses & Configurable Timers**: Spawns corpses even on empty-inventory deaths (configurable), follows Corpse's skeleton-decay and despawn timers by default (`-1` = inherit, `0` = never, `> 0` = custom ticks).
- **Staff of Life Revival**: Right-clicking a villager corpse with MCA's Staff of Life revives the villager directly with remaining items restored, prevents cloning if already revived via a village tombstone, clears matching tombstones, and resets Townstead needs.
- **MCA: Crime & MCA: Reputation Integration**: Optionally reports looting friendly villager corpses (`mcacrime:theft` / `mcacorpses:corpse_looted`) and rewards reviving friendly villagers (`mcacorpses:villager_revived`).

## Documentation

- [Documentation Hub](docs/README.md) — full index for players, server owners, and modpack authors.
- [Getting Started](docs/GETTING_STARTED.md) — installation, dependencies, controls, and first 10 minutes.
- [Corpses, Rendering & Decay](docs/CORPSES_AND_DECAY.md) · [Looting, Inventory & Revival](docs/LOOTING_AND_REVIVAL.md) · [FAQ & Troubleshooting](docs/FAQ.md)
- [Commands](docs/COMMANDS.md) · [Configuration](docs/CONFIGURATION.md) · [Compatibility](docs/COMPATIBILITY.md) · [Pack Authors](docs/PACK_AUTHORS.md)

## Commands
- `/mcacorpses status` — displays binding, Mixin hook, and integration status.
- `/mcacorpses inspect` — inspects the nearest MCA villager corpse within 16 blocks.
- `/mcacorpses revive` — revives the nearest MCA villager corpse within 16 blocks.
- `/mcacorpses clear [radius] [force]` — clears empty (or all, with `force=true`) MCA villager corpses.

## Build & Test
- `./gradlew build` — compiles, runs JUnit unit & binding probe tests, and runs `checkJarContents`, `verifyReobfJar`, `verifyProductionJar`.
- `./gradlew runGameTestServer` — runs all GameTests on Forge 1.20.1 with MCA 7.6.20 and Corpse 1.0.23 (`-PmcaDev77` runs against MCA 7.7.1-beta.5).

For the optional integration tests, supply `-PwithMobCompat -PmobCompatJar=<path>` and/or `-PwithCrime -PcrimeJar=<path>`. To exercise a real enlisted Guard Villagers character with both integrations enabled, also supply `-PdevExtraModJars=<guard-villagers-jar>`. Use `-PgameTestDir=<path>` to keep each GameTest run and its logs in a separate directory.
