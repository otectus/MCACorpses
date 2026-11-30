package dev.otectus.mcacorpses.corpse;

import dev.otectus.mcacorpses.integration.townstead.TownsteadCompat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryClassifierTest {

    private static final String EMPTY = "";

    private static InventoryClassifier.GenericLayout<String> classify(
            VillagerKind kind,
            Map<EquipmentSlot, String> eq,
            List<String> primary,
            List<String> extras,
            Set<EquipmentSlot> protectedSlots,
            boolean wearsArmor,
            boolean includeUnowned) {
        return InventoryClassifier.classifyGeneric(
                kind, eq, primary, extras, protectedSlots, wearsArmor, includeUnowned,
                EMPTY,
                s -> s == null || s.isEmpty(),
                s -> s,
                (pool, target) -> {
                    for (int i = 0; i < pool.size(); i++) {
                        if (Objects.equals(pool.get(i), target)) {
                            pool.remove(i);
                            return true;
                        }
                    }
                    return false;
                });
    }

    @Test
    void deduplicatesOwnedEquipmentAgainstPrimaryInventory() {
        EnumMap<EquipmentSlot, String> eq = new EnumMap<>(EquipmentSlot.class);
        eq.put(EquipmentSlot.HEAD, "iron_helmet");
        eq.put(EquipmentSlot.MAINHAND, "iron_sword");

        List<String> primary = List.of("iron_helmet", "iron_sword", "bread:4");

        var layout = classify(VillagerKind.VILLAGER, eq, primary, List.of(), Set.of(), true, false);

        assertFalse(layout.isEmpty(String::isEmpty));
        assertEquals("iron_helmet", layout.armorInventory().get(3));
        assertEquals("iron_sword", layout.mainInventory().get(0));
        assertEquals("bread:4", layout.mainInventory().get(1));
        assertEquals("", layout.mainInventory().get(2));
        assertEquals("iron_helmet", layout.equipment().get(EquipmentSlot.HEAD.ordinal()));
        assertEquals("iron_sword", layout.equipment().get(EquipmentSlot.MAINHAND.ordinal()));
    }

    @Test
    void filtersUnownedSyntheticGuardGearWhenDisabledAndPreservesTownsteadAssignedArmor() {
        EnumMap<EquipmentSlot, String> eq = new EnumMap<>(EquipmentSlot.class);
        eq.put(EquipmentSlot.HEAD, "diamond_helmet");
        eq.put(EquipmentSlot.CHEST, "iron_chestplate");
        eq.put(EquipmentSlot.MAINHAND, "iron_sword");

        CompoundTag townsteadNbt = new CompoundTag();
        townsteadNbt.putInt("townstead:assigned_armor", 1); // HEAD=1
        Set<EquipmentSlot> protectedSlots = TownsteadCompat.assignedArmorSlots(townsteadNbt);
        assertEquals(Set.of(EquipmentSlot.HEAD), protectedSlots);

        var filtered = classify(VillagerKind.VILLAGER, eq, List.of(), List.of(), protectedSlots, false, false);
        assertEquals("diamond_helmet", filtered.armorInventory().get(3));
        assertTrue(filtered.armorInventory().get(2).isEmpty());
        assertTrue(filtered.mainInventory().get(0).isEmpty());

        var included = classify(VillagerKind.VILLAGER, eq, List.of(), List.of(), protectedSlots, false, true);
        assertEquals("iron_chestplate", included.armorInventory().get(2));
        assertEquals("iron_sword", included.mainInventory().get(0));
    }

    @Test
    void overflowsPrimaryInventoryAndExtrasIntoAdditionalItems() {
        List<String> primary = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            primary.add("apple:" + i);
        }
        List<String> extras = List.of("emerald:3");

        var layout = classify(VillagerKind.BRIDGED_RECRUIT, Map.of(), primary, extras, Set.of(), false, false);
        assertEquals(5, layout.additionalItems().size());
        assertEquals("emerald:3", layout.additionalItems().get(4));
    }

    @Test
    void deriveEquipmentReflectsLootedSlots() {
        var layout = classify(
                VillagerKind.ZOMBIE_VILLAGER,
                Map.of(EquipmentSlot.FEET, "leather_boots", EquipmentSlot.OFFHAND, "shield"),
                List.of(), List.of(), Set.of(), false, false);

        layout.armorInventory().set(0, EMPTY);
        var derived = InventoryClassifier.deriveEquipmentGeneric(
                layout.mainInventory(), layout.armorInventory(), layout.offHandInventory(),
                EMPTY, String::isEmpty, s -> s);

        assertTrue(derived.get(EquipmentSlot.FEET.ordinal()).isEmpty());
        assertEquals("shield", derived.get(EquipmentSlot.OFFHAND.ordinal()));
    }
}
