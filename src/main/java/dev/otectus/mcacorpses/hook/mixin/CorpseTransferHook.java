package dev.otectus.mcacorpses.hook.mixin;

import dev.otectus.mcacorpses.event.CorpseLootingHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Corpse Transfer Items button has its own server packet and does not execute a vanilla menu click. */
@Pseudo
@Mixin(targets = "de.maxhenkel.corpse.net.MessageTransferItems", remap = false)
public abstract class CorpseTransferHook {
    @Unique
    private CorpseLootingHandler.LootAction mcacorpses$transfer;

    @Inject(method = "executeServerSide", at = @At("HEAD"), require = 0)
    private void mcacorpses$beforeTransfer(NetworkEvent.Context context, CallbackInfo ci) {
        ServerPlayer player = context.getSender();
        if (player != null) {
            mcacorpses$transfer = CorpseLootingHandler.begin(player, player.containerMenu);
        }
    }

    @Inject(method = "executeServerSide", at = @At("RETURN"), require = 0)
    private void mcacorpses$afterTransfer(NetworkEvent.Context context, CallbackInfo ci) {
        CorpseLootingHandler.LootAction action = mcacorpses$transfer;
        mcacorpses$transfer = null;
        CorpseLootingHandler.finish(action);
    }
}
