package dev.otectus.mcacorpses.util;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Safe config reader with thread-local overrides and multi-thread pins for GameTests.
 */
public final class ConfigAccess {

    private static final ThreadLocal<Map<ForgeConfigSpec.ConfigValue<?>, Object>> OVERRIDES =
            ThreadLocal.withInitial(IdentityHashMap::new);

    private static final Map<ForgeConfigSpec.ConfigValue<?>, Object> PINNED = new ConcurrentHashMap<>();

    private ConfigAccess() {
    }

    private static Object forced(ForgeConfigSpec.ConfigValue<?> value) {
        Object forced = OVERRIDES.get().get(value);
        return forced != null || PINNED.isEmpty() ? forced : PINNED.get(value);
    }

    public static boolean bool(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        Object forced = forced(value);
        if (forced instanceof Boolean flag) {
            return flag;
        }
        try {
            Boolean current = value.get();
            return current == null ? fallback : current;
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    public static int integer(ForgeConfigSpec.IntValue value, int fallback) {
        Object forced = forced(value);
        if (forced instanceof Integer number) {
            return number;
        }
        try {
            Integer current = value.get();
            return current == null ? fallback : current;
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    public static double dbl(ForgeConfigSpec.DoubleValue value, double fallback) {
        Object forced = forced(value);
        if (forced instanceof Double number) {
            return number;
        }
        try {
            Double current = value.get();
            return current == null ? fallback : current;
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    public static <T> void override(ForgeConfigSpec.ConfigValue<T> value, T replacement, Runnable body) {
        Map<ForgeConfigSpec.ConfigValue<?>, Object> overrides = OVERRIDES.get();
        boolean had = overrides.containsKey(value);
        Object previous = overrides.put(value, replacement);
        try {
            body.run();
        } finally {
            if (had) {
                overrides.put(value, previous);
            } else {
                overrides.remove(value);
            }
        }
    }

    public static <T> void pin(ForgeConfigSpec.ConfigValue<T> value, T replacement) {
        PINNED.put(value, replacement);
    }

    public static void unpin(ForgeConfigSpec.ConfigValue<?> value) {
        PINNED.remove(value);
    }
}
