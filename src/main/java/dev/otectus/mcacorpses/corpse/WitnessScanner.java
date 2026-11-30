package dev.otectus.mcacorpses.corpse;

import dev.otectus.mcacorpses.integration.mobcompat.MobCompatBridge;
import dev.otectus.mcacorpses.mca.McaEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Finds living friendly MCA villager witnesses near a corpse looting event.
 */
public final class WitnessScanner {

    private WitnessScanner() {
    }

    public static List<LivingEntity> findWitnesses(
            ServerLevel level,
            Entity corpse,
            ServerPlayer looter,
            double radius,
            boolean requireLineOfSight) {
        AABB box = corpse.getBoundingBox().inflate(radius);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box, entity ->
                entity.isAlive()
                        && !entity.isSleeping()
                        && McaEntities.isMcaLivingVillager(entity)
                        && !MobCompatBridge.isHiddenProxy(entity)
                        && !McaEntities.isOutlaw(entity)
                        && entity.distanceToSqr(corpse) <= radius * radius);

        if (!requireLineOfSight || looter == null) {
            return candidates;
        }
        return candidates.stream()
                .filter(v -> v.hasLineOfSight(corpse) || v.hasLineOfSight(looter))
                .toList();
    }
}
