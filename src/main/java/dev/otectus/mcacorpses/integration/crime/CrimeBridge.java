package dev.otectus.mcacorpses.integration.crime;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import dev.otectus.mcacorpses.util.ModIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Optional bridge to MCA: Crime (`mcacrime`).
 * Reports looting a friendly villager corpse as {@code mcacrime:theft} via
 * {@code CrimeDetector#commitDirect}.
 */
public final class CrimeBridge {

    private static final String DETECTOR_CLASS = "dev.otectus.mcacrime.detect.CrimeDetector";
    private static final ResourceLocation THEFT_CRIME = McaCorpses.location(ModIds.MCA_CRIME, "theft");

    private static volatile boolean resolved;
    private static volatile boolean available;
    private static volatile Method commitDirectLegacy;
    private static volatile Method commitDirect;
    private static volatile Method witnessResult;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private CrimeBridge() {
    }

    public static void resolve() {
        if (resolved) {
            return;
        }
        if (!ModList.get().isLoaded(ModIds.MCA_CRIME)) {
            resolved = true;
            available = false;
            return;
        }
        try {
            Class<?> detector = Class.forName(DETECTOR_CLASS, false, CrimeBridge.class.getClassLoader());
            commitDirectLegacy = detector.getMethod(
                    "commitDirect",
                    ServerPlayer.class,
                    ResourceLocation.class,
                    LivingEntity.class,
                    ServerLevel.class,
                    boolean.class,
                    int.class);
            try {
                Class<?> witnesses = Class.forName("dev.otectus.mcacrime.detect.WitnessResult", false,
                        CrimeBridge.class.getClassLoader());
                Method factory = witnesses.getMethod("of", Set.class, int.class, int.class);
                commitDirect = detector.getMethod("commitDirect", ServerPlayer.class, ResourceLocation.class,
                        LivingEntity.class, ServerLevel.class, witnesses, String.class);
                witnessResult = factory;
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Older Crime builds support only the count-based overload.
            }
            available = true;
        } catch (ReflectiveOperationException | LinkageError t) {
            warnOnce("resolve", t);
            available = false;
        }
        resolved = true;
    }

    public static boolean isInstalled() {
        return ModList.get().isLoaded(ModIds.MCA_CRIME);
    }

    public static boolean isAvailable() {
        resolve();
        return available && ConfigAccess.bool(McaCorpsesConfig.COMMON.enableCrime, true);
    }

    public static boolean reportCorpseTheft(
            ServerPlayer player, Entity corpse, McaCorpseData data,
            ServerLevel level, List<LivingEntity> nearbyWitnesses) {
        if (player instanceof FakePlayer || !isAvailable()) {
            return false;
        }
        try {
            LivingEntity victim = deceasedVictim(corpse, data, level);
            if (commitDirect != null) {
                Set<UUID> ids = nearbyWitnesses.stream().map(Entity::getUUID).collect(Collectors.toSet());
                Object witnesses = witnessResult.invoke(null, ids, ids.size(), ids.size());
                Object result = commitDirect.invoke(null, player, THEFT_CRIME, victim, level, witnesses, "corpse_looting");
                return result instanceof Optional<?> recorded && recorded.isPresent();
            }
            int count = nearbyWitnesses.size();
            commitDirectLegacy.invoke(null, player, THEFT_CRIME, victim, level, count > 0, count);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            warnOnce("reportCorpseTheft", failure);
            return false;
        }
    }

    private static LivingEntity deceasedVictim(Entity corpse, McaCorpseData data, ServerLevel level) {
        ResourceLocation id = ResourceLocation.tryParse(data.villagerEntityType());
        Entity existing = level.getEntity(data.villagerUuid());
        LivingEntity victim;
        if (existing instanceof LivingEntity living && living.isDeadOrDying()) {
            victim = living;
        } else {
            Entity profile = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id)
                    .map(type -> type.create(level)).orElse(null);
            victim = profile instanceof LivingEntity living ? living : new ArmorStand(EntityType.ARMOR_STAND, level);
            if (profile == victim && !data.revivalNbt().isEmpty()) {
                CompoundTag snapshot = data.revivalNbt().copy();
                snapshot.remove("ForgeCaps");
                victim.load(snapshot);
            }
            victim.setUUID(data.villagerUuid());
            victim.setCustomName(net.minecraft.network.chat.Component.literal(data.villagerName()));
            victim.setPos(corpse.getX(), corpse.getY(), corpse.getZ());
            victim.setHealth(0.0F);
        }
        return victim;
    }

    private static void warnOnce(String key, Throwable t) {
        if (WARNED.add(key)) {
            McaCorpses.LOGGER.warn("CrimeBridge '{}' failed; degrading safely.", key, t);
        }
    }
}
