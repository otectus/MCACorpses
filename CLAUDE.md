# MCA: Corpses - Forge 1.20.1 Mod

## Quick Reference
- **Mod ID**: `mcacorpses`
- **Package**: `dev.otectus.mcacorpses`
- **MC / Forge / Java**: MC `1.20.1`, Forge `47.4.29` (`[47,)`), Java 17, official mappings
- **Mandatory Dependencies**: `mca` `[7.6,8)`, `corpse` `[1.20.1-1.0.0,)`
- **License**: `GPL-3.0-only`

## Architecture Rules (Family Compatibility)
- **Zero static imports** of MCA Reborn, Corpse, or any optional mod anywhere in `src/main/java`.
  Enforced by both `NoOptionalModStaticLinkTest` and Gradle `checkJarContents`.
- Reflective access is isolated to single allowlisted bridge classes:
  `mca/McaBinding`, `corpse/CorpseBinding`, `integration/mobcompat/MobCompatBridge`,
  `integration/recruits/RecruitsCompat`, `integration/guardvillagers/GuardVillagersCompat`,
  `integration/townstead/TownsteadCompat`, `integration/curios/CuriosCompat`,
  `integration/crime/CrimeBridge`, and `integration/reputation/ReputationBridge`.
- Optional Mixin hooks live exclusively in `hook/mixin/` (`@Pseudo`, `remap = false`, `require = 0`,
  no refmap), gated and counted by `hook/HookPlugin` -> `hook/Hooks`:
  - `CorpseRendererHook` -> `de.maxhenkel.corpse.entities.CorpseRenderer#render`
  - `CorpseTransferHook` -> `de.maxhenkel.corpse.net.MessageTransferItems#executeServerSide`
  - `RecruitsCorpseHook` -> `com.talhanation.recruits.compat.corpse.RecruitCorpseSpawner#spawnCorpse`
- Core hooks run after `ForgeHooks#onLivingDrops` and bracket `AbstractContainerMenu#clicked` on Forge.
- `McaBinding` probes all 4 MCA package roots and is validated by `McaBindingProbeTest` across
  `7.6.20`, `7.6.26`, `7.7.0-beta.2`, `7.7.1-alpha.2`, `7.7.1-beta.1`, `7.7.1-beta.2`, `7.7.1-beta.5`.
- `CorpseBinding` is validated by `CorpseBindingProbeTest` against `corpse-forge-1.20.1-1.0.23`.

## NeoForge 1.21.1 Porting Notes
- Pure policy/data classes (`VillagerKind`, `CorpseTimerPolicy`, `CorpsePolicy`, `LootingPolicy`,
  `InventoryClassifier`, `SnapshotSanitizer`) avoid Forge-specific APIs where possible.
- `McaCorpses.location(ns, path)` / `McaCorpses.id(path)` isolate `ResourceLocation` construction.
- When porting to 1.21.1, replace `ItemStack.getTag()` hashing in `CorpseLootingHandler` with
  `ItemStack.hashItemAndComponents(stack)` and `ResourceLocation.fromNamespaceAndPath`.
