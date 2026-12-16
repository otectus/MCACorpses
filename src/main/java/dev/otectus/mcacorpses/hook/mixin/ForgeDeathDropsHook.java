package dev.otectus.mcacorpses.hook.mixin;

import dev.otectus.mcacorpses.event.VillagerCorpseDeathHandler;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

/** Forge has no post-dispatch event for the final drop list and cancellation decision. */
@Mixin(value = ForgeHooks.class, remap = false)
public abstract class ForgeDeathDropsHook {
    @Inject(method = "onLivingDrops", at = @At("RETURN"), require = 1)
    private static void mcacorpses$afterLivingDrops(
            LivingEntity entity, DamageSource source, Collection<ItemEntity> drops,
            int looting, boolean recentlyHit, CallbackInfoReturnable<Boolean> result) {
        VillagerCorpseDeathHandler.afterLivingDrops(entity, drops, result.getReturnValueZ());
    }
}
