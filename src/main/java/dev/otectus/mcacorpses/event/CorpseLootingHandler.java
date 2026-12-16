package dev.otectus.mcacorpses.event;

import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.corpse.InventoryClassifier;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.corpse.LootingPolicy;
import dev.otectus.mcacorpses.corpse.WitnessScanner;
import dev.otectus.mcacorpses.integration.crime.CrimeBridge;
import dev.otectus.mcacorpses.integration.reputation.ReputationBridge;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Measures each server-side looting action before another player can change the same inventory. */
public final class CorpseLootingHandler {

    private static final List<String> LOOT_LISTS = List.of("main", "armor", "offhand", "additional");

    public record LootAction(ServerPlayer player, Entity corpse, Map<CompoundTag, Integer> before) {
    }

    private CorpseLootingHandler() {
    }

    public static LootAction begin(ServerPlayer player, AbstractContainerMenu menu) {
        Entity corpse = CorpseBinding.getCorpseFromContainer(menu);
        McaCorpseData data = McaCorpseData.read(corpse);
        if (data == null || corpse.isRemoved()) {
            return null;
        }
        boolean report = ConfigAccess.bool(McaCorpsesConfig.SERVER.penalizeLootingFriendlyCorpses, true)
                && !data.hostile() && !player.isCreative() && !player.isSpectator()
                && !player.getUUID().equals(data.owner()) && !data.hasLooted(player.getUUID());
        return new LootAction(player, corpse, report ? inventoryCounts(corpse) : Map.of());
    }

    public static void finish(LootAction action) {
        if (action == null || action.corpse().isRemoved()
                || !(action.corpse().level() instanceof ServerLevel level)) {
            return;
        }
        if (ConfigAccess.bool(McaCorpsesConfig.SERVER.syncLootedEquipmentVisuals, true)) {
            syncEquipmentVisuals(action.corpse());
        }
        if (action.before().isEmpty()) {
            return;
        }
        McaCorpseData data = McaCorpseData.read(action.corpse());
        var player = action.player();
        if (data == null || player.getUUID().equals(data.owner())) return;
        boolean enabled = ConfigAccess.bool(McaCorpsesConfig.SERVER.penalizeLootingFriendlyCorpses, true);
        Map<CompoundTag, Integer> remaining = inventoryCounts(action.corpse());
        boolean removed = action.before().entrySet().stream().anyMatch(entry -> LootingPolicy.shouldPenalize(
                enabled, data.hostile(), player.isCreative() || player.isSpectator(), data.hasLooted(player.getUUID()),
                entry.getValue(), remaining.getOrDefault(entry.getKey(), 0)));
        if (removed) {
            data.markLooted(action.player().getUUID());
            McaCorpseData.write(action.corpse(), data);
            notifySocialMods(level, action.player(), action.corpse(), data);
        }
    }

    private static void syncEquipmentVisuals(Entity corpse) {
        Object death = CorpseBinding.getDeath(corpse);
        if (death == null) {
            return;
        }
        NonNullList<ItemStack> derived = InventoryClassifier.deriveEquipmentFromDeath(
                CorpseBinding.deathList(death, "main"),
                CorpseBinding.deathList(death, "armor"),
                CorpseBinding.deathList(death, "offhand"));
        NonNullList<ItemStack> equipment = CorpseBinding.getCorpseEquipment(corpse);
        if (derived.size() == equipment.size()) {
            boolean matches = true;
            for (int i = 0; i < derived.size(); i++) {
                matches &= ItemStack.matches(derived.get(i), equipment.get(i));
            }
            if (matches) {
                return;
            }
        }
        NonNullList<ItemStack> deathEquipment = CorpseBinding.deathList(death, "equipment");
        for (int i = 0; i < Math.min(deathEquipment.size(), derived.size()); i++) {
            deathEquipment.set(i, derived.get(i).copy());
        }
        CorpseBinding.setCorpseEquipment(corpse, derived);
    }

    private static void notifySocialMods(ServerLevel level, ServerPlayer player, Entity corpse, McaCorpseData data) {
        double radius = ConfigAccess.dbl(McaCorpsesConfig.SERVER.witnessRadius, 16.0);
        boolean requireLos = ConfigAccess.bool(McaCorpsesConfig.SERVER.requireLineOfSightForWitnesses, true);
        List<LivingEntity> witnesses = WitnessScanner.findWitnesses(level, corpse, player, radius, requireLos);

        boolean crimeReported = ConfigAccess.bool(McaCorpsesConfig.SERVER.enableCrimeHooks, true)
                && CrimeBridge.reportCorpseTheft(player, corpse, data, level, witnesses);
        if (!crimeReported
                && ConfigAccess.bool(McaCorpsesConfig.SERVER.enableReputationHooks, true)
                && ReputationBridge.isAvailable()) {
            ReputationBridge.recordCorpseLooted(level, player, corpse, data,
                    witnesses.stream().map(Entity::getUUID).toList());
        }
    }

    private static Map<CompoundTag, Integer> inventoryCounts(Entity corpse) {
        Map<CompoundTag, Integer> counts = new HashMap<>();
        Object death = CorpseBinding.getDeath(corpse);
        if (death != null) {
            for (String list : LOOT_LISTS) {
                for (ItemStack stack : CorpseBinding.deathList(death, list)) {
                    if (!stack.isEmpty()) {
                        CompoundTag key = stack.save(new CompoundTag());
                        key.remove("Count");
                        counts.merge(key, stack.getCount(), Integer::sum);
                    }
                }
            }
        }
        return counts;
    }
}
