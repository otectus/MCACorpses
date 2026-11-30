package dev.otectus.mcacorpses.corpse;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.network.CorpseAppearancePacket;
import dev.otectus.mcacorpses.network.CorpsePackets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Spawns real Corpse mod {@code CorpseEntity} instances populated with MCA villager metadata and inventory.
 * Deliberately does NOT call Corpse's {@code DeathManager.addDeath}, keeping player death history clean.
 */
public final class McaCorpseSpawner {

    private McaCorpseSpawner() {
    }

    public static Entity spawn(
            ServerLevel level,
            Vec3 pos,
            float yRot,
            McaCorpseData data,
            InventoryClassifier.CorpseInventoryLayout layout) {
        if (level == null || pos == null || data == null || layout == null) {
            return null;
        }
        if (!CorpseBinding.isAvailable()) {
            McaCorpses.LOGGER.warn("CorpseBinding is unavailable; cannot spawn MCA villager corpse for {}.",
                    data.villagerUuid());
            return null;
        }

        String dimension = level.dimension().location().toString();
        long timestamp = System.currentTimeMillis();
        Object death = CorpseBinding.createDeath(
                data.villagerUuid(),
                data.villagerName(),
                layout.mainInventory(),
                layout.armorInventory(),
                layout.offHandInventory(),
                layout.additionalItems(),
                layout.equipment(),
                pos.x,
                pos.y,
                pos.z,
                dimension,
                timestamp);
        if (death == null) {
            return null;
        }

        Entity corpse = CorpseBinding.createCorpseEntity(
                level,
                death,
                data.villagerUuid(),
                data.villagerName(),
                layout.equipment(),
                pos.x,
                pos.y,
                pos.z,
                yRot);
        if (corpse == null) {
            return null;
        }

        McaCorpseData.write(corpse, data);
        if (!level.addFreshEntity(corpse)) {
            return null;
        }

        CorpsePackets.sendToTracking(corpse, CorpseAppearancePacket.from(corpse.getId(), data));
        McaCorpses.debug("Spawned MCA corpse {} for {} ({}, {})",
                corpse.getUUID(), data.villagerName(), data.kind(), data.villagerUuid());
        return corpse;
    }
}
