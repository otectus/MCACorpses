# MCA: Corpses

**Full compatibility and integration between Minecraft Comes Alive: Reborn (MCA) and Corpse (by henkelmax) for Minecraft 1.20.1 (Forge).**

When an MCA villager, MCA zombie villager, or supported bridged NPC falls in battle or meets an untimely end, **MCA: Corpses** spawns a real Corpse entity styled after that exact villager instead of scattering their gear across the ground—and lets you bring them straight back to life with MCA's **Staff of Life**.

MCA: Corpses adds **no new items, blocks, crafting recipes, or custom keybinds**. Everything works seamlessly through Corpse's familiar grave interface and MCA's existing items.

---

## Requirements

Install on **both Client and Server** (and in singleplayer):

- **Minecraft:** `1.20.1` (Java 17)
- **Minecraft Forge:** `47+`
- **Minecraft Comes Alive: Reborn (`mca`):** `7.6.x` or `7.7.x` *(MCA 7.6 Forge builds also require Architectury API)*
- **Corpse (`corpse`):** `1.20.1-1.0.0+` (by henkelmax)

---

## Key Features

### Authentic Villager & Native Corpses
- **Exact MCA Appearance:** Living MCA villagers, MCA zombie villagers, and bridged NPCs leave lying corpses matching their genetics, skin, hair, eyes, age, clothing, Townstead visual layers, and role outfits—or their native entity model when configured.
- **Natural Decay:** Villager corpses respect Corpse's face-up / face-down orientation (`lie_on_face`) and transition into Corpse's skeleton model once their skeleton timer elapses.
- **Zero Clutter in Player Death History:** Villager deaths are never added to Corpse's personal player death history menu.

### Zero-Duplication Loot & Live Gear Visuals
- **Clean Inventory Capture:** Captures finalized Forge drops, MCA carried inventory, and eligible modded drops into a single unified corpse without item explosions or duplication.
- **Real-Time Equipment Sync:** Removing or adding armor and held weapons inside the Corpse GUI updates what is visibly worn on the body in real time.
- **Anti-Farming Defaults:** Unowned synthetic MCA guard armor is excluded from lootable drops by default (`dropUnownedGuardEquipment = false`), and zombie-villager conversions never leave ghost corpses behind.

### Direct Staff of Life Revival
- **Revive on the Spot:** Right-click a villager's corpse while holding MCA's **Staff of Life** to resurrect them right where they fell—complete with totem visuals, full health, and their preserved identity, traits, relationships, residency, and trade stock.
- **Restores Remaining Items:** Any unlooted armor and inventory still in the corpse are returned to the revived villager (overflow drops safely at their feet).
- **Anti-Cloning Protection:** Automatically updates MCA's `FamilyTree` and clears any matching MCA village tombstone within 192 blocks so the same villager can never be revived twice.
- **Flexible Rules:** Choose in server config whether skeletal corpses (`true` by default) or zombie villager corpses (`false` by default) can be revived.

### Configurable Empty Corpses & Independent Timers
- **Empty-Inventory Deaths:** Spawns corpses even when a villager dies empty-handed (`spawnEmptyCorpses = true`), so fallen villagers remain visible to mourn or revive.
- **Independent Villager Timers:** Control skeleton decay, empty despawn, and force despawn independently of player graves using three simple modes:
  - `-1` — Inherit from Corpse's `corpse-server.toml` *(default)*
  - `0` — Never decay / never despawn
  - `> 0` — Custom tick count (`20` ticks = `1` second)
- **Server-Friendly Access:** By default (`allowNonOwnerAccess = true`), players can open villager corpses even when Corpse's `only_owner` protection is enabled for player graves.

---

## Controls

| Action | Control |
|---|---|
| **Inspect / Loot Corpse** | **Right-click** the corpse with an empty hand or any non-Staff item |
| **Revive Villager** | **Right-click** the corpse while holding MCA's **Staff of Life** |

---

## Optional Mod Integrations

MCA: Corpses has **zero hard links** to optional mods—install only the ones you want and every integration activates automatically:

