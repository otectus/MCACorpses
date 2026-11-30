package dev.otectus.mcacorpses.event;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.CorpsePolicy;
import dev.otectus.mcacorpses.corpse.InventoryClassifier;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.corpse.McaCorpseSpawner;
import dev.otectus.mcacorpses.corpse.SnapshotSanitizer;
import dev.otectus.mcacorpses.corpse.VillagerKind;
import dev.otectus.mcacorpses.integration.curios.CuriosCompat;
import dev.otectus.mcacorpses.integration.guardvillagers.GuardVillagersCompat;
import dev.otectus.mcacorpses.integration.mobcompat.MobCompatBridge;
import dev.otectus.mcacorpses.integration.recruits.RecruitsCompat;
import dev.otectus.mcacorpses.integration.townstead.TownsteadCompat;
import dev.otectus.mcacorpses.mca.McaBinding;
import dev.otectus.mcacorpses.mca.McaEntities;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingConversionEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Coordinates MCA villager, MCA zombie villager, and MobCompat-bridged character deaths into unified
 * Corpse mod entities without item duplication or ground drops.
 */
@Mod.EventBusSubscriber(modid = McaCorpses.MOD_ID)
public final class VillagerCorpseDeathHandler {

    private record PendingCorpse(
            ServerLevel level,
            LivingEntity victim,
            Vec3 pos,
            float yRot,
            VillagerKind kind,
            McaCorpseData data,
            Map<EquipmentSlot, ItemStack> equipment,
            Set<EquipmentSlot> protectedSlots,
            boolean villagerWearsArmor,
            List<ItemStack> primaryInventory) {
    }

    private static final Map<UUID, PendingCorpse> PENDING = new ConcurrentHashMap<>();
    private static final Set<UUID> HANDLED_RECRUITS = ConcurrentHashMap.newKeySet();

