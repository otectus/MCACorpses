# Corpses, Rendering & Decay

This guide explains which entities produce MCA villager corpses, how their appearance is rendered on the client, and how decay and despawn timers work.

## Which deaths spawn an MCA corpse

MCA: Corpses classifies eligible deaths into `VillagerKind` categories. The existing per-kind toggles are in `mcacorpses-server.toml`:

| Kind | Source entity | Hostile by default? | Server config toggle |
|---|---|---|---|
| Living MCA Villager | `mca:male_villager`, `mca:female_villager` | No (unless `mca:outlaw` profession or `isHostile()`) | `enableVillagerCorpses` |
| MCA Zombie Villager | `mca:male_zombie_villager`, `mca:female_zombie_villager` | Yes | `enableZombieVillagerCorpses` |
| Bridged Guard | Guard Villagers actor via `MCA: Mob Compatibility` | No (unless hostile standing / outlaw) | `enableBridgedGuards` |
| Bridged Recruit | Villager Recruits actor via `MCA: Mob Compatibility` | No (unless hostile standing / outlaw) | `enableBridgedRecruits` |
| Bridged Worker | Villager Workers actor via `MCA: Mob Compatibility` | No (unless hostile standing / outlaw) | `enableBridgedWorkers` |
| Bridged Trader | Wandering Trader actor via `MCA: Mob Compatibility` | No (unless hostile standing / outlaw) | `enableBridgedTraders` |
| Bridged Pillager | Pillager actor via `MCA: Mob Compatibility` | Yes | `enableBridgedPillagers` |
| Other bridged character | Any additional entity accepted by a character adapter | Uses the adapter's standing | `enableMobCompat` in the common config |

### Empty corpses and conversions

- **Empty deaths (`spawnEmptyCorpses = true`):** By default, a corpse still spawns even if the villager died carrying zero items and zero owned equipment—useful if you want a visible body to mourn or revive with a Staff of Life. Set `spawnEmptyCorpses = false` to skip spawning corpses when the final captured inventory layout is empty.
- **Zombie conversions:** If an entity triggers `LivingConversionEvent.Post` (such as a villager converting into a zombie villager rather than dying permanently), MCA: Corpses cancels any pending corpse for that death so no ghost corpse is left behind.
- **Hidden MobCompat proxies:** `MCA: Mob Compatibility` uses hidden proxy villager entities (`mcamobcompat_proxy` scoreboard tag or `mcamobcompat:guard` data) behind visible guards, recruits, workers, traders, and pillagers. The visible actor's death produces the corpse. It keeps the canonical character UUID and captures the linked MCA identity when available.
- **No duplicate Recruits corpses:** When Villager Recruits is installed alongside MCA: Mob Compatibility, `RecruitsCorpseHook` suppresses Recruits' own `RecruitCorpseSpawner#spawnCorpse` for bridged recruits so only one unified MCA corpse spawns.

### Player death history stays clean

Because `McaCorpseSpawner` creates Corpse's `CorpseEntity` directly without calling Corpse's `DeathManager.addDeath(...)`, villager deaths never clutter your personal death history or Corpse's `/deaths` / death-menu log.

## Villager and native appearance rendering

On the client, an optional Mixin hook (`CorpseRendererHook` targeting `de.maxhenkel.corpse.entities.CorpseRenderer#render`) checks whether a `CorpseEntity` is an MCA villager corpse.

### How the detached model works

1. When a corpse spawns or enters a player's tracking range, the server sends a `CorpseAppearancePacket` containing the sanitized visual NBT (`SnapshotNbt`), `villagerEntityType`, `villagerName`, and optional `roleOutfit`.
2. `SnapshotSanitizer.sanitizeForClientRender` strips heavy server-only data (`Brain`, `Offers`, `Inventory`, `ArmorItems`, `HandItems`, `ActiveEffects`, `UUID`, `Attributes`, `HomePos`, and MobCompat proxy tags) while preserving visual traits such as MCA genetics, skin, hair, eyes, age, clothes, and Townstead visual data.
3. `ClientCorpseRegistry` creates a detached, unticked `LivingEntity` view with AI disabled, death/hurt timers zeroed, and custom name hidden so it renders purely as a still body.
4. `McaCorpseClientRenderer` freezes walk/head/body animations and lies the villager flat at the corpse's yaw:
   - **Face-up (default):** Rotated `-90°` on X when Corpse's `lie_on_face` (`spawnOnFace`) is `false`.
   - **Face-down:** Rotated `+90°` on X when Corpse's `lie_on_face` (`spawnOnFace`) is `true`.

