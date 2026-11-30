package dev.otectus.mcacorpses.integration.guardvillagers;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.util.ModIds;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Extracts and clears {@code Guard#guardInventory} for Guard Villagers entities when bridged
 * into an MCA corpse.
 */
public final class GuardVillagersCompat {

    private static final String GUARD_CLASS = "tallestegg.guardvillagers.entities.Guard";

    private static volatile boolean resolved;
    private static volatile Class<?> guardClass;
    private static volatile Field guardInventoryField;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private GuardVillagersCompat() {
    }

    public static void resolve() {
        if (resolved) {
            return;
        }
        if (!ModList.get().isLoaded(ModIds.GUARD_VILLAGERS)) {
            resolved = true;
            return;
        }
        try {
            guardClass = Class.forName(GUARD_CLASS, false, GuardVillagersCompat.class.getClassLoader());
            guardInventoryField = guardClass.getField("guardInventory");
        } catch (Throwable t) {
            warnOnce("resolve", t);
            guardClass = null;
            guardInventoryField = null;
        }
        resolved = true;
    }

    public static boolean isAvailable() {
        resolve();
        return guardClass != null && guardInventoryField != null;
    }

    public static List<ItemStack> drainInventory(Entity entity) {
        resolve();
        List<ItemStack> items = new ArrayList<>();
        if (entity == null || guardClass == null || guardInventoryField == null || !guardClass.isInstance(entity)) {
            return items;
        }
        try {
            Object raw = guardInventoryField.get(entity);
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
            McaCorpses.LOGGER.warn("GuardVillagersCompat '{}' failed; degrading safely.", key, t);
        }
    }
}