    private VillagerCorpseDeathHandler() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.isCanceled()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !(victim.level() instanceof ServerLevel level)) {
            return;
        }
        // Hidden MobCompat proxies NEVER spawn a standalone corpse; death is handled on the visible actor.
        if (MobCompatBridge.isHiddenProxy(victim)) {
            return;
        }

        VillagerKind kind;
        LivingEntity appearanceSource;
        UUID canonicalUuid;
        boolean hostile;
        String roleOutfit = null;
        Optional<MobCompatBridge.BridgedDeathContext> bridgedOpt = Optional.empty();

        if (McaEntities.isMcaLivingVillager(victim)) {
            kind = VillagerKind.VILLAGER;
            appearanceSource = victim;
            canonicalUuid = victim.getUUID();
            hostile = McaEntities.isOutlaw(victim);
        } else if (McaEntities.isMcaZombieVillager(victim)) {
            kind = VillagerKind.ZOMBIE_VILLAGER;
            appearanceSource = victim;
            canonicalUuid = victim.getUUID();
            hostile = true;
        } else {
            bridgedOpt = MobCompatBridge.resolveActorDeath(victim);
            if (bridgedOpt.isEmpty()) {
                return;
            }
            MobCompatBridge.BridgedDeathContext ctx = bridgedOpt.get();
            kind = ctx.kind();
            appearanceSource = ctx.proxyVillager();
            canonicalUuid = ctx.canonicalCharacterUuid();
            hostile = ctx.hostile() || McaEntities.isOutlaw(ctx.proxyVillager());
            roleOutfit = ctx.roleOutfit();
        }

        if (!CorpsePolicy.shouldHandle(kind)) {
            return;
        }

        // Capture visual & revival NBT immediately before proxy unlinks or entity data mutates.
        CompoundTag rawNbt = new CompoundTag();
        appearanceSource.saveWithoutId(rawNbt);
        String entityTypeId = EntityType.getKey(appearanceSource.getType()).toString();
        rawNbt.putString("id", entityTypeId);
        CompoundTag snapshotNbt = SnapshotSanitizer.sanitizeForClientRender(rawNbt);
        CompoundTag revivalNbt = SnapshotSanitizer.sanitizeForRevival(rawNbt);

        String villagerName = appearanceSource.hasCustomName() && appearanceSource.getCustomName() != null
                ? appearanceSource.getCustomName().getString()
                : appearanceSource.getName().getString();
        if (villagerName.isBlank() && victim.hasCustomName() && victim.getCustomName() != null) {
            villagerName = victim.getCustomName().getString();
        }

        Optional<McaBinding.VillageRef> villageRef = McaBinding.homeVillage(appearanceSource);
        OptionalInt villageId = villageRef.isPresent()
                ? OptionalInt.of(villageRef.get().id())
                : OptionalInt.empty();
        String villageName = villageRef.map(McaBinding.VillageRef::name).orElse(null);

        McaCorpseData data = new McaCorpseData(
                entityTypeId,
                canonicalUuid,
                villagerName,
                kind,
                hostile,
                roleOutfit,
                villageId,
                villageName,
                snapshotNbt,
                revivalNbt);

        PreDeathCaptureHandler.PreDeathSnapshot preDeath = PreDeathCaptureHandler.consume(victim.getUUID());
        Map<EquipmentSlot, ItemStack> equipment = preDeath != null
                ? preDeath.equipment()
                : snapshotCurrentEquipment(victim);
        Set<EquipmentSlot> protectedSlots = preDeath != null
                ? preDeath.protectedSlots()
                : TownsteadCompat.assignedArmorSlots(victim);

        boolean wearsArmor = kind == VillagerKind.VILLAGER && McaBinding.wearsArmor(victim);

        List<ItemStack> primaryInventory = drainPrimaryInventories(victim, kind, bridgedOpt.orElse(null));

        PENDING.put(victim.getUUID(), new PendingCorpse(
                level,
                victim,
                victim.position(),
                victim.getYRot(),
                kind,
                data,
                equipment,
                protectedSlots,
                wearsArmor,
                primaryInventory));

        if (kind == VillagerKind.BRIDGED_RECRUIT || RecruitsCompat.isRecruitInventoryEntity(victim)) {
            HANDLED_RECRUITS.add(victim.getUUID());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingConversion(LivingConversionEvent.Post event) {
        UUID id = event.getEntity().getUUID();
        PENDING.remove(id);
        HANDLED_RECRUITS.remove(id);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide) {
            return;
        }
        PendingCorpse pending = PENDING.remove(entity.getUUID());
        if (pending == null) {
            return;
        }

        List<ItemStack> extraDrops = new ArrayList<>();
        if (ConfigAccess.bool(McaCorpsesConfig.SERVER.captureLivingDrops, true) && !event.isCanceled()) {
            for (ItemEntity itemEntity : event.getDrops()) {
                if (itemEntity != null && !itemEntity.getItem().isEmpty()) {
                    extraDrops.add(itemEntity.getItem().copy());
                }
            }
            event.getDrops().clear();
            event.setCanceled(true);
        }
        extraDrops.addAll(CuriosCompat.drainRemainingCurios(entity));

        finalizeAndSpawn(pending, extraDrops);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!PENDING.isEmpty()) {
            for (PendingCorpse pending : List.copyOf(PENDING.values())) {
                if (!pending.victim().isRemoved() || pending.victim().isDeadOrDying()) {
                    List<ItemStack> extras = CuriosCompat.drainRemainingCurios(pending.victim());
                    finalizeAndSpawn(pending, extras);
                }
            }
            PENDING.clear();
        }
        if (!HANDLED_RECRUITS.isEmpty()) {
            HANDLED_RECRUITS.clear();
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        PENDING.clear();
        HANDLED_RECRUITS.clear();
    }

    public static boolean consumeHandledRecruit(UUID entityUuid) {
        return entityUuid != null && HANDLED_RECRUITS.remove(entityUuid);
    }

    private static void finalizeAndSpawn(PendingCorpse pending, List<ItemStack> extraDrops) {
        boolean includeUnowned = ConfigAccess.bool(McaCorpsesConfig.SERVER.dropUnownedGuardEquipment, false);
        InventoryClassifier.CorpseInventoryLayout layout = InventoryClassifier.classify(
                pending.kind(),
                pending.equipment(),
                pending.primaryInventory(),
                extraDrops,
                pending.protectedSlots(),
                pending.villagerWearsArmor(),
                includeUnowned);

        if (!CorpsePolicy.shouldSpawn(layout.isEmpty())) {
            McaCorpses.debug("Skipping empty MCA corpse for {} ({}).",
                    pending.data().villagerName(), pending.data().villagerUuid());
            return;
        }

        McaCorpseSpawner.spawn(
                pending.level(),
                pending.pos(),
                pending.yRot(),
                pending.data(),
                layout);
    }

    private static Map<EquipmentSlot, ItemStack> snapshotCurrentEquipment(LivingEntity entity) {
        EnumMap<EquipmentSlot, ItemStack> eq = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            eq.put(slot, stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
        }
        return eq;
    }

    private static List<ItemStack> drainPrimaryInventories(
            LivingEntity victim,
            VillagerKind kind,
            MobCompatBridge.BridgedDeathContext bridged) {
        List<ItemStack> items = new ArrayList<>();
        if (kind == VillagerKind.VILLAGER && victim instanceof InventoryCarrier carrier) {
            drainContainer(carrier.getInventory(), items);
        } else if (kind == VillagerKind.ZOMBIE_VILLAGER) {
            drainContainer(McaBinding.zombieInventory(victim), items);
        } else if (bridged != null) {
            if (victim instanceof InventoryCarrier carrier) {
                drainContainer(carrier.getInventory(), items);
            }
            items.addAll(RecruitsCompat.drainInventory(victim));
            items.addAll(GuardVillagersCompat.drainInventory(victim));

            if (ConfigAccess.bool(McaCorpsesConfig.SERVER.mergeEnlistedCivilianInventory, true)
                    && bridged.proxyVillager() instanceof InventoryCarrier proxyCarrier) {
                drainContainer(proxyCarrier.getInventory(), items);
            }
        }
        return items;
    }

    private static void drainContainer(Container container, List<ItemStack> out) {
        if (container == null) {
            return;
        }
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) {
                out.add(stack.copy());
                container.setItem(i, ItemStack.EMPTY);
            }
        }
        container.setChanged();
    }
}
