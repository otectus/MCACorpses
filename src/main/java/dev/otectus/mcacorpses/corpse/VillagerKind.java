package dev.otectus.mcacorpses.corpse;

import java.util.Locale;

/**
 * Classifies the origin of an MCA corpse for config gating, rendering, revival, and social hooks.
 */
public enum VillagerKind {
    VILLAGER(false, false),
    ZOMBIE_VILLAGER(false, true),
    BRIDGED_GUARD(true, false),
    BRIDGED_RECRUIT(true, false),
    BRIDGED_WORKER(true, false),
    BRIDGED_TRADER(true, false),
    BRIDGED_PILLAGER(true, true),
    BRIDGED_CHARACTER(true, false);

    private final boolean bridged;
    private final boolean hostileByKind;

    VillagerKind(boolean bridged, boolean hostileByKind) {
        this.bridged = bridged;
        this.hostileByKind = hostileByKind;
    }

    public boolean isBridged() {
        return bridged;
    }

    public boolean isZombie() {
        return this == ZOMBIE_VILLAGER;
    }

    public boolean isHostileByKind() {
        return hostileByKind;
    }

    public static VillagerKind fromId(String raw) {
        if (raw == null || raw.isBlank()) {
            return VILLAGER;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return VILLAGER;
        }
    }
}
