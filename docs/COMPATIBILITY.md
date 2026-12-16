# Compatibility

MCA: Corpses is engineered with **zero compile-time static links** to MCA Reborn, Corpse, or any optional companion mod (enforced by `NoOptionalModStaticLinkTest` and Gradle `checkJarContents`). All integrations bind reflectively at runtime or through guarded `@Pseudo` Mixin hooks, so missing optional mods degrade cleanly without crashes.

## Mandatory dependencies

| Mod (`modId`) | Supported range | Tested versions | Integration details |
|---|---|---|---|
| **MCA Reborn** (`mca`) | `[7.6,8)` | `7.6.20`, `7.6.26`, `7.7.0-beta.2`, `7.7.1-alpha.2`, `7.7.1-beta.1`, `7.7.1-beta.2`, `7.7.1-beta.5` | Probes all four MCA package roots (`forge.net.conczin.mca`, `forge.net.mca`, `net.conczin.mca`, `net.mca`) via `McaBinding`. Note: MCA `7.6` Forge builds require Architectury API (`9.2.14`) at runtime. |
| **Corpse** (`corpse`) | `[1.20.1-1.0.0,)` | `1.20.1-1.0.23` | Uses `CorpseBinding` for `CorpseEntity`, `Death.Builder`, `ServerConfig`, `Guis.openCorpseGUI`, and `CorpseContainerBase`. Client rendering hooks `CorpseRenderer#render` via `CorpseRendererHook`. |

## Optional companion integrations

All optional dependencies use `ordering="AFTER"` in `mods.toml` so their entity types, APIs, and event listeners initialize before MCA: Corpses.

| Mod (`modId`) | Version range | Bridge / Hook | What it does |
|---|---|---|---|
| **MCA: Mob Compatibility** (`mcamobcompat`) | `[0.3,)` | `MobCompatBridge` | Uses the active character adapter and canonical identity. Saves both native and MCA views when available and combines eligible actor and identity drops. |
| **Townstead** (`townstead`) | `[0.7.5,0.9)` | `TownsteadCompat` | Preserves species and visual data. The standalone corpse path uses Townstead's assigned armor, and revival resets supported needs. When Crime is installed, Crime supplies Townstead-approved equipment drops. |
| **Villager Recruits** (`recruits`) | `[0,)` | `RecruitsCorpseHook` | Transfers a bridged recruit’s native drops or native corpse inventory into one unified corpse. |
| **Villager Workers** (`workers`) | `[0,)` | Forge and native drops | Collects drops emitted by the bridged worker's native death path. |
| **Guard Villagers** (`guardvillagers`) | `[0,)` | Forge and native drops | Preserves the actor's native equipment-drop rules. An enlisted villager's eligible identity drops join the same corpse. |
| **Curios API** (`curios`) | `[0,)` | `CuriosCompat` | Captures approved Curios drops. Ordinary stand-alone MCA corpses retain the remaining-slot fallback when enabled. |
| **MCA: Crime** (`mcacrime`) | `[0.7,)` | `CrimeBridge` and the Forge drop stage | Collects Crime-approved equipment, trade stock and other death drops. Reports `mcacrime:theft` against the deceased identity and leaves murder handling with Crime. |
| **MCA: Reputation** (`mcareputation`) | `[0.6,)` | `ReputationBridge` | Drift-checks `standing_change` capability on server start; records `mcacorpses:corpse_looted` (only when Crime is absent/disabled) and `mcacorpses:villager_revived` against the villager's home or nearest village. On **MCA: Reputation `0.6.5+`**, integrates with `[integration].enableCorpsesIntegration`, `"public"` visibility alias support, and conditional `CompanionFallbackProfiles`. |

> [!NOTE]
> **Standalone Recruits, Workers, and Guard Villagers (without `mcamobcompat`):** MCA: Corpses only handles entities recognized as MCA villagers, MCA zombie villagers, or `MCA: Mob Compatibility` character actors (`MobCompatBridge.resolveActorDeath`). If `mcamobcompat` is not installed, non-MCA Recruits, Workers, and Guard Villagers keep their native death behavior untouched—including Recruits' own corpse spawning.

## Optional Mixin hooks

`mcacorpses.mixins.json` declares `"required": false` with no refmap (`HookPlugin` checks both mod presence via `LoadingModList` and target `.class` presence before applying):

| Hook class | Target | Side | Fallback if unapplied |
|---|---|---|---|
| `CorpseRendererHook` | `de.maxhenkel.corpse.entities.CorpseRenderer#render` | Client | MCA villager corpses still exist, hold loot, and revive normally, but render using Corpse's default player model. |
| `McaHeadstoneHook` (`mca.headstones`) | `Relationship#onDeath` & `Relationship#placeTombstone` across all 4 MCA package roots (`forge.net.conczin.mca`, `forge.net.mca`, `net.conczin.mca`, `net.mca`) | Common / Server | MCA Reborn may still place or fill headstones after villager deaths even when `disableMcaHeadstones = true`. |
| `RecruitsCorpseHook` | `com.talhanation.recruits.compat.corpse.RecruitCorpseSpawner#spawnCorpse` | Common / Server | Bridged Villager Recruits would also trigger Recruits' native corpse spawner alongside MCA: Corpses. |

Three core required Mixin hooks also drive drop capture and server-side looting attribution: `ForgeDeathDropsHook` (`ForgeHooks#onLivingDrops` return), `CorpseMenuClickHook` (`AbstractContainerMenu#clicked`), and `CorpseTransferHook` (`de.maxhenkel.corpse.net.MessageTransferItems#executeServerSide`). Items spawned directly by a third-party mod outside the victim's drop path stay in the world.

`/mcacorpses status` prints MCA root resolution, Corpse binding status, loaded `ACTIVE_CORPSES` count, `Hooks: CorpseRenderer=... | RecruitCorpseSpawner=...`, and live integration flags (`MobCompat`, `Townstead`, `Curios`, `Recruits`, `GuardVillagers`, `Crime`, `Reputation`).

## Client/server network & sync behavior

- **Both sides required:** Channel `mcacorpses:main` requires protocol version `"1"` on both client and server.
- **Visual packet (`CorpseAppearancePacket`):** When an MCA villager corpse spawns or a player starts tracking it (`PlayerEvent.StartTracking`), the server sends `corpseEntityId`, `villagerEntityType`, `villagerName`, `roleOutfit`, and sanitized `SnapshotNbt` (capped at `524,288` bytes) to tracking clients.
- **Server-authoritative storage:** `RevivalNbt`, `Looters`, `McaAge`, `McaEmptyAge`, `HomeVillageId`, and `Revived` flags stay strictly server-side inside `ForgeData."mcacorpses:data"`.
- **Safe renderer isolation:** Client dummy entities created in `ClientCorpseRegistry` are never added to `ClientLevel` and never ticked, avoiding AI/pathfinding/sound conflicts with client-side villager mods.
