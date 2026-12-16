# Getting Started

**MCA: Corpses** integrates **Minecraft Comes Alive: Reborn** with **Corpse** (by henkelmax). When an MCA villager, MCA zombie villager, or supported bridged NPC dies, the mod spawns a real Corpse entity styled after that exact villager, captures their inventory and equipment without duplicating gear or dropping items on the ground, and lets you revive them directly from the corpse with a Staff of Life.

MCA: Corpses adds **no new items, blocks, crafting recipes, or custom keybinds**. Everything uses Corpse's familiar grave interface and MCA's existing items.

## Requirements

Install **Minecraft Forge** for `1.20.1` alongside the mandatory mods on **both client and server** (and in singleplayer):

| Mod | Mod ID | Required | Version | Side | Notes |
|---|---|---|---|---|---|
| Minecraft | `minecraft` | Yes | `1.20.1` (`[1.20.1,1.21)`) | Both | Java 17 |
| Minecraft Forge | `forge` | Yes | `47.4.29` (`[47,)`) | Both | Built and tested on `47.4.29` |
| MCA Reborn | `mca` | Yes | `[7.6,8)` | Both | Tested on `7.6.20`, `7.6.26`, and `7.7.x` lines (`7.6` Forge builds also require Architectury API) |
| Corpse | `corpse` | Yes | `[1.20.1-1.0.0,)` | Both | Tested on `1.20.1-1.0.23` |
| MCA: Corpses | `mcacorpses` | Yes | Current release | Both | Required on client and server (`mcacorpses:main` network channel) |
| MCA: Mob Compatibility | `mcamobcompat` | Optional | `[0.3,)` | Both | Unified corpses across all eligible bridged character adapters (guards, recruits, workers, traders, pillagers, and `BRIDGED_CHARACTER` species, with native or MCA rendering) |
| Townstead | `townstead` | Optional | `[0.7.5,0.9)` | Both | Preserves `AssignedArmor` on death and resets villager needs on revival |
| MCA: Reputation | `mcareputation` | Optional | `[0.6,)` | Both | Records praise on revival and theft penalties on witnessed corpse looting |
| MCA: Crime | `mcacrime` | Optional | `[0.7,)` | Both | Reports friendly corpse looting as `mcacrime:theft` |
| Villager Recruits | `recruits` | Optional | Any (`[0,)`) | Both | Captures finalized Forge death drops (`ForgeDeathDropsHook`), `spawnAtLocation` items, and Recruits corpse contents while suppressing duplicate corpses (`RecruitsCorpseHook`) |
| Villager Workers | `workers` | Optional | Any (`[0,)`) | Both | Captures finalized Forge drops & `spawnAtLocation` items, plus approved linked identity drops (`mergeEnlistedCivilianInventory`) |
| Guard Villagers | `guardvillagers` | Optional | Any (`[0,)`) | Both | Captures finalized Forge drops & `spawnAtLocation` items, plus approved linked identity drops (`mergeEnlistedCivilianInventory`) |
| Curios API | `curios` | Optional | Any (`[0,)`) | Both | Captures and restores remaining Curios slots if not already dropped |

If you update or install into an existing world, no world-generation changes or conversions are needed.

## Controls and interactions

MCA: Corpses uses standard Minecraft interaction controls on corpse entities:

| Action | Control | Effect |
|---|---|---|
| Inspect / loot a villager corpse | **Right-click** the corpse (empty hand or any non-Staff item) | Opens Corpse's inventory GUI with the deceased villager's items, armor, and offhand |
| Revive a fallen villager | **Right-click** the corpse holding MCA's **Staff of Life** (`mca:staff_of_life`) | Restores the villager to life at the corpse's location with remaining items intact and clears matching village tombstones |

No extra keybinds are added by MCA: Corpses.

## What changes in your world

- **Exact villager corpses instead of item explosions.** Dead villagers leave a lying Corpse entity matching their MCA genetics, skin, hair, clothing, age, and role outfit rather than tossing their inventory across the ground.
- **Any player can recover villager gear.** By default (`allowNonOwnerAccess = true`), players can open MCA villager corpses even if Corpse's `only_owner` setting is enabled for player graves.
- **Live gear updates.** Pulling armor or a weapon out of a villager corpse removes that item from the rendered body in real time.
- **Natural decay, controllable per villager.** Villager corpses follow Corpse's skeleton-decay and despawn timers by default (`-1`), or you can give villagers their own timers in `mcacorpses-server.toml`.
- **Clean player death history.** Villager deaths are **not** added to Corpse's player death log/history menu.
- **Direct Staff of Life revival.** You do not need to wait for or build a village tombstone first—you can revive the villager straight from their corpse, while automatic tombstone cleanup prevents cloning the same villager twice.

## First 10 minutes

1. **Confirm your setup.** Launch a world with MCA Reborn, Corpse, and MCA: Corpses installed. Run `/mcacorpses status` in chat to verify that MCA Reborn, Corpse, the renderer hook, and any optional add-ons are bound cleanly.
2. **Test a villager death or visit a village.** When an MCA villager dies—whether in a raid, an accident, or defending town—their body remains on the ground wearing their equipped armor and holding their main-hand/offhand gear.
3. **Open and recover items.** Right-click the corpse to open the Corpse GUI. Armor sits in the four armor slots, the held main-hand item sits in slot 0 of the main inventory, offhand sits in the offhand slot, and extra items fill the rest of the container (plus overflow slots if they carried more than 36 stacks).
4. **Watch out for witnesses (if using MCA: Crime or MCA: Reputation).** Taking items from a friendly villager's corpse while awake, non-outlaw villagers are watching within 16 blocks can trigger a theft crime or reputation drop. Hostile corpses (zombie villagers, outlaws, pillagers) are always safe to loot.
5. **Revive with a Staff of Life.** Hold MCA's **Staff of Life** and right-click the corpse. In a burst of totem particles and thunder visuals, the villager stands back up with full health, keeps any unlooted items still inside the corpse, and any matching MCA tombstone nearby is cleared so they cannot be cloned.

## Next steps

- Learn how rendering, bridged NPCs, and decay timers work in [Corpses, Rendering & Decay](CORPSES_AND_DECAY.md).
- Read the full rules for gear protection, looting penalties, and revival in [Looting, Inventory & Revival](LOOTING_AND_REVIVAL.md).
- Tune timers, social rules, or bridged mob handling in [Configuration](CONFIGURATION.md).
