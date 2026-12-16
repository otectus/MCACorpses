# Pack Authors & Server Operators

This guide covers data-driven overrides, language customization, server config presets, persistent corpse NBT structure, and safely adding or removing MCA: Corpses from existing worlds.

## Resource & data pack format

- **Pack format:** `15` (Minecraft `1.20.1`, Forge `47+`)
- **Mod ID / namespace:** `mcacorpses`

## What pack authors can customize

MCA: Corpses adds no recipes, blocks, items, loot tables, or worldgen files. Pack customization targets **MCA: Reputation incident definitions**, **localization keys**, and **server configuration presets**:

| Target | Path in pack | Merge behavior | Reload timing |
|---|---|---|---|
| Corpse looting incident | `data/mcacorpses/mcareputation/incidents/corpse_looted.json` | Replaces built-in incident | `/reload` (when `mcareputation` is loaded) |
| Corpse revival incident | `data/mcacorpses/mcareputation/incidents/villager_revived.json` | Replaces built-in incident | `/reload` (when `mcareputation` is loaded) |
| Language strings | `assets/mcacorpses/lang/en_us.json` (or locale code) | Merges/overrides keys | `F3+T` / resource reload |
| Default server config | `defaultconfigs/mcacorpses-server.toml` | Applied to new worlds | New world creation |
| Common / client config | `config/mcacorpses-common.toml`, `config/mcacorpses-client.toml` | Direct TOML | Hot-reloads on edit |

## Inline data pack examples

### Overriding MCA: Reputation incident weights (`pack_format: 15`)

Place modified copies of the shipped incident definitions inside `<world>/datapacks/<your_pack>/data/mcacorpses/mcareputation/incidents/`:

#### `data/mcacorpses/mcareputation/incidents/corpse_looted.json` (shipped defaults)

```json
{
  "display": {
    "translate": "mcacorpses.incident.corpse_looted"
  },
  "default_delta": -5,
  "visibility": "witnessed",
  "severity": "moderate",
  "tags": [
    "crime",
    "theft"
  ],
  "retention_ticks": 336000,
  "decay": {
    "type": "linear_to_zero",
    "delay_ticks": 24000,
    "amount_per_day": 2
  },
  "resolution": {
    "apologized": 0.75,
    "atoned": 0.25,
    "forgiven": 0.0,
    "disproven": 0.0
  },
  "gossip": {
    "tone": "condemnation",
    "phrase": "mcacorpses.gossip.corpse_looted",
    "with": [
      "player",
      "subject"
    ]
  },
  "max_override_abs": 15,
  "social_profile": "mcacorpses:corpse_looted"
}
```

#### `data/mcacorpses/mcareputation/incidents/villager_revived.json` (shipped defaults)

```json
{
  "display": {
    "translate": "mcacorpses.incident.villager_revived"
  },
  "default_delta": 10,
  "visibility": "public",
  "severity": "major",
  "tags": [
    "benevolence",
    "revival"
  ],
  "retention_ticks": 336000,
  "decay": {
    "type": "linear_to_zero",
    "delay_ticks": 72000,
    "amount_per_day": 1
  },
  "resolution": {
    "apologized": 0.0,
    "atoned": 0.0,
    "forgiven": 0.0,
    "disproven": 0.0
  },
  "gossip": {
    "tone": "praise",
    "phrase": "mcacorpses.gossip.villager_revived",
    "with": [
      "player",
      "subject"
    ]
  },
  "max_override_abs": 20,
  "social_profile": "mcacorpses:villager_revived"
}
```

> [!NOTE]
> `corpse_looted` is only sent to MCA: Reputation when **MCA: Crime** is absent or disabled (`enableCrime = false` / `enableCrimeHooks = false`). When MCA: Crime is active, MCA: Corpses reports `mcacrime:theft` directly instead so villages do not double-penalize the player. In **MCA: Reputation `0.6.5+`**, `"public"` is accepted as a datapack alias for `"village"` visibility, and `CompanionFallbackProfiles` seeds default social profiles for `mcacorpses:corpse_looted` and `mcacorpses:villager_revived` automatically when no pack overrides them.

### Customizing action-bar, gossip, and command messages

Create a resource pack (`pack_format: 15`) with `assets/mcacorpses/lang/en_us.json` overriding any of the `17` shipped keys:

