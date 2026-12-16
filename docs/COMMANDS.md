# Commands

MCA: Corpses registers one root command, `/mcacorpses`, with four subcommands for inspecting bindings, debugging corpses, manually reviving villagers, and cleaning up stray villager corpses.

## Command reference

| Command | Permission | Arguments | What it does |
|---|---|---|---|
| `/mcacorpses status` | Level `0` (all players) | None | Prints mod version, MCA package root, Corpse binding status, active tracked MCA corpse count, Mixin hook status (`CorpseRenderer`, `RecruitCorpseSpawner`), and integration availability |
| `/mcacorpses inspect` | Level `2` (operator / cheats) | None | Inspects the nearest MCA villager corpse within `16` blocks of the command source |
| `/mcacorpses revive` | Level `2` (operator / cheats) | None | Revives the nearest MCA villager corpse within `16` blocks using the Staff of Life revival flow (without needing or consuming a Staff item) |
| `/mcacorpses clear [radius] [force]` | Level `2` (operator / cheats) | `radius`: `1`–`256` (default `32`)<br>`force`: `true`/`false` (default `false`) | Discards MCA villager corpses within a cubic box of `radius` blocks; only removes empty corpses unless `force` is `true` |

## Subcommand details

### `/mcacorpses status`

Useful for verifying installation, debugging modpacks, and reporting issues. It reports four lines:

1. **Header:** Installed `mcacorpses` version (`MCA: Corpses <version> status:`).
2. **Core bindings:** Resolved MCA Reborn package root (`forge.net.conczin.mca`, `forge.net.mca`, `net.conczin.mca`, or `net.mca`), whether Corpse's classes bound cleanly (`true`/`false`), and the server's currently loaded `ACTIVE_CORPSES` count.
3. **Optional Mixin hooks:** Whether `CorpseRendererHook` (`CorpseRenderer`) and `RecruitsCorpseHook` (`RecruitCorpseSpawner`) armed cleanly at startup (`true`/`false`).
4. **Integrations:** Availability status for `MobCompat`, `Townstead`, `Curios`, `Recruits`, `GuardVillagers`, `Crime`, and `Reputation`.
   - Note: `Crime` and `Reputation` reflect both mod presence **and** `enableCrime` / `enableReputation` in `mcacorpses-common.toml`; `Townstead` and `Curios` report whether those mods are loaded.

### `/mcacorpses inspect`

Finds the closest entity with `mcacorpses:data` within `16` blocks and prints a single-line diagnostic summary:

```text
MCA Corpse [<villagerName>] uuid=<villagerUuid> kind=<VillagerKind> type=<entityType> hostile=<bool> skeleton=<bool> age=<mcaAge> emptyAge=<mcaEmptyAge> revived=<bool> items=<count> outfit=<roleOutfit|none>
```

If no MCA villager corpse is within `16` blocks, it returns *"No MCA villager corpse found within 16 blocks."*

### `/mcacorpses revive`

Finds the closest MCA villager corpse within `16` blocks and executes `StaffOfLifeRevival.tryRevive` with `ItemStack.EMPTY` (so no Staff of Life item or durability is spent).

- Respects server revival rules (`enableStaffOfLifeRevival`, `allowRevivingZombieCorpses`, `allowRevivingSkeletonCorpses`, `restoreRemainingCorpseItems`, `clearMatchingTombstone`, duplicate-UUID / `FamilyTree` protection, and Townstead needs reset).
- When invoked by a player with `rewardRevivingFriendlyCorpses = true`, records `mcacorpses:villager_revived` in MCA: Reputation just like manual Staff of Life use.
- Can also be run from command blocks or the server console (at the command source's level/position).

### `/mcacorpses clear [radius] [force]`

Removes **only** entities carrying `mcacorpses:data` inside an AABB inflated by `radius` blocks (`1` to `256`, default `32`) around the command source's position. **Player corpses are never affected.**

- `/mcacorpses clear` — removes empty MCA villager corpses within `32` blocks.
- `/mcacorpses clear 64` — removes empty MCA villager corpses within `64` blocks.
- `/mcacorpses clear 64 true` — removes **all** MCA villager corpses within `64` blocks, even if they still contain items.

## Useful vanilla diagnostic commands

Inspect the full `mcacorpses:data` compound stored on the nearest Corpse entity:

```mcfunction
/data get entity @e[type=corpse:corpse,limit=1,sort=nearest] ForgeData."mcacorpses:data"
```
