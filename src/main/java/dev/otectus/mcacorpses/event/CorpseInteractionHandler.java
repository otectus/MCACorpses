package dev.otectus.mcacorpses.event;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.corpse.StaffOfLifeRevival;
import dev.otectus.mcacorpses.mca.McaEntities;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Handles player interactions with MCA villager corpses:
 * 1) Staff of Life direct revival (enabled by default, configurable);
 * 2) Opening an MCA villager corpse even when Corpse's {@code onlyOwnerAccess} is enabled.
 */
@Mod.EventBusSubscriber(modid = McaCorpses.MOD_ID)
public final class CorpseInteractionHandler {

    private CorpseInteractionHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (!CorpseBinding.isCorpseEntity(target)) {
            return;
        }
        Player player = event.getEntity();
        ItemStack held = event.getItemStack();

        // On client, if this is a CorpseEntity and either Staff of Life is held or we don't have
        // PersistentData synced, let server handle Staff of Life cleanly without offhand double-fire.
        if (event.getLevel().isClientSide()) {
            if (McaEntities.isStaffOfLife(held)
                    && ConfigAccess.bool(McaCorpsesConfig.SERVER.enableStaffOfLifeRevival, true)) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
            return;
        }

        McaCorpseData data = McaCorpseData.read(target);
        if (data == null || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        if (McaEntities.isStaffOfLife(held)
                && ConfigAccess.bool(McaCorpsesConfig.SERVER.enableStaffOfLifeRevival, true)) {
            StaffOfLifeRevival.tryRevive(serverPlayer, event.getHand(), held, target, data);
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        if (CorpseBinding.serverConfig().onlyOwnerAccess()
                && (serverPlayer.getUUID().equals(data.owner())
                        || ConfigAccess.bool(McaCorpsesConfig.SERVER.allowNonOwnerAccess, true))) {
            if (CorpseBinding.openCorpseGui(serverPlayer, target)) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }
    }
}
