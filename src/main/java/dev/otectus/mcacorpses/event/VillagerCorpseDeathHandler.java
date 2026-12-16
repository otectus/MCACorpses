package dev.otectus.mcacorpses.event;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.corpse.CorpsePolicy;
import dev.otectus.mcacorpses.corpse.InventoryClassifier;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.corpse.McaCorpseSpawner;
import dev.otectus.mcacorpses.corpse.SnapshotSanitizer;
import dev.otectus.mcacorpses.corpse.VillagerKind;
import dev.otectus.mcacorpses.integration.crime.CrimeBridge;
import dev.otectus.mcacorpses.integration.curios.CuriosCompat;
import dev.otectus.mcacorpses.integration.mobcompat.MobCompatBridge;
import dev.otectus.mcacorpses.integration.townstead.TownsteadCompat;
import dev.otectus.mcacorpses.mca.McaBinding;
import dev.otectus.mcacorpses.mca.McaEntities;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingConversionEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = McaCorpses.MOD_ID)
public final class VillagerCorpseDeathHandler {

    private record DropCapture(LivingEntity source, List<ItemEntity> items, boolean late) {
    }

    private static final class PendingCorpse {
        final LivingDeathEvent death;
        final ServerLevel level;
        final Vec3 position;
        final float yaw;
        final McaCorpseData data;
        final Map<EquipmentSlot, ItemStack> equipment;
        final Map<EquipmentSlot, ItemStack> nativeEquipment;
        final Set<EquipmentSlot> protectedSlots;
        final boolean wearsArmor;
        final boolean captureForgeDrops;
        final boolean spawnEmpty;
        final List<DropCapture> captures = new ArrayList<>();
        final Set<ItemStack> worldDropStacks = Collections.newSetFromMap(new IdentityHashMap<>());
        final List<ItemStack> legacyCurios = new ArrayList<>();
        boolean confirmed;

        PendingCorpse(LivingDeathEvent death, ServerLevel level, McaCorpseData data,
                      Map<EquipmentSlot, ItemStack> equipment, Set<EquipmentSlot> protectedSlots) {
            this.death = death;
            this.level = level;
            this.position = death.getEntity().position();
            this.yaw = death.getEntity().getYRot();
            this.data = data;
            this.equipment = equipment;
            this.nativeEquipment = data.kind().isBridged() ? currentEquipment(death.getEntity(), false) : Map.of();
            this.protectedSlots = protectedSlots;
            this.wearsArmor = data.kind() == VillagerKind.VILLAGER && McaBinding.wearsArmor(death.getEntity());
            this.captureForgeDrops = ConfigAccess.bool(McaCorpsesConfig.SERVER.captureLivingDrops, true);
            this.spawnEmpty = ConfigAccess.bool(McaCorpsesConfig.SERVER.spawnEmptyCorpses, true);
        }
    }

    // Accessed on the server game thread. Both UUIDs resolve to the same pending corpse.
    private static final Map<UUID, PendingCorpse> ACTORS = new HashMap<>();
    private static final Map<UUID, PendingCorpse> IDENTITIES = new HashMap<>();