### Appearance modes and equipment

- The server adapter's appearance mode controls whether a bridged corpse uses MCA or the native entity renderer. Mob Compat's client `rendering.mcaAppearance` and `rendering.nativeRenderTypes` settings can select the native renderer. A corpse whose identity was unavailable uses the actor's saved appearance.
- A Mob Compat build with the detached-render API supplies its own species layers, proportions and role outfits to the corpse renderer. Earlier builds use the underlying MCA renderer for their MCA appearances and the actor's own renderer for their native appearances. Role outfits honor the server's policy and both mods' client settings.
- Equipment which the deceased was visibly wearing and which the death did not yield stays on the corpse as a visual. Equipment stored in the lootable slots is synchronized when players move it. Both Corpse's and MCA: Corpses' equipment display settings apply.
- The client keeps a snapshot while it tracks the corpse and recreates idle detached views as needed. It releases the snapshot when the entity leaves the client level. If a third-party renderer rejects a detached entity, that corpse falls back to Corpse's default model.

## Decay and despawn lifecycle

Each MCA villager corpse tracks its own age (`McaAge`) and empty age (`McaEmptyAge`) inside `mcacorpses:data`. Three server config timers in `mcacorpses-server.toml` control how they age:

- `villagerSkeletonTime` (default `-1`)
- `villagerEmptyDespawnTime` (default `-1`)
- `villagerForceDespawnTime` (default `-1`)

Each override uses the same three-mode convention:

| Value | Meaning | Behavior |
|---|---|---|
| `-1` | **Inherit Corpse config** (default) | Uses Corpse's `corpse-server.toml` settings (`skeleton_time`, `despawn.time`, `despawn.force_time`). When all three are `-1`, MCA: Corpses defers ticking entirely to Corpse mod natively. |
| `0` | **Never** | Disables that timer permanently for MCA villager corpses (e.g., `villagerSkeletonTime = 0` keeps full villager skin forever; `0` on despawn prevents removal). |
| `> 0` | **Custom tick count** | Uses that exact number of game ticks (`20` ticks = `1` second) for MCA villager corpses without changing player corpses. |

For reference, Corpse mod's own default `corpse-server.toml` values (tested on `1.20.1-1.0.23`) are:

- `corpse.skeleton_time = 72000` (3,600 seconds / 60 minutes)
- `corpse.despawn.time = 600` (30 seconds after becoming empty)
- `corpse.despawn.force_time = -1` (never force-despawn non-empty corpses)

### What happens at the skeleton stage

1. Once `McaAge >= effectiveSkeletonTime` (when `effectiveSkeletonTime > 0`), the corpse's `isSkeleton` flag becomes `true`.
2. `McaCorpseClientRenderer` intentionally skips custom MCA rendering when `CorpseBinding.isSkeleton(corpse)` is `true`, letting Corpse mod render the decayed **skeleton model** (still wearing any remaining equipment if enabled).
3. If `villagerForceDespawnTime > 0` and `McaAge > villagerForceDespawnTime`, the corpse is discarded even if it still holds items.
4. Otherwise, once all items are removed (or immediately if spawned empty), `McaEmptyAge` starts counting from the first empty tick; when `McaAge - McaEmptyAge >= effectiveEmptyDespawnTime` (and `> 0`), the empty corpse despawns.
5. By default (`allowRevivingSkeletonCorpses = true`), even a skeletonized villager corpse can still be revived with a Staff of Life unless you disable that option in `mcacorpses-server.toml`.
