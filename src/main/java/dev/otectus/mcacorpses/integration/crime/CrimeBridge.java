package dev.otectus.mcacorpses.integration.crime;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.util.ConfigAccess;
import dev.otectus.mcacorpses.util.ModIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Set;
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
            available = true;
        } catch (Throwable t) {
            warnOnce("resolve", t);
            available = false;
        }
        resolved = true;
    }

    public static boolean isAvailable() {
        resolve();
        return available && ConfigAccess.bool(McaCorpsesConfig.COMMON.enableCrime, true);
    }

    public static boolean reportCorpseTheft(
            ServerPlayer player,
            LivingEntity witnessSubject,
            ServerLevel level,
            int witnessCount) {
        if (player == null || level == null || !isAvailable() || commitDirectLegacy == null) {
            return false;
        }
        try {
            commitDirectLegacy.invoke(null, player, THEFT_CRIME, witnessSubject, level, witnessCount > 0, witnessCount);
            return true;
        } catch (Throwable t) {
            warnOnce("reportCorpseTheft", t);
            return false;
        }
    }

    private static void warnOnce(String key, Throwable t) {
        if (WARNED.add(key)) {
            McaCorpses.LOGGER.warn("CrimeBridge '{}' failed; degrading safely.", key, t);
        }
    }
}
