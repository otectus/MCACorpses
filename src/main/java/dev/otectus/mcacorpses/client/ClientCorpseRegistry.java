package dev.otectus.mcacorpses.client;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.mca.McaBinding;
import dev.otectus.mcacorpses.corpse.SnapshotSanitizer;
import dev.otectus.mcacorpses.integration.mobcompat.MobCompatBridge;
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
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Client-side snapshots and idle-expiring detached render views keyed by {@code CorpseEntity} runtime ID.
 * Views are never added to the client world, never ticked, and carry exact synced appearance + Townstead layers.
 */
@Mod.EventBusSubscriber(modid = McaCorpses.MOD_ID, value = Dist.CLIENT)
public final class ClientCorpseRegistry {

    private static final long IDLE_EXPIRE_TICKS = 600L;

    public static final class VisualEntry {
        final String entityType;
        final String villagerName;
        final String roleOutfit;
        final CompoundTag snapshotNbt;
        LivingEntity dummy;
        LivingEntity nativeDummy;
        boolean nativeAppearance;
        ClientLevel level;
        boolean renderRoleOutfitsApplied;
        long lastUsedTick;

        VisualEntry(String entityType, String villagerName, String roleOutfit, CompoundTag snapshotNbt) {
            this.entityType = entityType;
            this.villagerName = villagerName;
            this.roleOutfit = roleOutfit;
            this.lastUsedTick = clock;
            this.snapshotNbt = snapshotNbt == null ? new CompoundTag() : snapshotNbt.copy();
        }
    }

    private static final Map<Integer, VisualEntry> ENTRIES = new LinkedHashMap<>(64, 0.75F, true);
    private static final Set<Integer> FAILED_VIEWS = new HashSet<>();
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
        FAILED_VIEWS.remove(entityId);
    }

    static VisualEntry getOrCreateView(Entity corpse) {
        if (corpse == null || !(corpse.level() instanceof ClientLevel level)) {
            return null;
        }
        VisualEntry entry = ENTRIES.get(corpse.getId());
        if (entry == null || entry.snapshotNbt.isEmpty() || FAILED_VIEWS.contains(corpse.getId())) {
            return null;
        }
        entry.lastUsedTick = clock;

        CompoundTag nativeNbt = entry.snapshotNbt.getCompound(SnapshotSanitizer.NATIVE_VIEW);
        ResourceLocation nativeType = ResourceLocation.tryParse(nativeNbt.getString("id"));
        boolean useNative = nativeType != null && !nativeNbt.isEmpty()
                && (!entry.snapshotNbt.getBoolean(SnapshotSanitizer.USE_MCA_VIEW)
                        || MobCompatBridge.usesNativeClientAppearance(nativeType));
        boolean applyOutfit = !useNative && entry.roleOutfit != null && !entry.roleOutfit.isBlank()
                && ConfigAccess.bool(McaCorpsesConfig.CLIENT.renderRoleOutfits, true)
                && MobCompatBridge.showsRoleOutfits();

        if (entry.dummy == null || entry.level != level || entry.nativeAppearance != useNative
                || entry.renderRoleOutfitsApplied != applyOutfit) {
            entry.nativeDummy = nativeNbt.isEmpty() ? null : createDummy(level, nativeType, nativeNbt, null);
            entry.dummy = useNative ? entry.nativeDummy
                    : createDummy(level, ResourceLocation.tryParse(entry.entityType), entry.snapshotNbt,
                            applyOutfit ? entry.roleOutfit : null);
            if (entry.dummy == null) {
                entry.dummy = entry.nativeDummy;
            }
            if (entry.dummy == null) {
                FAILED_VIEWS.add(corpse.getId());
                return null;
            }
            entry.level = level;
            entry.nativeAppearance = useNative;
            entry.renderRoleOutfitsApplied = applyOutfit;
        }
        return entry;
    }

    public static void markFailedView(Entity corpse, Throwable failure) {
        if (FAILED_VIEWS.add(corpse.getId())) {
            McaCorpses.LOGGER.warn("Failed to render MCA corpse {}; falling back to the default renderer.",
                    corpse.getUUID(), failure);
        }
    }

    static LivingEntity createDummy(ClientLevel level, ResourceLocation id, CompoundTag snapshot, String outfit) {
        try {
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
            CompoundTag nbt = snapshot.copy();
            nbt.remove(SnapshotSanitizer.NATIVE_VIEW);
            nbt.remove(SnapshotSanitizer.COSMETIC_EQUIPMENT);
            nbt.putUUID("UUID", UUID.randomUUID());
            dummy.load(nbt);
            dummy.setInvisible(false);
            if (dummy instanceof net.minecraft.world.entity.Mob mob) {
                mob.setNoAi(true);
            }
            dummy.hurtTime = 0;
            dummy.deathTime = 0;
            dummy.setCustomNameVisible(false);
            if (outfit != null) {
                McaBinding.setClothes(dummy, outfit);
            }
            dummy.refreshDimensions();
            return dummy;
        } catch (Throwable t) {
            McaCorpses.LOGGER.warn("Failed to instantiate MCA corpse preview for {}", id, t);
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
        for (VisualEntry entry : ENTRIES.values()) {
            if (clock - entry.lastUsedTick > IDLE_EXPIRE_TICKS) {
                entry.dummy = null;
                entry.nativeDummy = null;
                entry.level = null;
            }
        }
        ENTRIES.entrySet().removeIf(entry -> clock - entry.getValue().lastUsedTick > IDLE_EXPIRE_TICKS
                && (current == null || current.getEntity(entry.getKey()) == null));
        FAILED_VIEWS.retainAll(ENTRIES.keySet());
    }

    @SubscribeEvent
    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            ENTRIES.remove(event.getEntity().getId());
            FAILED_VIEWS.remove(event.getEntity().getId());
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            ENTRIES.clear();
            FAILED_VIEWS.clear();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ENTRIES.clear();
        FAILED_VIEWS.clear();
    }
}
