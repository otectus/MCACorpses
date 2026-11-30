package dev.otectus.mcacorpses.corpse;

/**
 * Pure skeleton-decay and despawn policy for MCA villager corpses.
 *
 * <p>For each timer, an override value of:
 * <ul>
 *   <li>{@code -1}: inherits Corpse mod's server config value;</li>
 *   <li>{@code 0}: disables that timer (never turns skeleton / never despawns);</li>
 *   <li>{@code > 0}: overrides with that exact tick count.</li>
 * </ul>
 */
public final class CorpseTimerPolicy {

    public record TickDecision(
            boolean hasAnyOverride,
            boolean shouldBeSkeleton,
            boolean shouldDespawn,
            int nextAge,
            int nextEmptyAge) {
    }

    private CorpseTimerPolicy() {
    }

    public static boolean hasOverride(int skeletonOverride, int emptyDespawnOverride, int forceDespawnOverride) {
        return skeletonOverride >= 0 || emptyDespawnOverride >= 0 || forceDespawnOverride >= 0;
    }

    public static TickDecision evaluate(
            int currentAge,
            int currentEmptyAge,
            boolean isEmpty,
            int corpseSkeletonTime,
            int corpseEmptyDespawnTime,
            int corpseForceDespawnTime,
            int villagerSkeletonOverride,
            int villagerEmptyDespawnOverride,
            int villagerForceDespawnOverride) {

        boolean overrideActive = hasOverride(
                villagerSkeletonOverride, villagerEmptyDespawnOverride, villagerForceDespawnOverride);

        int nextAge = currentAge + 1;
        int nextEmptyAge = isEmpty ? (currentEmptyAge < 0 ? nextAge : currentEmptyAge) : -1;

        int effectiveSkeleton = villagerSkeletonOverride >= 0 ? villagerSkeletonOverride : corpseSkeletonTime;
        boolean skeleton = effectiveSkeleton > 0 && nextAge >= effectiveSkeleton;

        int effectiveForce = villagerForceDespawnOverride >= 0 ? villagerForceDespawnOverride : corpseForceDespawnTime;
        if (effectiveForce > 0 && nextAge > effectiveForce) {
            return new TickDecision(overrideActive, skeleton, true, nextAge, nextEmptyAge);
        }

        int effectiveEmpty = villagerEmptyDespawnOverride >= 0 ? villagerEmptyDespawnOverride : corpseEmptyDespawnTime;
        boolean emptyDespawn = isEmpty && effectiveEmpty > 0 && nextEmptyAge >= 0
                && (nextAge - nextEmptyAge) >= effectiveEmpty;

        return new TickDecision(overrideActive, skeleton, emptyDespawn, nextAge, nextEmptyAge);
    }
}
