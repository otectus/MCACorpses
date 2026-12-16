# Looting, Inventory & Revival

This page covers how MCA: Corpses captures gear without duplicating items, how looting and witness penalties work, and how Staff of Life revival restores villagers safely.

## Zero-duplication inventory & gear capture

MCA Reborn clears a villager's `EquipmentSlot`s inside `VillagerEntityMCA.die()` before `LivingDeathEvent` fires. To prevent lost armor or duplicated items, MCA: Corpses captures inventory in three coordinated stages:

### 1. Pre-death equipment snapshot

`PreDeathCaptureHandler` listens at `LOWEST` priority on `LivingDamageEvent` and `LivingHurtEvent`. Whenever fatal incoming damage reduces `entity.getHealth() - event.getAmount() <= 0`, it snapshots:

- All six `EquipmentSlot`s (`MAINHAND`, `OFFHAND`, `HEAD`, `CHEST`, `LEGS`, `FEET`) before MCA clears them.
- Townstead's `townstead:assigned_armor` bitmask (`HEAD = 1`, `CHEST = 2`, `LEGS = 4`, `FEET = 8`) when Townstead is installed and `enableTownstead = true`.

These snapshots are single-use and automatically cleared at the end of every server tick so non-lethal events never leak state.

### 2. Finalized Forge drop capture & standalone fallbacks

Instead of bypassing loot tables or draining containers prematurely, MCA: Corpses captures the **finalized** Forge drop collection after all `LivingDropsEvent` listeners finish (`ForgeDeathDropsHook` on `ForgeHooks#onLivingDrops`), then adds post-event `spawnAtLocation` emissions and standalone fallbacks:

- Forge generates loot once with the original damage source, loot table, Looting level and global loot modifiers. MCA: Crime applies its equipment and trade stock rules in `LivingDropsEvent`. Corpses transfers the approved collection after every Forge listener has run when `captureLivingDrops = true`.
- MCA villagers release carried inventory after Forge's event. Corpses also collects items emitted through the same entity's `spawnAtLocation` during the remainder of that death, including the native Recruits inventory path. If Recruits is configured to create its own corpse while loose mob loot is disabled, that corpse’s inventory transfers into the unified corpse. A failed corpse spawn releases the collected items at their original locations.
- Mob Compat handles the actor's linked identity through its own death relay. When `mergeEnlistedCivilianInventory = true`, approved drops from an enlisted identity join the actor's corpse. Mob Compat's cancellation of generated identity loot still applies.
- When Crime is installed or an actor is bridged, pre-death equipment determines placement and appearance. The lootable items come from the drops themselves. For stand-alone MCA villagers, the existing Townstead-assigned armor, guard gear and Curios fallback settings still apply.

### 3. Slot layout

| Corpse GUI section | Source |
|---|---|
| Armor | The four equipped slots when those items are lootable |
| Main inventory | Lootable main-hand item and carried inventory |
| Offhand | Lootable offhand item |
| Additional items | Other death drops and carried inventory overflow |

## Corpse looting & access

Right-click a corpse to use Corpse's standard inventory. With Corpse's `only_owner` setting on, the deceased character's known player owner can open it. `allowNonOwnerAccess` also lets other players open it. This defaults to enabled for villager corpses.

Taking an item through a slot click or the **Transfer Items** button can report `mcacrime:theft` for a friendly corpse. The server attributes the action to the player who changed the inventory and records it once per player per corpse. Owners, Creative and Spectator players, and hostile corpses are exempt. When Crime records the theft, its witness and incident policies apply. If Crime does not record it and MCA: Reputation is enabled, Corpses can record `mcacorpses:corpse_looted` using its own nearby-witness settings.

## Staff of Life revival

When `enableStaffOfLifeRevival = true` (default), right-clicking an MCA villager corpse with MCA's **Staff of Life** (`mca:staff_of_life`) attempts to resurrect the villager on the spot. Operators can also trigger the same revival flow via `/mcacorpses revive`.

### Revival rules & status messages

| Condition | Result | Action-bar message |
|---|---|---|
| `enableStaffOfLifeRevival = false` | Blocked silently | *(None; falls through to normal interaction)* |
| Corpse was already revived | Blocked | *"This corpse has already been revived."* |
| Zombie villager corpse & `allowRevivingZombieCorpses = false` | Blocked | *"Zombie villager corpses cannot be revived with the Staff of Life."* |
| Skeletonized corpse & `allowRevivingSkeletonCorpses = false` | Blocked | *"Skeletal corpses are too decayed to be revived."* |
| Corpse lacks saved `RevivalNbt` | Blocked | *"This corpse does not contain enough spirit to be revived."* |
| Same villager UUID is already alive in the level or marked alive in MCA `FamilyTree` | Blocked & corpse marked revived | *"<Name> is already alive in the world."* |
| Valid revivable corpse | Restored to world! | *"<Name> has been restored to life!"* |

> [!NOTE]
> If the villager's original entity is still inside its 20-tick death animation when you revive the corpse immediately after death, `StaffOfLifeRevival` cleanly discards that dying body so the canonical UUID can spawn without a duplicate-UUID conflict.

### What gets restored

1. **Full MCA identity & state:** `SnapshotSanitizer.sanitizeForRevival` preserves genetics, traits, relationships, residency, `Brain`, villager trade stock after the death drops (`Offers`), and Townstead data while clearing old inventories, active potion effects, death state, and MobCompat proxy metadata. The revived villager spawns at the corpse's position/yaw with full health and zero active effects.
2. **Remaining corpse items (`restoreRemainingCorpseItems = true`):**
   - Townstead `AssignedArmor` pieces (and all armor slots if the entity has no `InventoryCarrier` / zombie inventory) are equipped directly back onto empty armor slots.
   - Other armor, offhand, main inventory, and additional items are inserted back into the revived villager's inventory. Any overflow that does not fit spawns safely as item drops at the revived villager's feet.
   - The corpse's item lists are cleared and the `CorpseEntity` is discarded.
3. **Anti-cloning & tombstone cleanup (`clearMatchingTombstone = true`):**
   - Updates MCA's `FamilyTree` node so `isDeceased` is `false`.
   - Scans a `192`-block radius around the corpse via MCA's `GraveyardManager` and clears any filled `TombstoneBlock` holding the same villager UUID so the villager cannot be revived a second time from a village grave.
4. **Townstead needs reset:** When Townstead is installed (`enableTownstead = true`), `TownsteadCompat.onVillagerRevived` resets villager hunger (`50`, `50.0F` saturation), thirst (`10`, `5` if thirst compat is active), and fatigue (`10` if villager fatigue is enabled), matching Townstead's own tombstone revival behavior.
5. **Visuals, durability & praise:** Spawns visual-only lightning, plays the Totem of Undying sound with totem and soul particles, consumes `1` durability from the Staff of Life in non-Creative modes, and records `mcacorpses:villager_revived` (`+10` default delta, `public` visibility) in **MCA: Reputation** if reviving a friendly villager and `rewardRevivingFriendlyCorpses = true`.