    private VillagerCorpseDeathHandler() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || MobCompatBridge.isHiddenProxy(victim)
                || ACTORS.containsKey(victim.getUUID())) {
            return;
        }

        MobCompatBridge.BridgedDeathContext bridged = null;
        VillagerKind kind;
        if (McaEntities.isMcaLivingVillager(victim)) {
            kind = VillagerKind.VILLAGER;
        } else if (McaEntities.isMcaZombieVillager(victim)) {
            kind = VillagerKind.ZOMBIE_VILLAGER;
        } else {
            bridged = MobCompatBridge.resolveActorDeath(victim).orElse(null);
            if (bridged == null) {
                return;
            }
            kind = bridged.kind();
        }
        if (!CorpsePolicy.shouldHandle(kind)) {
            return;
        }

        LivingEntity identity = bridged == null ? victim : bridged.proxyVillager();
        LivingEntity profile = identity == null ? victim : identity;
        CompoundTag raw = saveAppearance(profile);
        CompoundTag snapshot = SnapshotSanitizer.sanitizeForClientRender(raw);
        CompoundTag revival = identity == null ? new CompoundTag() : SnapshotSanitizer.sanitizeForRevival(raw);
        Optional<McaBinding.VillageRef> home = identity == null ? Optional.empty() : McaBinding.homeVillage(identity);
        UUID character = bridged == null ? victim.getUUID() : bridged.canonicalCharacterUuid();
        if (bridged != null) {
            snapshot.put(SnapshotSanitizer.NATIVE_VIEW, SnapshotSanitizer.sanitizeNativeView(
                    profile == victim ? raw : saveAppearance(victim)));
            snapshot.putBoolean(SnapshotSanitizer.USE_MCA_VIEW, bridged.mcaAppearance());
            snapshot.putUUID(SnapshotSanitizer.CHARACTER, character);
            snapshot.putBoolean(SnapshotSanitizer.ROLE_OUTFITS, bridged.roleOutfits());
        }
        McaCorpseData data = new McaCorpseData(
                raw.getString("id"), character,
                bridged != null && !bridged.mcaAppearance() && victim.hasCustomName()
                        ? victim.getName().getString() : profile.getName().getString(), kind,
                kind.isHostileByKind() || identity != null && McaEntities.isOutlaw(identity)
                        || bridged != null && bridged.hostile(),
                bridged == null ? null : bridged.roleOutfit(),
                home.isPresent() ? OptionalInt.of(home.get().id()) : OptionalInt.empty(),
                home.map(McaBinding.VillageRef::name).orElse(null), snapshot, revival);
        if (bridged != null) {
            data.setOwner(bridged.owner());
        }

        PreDeathCaptureHandler.PreDeathSnapshot preDeath = PreDeathCaptureHandler.consume(victim.getUUID());
        Map<EquipmentSlot, ItemStack> equipment = preDeath == null || bridged != null
                ? currentEquipment(victim, true) : preDeath.equipment();
        Set<EquipmentSlot> protectedSlots = preDeath == null
                ? TownsteadCompat.assignedArmorSlots(victim) : preDeath.protectedSlots();
        PendingCorpse pending = new PendingCorpse(event, level, data, equipment, protectedSlots);
        ACTORS.put(victim.getUUID(), pending);
        if (bridged != null && identity != null
                && ConfigAccess.bool(McaCorpsesConfig.SERVER.mergeEnlistedCivilianInventory, true)) {
            IDENTITIES.put(identity.getUUID(), pending);
        }
    }

    /** Called after the entire Forge event bus returns, including later LOWEST listeners. */
    public static void afterLivingDrops(LivingEntity entity, Collection<ItemEntity> drops, boolean canceled) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        PendingCorpse pending = ACTORS.get(entity.getUUID());
        boolean actor = pending != null;
        if (!actor) {
            pending = IDENTITIES.get(entity.getUUID());
            // Mob Compat cancels generated identities' loot and lets enlisted civilians drop their own.
            if (pending == null || !pending.confirmed || canceled) {
                return;
            }
        }
        if (level != pending.level || pending.death.isCanceled()
                || actor && pending.death.getEntity() != entity) {
            return;
        }
        if (actor) {
            if (pending.confirmed) {
                return;
            }
            pending.confirmed = true;
        }
        if (!canceled) {
            if (pending.captureForgeDrops) {
                pending.captures.add(new DropCapture(entity, new ArrayList<>(drops), false));
                drops.clear();
            } else {
                for (ItemEntity drop : drops) {
                    if (drop != null) {
                        pending.worldDropStacks.add(drop.getItem());
                    }
                }
            }
        }
        if (CrimeBridge.isInstalled() && McaEntities.isMcaLivingVillager(entity)
                && !pending.data.revivalNbt().isEmpty()) {
            // Crime debits the offer stock when it becomes loot. Revival must use that state.
            Tag offers = entity.saveWithoutId(new CompoundTag()).get("Offers");
            pending.data.revivalNbt().remove("Offers");
            if (offers != null) {
                pending.data.revivalNbt().put("Offers", offers);
            }
        }

        // MCA drops its carried inventory through spawnAtLocation after super.die(). Recruits
        // and other native actors can do the same. Limit capture to this death and release it on settlement.
        if (entity.captureDrops() == null) {
            List<ItemEntity> late = new ArrayList<>();
            entity.captureDrops(late);
            pending.captures.add(new DropCapture(entity, late, true));
        }
        if (actor && !canceled && !pending.data.kind().isBridged() && !CrimeBridge.isInstalled()) {
            pending.legacyCurios.addAll(CuriosCompat.drainRemainingCurios(entity));
        }
    }

    @SubscribeEvent
    public static void onLivingConversion(LivingConversionEvent.Post event) {
        PendingCorpse pending = ACTORS.get(event.getEntity().getUUID());
        if (pending != null && !pending.confirmed) {
            ACTORS.remove(event.getEntity().getUUID());
            IDENTITIES.values().removeIf(value -> value == pending);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        // Mob Compat relays confirmed actor deaths at END, regardless of mod registration order.
        if (event.phase == TickEvent.Phase.START) {
            flush(event.getServer(), true);
        } else {
            flush(event.getServer(), false);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        flush(event.getServer(), true);
    }

    public static boolean isCollectingRecruitDrops(UUID id) {
        PendingCorpse pending = ACTORS.get(id);
        return pending != null && pending.confirmed && pending.data.kind().isBridged()
                && pending.captures.stream().anyMatch(capture -> capture.late()
                        && capture.source() == pending.death.getEntity());
    }

    /** Recruits can build a native corpse even when the gamerule disables its loose inventory drops. */
    public static boolean captureRecruitCorpse(Entity recruit, Entity nativeCorpse) {
        if (!isCollectingRecruitDrops(recruit.getUUID())) {
            return false;
        }
        Object death = CorpseBinding.getDeath(nativeCorpse);
        if (death == null) {
            return false;
        }
        PendingCorpse pending = ACTORS.get(recruit.getUUID());
        List<ItemEntity> items = new ArrayList<>();
        for (String section : List.of("main", "armor", "offhand", "additional")) {
            for (ItemStack stack : CorpseBinding.deathList(death, section)) {
                if (!stack.isEmpty()) {
                    ItemEntity item = new ItemEntity(pending.level, pending.position.x, pending.position.y,
                            pending.position.z, stack.copy());
                    item.setDefaultPickUpDelay();
                    items.add(item);
                }
            }
        }
        pending.captures.add(new DropCapture(pending.death.getEntity(), items, true));
        return true;
    }

    private static void flush(MinecraftServer server, boolean includeBridged) {
        if (ACTORS.isEmpty()) {
            return;
        }
        List<PendingCorpse> ready = new ArrayList<>();
        ACTORS.values().removeIf(pending -> {
            if (pending.level.getServer() != server || !includeBridged && pending.data.kind().isBridged()) {
                return false;
            }
            ready.add(pending);
            return true;
        });
        if (!IDENTITIES.isEmpty()) {
            IDENTITIES.values().removeIf(pending -> pending.level.getServer() == server && includeBridged);
        }
        for (PendingCorpse pending : ready) {
            if (pending.confirmed) {
                finish(pending);
            }
        }
    }

    private static void finish(PendingCorpse pending) {
        List<ItemStack> carried = new ArrayList<>();
        List<ItemStack> drops = new ArrayList<>(pending.legacyCurios);
        List<ItemEntity> originals = new ArrayList<>();
        Set<ItemEntity> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<ItemStack> earlierStacks = pending.worldDropStacks;
        Set<ItemStack> nativeDrops = Collections.newSetFromMap(new IdentityHashMap<>());
        // A native die() override can emit the same stack object after Forge already captured it.
        // Equality is insufficient here: two independent identical possessions are both legitimate.
        for (DropCapture capture : pending.captures) {
            if (capture.late() && capture.source().captureDrops() == capture.items()) {
                capture.source().captureDrops(null);
            }
            for (ItemEntity item : capture.items()) {
                if (item == null || item.getItem().isEmpty() || !seen.add(item)
                        || capture.late() && earlierStacks.contains(item.getItem())) {
                    continue;
                }
                if (!capture.late()) {
                    earlierStacks.add(item.getItem());
                }
                originals.add(item);
                if (capture.source() == pending.death.getEntity()) {
                    nativeDrops.add(item.getItem());
                }
                (capture.late() ? carried : drops).add(item.getItem());
            }
        }

        boolean strict = pending.data.kind().isBridged() || CrimeBridge.isInstalled();
        Map<EquipmentSlot, ItemStack> equipment = new EnumMap<>(pending.equipment);
        // Native loot may change the damage value before emitting the original stack.
        pending.nativeEquipment.forEach((slot, stack) -> {
            if (nativeDrops.contains(stack)) {
                equipment.put(slot, stack);
            }
        });
        InventoryClassifier.CorpseInventoryLayout layout = strict
                ? InventoryClassifier.classifyDrops(equipment, carried, drops)
                : InventoryClassifier.classify(pending.data.kind(), pending.equipment, carried, drops,
                        pending.protectedSlots, pending.wearsArmor,
                        ConfigAccess.bool(McaCorpsesConfig.SERVER.dropUnownedGuardEquipment, false));

        if (pending.data.kind().isBridged()) {
            CompoundTag cosmetic = new CompoundTag();
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack stack = pending.equipment.get(slot);
                if (!stack.isEmpty() && layout.equipment().get(slot.ordinal()).isEmpty()) {
                    cosmetic.put(slot.getName(), stack.save(new CompoundTag()));
                }
            }
            pending.data.snapshotNbt().put(SnapshotSanitizer.COSMETIC_EQUIPMENT, cosmetic);
        }
        if (!CorpsePolicy.shouldSpawn(layout.isEmpty(), pending.spawnEmpty)) {
            return;
        }
        Entity corpse = McaCorpseSpawner.spawn(pending.level, pending.position, pending.yaw, pending.data, layout);
        if (corpse == null) {
            originals.forEach(pending.level::addFreshEntity);
            for (ItemStack stack : pending.legacyCurios) {
                pending.level.addFreshEntity(new ItemEntity(pending.level, pending.position.x,
                        pending.position.y, pending.position.z, stack));
            }
        }
    }

    private static CompoundTag saveAppearance(LivingEntity entity) {
        CompoundTag raw = new CompoundTag();
        entity.saveWithoutId(raw);
        raw.putString("id", EntityType.getKey(entity.getType()).toString());
        return raw;
    }

    private static Map<EquipmentSlot, ItemStack> currentEquipment(LivingEntity entity, boolean copy) {
        Map<EquipmentSlot, ItemStack> equipment = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            equipment.put(slot, copy ? stack.copy() : stack);
        }
        return equipment;
    }
}
