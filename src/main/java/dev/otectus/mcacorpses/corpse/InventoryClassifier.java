package dev.otectus.mcacorpses.corpse;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Classifies pre-death equipment, container inventories, and {@code LivingDropsEvent} extras into
 * Corpse mod's exact slot layout without item duplication or synthetic guard-gear exploits.
 */
public final class InventoryClassifier {

    public static final int MAIN_INVENTORY_SIZE = 36;
    public static final int ARMOR_INVENTORY_SIZE = 4;
    public static final int OFFHAND_INVENTORY_SIZE = 1;
    public static final int EQUIPMENT_SIZE = EquipmentSlot.values().length;

    public record CorpseInventoryLayout(
            NonNullList<ItemStack> mainInventory,
            NonNullList<ItemStack> armorInventory,
            NonNullList<ItemStack> offHandInventory,
            NonNullList<ItemStack> additionalItems,
            NonNullList<ItemStack> equipment) {

        public boolean isEmpty() {
            return allEmpty(mainInventory)
                    && allEmpty(armorInventory)
                    && allEmpty(offHandInventory)
                    && allEmpty(additionalItems);
        }

        private static boolean allEmpty(List<ItemStack> list) {
            for (ItemStack stack : list) {
                if (stack != null && !stack.isEmpty()) {
                    return false;
                }
            }
            return true;
        }
    }

    public record GenericLayout<T>(
            List<T> mainInventory,
            List<T> armorInventory,
            List<T> offHandInventory,
            List<T> additionalItems,
            List<T> equipment) {

        public boolean isEmpty(Predicate<T> isEmpty) {
            return allEmpty(mainInventory, isEmpty)
                    && allEmpty(armorInventory, isEmpty)
                    && allEmpty(offHandInventory, isEmpty)
                    && allEmpty(additionalItems, isEmpty);
        }

        private static <T> boolean allEmpty(List<T> list, Predicate<T> isEmpty) {
            for (T item : list) {
                if (item != null && !isEmpty.test(item)) {
                    return false;
                }
            }
            return true;
        }
    }

    private InventoryClassifier() {
    }

    public static CorpseInventoryLayout classify(
            VillagerKind kind,
            Map<EquipmentSlot, ItemStack> preDeathEquipment,
            List<ItemStack> primaryInventory,
            List<ItemStack> extraDrops,
            Set<EquipmentSlot> protectedSlots,
            boolean villagerWearsArmor,
            boolean includeUnownedEquipment) {

        return toCorpseLayout(classifyGeneric(
                kind, preDeathEquipment, primaryInventory, extraDrops, protectedSlots, villagerWearsArmor,
                includeUnownedEquipment, ItemStack.EMPTY, stack -> stack == null || stack.isEmpty(), ItemStack::copy,
                InventoryClassifier::consumeMatchingStack));
    }

    /** Moves matching items into equipment slots using only items the death actually yielded. */
    public static CorpseInventoryLayout classifyDrops(
            Map<EquipmentSlot, ItemStack> equipment, List<ItemStack> carried, List<ItemStack> drops) {
        return toCorpseLayout(classifyGeneric(
                VillagerKind.VILLAGER, equipment, carried, drops, Set.of(), false, false,
                ItemStack.EMPTY, stack -> stack == null || stack.isEmpty(), ItemStack::copy,
                InventoryClassifier::consumeMatchingStack, true));
    }

    private static CorpseInventoryLayout toCorpseLayout(GenericLayout<ItemStack> generic) {
        NonNullList<ItemStack> main = NonNullList.withSize(MAIN_INVENTORY_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < MAIN_INVENTORY_SIZE; i++) {
            main.set(i, generic.mainInventory().get(i));
        }
        NonNullList<ItemStack> armor = NonNullList.withSize(ARMOR_INVENTORY_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < ARMOR_INVENTORY_SIZE; i++) {
            armor.set(i, generic.armorInventory().get(i));
        }
        NonNullList<ItemStack> offhand = NonNullList.withSize(OFFHAND_INVENTORY_SIZE, ItemStack.EMPTY);
        offhand.set(0, generic.offHandInventory().get(0));

        NonNullList<ItemStack> additional = NonNullList.create();
        additional.addAll(generic.additionalItems());

        NonNullList<ItemStack> equipment = NonNullList.withSize(EQUIPMENT_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < EQUIPMENT_SIZE; i++) {
            equipment.set(i, generic.equipment().get(i));
        }

        return new CorpseInventoryLayout(main, armor, offhand, additional, equipment);
    }

