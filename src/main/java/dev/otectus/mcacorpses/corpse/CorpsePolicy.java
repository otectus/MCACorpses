package dev.otectus.mcacorpses.corpse;

import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.util.ConfigAccess;

/**
 * Pure gating decisions for spawning and reviving MCA villager corpses.
 */
public final class CorpsePolicy {

    public enum RevivalRejection {
        NONE,
        DISABLED,
        ALREADY_REVIVED,
        ZOMBIE_DISABLED,
        SKELETON_DISABLED,
        NO_REVIVAL_DATA
    }

    private CorpsePolicy() {
    }

    public static boolean shouldHandle(VillagerKind kind) {
        if (kind == null) {
            return false;
        }
        return switch (kind) {
            case VILLAGER -> ConfigAccess.bool(McaCorpsesConfig.SERVER.enableVillagerCorpses, true);
            case ZOMBIE_VILLAGER -> ConfigAccess.bool(McaCorpsesConfig.SERVER.enableZombieVillagerCorpses, true);
            case BRIDGED_GUARD -> ConfigAccess.bool(McaCorpsesConfig.SERVER.enableBridgedGuards, true);
            case BRIDGED_RECRUIT -> ConfigAccess.bool(McaCorpsesConfig.SERVER.enableBridgedRecruits, true);
            case BRIDGED_WORKER -> ConfigAccess.bool(McaCorpsesConfig.SERVER.enableBridgedWorkers, true);
            case BRIDGED_TRADER -> ConfigAccess.bool(McaCorpsesConfig.SERVER.enableBridgedTraders, true);
            case BRIDGED_CHARACTER -> ConfigAccess.bool(McaCorpsesConfig.COMMON.enableMobCompat, true);
            case BRIDGED_PILLAGER -> ConfigAccess.bool(McaCorpsesConfig.SERVER.enableBridgedPillagers, true);
        };
    }

    public static boolean shouldSpawn(boolean layoutEmpty, boolean spawnEmptyCorpses) {
        return !layoutEmpty || spawnEmptyCorpses;
    }

    public static boolean shouldSpawn(boolean layoutEmpty) {
        return shouldSpawn(layoutEmpty, ConfigAccess.bool(McaCorpsesConfig.SERVER.spawnEmptyCorpses, true));
    }

    public static RevivalRejection canRevive(
            boolean revivalEnabled,
            boolean alreadyRevived,
            boolean isZombie,
            boolean allowZombie,
            boolean isSkeleton,
            boolean allowSkeleton,
            boolean hasRevivalData) {
        if (!revivalEnabled) {
            return RevivalRejection.DISABLED;
        }
        if (alreadyRevived) {
            return RevivalRejection.ALREADY_REVIVED;
        }
        if (isZombie && !allowZombie) {
            return RevivalRejection.ZOMBIE_DISABLED;
        }
        if (isSkeleton && !allowSkeleton) {
            return RevivalRejection.SKELETON_DISABLED;
        }
        if (!hasRevivalData) {
            return RevivalRejection.NO_REVIVAL_DATA;
        }
        return RevivalRejection.NONE;
    }
}
