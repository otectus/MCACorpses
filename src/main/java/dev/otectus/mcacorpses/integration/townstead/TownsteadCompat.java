package dev.otectus.mcacorpses.integration.townstead;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.mca.McaBinding;
import dev.otectus.mcacorpses.util.ConfigAccess;
import dev.otectus.mcacorpses.util.ModIds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Compatibility bridge for Townstead (`townstead`):
 * 1) Reads Townstead's `AssignedArmor` NBT bitmask so player-assigned armor on MCA villagers is
 *    always treated as owned gear even when MCA's own `getArmorWear()` flag is false.
 * 2) Resets Townstead hunger/thirst/fatigue needs when a villager is revived from a corpse with the
 *    Staff of Life, matching Townstead's `TombstoneRevivalMixin`.
 */
public final class TownsteadCompat {

    private static final String ASSIGNED_ARMOR_KEY = "townstead:assigned_armor";
    private static final String TOWNSTEAD_VILLAGERS_CLASS = "com.aetherianartificer.townstead.villager.TownsteadVillagers";
    private static final String THIRST_BRIDGE_CLASS = "com.aetherianartificer.townstead.compat.thirst.ThirstBridgeResolver";
    private static final String TOWNSTEAD_CONFIG_CLASS = "com.aetherianartificer.townstead.TownsteadConfig";

    private static volatile boolean resolved;
    private static volatile boolean available;
    private static volatile Method villagersGet;
    private static volatile Method villagersFlush;
    private static volatile Method villagerNeeds;
    private static volatile Method resetHunger;
    private static volatile Method resetThirst;
    private static volatile Method resetFatigue;
    private static volatile Method thirstIsActive;
    private static volatile Method fatigueEnabled;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private TownsteadCompat() {
    }

    public static void resolve() {
        if (resolved) {
            return;
        }
        if (!ModList.get().isLoaded(ModIds.TOWNSTEAD)) {
            resolved = true;
            available = false;
            return;
        }
        try {
            ClassLoader cl = TownsteadCompat.class.getClassLoader();
            Class<?> tvClass = Class.forName(TOWNSTEAD_VILLAGERS_CLASS, false, cl);
            for (Method m : tvClass.getMethods()) {
                if ("get".equals(m.getName()) && m.getParameterCount() == 1) {
                    villagersGet = m;
                } else if ("flush".equals(m.getName()) && m.getParameterCount() == 1) {
                    villagersFlush = m;
                }
            }
            if (villagersGet != null) {
                villagerNeeds = villagersGet.getReturnType().getMethod("needs");
                Class<?> needsClass = villagerNeeds.getReturnType();
                resetHunger = needsClass.getMethod("resetHunger", int.class, float.class);
                resetThirst = needsClass.getMethod("resetThirst", int.class, int.class);
                resetFatigue = needsClass.getMethod("resetFatigue", int.class);
            }
            try {
                Class<?> thirst = Class.forName(THIRST_BRIDGE_CLASS, false, cl);
                thirstIsActive = thirst.getMethod("isActive");
            } catch (Throwable ignored) {
            }
            try {
                Class<?> cfg = Class.forName(TOWNSTEAD_CONFIG_CLASS, false, cl);
                fatigueEnabled = cfg.getMethod("isVillagerFatigueEnabled");
            } catch (Throwable ignored) {
            }
            available = villagersGet != null && villagerNeeds != null;
        } catch (Throwable t) {
            warnOnce("resolve", t);
            available = false;
        }
        resolved = true;
    }

    public static boolean isAvailable() {
        return ModList.get().isLoaded(ModIds.TOWNSTEAD);
    }

    public static Set<EquipmentSlot> assignedArmorSlots(Entity entity) {
        if (entity == null || !ConfigAccess.bool(McaCorpsesConfig.COMMON.enableTownstead, true) || !isAvailable()) {
            return EnumSet.noneOf(EquipmentSlot.class);
        }
        return assignedArmorSlots(entity.getPersistentData());
    }

    /** Pure NBT helper, directly unit-testable without Minecraft/Townstead loaded. */
    public static Set<EquipmentSlot> assignedArmorSlots(CompoundTag persistentData) {
        EnumSet<EquipmentSlot> slots = EnumSet.noneOf(EquipmentSlot.class);
        if (persistentData == null || !persistentData.contains(ASSIGNED_ARMOR_KEY, Tag.TAG_INT)) {
            return slots;
        }
        int mask = persistentData.getInt(ASSIGNED_ARMOR_KEY);
        if ((mask & 1) != 0) slots.add(EquipmentSlot.HEAD);
        if ((mask & 2) != 0) slots.add(EquipmentSlot.CHEST);
        if ((mask & 4) != 0) slots.add(EquipmentSlot.LEGS);
        if ((mask & 8) != 0) slots.add(EquipmentSlot.FEET);
        return slots;
    }

    public static void onVillagerRevived(Entity villager) {
        if (villager == null
                || !ConfigAccess.bool(McaCorpsesConfig.COMMON.enableTownstead, true)
                || !McaBinding.isMcaVillagerInstance(villager)) {
            return;
        }
        resolve();
        if (!available || villagersGet == null || villagerNeeds == null) {
            return;
        }
        try {
            Object tv = villagersGet.invoke(null, villager);
            if (tv == null) {
                return;
            }
            Object needs = villagerNeeds.invoke(tv);
            if (needs != null) {
                if (resetHunger != null) {
                    resetHunger.invoke(needs, 50, 50.0F);
                }
                if (resetThirst != null && thirstIsActive != null
                        && Boolean.TRUE.equals(thirstIsActive.invoke(null))) {
                    resetThirst.invoke(needs, 10, 5);
                }
                if (resetFatigue != null && fatigueEnabled != null
                        && Boolean.TRUE.equals(fatigueEnabled.invoke(null))) {
                    resetFatigue.invoke(needs, 10);
                }
            }
            if (villagersFlush != null) {
                villagersFlush.invoke(null, villager);
            }
        } catch (Throwable t) {
            warnOnce("onVillagerRevived", t);
        }
    }

    private static void warnOnce(String key, Throwable t) {
        if (WARNED.add(key)) {
            McaCorpses.LOGGER.warn("TownsteadCompat '{}' failed; degrading safely.", key, t);
        }
    }
}
