# FAQ & Troubleshooting

## General & setup

**Does MCA: Corpses add any items, blocks, or recipes?**
No. It integrates MCA Reborn and Corpse directly using Corpse's `CorpseEntity` and MCA's existing `mca:staff_of_life`.

**Does MCA: Corpses need to be installed on both client and server?**
Yes. Both sides must install `mcacorpses` (network channel `mcacorpses:main` enforces protocol `"1"` on both client and server). The client also needs the mod so `CorpseRendererHook` renders MCA villager bodies instead of Steve/player skins.

**Will villager deaths clutter my Corpse death history menu?**
No. `McaCorpseSpawner` bypasses Corpse's `DeathManager.addDeath`, so only player deaths appear in Corpse's death history.

## Corpses & rendering

**A villager corpse looks like a generic player/Steve skin instead of an MCA villager.**
Check these four things:
1. Confirm `mcacorpses` is installed on the **client** as well as the server.
2. Check `config/mcacorpses-client.toml` and verify `renderMcaVillagerCorpses = true`.
3. Check if the corpse has already decayed into a skeleton—once `isSkeleton` is `true`, MCA: Corpses intentionally hands rendering back to Corpse's skeleton model.
4. Run `/mcacorpses status` and verify `Hooks: CorpseRenderer=true` and `MCA root` is non-null. Check `latest.log` for `"Disabling MCA corpse renderer for ... after render error"` if a third-party entity or render layer threw an exception (the blacklist resets automatically every 60 seconds / 1200 client ticks).

**Why isn't the corpse wearing the villager's armor or role outfit?**
- For armor/held items, **both** `renderCorpseEquipment = true` (`config/mcacorpses-client.toml`) and `show_equipment = true` (`<world>/serverconfig/corpse-server.toml`) must be enabled.
- For bridged NPC outfits (guards, recruits, workers, traders, pillagers, and `BRIDGED_CHARACTER` adapters), check `renderRoleOutfits = true` in `config/mcacorpses-client.toml` **and** check **MCA: Mob Compatibility**'s client `[rendering]` switches (`mcaAppearance`, `nativeRenderTypes`, `roleOutfits` in `config/mcamobcompat-client.toml`), which can keep a character on its native model or hide role outfits per client.
- If the villager was a normal MCA guard wearing unowned synthetic gear (`VillagerBrain.getArmorWear() == false`), that gear is intentionally excluded by `dropUnownedGuardEquipment = false` to prevent armor farming.

**I installed Villager Recruits + MCA: Mob Compatibility and see two corpses when a recruit dies.**
Run `/mcacorpses status` and verify `RecruitCorpseSpawner=true` in the `Hooks:` line. If `false`, check your Villager Recruits version and `logs/latest.log` for mixin warnings on `com.talhanation.recruits.compat.corpse.RecruitCorpseSpawner`. Also confirm `enableBridgedRecruits = true` in `mcacorpses-server.toml`.

**A corpse spawned even though the villager had no items.**
That is the default behavior (`spawnEmptyCorpses = true`) so fallen villagers can still be seen and revived with a Staff of Life. Set `spawnEmptyCorpses = false` in `<world>/serverconfig/mcacorpses-server.toml` to skip spawning empty corpses.

## Looting & gear recovery

**Players can't open MCA villager corpses on my server.**
Check `<world>/serverconfig/mcacorpses-server.toml` and make sure `allowNonOwnerAccess = true`. If `allowNonOwnerAccess = false` and Corpse's `only_owner = true`, a corpse opens only for the character's known player owner. Most villagers have no player owner.

**Why did I lose reputation or get charged with theft for looting a villager corpse?**
If **MCA: Crime** or **MCA: Reputation** is installed, taking items from a **friendly** villager corpse in Survival/Adventure mode triggers `mcacrime:theft` (or `mcacorpses:corpse_looted` if Crime is absent/disabled) when awake, non-outlaw MCA villagers are within `witnessRadius` (`16.0` blocks) and pass line of sight (`requireLineOfSightForWitnesses = true`). Looting zombie villagers, pillagers, outlaws, or hostile bridged NPCs never causes a penalty.

**I didn't get penalized even though villagers were nearby.**
Possible causes:
- You are in **Creative** or **Spectator** mode (`CorpseLootingHandler.begin` / `LootingPolicy` exempt both).
- You are the recorded **`Owner`** of that companion corpse (`!player.getUUID().equals(data.owner())` in `CorpseLootingHandler.begin` lets owners reclaim their recruit/worker/companion's gear without a theft report).
- You already took an item from that same corpse earlier (each player is penalized at most once per corpse).
- Nearby villagers were sleeping, dead, hidden proxies, or outlaws, or their view was blocked while `requireLineOfSightForWitnesses = true`.

## Staff of Life revival

**"This corpse has already been revived." or "<Name> is already alive in the world."**
MCA: Corpses blocks revival if the corpse's `Revived` flag is set, an entity with that villager's UUID is already alive in the dimension, or MCA's `FamilyTree` says the villager is not deceased (for example, someone already revived them at a village tombstone).

**"Zombie villager corpses cannot be revived with the Staff of Life."**
By default `allowRevivingZombieCorpses = false`. Change it to `true` in `mcacorpses-server.toml` if you want players to revive MCA zombie villagers directly from corpses.

**"Skeletal corpses are too decayed to be revived."**
Your server has `allowRevivingSkeletonCorpses = false` (default is `true`). Either revive corpses before `villagerSkeletonTime` elapses or set `allowRevivingSkeletonCorpses = true`.

**Where did the extra items go when I revived a villager?**
When `restoreRemainingCorpseItems = true`, Townstead-assigned armor goes back onto empty armor slots and remaining items fill the villager's personal inventory. If the villager's inventory is already full, overflow items drop safely at their feet.

## Timers & cleanup

**Why aren't my villager corpses despawning or turning into skeletons?**
Check `villagerSkeletonTime`, `villagerEmptyDespawnTime`, and `villagerForceDespawnTime` in `mcacorpses-server.toml`. Setting any of them to `0` disables that timer completely (`-1` inherits `corpse-server.toml`).

**How do I clean up stray empty villager corpses without touching player graves?**
Use `/mcacorpses clear` (defaults to 32-block radius, empty MCA corpses only) or `/mcacorpses clear <radius> true` to remove all MCA villager corpses in range. Player corpses are never targeted.

## Reporting a problem

When reporting an issue or crash, please include:

1. Output of `/mcacorpses status` (and `/mcacorpses inspect` next to an affected corpse, if relevant).
2. Exact versions of Minecraft, Forge, MCA Reborn, Corpse, MCA: Corpses, and any installed optional mods (`mcamobcompat`, `townstead`, `mcareputation`, `mcacrime`, `recruits`, `workers`, `guardvillagers`, `curios`).
3. Relevant excerpts from `logs/latest.log` and `logs/debug.log` (set `debugLogging = true` in `config/mcacorpses-common.toml` when reproducing).
4. Any modified values in `mcacorpses-common.toml`, `mcacorpses-server.toml`, `mcacorpses-client.toml`, and `corpse-server.toml`.
