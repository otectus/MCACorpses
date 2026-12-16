# Changelog

## 0.1.2 — 2026-12-16

- A cancelled Staff of Life revival leaves the corpse and inventory intact. You can retry without losing the villager or duplicating their items.
- Guard, recruit and worker corpses now respect Mob Compatibility's `keepOriginalGuardRecruitWorkerModels` setting.
- Active Mob Compatibility guards can witness corpse looting. Proxy entities no longer count as additional witnesses.

## 0.1.1

- Extended corpse support to eligible MCA: Mob Compatibility character adapters, including characters with native models and client-specific rendering preferences.
- Collected finalized Forge drops, MCA carried inventory, and eligible enlisted identity drops in a single corpse. Crime-generated gear and trade stock follow Crime's drop rules, and revival preserves the updated trade stock.
- Applied theft reporting to the player whose inventory action removed the loot. Owners can retrieve their own character's possessions without a corpse theft report.
- Kept corpse appearance data available while a client tracks the corpse, including when the detached model has been idle.

## 0.1.0
- Initial Forge 1.20.1 release of **MCA: Corpses**.
- Unified MCA villager corpses for living MCA villagers, MCA zombie villagers, and `MCA: Mob Compatibility` bridged characters (Guard Villagers, Villager Recruits, Villager Workers, Wandering Traders, Pillagers).
- Client-side detached MCA entity renderer inside `CorpseRenderer` so corpses match the deceased villager's exact MCA appearance and Townstead visual layers, transitioning to Corpse's skeleton model when decayed.
- Pre-death equipment capture and `UpdatableInventory` / native inventory / Curios draining with zero duplication and Townstead `AssignedArmor` support.
- Suppressed duplicate Villager Recruits corpses via optional `RecruitsCorpseHook`.
- Configurable empty-corpse spawning, non-owner corpse access, and per-timer overrides (`villagerSkeletonTime`, `villagerEmptyDespawnTime`, `villagerForceDespawnTime`).
- Staff of Life revival directly on villager corpses with remaining item restoration, FamilyTree/tombstone duplicate-revival protection, and Townstead needs reset.
- Optional `MCA: Crime` (`mcacrime:theft`) and `MCA: Reputation` (`mcacorpses:corpse_looted`, `mcacorpses:villager_revived`) hooks.
- `/mcacorpses` diagnostic and operator utility command (`status`, `inspect`, `revive`, `clear`).