- **MCA: Mob Compatibility (`mcamobcompat`):** Unified corpses, role outfits, MCA/native appearance handling, and combined actor + enlisted identity drops for **Guard Villagers**, **Villager Recruits**, **Villager Workers**, **Wandering Traders**, **Pillagers**, and other bridged character adapters.
- **Townstead (`townstead`):** Preserves `AssignedArmor` on death, carries species and visual layers onto rendered corpses, and resets villager hunger, thirst, and fatigue on revival.
- **MCA: Crime (`mcacrime`):** Respects Crime's equipment and trade-stock drop rules, preserves updated trade stock on revival, and reports looting friendly villager corpses as `mcacrime:theft` attributed to the exact player who took the items *(owners, Creative/Spectator players, and hostile corpses are exempt)*.
- **MCA: Reputation (`mcareputation`):** Rewards reviving friendly villagers with public praise (`mcacorpses:villager_revived`) and—when MCA: Crime is absent or disabled—reports witnessed looting of friendly corpses (`mcacorpses:corpse_looted`). Both incident definitions are customizable via data packs.
- **Villager Recruits, Villager Workers & Guard Villagers** *(via MCA: Mob Compatibility)*: Drains native inventories into the unified corpse and suppresses Recruits' duplicate corpse spawner so only one body appears.
- **Curios API (`curios`):** Captures approved Curios drops and remaining Curios slots into the corpse.

---

## Configuration

Every aspect of the mod is configurable via standard Forge TOML files (with `defaultconfigs/` support for modpacks):

- **`config/mcacorpses-common.toml`** — Master toggles for each optional integration (`MobCompat`, `Townstead`, `Curios`, `Crime`, `Reputation`) and debug logging.
- **`<world>/serverconfig/mcacorpses-server.toml`** — Per-kind corpse toggles, optional MCA headstone suppression (`disableMcaHeadstones`), empty-corpse spawning, non-owner access, guard-gear policy, independent skeleton/despawn timers, bridged NPC inventory merging, Staff of Life revival rules, and witness radius / line-of-sight rules.
- **`config/mcacorpses-client.toml`** — Local client toggles for MCA corpse rendering, Mob Compatibility role outfits, and corpse equipment rendering.

---

## Commands

| Command | Permission | Description |
|---|---|---|
| `/mcacorpses status` | All players | Displays MCA binding root, Corpse binding status, active villager corpse count, Mixin hook status, and detected optional integrations |
| `/mcacorpses inspect` | Operator (level 2) | Prints diagnostic details for the nearest MCA villager corpse within 16 blocks |
| `/mcacorpses revive` | Operator (level 2) | Revives the nearest MCA villager corpse within 16 blocks without consuming a Staff of Life |
| `/mcacorpses clear [radius] [force]` | Operator (level 2) | Clears empty MCA villager corpses within `radius` blocks (`1`–`256`, default `32`), or all MCA villager corpses when `force` is `true` — **never touches player corpses** |

---

## World Safety & Modpacks

- **Safe to add to existing worlds:** Adds no worldgen, blocks, items, or custom entity registrations. Villager deaths begin spawning MCA corpses immediately.
- **Safe to remove:** Corpses are stored as standard `corpse:corpse` entities, so removing MCA: Corpses will not cause missing-registry errors *(optionally run `/mcacorpses clear 256 true` near active villages before uninstalling)*.
- **Modpack Friendly:** Licensed under **GPL-3.0-only**. Free to include in CurseForge modpacks, customize via `defaultconfigs/mcacorpses-server.toml`, and override Reputation incidents or text via data and resource packs.

---

## Documentation & Support

- **Full Documentation:** [Docs Hub on GitHub](https://github.com/otectus/MCACorpses/blob/main/docs/README.md) (Getting Started, Corpses & Decay, Looting & Revival, Commands, Configuration, Compatibility, Pack Authors, FAQ)
- **Source Code & Issue Tracker:** [github.com/otectus/MCACorpses](https://github.com/otectus/MCACorpses)

> **Reporting an issue?** Please include the output of `/mcacorpses status`, your versions of Minecraft, Forge, MCA Reborn, Corpse, and any optional companion mods, plus relevant excerpts from `logs/latest.log`.
