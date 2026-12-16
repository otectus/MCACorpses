package dev.otectus.mcacorpses.hook.mixin;

import dev.otectus.mcacorpses.event.VillagerCorpseDeathHandler;
import dev.otectus.mcacorpses.hook.Hooks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses Villager Recruits' own {@code RecruitCorpseSpawner} when MCA: Corpses is collecting the drops. A false result
 * makes the native death path emit the recruit inventory through spawnAtLocation.
 */
@Pseudo
@Mixin(targets = "com.talhanation.recruits.compat.corpse.RecruitCorpseSpawner", remap = false)
public abstract class RecruitsCorpseHook {

    @Inject(method = "spawnCorpse", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void mcacorpses$suppressRecruitCorpse(
            @Coerce Entity entity,
            CallbackInfoReturnable<Boolean> cir) {
        Hooks.called(Hooks.RECRUITS_CORPSE_SPAWNER);
        if (entity != null && entity.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)
                && VillagerCorpseDeathHandler.isCollectingRecruitDrops(entity.getUUID())) {
            cir.setReturnValue(false);
        }
    }

    @Redirect(method = "spawnCorpse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),
            remap = false, require = 0)
    private static boolean mcacorpses$captureRecruitInventoryDev(ServerLevel level, Entity corpse,
                                                               @Coerce Entity recruit) {
        return VillagerCorpseDeathHandler.captureRecruitCorpse(recruit, corpse) || level.addFreshEntity(corpse);
    }

    @Redirect(method = "spawnCorpse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;m_7967_(Lnet/minecraft/world/entity/Entity;)Z"),
            remap = false, require = 0)
    private static boolean mcacorpses$captureRecruitInventorySrg(ServerLevel level, Entity corpse,
                                                               @Coerce Entity recruit) {
        return VillagerCorpseDeathHandler.captureRecruitCorpse(recruit, corpse) || level.addFreshEntity(corpse);
    }
}
