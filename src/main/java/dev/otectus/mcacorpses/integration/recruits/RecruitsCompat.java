package dev.otectus.mcacorpses.integration.recruits;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.util.ModIds;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Extracts and clears inventory containers on Villager Recruits and Villager Workers entities
 * (both extend {@code AbstractInventoryEntity}) without any static class references.
 */
public final class RecruitsCompat {

    private static final String ABSTRACT_INVENTORY_ENTITY = "com.talhanation.recruits.entities.AbstractInventoryEntity";

    private static volatile boolean resolved;
    private static volatile Class<?> abstractInventoryEntityClass;
    private static volatile Method getInventoryMethod;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private RecruitsCompat() {
    }

    public static void resolve() {
        if (resolved) {
            return;
        }
        if (!ModList.get().isLoaded(ModIds.RECRUITS) && !ModList.get().isLoaded(ModIds.WORKERS)) {
            resolved = true;
            return;
        }
        try {
            abstractInventoryEntityClass = Class.forName(
                    ABSTRACT_INVENTORY_ENTITY, false, RecruitsCompat.class.getClassLoader());
            getInventoryMethod = abstractInventoryEntityClass.getMethod("getInventory");
        } catch (Throwable t) {
            warnOnce("resolve", t);
            abstractInventoryEntityClass = null;
            getInventoryMethod = null;
        }
        resolved = true;
    }

    public static boolean isAvailable() {
        resolve();
        return abstractInventoryEntityClass != null && getInventoryMethod != null;
    }

    public static boolean isRecruitInventoryEntity(Entity entity) {
        resolve();
        return entity != null && abstractInventoryEntityClass != null && abstractInventoryEntityClass.isInstance(entity);
    }

    public static List<ItemStack> drainInventory(Entity entity) {
        resolve();
        List<ItemStack> items = new ArrayList<>();
        if (!isRecruitInventoryEntity(entity) || getInventoryMethod == null) {
            return items;
        }
        try {
            Object raw = getInventoryMethod.invoke(entity);
            if (raw instanceof Container container) {
                for (int i = 0; i < container.getContainerSize(); i++) {
                    ItemStack stack = container.getItem(i);
                    if (!stack.isEmpty()) {
                        items.add(stack.copy());
                        container.setItem(i, ItemStack.EMPTY);
                    }
                }
                container.setChanged();
            }
        } catch (Throwable t) {
            warnOnce("drainInventory", t);
        }
        return items;
    }

    private static void warnOnce(String key, Throwable t) {
        if (WARNED.add(key)) {
            McaCorpses.LOGGER.warn("RecruitsCompat '{}' failed; degrading safely.", key, t);
        }
    }
}
