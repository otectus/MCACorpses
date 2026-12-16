package dev.otectus.mcacorpses.hook.mixin;

import dev.otectus.mcacorpses.event.CorpseLootingHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Covers every vanilla menu click mode, including shift-click, swaps, and taking an item onto the cursor. */
@Mixin(value = AbstractContainerMenu.class, remap = false)
public abstract class CorpseMenuClickHook {
    @Unique
    private CorpseLootingHandler.LootAction mcacorpses$lootAction;

    @Inject(method = {"clicked", "m_150399_"}, at = @At("HEAD"), require = 1)
    private void mcacorpses$beforeClick(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) {
            mcacorpses$lootAction = CorpseLootingHandler.begin(serverPlayer, (AbstractContainerMenu) (Object) this);
        }
    }

    @Inject(method = {"clicked", "m_150399_"}, at = @At("RETURN"), require = 1)
    private void mcacorpses$afterClick(int slot, int button, ClickType type, Player player, CallbackInfo ci) {
        CorpseLootingHandler.LootAction action = mcacorpses$lootAction;
        mcacorpses$lootAction = null;
        CorpseLootingHandler.finish(action);
    }
}
