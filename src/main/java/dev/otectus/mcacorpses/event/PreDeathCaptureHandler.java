package dev.otectus.mcacorpses.event;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.integration.mobcompat.MobCompatBridge;
import dev.otectus.mcacorpses.integration.townstead.TownsteadCompat;
import dev.otectus.mcacorpses.mca.McaEntities;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Captures equipment slots and Townstead {@code AssignedArmor} BEFORE {@code VillagerEntityMCA.die()}
 * wipes all {@code EquipmentSlot}s prior to {@code super.die()} / {@code LivingDeathEvent}.
 */
@Mod.EventBusSubscriber(modid = McaCorpses.MOD_ID)
public final class PreDeathCaptureHandler {

    public record PreDeathSnapshot(
            Map<EquipmentSlot, ItemStack> equipment,
            Set<EquipmentSlot> protectedSlots,
            long capturedTick) {
    }

    private static final Map<UUID, PreDeathSnapshot> SNAPSHOTS = new ConcurrentHashMap<>();

    private PreDeathCaptureHandler() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.isCanceled()) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || event.getAmount() <= 0.0F) {
            return;
        }
        if (entity.getHealth() - event.getAmount() <= 0.0F) {
            captureIfEligible(entity);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled()) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || event.getAmount() <= 0.0F) {
            return;
        }
        if (entity.getHealth() - event.getAmount() <= 0.0F && !SNAPSHOTS.containsKey(entity.getUUID())) {
            captureIfEligible(entity);
        }
    }

    private static void captureIfEligible(LivingEntity entity) {
        if (MobCompatBridge.isHiddenProxy(entity)) {
            return;
        }
        boolean eligible = McaEntities.isMcaVillagerOrZombie(entity)
                || MobCompatBridge.resolveActorDeath(entity).isPresent();
        if (!eligible) {
            return;
        }
        EnumMap<EquipmentSlot, ItemStack> eq = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = entity.getItemBySlot(slot);
            eq.put(slot, stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
        }
        Set<EquipmentSlot> protectedSlots = TownsteadCompat.assignedArmorSlots(entity);
        SNAPSHOTS.put(entity.getUUID(), new PreDeathSnapshot(eq, protectedSlots, entity.level().getGameTime()));
    }

    public static PreDeathSnapshot consume(UUID entityUuid) {
        return entityUuid == null ? null : SNAPSHOTS.remove(entityUuid);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !SNAPSHOTS.isEmpty()) {
            SNAPSHOTS.clear();
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SNAPSHOTS.clear();
    }
}
