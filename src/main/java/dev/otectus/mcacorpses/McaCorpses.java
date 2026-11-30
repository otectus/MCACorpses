package dev.otectus.mcacorpses;

import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.hook.Hooks;
import dev.otectus.mcacorpses.integration.crime.CrimeBridge;
import dev.otectus.mcacorpses.integration.curios.CuriosCompat;
import dev.otectus.mcacorpses.integration.guardvillagers.GuardVillagersCompat;
import dev.otectus.mcacorpses.integration.mobcompat.MobCompatBridge;
import dev.otectus.mcacorpses.integration.recruits.RecruitsCompat;
import dev.otectus.mcacorpses.integration.reputation.ReputationBridge;
import dev.otectus.mcacorpses.integration.townstead.TownsteadCompat;
import dev.otectus.mcacorpses.mca.McaBinding;
import dev.otectus.mcacorpses.network.CorpsePackets;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * MCA: Corpses — full compatibility between MCA Reborn, Corpse, MCA: Mob Compatibility,
 * Townstead, Villager Recruits/Workers, Guard Villagers, Curios, MCA: Crime, and MCA: Reputation.
 */
@Mod(McaCorpses.MOD_ID)
public final class McaCorpses {

    public static final String MOD_ID = "mcacorpses";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public McaCorpses() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, McaCorpsesConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, McaCorpsesConfig.SERVER_SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, McaCorpsesConfig.CLIENT_SPEC);

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::onCommonSetup);
        modBus.addListener(this::onConfigReload);

        CorpsePackets.register();
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            McaBinding.resolve();
            CorpseBinding.resolve();
            MobCompatBridge.resolve();
            RecruitsCompat.resolve();
            GuardVillagersCompat.resolve();
            TownsteadCompat.resolve();
            CuriosCompat.resolve();
            CrimeBridge.resolve();
            ReputationBridge.resolve();

            LOGGER.info("MCA: Corpses initialized (MCA root={}, Corpse bound={}).",
                    McaBinding.packageRoot(), CorpseBinding.isAvailable());
            for (String line : Hooks.describe()) {
                debug("Hook status: {}", line);
            }
        });
    }

    private void onConfigReload(ModConfigEvent.Reloading event) {
        debug("Config reloaded: {}", event.getConfig().getFileName());
    }

    public static ResourceLocation location(String namespace, String path) {
        return new ResourceLocation(namespace, path);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    public static void debug(String message, Object... args) {
        if (ConfigAccess.bool(McaCorpsesConfig.COMMON.debugLogging, false)) {
            LOGGER.info("[MCA: Corpses] " + message, args);
        }
    }
}
