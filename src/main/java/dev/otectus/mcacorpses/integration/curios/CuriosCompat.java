package dev.otectus.mcacorpses.integration.curios;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.util.ConfigAccess;
import dev.otectus.mcacorpses.util.ModIds;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.items.IItemHandlerModifiable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fallback reflective bridge to Curios API (`curios`).
 * Curios already emits equipped curios into `LivingDropsEvent`; this bridge drains any remaining
 * Curios slots on death if another mod suppressed Curios drops before our handler ran.
 */
public final class CuriosCompat {

    private static final String CURIOS_API_CLASS = "top.theillusivec4.curios.api.CuriosApi";

    private static volatile boolean resolved;
    private static volatile boolean available;
    private static volatile Method getCuriosInventory;
    private static volatile Method getEquippedCurios;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private CuriosCompat() {
    }

    public static void resolve() {
        if (resolved) {
            return;
        }
        if (!ModList.get().isLoaded(ModIds.CURIOS)) {
            resolved = true;
            available = false;
            return;
        }
        try {
            ClassLoader cl = CuriosCompat.class.getClassLoader();
            Class<?> api = Class.forName(CURIOS_API_CLASS, false, cl);
            getCuriosInventory = api.getMethod("getCuriosInventory", LivingEntity.class);
            Class<?> handlerClass = Class.forName(
                    "top.theillusivec4.curios.api.type.capability.ICuriosItemHandler", false, cl);
            getEquippedCurios = handlerClass.getMethod("getEquippedCurios");
            available = true;
        } catch (Throwable t) {
            warnOnce("resolve", t);
            available = false;
        }
        resolved = true;
    }

    public static boolean isAvailable() {
        return ModList.get().isLoaded(ModIds.CURIOS);
    }

    public static List<ItemStack> drainRemainingCurios(LivingEntity entity) {
        List<ItemStack> drained = new ArrayList<>();
        if (entity == null || !ConfigAccess.bool(McaCorpsesConfig.COMMON.enableCurios, true)) {
            return drained;
        }
        resolve();
        if (!available || getCuriosInventory == null || getEquippedCurios == null) {
            return drained;
        }
        try {
            Object rawLazy = getCuriosInventory.invoke(null, entity);
            if (!(rawLazy instanceof LazyOptional<?> lazy)) {
                return drained;
            }
            Optional<?> resolvedHandler = lazy.resolve();
            if (resolvedHandler.isEmpty()) {
                return drained;
            }
            Object rawEquipped = getEquippedCurios.invoke(resolvedHandler.get());
            if (rawEquipped instanceof IItemHandlerModifiable handler) {
                for (int i = 0; i < handler.getSlots(); i++) {
                    ItemStack stack = handler.getStackInSlot(i);
                    if (!stack.isEmpty()) {
                        drained.add(stack.copy());
                        handler.setStackInSlot(i, ItemStack.EMPTY);
                    }
                }
            }
        } catch (Throwable t) {
            warnOnce("drainRemainingCurios", t);
        }
        return drained;
    }

    private static void warnOnce(String key, Throwable t) {
        if (WARNED.add(key)) {
            McaCorpses.LOGGER.warn("CuriosCompat '{}' failed; degrading safely.", key, t);
        }
    }
}
