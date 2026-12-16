package dev.otectus.mcacorpses.hook.mixin;

import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.hook.Hooks;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Pseudo
@Mixin(targets = {
        "forge.net.conczin.mca.entity.ai.Relationship",
        "forge.net.mca.entity.ai.Relationship",
        "net.conczin.mca.entity.ai.Relationship",
        "net.mca.entity.ai.Relationship"
}, remap = false)
public abstract class McaHeadstoneHook {

    @ModifyVariable(method = "onDeath(Lnet/minecraft/world/damagesource/DamageSource;)V",
            at = @At(value = "STORE", ordinal = 0), ordinal = 0, remap = false, require = 0)
    private Optional<BlockPos> mcacorpses$skipEmptyHeadstone(Optional<BlockPos> headstone) {
        // The first Optional stored by onDeath holds the nearby empty grave, if one was found.
        Hooks.called(Hooks.MCA_HEADSTONES);
        return ConfigAccess.bool(McaCorpsesConfig.SERVER.disableMcaHeadstones, false)
                ? Optional.empty() : headstone;
    }

    @Inject(method = "placeTombstone(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Ljava/util/Optional;",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void mcacorpses$skipHeadstonePlacement(ServerLevel level, BlockPos pos,
                                                  CallbackInfoReturnable<Optional<BlockPos>> cir) {
        if (ConfigAccess.bool(McaCorpsesConfig.SERVER.disableMcaHeadstones, false)) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
