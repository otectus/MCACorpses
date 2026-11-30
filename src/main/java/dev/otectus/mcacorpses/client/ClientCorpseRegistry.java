package dev.otectus.mcacorpses.client;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.mca.McaBinding;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Client-side bounded LRU cache of detached MCA villager views keyed by {@code CorpseEntity} runtime ID.
 * Views are never added to the client world, never ticked, and carry exact synced appearance + Townstead layers.
 */
@Mod.EventBusSubscriber(modid = McaCorpses.MOD_ID, value = Dist.CLIENT)
public final class ClientCorpseRegistry {

    private static final int MAX_ENTRIES = 256;
    private static final long IDLE_EXPIRE_TICKS = 600L;

    public static final class VisualEntry {
        final String entityType;
        final String villagerName;
        final String roleOutfit;
        final CompoundTag snapshotNbt;
        LivingEntity dummy;
        ClientLevel level;
        boolean renderRoleOutfitsApplied;
        long lastUsedTick;

        VisualEntry(String entityType, String villagerName, String roleOutfit, CompoundTag snapshotNbt) {
            this.entityType = entityType;
            this.villagerName = villagerName;
            this.roleOutfit = roleOutfit;
            this.snapshotNbt = snapshotNbt == null ? new CompoundTag() : snapshotNbt.copy();
        }
    }

    private static final Map<Integer, VisualEntry> ENTRIES = new LinkedHashMap<>(64, 0.75F, true);
    private static final Set<String> FAILED_TYPES = new HashSet<>();
    private static long clock;

    private ClientCorpseRegistry() {
    }

    public static void put(
            int entityId,
            String entityType,
            String villagerName,
            String roleOutfit,
            CompoundTag snapshotNbt) {
        ENTRIES.put(entityId, new VisualEntry(entityType, villagerName, roleOutfit, snapshotNbt));
        while (ENTRIES.size() > MAX_ENTRIES) {
            Iterator<Integer> it = ENTRIES.keySet().iterator();
            it.next();
            it.remove();
        }
    }

    public static LivingEntity getOrCreateView(Entity corpse) {
        if (corpse == null || !(corpse.level() instanceof ClientLevel level)) {
            return null;
        }
        VisualEntry entry = ENTRIES.get(corpse.getId());
        if (entry == null || FAILED_TYPES.contains(entry.entityType)) {
            return null;
        }
        entry.lastUsedTick = clock;

        boolean applyOutfit = entry.roleOutfit != null
                && !entry.roleOutfit.isBlank()
                && ConfigAccess.bool(McaCorpsesConfig.CLIENT.renderRoleOutfits, true);

        if (entry.dummy == null || entry.level != level || entry.renderRoleOutfitsApplied != applyOutfit) {
            LivingEntity created = createDummy(level, entry, applyOutfit);
            if (created == null) {
                FAILED_TYPES.add(entry.entityType);
                return null;
            }
            entry.dummy = created;
            entry.level = level;
            entry.renderRoleOutfitsApplied = applyOutfit;
        }
        return entry.dummy;
    }

    public static void markFailedType(Entity corpse, Throwable failure) {
        if (corpse == null) {
            return;
        }
        VisualEntry entry = ENTRIES.get(corpse.getId());
        if (entry != null && FAILED_TYPES.add(entry.entityType)) {
            McaCorpses.LOGGER.warn("Disabling MCA corpse renderer for {} after render error; falling back to default corpse.",
                    entry.entityType, failure);
        }
    }

    private static LivingEntity createDummy(ClientLevel level, VisualEntry entry, boolean applyOutfit) {
        try {
            ResourceLocation id = ResourceLocation.tryParse(entry.entityType);
            if (id == null) {
                return null;
            }
            var typeOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
            if (typeOpt.isEmpty()) {
                return null;
            }
            Entity raw = typeOpt.get().create(level);
            if (!(raw instanceof LivingEntity dummy)) {
                return null;
            }
            CompoundTag nbt = entry.snapshotNbt.copy();
            nbt.putUUID("UUID", UUID.randomUUID());
            dummy.load(nbt);
            dummy.setInvisible(false);
            if (dummy instanceof net.minecraft.world.entity.Mob mob) {
                mob.setNoAi(true);
            }
            dummy.hurtTime = 0;
            dummy.deathTime = 0;
            dummy.setCustomName(null);
            dummy.setCustomNameVisible(false);
            if (applyOutfit) {
                McaBinding.setClothes(dummy, entry.roleOutfit);
            }
            dummy.refreshDimensions();
            return dummy;
        } catch (Throwable t) {
            McaCorpses.LOGGER.warn("Failed to instantiate MCA corpse preview for {}", entry.entityType, t);
            return null;
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        clock++;
        if (clock % 40 != 0) {
            return;
        }
        ClientLevel current = Minecraft.getInstance().level;
        ENTRIES.values().removeIf(e ->
                (e.dummy != null && e.level != current) || (clock - e.lastUsedTick) > IDLE_EXPIRE_TICKS);
        if (clock % 1200 == 0) {
            FAILED_TYPES.clear();
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            ENTRIES.clear();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ENTRIES.clear();
        FAILED_TYPES.clear();
    }
}
