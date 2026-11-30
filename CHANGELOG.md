# Changelog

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
