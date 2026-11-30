package dev.otectus.mcacorpses.hook.mixin;

import dev.otectus.mcacorpses.event.VillagerCorpseDeathHandler;
import dev.otectus.mcacorpses.hook.Hooks;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses Villager Recruits' own {@code RecruitCorpseSpawner} when MCA: Corpses has already
 * spawned a unified MCA villager corpse for a bridged recruit.
 */
@Pseudo
@Mixin(targets = "com.talhanation.recruits.compat.corpse.RecruitCorpseSpawner", remap = false)
public abstract class RecruitsCorpseHook {

    @Inject(method = "spawnCorpse", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void mcacorpses$suppressRecruitCorpse(
            @Coerce Entity entity,
            CallbackInfoReturnable<Boolean> cir) {
        Hooks.called(Hooks.RECRUITS_CORPSE_SPAWNER);
        if (entity != null && VillagerCorpseDeathHandler.consumeHandledRecruit(entity.getUUID())) {
            cir.setReturnValue(true);
        }
    }
}
