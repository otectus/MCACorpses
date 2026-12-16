# Configuration

MCA: Corpses uses three standard Forge TOML configuration files. Every option has safe defaults for survival gameplay and can be tuned without changing code.

| File | Location | Scope | Reload behavior |
|---|---|---|---|
| Common | `config/mcacorpses-common.toml` | Debug logging and integration toggles | Reloads automatically when edited; read dynamically at runtime |
| Server | `<world>/serverconfig/mcacorpses-server.toml` | Corpse spawning, decay timers, bridged NPCs, revival, and Crime/Reputation hooks | Reloads automatically while the world runs; server copy is authoritative in multiplayer |
| Client | `config/mcacorpses-client.toml` | Local client corpse model, outfit, and equipment rendering | Reloads immediately on the client |

> [!TIP]
> To apply the same `mcacorpses-server.toml` settings to every newly created world in a modpack or server template, place your customized `mcacorpses-server.toml` inside `<instance>/defaultconfigs/`.

## Common configuration (`mcacorpses-common.toml`)

### `[general]`

| Key | Type | Default | Effect |
|---|---|---|---|
| `debugLogging` | `boolean` | `false` | Enables verbose `[MCA: Corpses]` diagnostic messages in the log (hook status at startup, corpse spawns, tombstone cleanups, config reloads, and skipped empty corpses). |

### `[integrations]`

| Key | Type | Default | Effect |
|---|---|---|---|
| `enableMobCompat` | `boolean` | `true` | Enables bridging deaths from eligible `MCA: Mob Compatibility` character adapters (guards, recruits, workers, wandering traders, pillagers, and other `BRIDGED_CHARACTER` species) into unified MCA corpses. |
| `enableTownstead` | `boolean` | `true` | Preserves Townstead `AssignedArmor` (`townstead:assigned_armor`) as owned gear on death and resets Townstead hunger, thirst, and fatigue when a villager is revived from a corpse. |
| `enableCurios` | `boolean` | `true` | Collects remaining Curios slots for ordinary standalone MCA corpses. With Crime or Mob Compat actors, emitted Curios drops use `captureLivingDrops`. |
| `enableCrime` | `boolean` | `true` | Enables reporting friendly corpse looting to `MCA: Crime`. |
| `enableReputation` | `boolean` | `true` | Enables reporting corpse looting and Staff of Life revival incidents to `MCA: Reputation`. |

## Server configuration (`mcacorpses-server.toml`)

### `[corpses]`

| Key | Type | Default | Range | Effect |
|---|---|---|---|---|
| `enableVillagerCorpses` | `boolean` | `true` | `true` / `false` | Spawn an MCA corpse when a living MCA villager (`mca:male_villager`, `mca:female_villager`) dies. |
| `enableZombieVillagerCorpses` | `boolean` | `true` | `true` / `false` | Spawn an MCA corpse when an MCA zombie villager (`mca:male_zombie_villager`, `mca:female_zombie_villager`) dies. |
| `disableMcaHeadstones` | `boolean` | `false` | `true` / `false` | Prevent MCA Reborn from placing headstones or filling nearby empty ones when villagers die. |
| `spawnEmptyCorpses` | `boolean` | `true` | `true` / `false` | Spawn a corpse even when the villager dies carrying no items or owned equipment. Set `false` to skip empty bodies. |
| `allowNonOwnerAccess` | `boolean` | `true` | `true` / `false` | Allow any player to open MCA villager corpses even when Corpse's `only_owner` setting is enabled. Turn it off to limit access under `only_owner` to the character’s known player owner, if any. |
| `dropUnownedGuardEquipment` | `boolean` | `false` | `true` / `false` | Include unowned synthetic MCA guard gear (when `VillagerBrain.getArmorWear()` is `false` and the item was not in primary/Townstead/drop inventories) on **standalone MCA villager corpses** only. MCA: Crime and bridged mob corpses always use approved death drops. |
| `captureLivingDrops` | `boolean` | `true` | `true` / `false` | Absorb `LivingDropsEvent` items (such as Curios and modded mob drops) into the corpse and cancel ground `ItemEntity` drops. |
| `syncLootedEquipmentVisuals` | `boolean` | `true` | `true` / `false` | Update the rendered armor and held items on an MCA corpse in real time as players add or remove items in the Corpse GUI. |
| `villagerSkeletonTime` | `int` | `-1` | `-1` to `2147483647` | Ticks before an MCA villager corpse turns into a skeleton (`-1` = inherit Corpse config, `0` = never turn skeleton, `> 0` = custom ticks). |
| `villagerEmptyDespawnTime` | `int` | `-1` | `-1` to `2147483647` | Ticks after becoming empty before an MCA villager corpse despawns (`-1` = inherit Corpse config, `0` = never despawn when empty, `> 0` = custom ticks). |
| `villagerForceDespawnTime` | `int` | `-1` | `-1` to `2147483647` | Ticks before an MCA villager corpse forcibly despawns even if it still holds items (`-1` = inherit Corpse config, `0` = never force despawn, `> 0` = custom ticks). |

### `[bridged_characters]`

These options only apply when `MCA: Mob Compatibility` is installed and `enableMobCompat = true` in `mcacorpses-common.toml`.

