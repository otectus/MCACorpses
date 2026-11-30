package dev.otectus.mcacorpses.corpse;

/**
 * Pure decision logic for whether taking items from an MCA corpse should trigger Crime/Reputation hooks.
 */
public final class LootingPolicy {

    private LootingPolicy() {
    }

    public static boolean shouldPenalize(
            boolean featureEnabled,
            boolean hostileCorpse,
            boolean playerCreativeOrSpectator,
            boolean playerAlreadyPenalized,
            int previousItemCount,
            int currentItemCount) {
        if (!featureEnabled || hostileCorpse || playerCreativeOrSpectator || playerAlreadyPenalized) {
            return false;
        }
        return currentItemCount < previousItemCount;
    }
}
