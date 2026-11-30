# MCA: Corpses

Full compatibility and integration between **Minecraft Comes Alive: Reborn** and **Corpse** (by henkelmax) for Forge 1.20.1.

## Features (0.1.0)
- **Exact Villager Corpses**: Living MCA villagers, MCA zombie villagers, and `MCA: Mob Compatibility` bridged characters (Guard Villagers, Villager Recruits, Villager Workers, Wandering Traders, Pillagers) leave behind real `CorpseEntity` corpses rendered using the deceased villager's exact MCA model, skin, genetics, age, hair, clothing, and Townstead visual layers.
- **Zero-Duplication Inventory Capture**: Captures `UpdatableInventory`, pre-death `EquipmentSlot`s (including Townstead `AssignedArmor`), Curios drops, and bridged native inventories into the corpse without ground drops or synthetic MCA guard-gear farming. Live looting updates worn armor/weapons on the corpse in real time.
- **Empty Corpses & Configurable Timers**: Spawns corpses even on empty-inventory deaths (configurable), follows Corpse's skeleton-decay and despawn timers by default (`-1` = inherit, `0` = never, `> 0` = custom ticks).
- **Staff of Life Revival**: Right-clicking a villager corpse with MCA's Staff of Life revives the villager directly with remaining items restored, prevents cloning if already revived via a village tombstone, clears matching tombstones, and resets Townstead needs.
- **MCA: Crime & MCA: Reputation Integration**: Optionally reports looting friendly villager corpses (`mcacrime:theft` / `mcacorpses:corpse_looted`) and rewards reviving friendly villagers (`mcacorpses:villager_revived`).

## Commands
- `/mcacorpses status` — displays binding, Mixin hook, and integration status.
- `/mcacorpses inspect` — inspects the nearest MCA villager corpse within 16 blocks.
- `/mcacorpses revive` — revives the nearest MCA villager corpse within 16 blocks.
- `/mcacorpses clear [radius] [force]` — clears empty (or all, with `force=true`) MCA villager corpses.

## Build & Test
- `./gradlew build` — compiles, runs JUnit unit & binding probe tests, and runs `checkJarContents`, `verifyReobfJar`, `verifyProductionJar`.
- `./gradlew runGameTestServer` — runs all GameTests on Forge 1.20.1 with MCA 7.6.20 and Corpse 1.0.23 (`-PmcaDev77` runs against MCA 7.7.1-beta.5).