| Key | Type | Default | Effect |
|---|---|---|---|
| `enableBridgedGuards` | `boolean` | `true` | Spawn unified MCA corpses for bridged `Guard Villagers` guards (`mcamobcompat:guardvillagers`). |
| `enableBridgedRecruits` | `boolean` | `true` | Spawn unified MCA corpses for bridged `Villager Recruits` (`mcamobcompat:recruits`) and suppress Recruits' duplicate corpse. |
| `enableBridgedWorkers` | `boolean` | `true` | Spawn unified MCA corpses for bridged `Villager Workers` (`mcamobcompat:workers`). |
| `enableBridgedTraders` | `boolean` | `true` | Spawn unified MCA corpses for bridged `Wandering Traders` (`mcamobcompat:wandering_traders`). |
| `enableBridgedPillagers` | `boolean` | `true` | Spawn unified MCA corpses for bridged `Pillagers` (`mcamobcompat:pillagers`). |
| `mergeEnlistedCivilianInventory` | `boolean` | `true` | Include approved loot drops from an enlisted character's linked MCA identity alongside the native actor's drops (honoring `MCA: Mob Compatibility` loot cancellation). |

### `[revival]`

| Key | Type | Default | Effect |
|---|---|---|---|
| `enableStaffOfLifeRevival` | `boolean` | `true` | Allow right-clicking an MCA villager corpse with MCA's Staff of Life to revive the villager directly. |
| `allowRevivingZombieCorpses` | `boolean` | `false` | Allow reviving `ZOMBIE_VILLAGER` corpses with the Staff of Life. |
| `allowRevivingSkeletonCorpses` | `boolean` | `true` | Allow reviving MCA villager corpses even after they have decayed into a skeleton. |
| `restoreRemainingCorpseItems` | `boolean` | `true` | Return remaining items from the corpse back into the revived villager's armor slots and inventory (overflow drops at their feet). |
| `clearMatchingTombstone` | `boolean` | `true` | Clear any MCA village tombstone within `192` blocks holding the same villager UUID after corpse revival to prevent duplicate revivals. |

### `[social]`

| Key | Type | Default | Range | Effect |
|---|---|---|---|---|
| `enableCrimeHooks` | `boolean` | `true` | `true` / `false` | Report looting a friendly villager corpse to `MCA: Crime` (`mcacrime:theft`). |
| `enableReputationHooks` | `boolean` | `true` | `true` / `false` | Report friendly corpse looting (when Crime is absent/disabled) and corpse revival events to `MCA: Reputation`. |
| `penalizeLootingFriendlyCorpses` | `boolean` | `true` | `true` / `false` | Trigger theft/reputation penalties when a Survival/Adventure player removes items from a friendly villager corpse. |
| `rewardRevivingFriendlyCorpses` | `boolean` | `true` | `true` / `false` | Record positive `mcacorpses:villager_revived` reputation when reviving a friendly villager corpse. |
| `witnessRadius` | `double` | `16.0` | `1.0` to `64.0` | Radius in blocks around the corpse within which living, awake, non-outlaw MCA villagers count as looting witnesses. |
| `requireLineOfSightForWitnesses` | `boolean` | `true` | `true` / `false` | Require potential witness villagers to have line of sight to either the corpse or the looting player. |

## Client configuration (`mcacorpses-client.toml`)

### `[rendering]`

| Key | Type | Default | Effect |
|---|---|---|---|
| `renderMcaVillagerCorpses` | `boolean` | `true` | Render non-skeletal MCA villager corpses using the deceased villager's exact MCA model, skin, genetics, clothing, and visual layers. Set `false` to use Corpse's default player renderer. |
| `renderRoleOutfits` | `boolean` | `true` | Apply `MCA: Mob Compatibility` role outfits onto bridged character corpses while rendering. |
| `renderCorpseEquipment` | `boolean` | `true` | Render remaining armor and hand items on MCA villager corpses (also requires Corpse's `corpse.show_equipment = true`). |

## Relevant Corpse mod settings (`corpse-server.toml`)

MCA: Corpses reads Corpse's `<world>/serverconfig/corpse-server.toml` at runtime via `CorpseBinding`:

| Corpse TOML key | Corpse `1.20.1-1.0.23` default | How MCA: Corpses uses it |
|---|---|---|
| `corpse.skeleton_time` | `72000` | Inherited by MCA villager corpses when `villagerSkeletonTime = -1`. |
| `corpse.despawn.time` | `600` | Inherited by empty MCA villager corpses when `villagerEmptyDespawnTime = -1`. |
| `corpse.despawn.force_time` | `-1` | Inherited by MCA villager corpses when `villagerForceDespawnTime = -1`. |
| `corpse.lie_on_face` | `false` | Flips the rendered MCA villager corpse face-down (`+90°`) instead of face-up (`-90°`). |
| `corpse.show_equipment` | `true` | Master server switch for equipment rendering; MCA: Corpses also checks client `renderCorpseEquipment`. |
| `corpse.access.only_owner` | `false` | MCA corpses allow a known player owner. The `allowNonOwnerAccess` setting extends access to others. |
