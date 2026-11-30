package dev.otectus.mcacorpses.event;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.corpse.InventoryClassifier;
import dev.otectus.mcacorpses.corpse.LootingPolicy;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.corpse.WitnessScanner;
import dev.otectus.mcacorpses.integration.crime.CrimeBridge;
import dev.otectus.mcacorpses.integration.reputation.ReputationBridge;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Watches open MCA corpse GUIs to:
 * 1) sync looted armor/weapons off the rendered corpse in real time, and
 * 2) fire MCA: Crime / MCA: Reputation theft hooks when items are taken from a friendly corpse.
 */
@Mod.EventBusSubscriber(modid = McaCorpses.MOD_ID)
public final class CorpseLootingHandler {

    private static final class OpenSession {
        final ServerPlayer player;
        final AbstractContainerMenu menu;
        final Entity corpse;
        int lastItemCount;
        int lastEquipmentHash;

        OpenSession(ServerPlayer player, AbstractContainerMenu menu, Entity corpse, int itemCount, int eqHash) {
            this.player = player;
            this.menu = menu;
            this.corpse = corpse;
            this.lastItemCount = itemCount;
            this.lastEquipmentHash = eqHash;
        }
    }

    private static final Map<UUID, OpenSession> SESSIONS = new ConcurrentHashMap<>();

    private CorpseLootingHandler() {
    }

    @SubscribeEvent
    public static void onContainerOpen(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Entity corpse = CorpseBinding.getCorpseFromContainer(event.getContainer());
        if (corpse == null || !McaCorpseData.isMcaCorpse(corpse)) {
            return;
        }
        int count = totalItemCount(corpse);
        int eqHash = equipmentHash(corpse);
        SESSIONS.put(player.getUUID(), new OpenSession(player, event.getContainer(), corpse, count, eqHash));
    }

    @SubscribeEvent
    public static void onContainerClose(PlayerContainerEvent.Close event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            OpenSession session = SESSIONS.remove(player.getUUID());
            if (session != null) {
                evaluateSession(session);
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || SESSIONS.isEmpty()) {
            return;
        }
        for (OpenSession session : List.copyOf(SESSIONS.values())) {
            if (session.player.isRemoved()
                    || session.player.containerMenu != session.menu
                    || session.corpse.isRemoved()) {
                SESSIONS.remove(session.player.getUUID());
                evaluateSession(session);
                continue;
            }
            evaluateSession(session);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SESSIONS.clear();
    }

    private static void evaluateSession(OpenSession session) {
        if (session.corpse.isRemoved() || !(session.corpse.level() instanceof ServerLevel level)) {
            return;
        }
        if (ConfigAccess.bool(McaCorpsesConfig.SERVER.syncLootedEquipmentVisuals, true)) {
            syncEquipmentVisuals(session);
        }

        int currentCount = totalItemCount(session.corpse);
        if (currentCount < session.lastItemCount) {
            McaCorpseData data = McaCorpseData.read(session.corpse);
            if (data != null) {
                boolean featureEnabled = ConfigAccess.bool(McaCorpsesConfig.SERVER.penalizeLootingFriendlyCorpses, true);
                boolean creativeOrSpec = session.player.isCreative() || session.player.isSpectator();
                if (LootingPolicy.shouldPenalize(
                        featureEnabled,
                        data.hostile(),
                        creativeOrSpec,
                        data.hasLooted(session.player.getUUID()),
                        session.lastItemCount,
                        currentCount)) {
                    data.markLooted(session.player.getUUID());
                    McaCorpseData.write(session.corpse, data);
                    notifySocialMods(level, session.player, session.corpse, data);
                }
            }
        }
        session.lastItemCount = currentCount;
    }

    private static void syncEquipmentVisuals(OpenSession session) {
        Object death = CorpseBinding.getDeath(session.corpse);
        if (death == null) {
            return;
        }
        NonNullList<ItemStack> derived = InventoryClassifier.deriveEquipmentFromDeath(
                CorpseBinding.deathList(death, "main"),
                CorpseBinding.deathList(death, "armor"),
                CorpseBinding.deathList(death, "offhand"));
        int hash = hashList(derived);
        if (hash != session.lastEquipmentHash) {
            session.lastEquipmentHash = hash;
            NonNullList<ItemStack> deathEquipment = CorpseBinding.deathList(death, "equipment");
            for (int i = 0; i < Math.min(deathEquipment.size(), derived.size()); i++) {
                deathEquipment.set(i, derived.get(i).copy());
            }
            CorpseBinding.setCorpseEquipment(session.corpse, derived);
        }
    }

    private static void notifySocialMods(
            ServerLevel level,
            ServerPlayer player,
            Entity corpse,
            McaCorpseData data) {
        double radius = ConfigAccess.dbl(McaCorpsesConfig.SERVER.witnessRadius, 16.0);
        boolean requireLos = ConfigAccess.bool(McaCorpsesConfig.SERVER.requireLineOfSightForWitnesses, true);
        List<LivingEntity> witnesses = WitnessScanner.findWitnesses(level, corpse, player, radius, requireLos);

        boolean crimeReported = false;
        if (ConfigAccess.bool(McaCorpsesConfig.SERVER.enableCrimeHooks, true) && CrimeBridge.isAvailable()) {
            LivingEntity primaryWitness = witnesses.isEmpty() ? null : witnesses.get(0);
            crimeReported = CrimeBridge.reportCorpseTheft(player, primaryWitness, level, witnesses.size());
        }

        // Never double-penalize in Reputation if Crime already recorded and bridged theft.
        if (!crimeReported
                && ConfigAccess.bool(McaCorpsesConfig.SERVER.enableReputationHooks, true)
                && ReputationBridge.isAvailable()) {
            List<UUID> witnessIds = witnesses.stream().map(Entity::getUUID).toList();
            ReputationBridge.recordCorpseLooted(level, player, corpse, data, witnessIds);
        }
    }

    private static int totalItemCount(Entity corpse) {
        Object death = CorpseBinding.getDeath(corpse);
        if (death == null) {
            return 0;
        }
        return countList(CorpseBinding.deathList(death, "main"))
                + countList(CorpseBinding.deathList(death, "armor"))
                + countList(CorpseBinding.deathList(death, "offhand"))
                + countList(CorpseBinding.deathList(death, "additional"));
    }

    private static int countList(List<ItemStack> list) {
        int total = 0;
        for (ItemStack s : list) {
            if (s != null && !s.isEmpty()) {
                total += s.getCount();
            }
        }
        return total;
    }

    private static int equipmentHash(Entity corpse) {
        return hashList(CorpseBinding.getCorpseEquipment(corpse));
    }

    private static int hashList(List<ItemStack> list) {
        int h = 1;
        for (ItemStack s : list) {
            if (s == null || s.isEmpty()) {
                h = 31 * h;
            } else {
                h = 31 * h + s.getItem().hashCode();
                h = 31 * h + s.getCount();
                h = 31 * h + java.util.Objects.hashCode(s.getTag());
            }
        }
        return h;
    }
}