    public static <T> GenericLayout<T> classifyGeneric(
            VillagerKind kind,
            Map<EquipmentSlot, T> preDeathEquipment,
            List<T> primaryInventory,
            List<T> extraDrops,
            Set<EquipmentSlot> protectedSlots,
            boolean villagerWearsArmor,
            boolean includeUnownedEquipment,
            T emptyValue,
            Predicate<T> isEmpty,
            UnaryOperator<T> copyFn,
            BiPredicate<List<T>, T> consumeFn) {

        return classifyGeneric(kind, preDeathEquipment, primaryInventory, extraDrops, protectedSlots,
                villagerWearsArmor, includeUnownedEquipment, emptyValue, isEmpty, copyFn, consumeFn, false);
    }

    private static <T> GenericLayout<T> classifyGeneric(
            VillagerKind kind,
            Map<EquipmentSlot, T> preDeathEquipment,
            List<T> primaryInventory,
            List<T> extraDrops,
            Set<EquipmentSlot> protectedSlots,
            boolean villagerWearsArmor,
            boolean includeUnownedEquipment,
            T emptyValue,
            Predicate<T> isEmpty,
            UnaryOperator<T> copyFn,
            BiPredicate<List<T>, T> consumeFn,
            boolean reserveMainHand) {

        List<T> mainInventory = filledList(MAIN_INVENTORY_SIZE, emptyValue);
        List<T> armorInventory = filledList(ARMOR_INVENTORY_SIZE, emptyValue);
        List<T> offHandInventory = filledList(OFFHAND_INVENTORY_SIZE, emptyValue);
        List<T> additionalItems = new ArrayList<>();
        List<T> equipment = filledList(EQUIPMENT_SIZE, emptyValue);

        List<T> remainingPrimary = new ArrayList<>();
        if (primaryInventory != null) {
            for (T item : primaryInventory) {
                if (item != null && !isEmpty.test(item)) {
                    remainingPrimary.add(copyFn.apply(item));
                }
            }
        }

        List<T> remainingExtras = new ArrayList<>();
        if (extraDrops != null) {
            for (T item : extraDrops) {
                if (item != null && !isEmpty.test(item)) {
                    remainingExtras.add(copyFn.apply(item));
                }
            }
        }

        Map<EquipmentSlot, T> resolvedSlots = new EnumMap<>(EquipmentSlot.class);
        if (preDeathEquipment != null) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                T equipped = preDeathEquipment.getOrDefault(slot, emptyValue);
                if (equipped == null || isEmpty.test(equipped)) {
                    continue;
                }
                boolean isProtected = protectedSlots != null && protectedSlots.contains(slot);
                boolean consumedFromPrimary = consumeFn.test(remainingPrimary, equipped);
                boolean consumedFromExtras = !consumedFromPrimary && consumeFn.test(remainingExtras, equipped);

                boolean ownedByKind = kind != VillagerKind.VILLAGER
                        || isProtected
                        || consumedFromPrimary
                        || consumedFromExtras
                        || (villagerWearsArmor && slot.getType() == EquipmentSlot.Type.ARMOR)
                        || includeUnownedEquipment;

                if (ownedByKind) {
                    resolvedSlots.put(slot, copyFn.apply(equipped));
                }
            }
        }

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            T stack = resolvedSlots.getOrDefault(slot, emptyValue);
            equipment.set(slot.ordinal(), copyFn.apply(stack));
            switch (slot) {
                case FEET -> armorInventory.set(0, copyFn.apply(stack));
                case LEGS -> armorInventory.set(1, copyFn.apply(stack));
                case CHEST -> armorInventory.set(2, copyFn.apply(stack));
                case HEAD -> armorInventory.set(3, copyFn.apply(stack));
                case OFFHAND -> offHandInventory.set(0, copyFn.apply(stack));
                case MAINHAND -> mainInventory.set(0, copyFn.apply(stack));
            }
        }

        int nextMainIndex = reserveMainHand || !isEmpty.test(mainInventory.get(0)) ? 1 : 0;
        for (T stack : remainingPrimary) {
            if (nextMainIndex < MAIN_INVENTORY_SIZE) {
                mainInventory.set(nextMainIndex++, stack);
            } else {
                additionalItems.add(stack);
            }
        }

        additionalItems.addAll(remainingExtras);
        return new GenericLayout<>(mainInventory, armorInventory, offHandInventory, additionalItems, equipment);
    }

    public static NonNullList<ItemStack> deriveEquipmentFromDeath(
            List<ItemStack> mainInventory,
            List<ItemStack> armorInventory,
            List<ItemStack> offHandInventory) {
        List<ItemStack> derived = deriveEquipmentGeneric(
                mainInventory, armorInventory, offHandInventory, ItemStack.EMPTY,
                s -> s == null || s.isEmpty(), ItemStack::copy);
        NonNullList<ItemStack> out = NonNullList.withSize(EQUIPMENT_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < EQUIPMENT_SIZE; i++) {
            out.set(i, derived.get(i));
        }
        return out;
    }

    public static <T> List<T> deriveEquipmentGeneric(
            List<T> mainInventory,
            List<T> armorInventory,
            List<T> offHandInventory,
            T emptyValue,
            Predicate<T> isEmpty,
            UnaryOperator<T> copyFn) {
        List<T> equipment = filledList(EQUIPMENT_SIZE, emptyValue);
        if (mainInventory != null && !mainInventory.isEmpty()) {
            equipment.set(EquipmentSlot.MAINHAND.ordinal(), safeCopy(mainInventory.get(0), emptyValue, isEmpty, copyFn));
        }
        if (offHandInventory != null && !offHandInventory.isEmpty()) {
            equipment.set(EquipmentSlot.OFFHAND.ordinal(), safeCopy(offHandInventory.get(0), emptyValue, isEmpty, copyFn));
        }
        if (armorInventory != null) {
            if (armorInventory.size() > 0) equipment.set(EquipmentSlot.FEET.ordinal(), safeCopy(armorInventory.get(0), emptyValue, isEmpty, copyFn));
            if (armorInventory.size() > 1) equipment.set(EquipmentSlot.LEGS.ordinal(), safeCopy(armorInventory.get(1), emptyValue, isEmpty, copyFn));
            if (armorInventory.size() > 2) equipment.set(EquipmentSlot.CHEST.ordinal(), safeCopy(armorInventory.get(2), emptyValue, isEmpty, copyFn));
            if (armorInventory.size() > 3) equipment.set(EquipmentSlot.HEAD.ordinal(), safeCopy(armorInventory.get(3), emptyValue, isEmpty, copyFn));
        }
        return equipment;
    }

    private static <T> List<T> filledList(int size, T fill) {
        List<T> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(fill);
        }
        return list;
    }

    private static <T> T safeCopy(T item, T emptyValue, Predicate<T> isEmpty, UnaryOperator<T> copyFn) {
        return item == null || isEmpty.test(item) ? emptyValue : copyFn.apply(item);
    }

    private static boolean consumeMatchingStack(List<ItemStack> pool, ItemStack target) {
        for (int i = 0; i < pool.size(); i++) {
            ItemStack candidate = pool.get(i);
            if (ItemStack.matches(candidate, target)) {
                pool.remove(i);
                return true;
            }
        }
        for (int i = 0; i < pool.size(); i++) {
            ItemStack candidate = pool.get(i);
            if (ItemStack.isSameItemSameTags(candidate, target) && candidate.getCount() >= target.getCount()) {
                if (candidate.getCount() == target.getCount()) {
                    pool.remove(i);
                } else {
                    candidate.shrink(target.getCount());
                }
                return true;
            }
        }
        return false;
    }
}