```json
{
  "mcacorpses.revive.success": "%s has been restored to life!",
  "mcacorpses.revive.already_alive": "%s is already alive in the world.",
  "mcacorpses.revive.already_revived": "This corpse has already been revived.",
  "mcacorpses.revive.zombie_disabled": "Zombie villager corpses cannot be revived with the Staff of Life.",
  "mcacorpses.revive.skeleton_disabled": "Skeletal corpses are too decayed to be revived.",
  "mcacorpses.revive.no_data": "This corpse does not contain enough spirit to be revived.",
  "mcacorpses.revive.failed": "Could not restore %s to life.",
  "mcacorpses.incident.corpse_looted": "Looted a villager's corpse",
  "mcacorpses.gossip.corpse_looted": "%s robbed %s's body without a shred of shame.",
  "mcacorpses.incident.villager_revived": "Revived a fallen villager",
  "mcacorpses.gossip.villager_revived": "%s brought %s back from the brink of death.",
  "mcacorpses.command.status.header": "MCA: Corpses %s status:",
  "mcacorpses.command.status.bindings": "  MCA root: %s | Corpse bound: %s | Active MCA corpses: %d",
  "mcacorpses.command.status.hooks": "  Hooks: CorpseRenderer=%s | RecruitCorpseSpawner=%s",
  "mcacorpses.command.status.integrations": "  Integrations: MobCompat=%s, Townstead=%s, Curios=%s, Recruits=%s, GuardVillagers=%s, Crime=%s, Reputation=%s",
  "mcacorpses.command.none_nearby": "No MCA villager corpse found within %d blocks.",
  "mcacorpses.command.cleared": "Removed %d MCA villager corpse(s)."
}
```

## Example `defaultconfigs/mcacorpses-server.toml` snippet

For hardcore or roleplay modpacks that want permanent memorial corpses (`0` = never turn skeleton / never despawn when empty) and strict witness rules:

```toml
[corpses]
	spawnEmptyCorpses = true
	allowNonOwnerAccess = true
	dropUnownedGuardEquipment = false
	villagerSkeletonTime = 72000
	villagerEmptyDespawnTime = 0
	villagerForceDespawnTime = -1

[revival]
	enableStaffOfLifeRevival = true
	allowRevivingZombieCorpses = false
	allowRevivingSkeletonCorpses = false
	restoreRemainingCorpseItems = true
	clearMatchingTombstone = true

[social]
	penalizeLootingFriendlyCorpses = true
	rewardRevivingFriendlyCorpses = true
	witnessRadius = 24.0
	requireLineOfSightForWitnesses = true
```

## Persistent corpse NBT schema (`ForgeData."mcacorpses:data"`)

For diagnostic scripts, datapack selectors, or server tools inspecting `corpse:corpse` entities, MCA: Corpses stores metadata under `entity.getPersistentData().getCompound("mcacorpses:data")`:

| Tag | Type | Description |
|---|---|---|
| `SchemaVersion` | `Int` | Schema version (`1`). |
| `EntityType` | `String` | Original MCA entity ID (e.g., `mca:male_villager`, `mca:female_zombie_villager`). |
| `VillagerUuid` | `UUID` | Canonical villager UUID (used for Staff of Life revival and tombstone matching). |
| `VillagerName` | `String` | Captured display name. |
| `Kind` | `String` | `VillagerKind` enum name (`VILLAGER`, `ZOMBIE_VILLAGER`, `BRIDGED_GUARD`, `BRIDGED_RECRUIT`, `BRIDGED_WORKER`, `BRIDGED_TRADER`, `BRIDGED_PILLAGER`, `BRIDGED_CHARACTER`). |
| `Owner` | `UUID` *(optional)* | Recorded player owner UUID for owned companions (e.g., Recruits/Workers), granting owner access and theft-penalty exemption. |
| `Hostile` | `Byte` (`boolean`) | Whether looting penalties and revival praise are bypassed for this corpse. |
| `RoleOutfit` | `String` *(optional)* | MobCompat outfit override applied on the client when `renderRoleOutfits = true`. |
| `HomeVillageId` | `Int` *(optional)* | MCA home village ID for reputation incident attribution. |
| `HomeVillageName` | `String` *(optional)* | MCA home village name. |
| `SnapshotNbt` | `Compound` | Client-safe sanitized visual NBT (genetics, hair, clothes, Townstead visual tags; bloat/proxy tags stripped). |
| `RevivalNbt` | `Compound` | Server-side revival NBT (keeps `Brain`, `Offers`, traits, residency; strips old inventories, active effects, death state, and proxy links). |
| `McaAge` | `Int` | Age in ticks tracked when timer overrides are active. |
| `McaEmptyAge` | `Int` | Tick age when the corpse first became empty (`-1` if not empty). |
| `Revived` | `Byte` (`boolean`) | Set `1b` once revived (or blocked because the UUID is already alive) to prevent duplicate revival. |
| `Looters` | `List<String>` *(optional)* | String UUIDs of players already penalized for looting this corpse. |

## Adding to or removing from existing worlds

- **Adding to an existing save:** Completely safe. No worldgen, chunk data, or existing registries are modified; villager deaths after installation begin spawning MCA corpses immediately.
- **Updating MCA Reborn (7.6 ↔ 7.7):** Safe—`McaBinding` resolves MCA package roots dynamically across all four layouts.
- **Removing MCA: Corpses:** Because MCA: Corpses stores corpses as real `corpse:corpse` entities (`Corpse` mod's own entity type), removing `mcacorpses` does **not** remove missing registry blocks/items/entities from your world save:
  - Existing villager corpses remain in the world as ordinary Corpse entities holding their items (though they will revert to Corpse's default player-skin renderer, follow `corpse-server.toml` timers, and lose direct Staff of Life corpse revival).
  - Run `/mcacorpses clear 256 true` near active villages before uninstalling if you prefer to clear villager corpses ahead of removal.
