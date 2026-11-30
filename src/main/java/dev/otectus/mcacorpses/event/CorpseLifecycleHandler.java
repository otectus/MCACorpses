package dev.otectus.mcacorpses.event;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.CorpseBinding;
import dev.otectus.mcacorpses.corpse.CorpseTimerPolicy;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.network.CorpseAppearancePacket;
import dev.otectus.mcacorpses.network.CorpsePackets;
import dev.otectus.mcacorpses.util.ConfigAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Syncs MCA corpse appearance to newly tracking players and enforces custom skeleton-decay and
 * despawn timer overrides before {@code CorpseEntity.tick()} runs.
 */
@Mod.EventBusSubscriber(modid = McaCorpses.MOD_ID)
public final class CorpseLifecycleHandler {

    private static final Map<UUID, Entity> ACTIVE_CORPSES = new ConcurrentHashMap<>();

    private CorpseLifecycleHandler() {
    }

    public static int activeCorpseCount() {
        return ACTIVE_CORPSES.size();
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Entity target = event.getTarget();
        McaCorpseData data = McaCorpseData.read(target);
        if (data != null) {
            CorpsePackets.sendToPlayer(player, CorpseAppearancePacket.from(target.getId(), data));
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && McaCorpseData.isMcaCorpse(event.getEntity())) {
            ACTIVE_CORPSES.put(event.getEntity().getUUID(), event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide()) {
            ACTIVE_CORPSES.remove(event.getEntity().getUUID());
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.START
                || event.level.isClientSide()
                || !(event.level instanceof ServerLevel serverLevel)
                || ACTIVE_CORPSES.isEmpty()) {
            return;
        }

        int skelOverride = ConfigAccess.integer(McaCorpsesConfig.SERVER.villagerSkeletonTime, -1);
        int emptyOverride = ConfigAccess.integer(McaCorpsesConfig.SERVER.villagerEmptyDespawnTime, -1);
        int forceOverride = ConfigAccess.integer(McaCorpsesConfig.SERVER.villagerForceDespawnTime, -1);

        if (!CorpseTimerPolicy.hasOverride(skelOverride, emptyOverride, forceOverride)) {
            return;
        }

        CorpseBinding.CorpseConfigSnapshot corpseCfg = CorpseBinding.serverConfig();
        for (Entity corpse : List.copyOf(ACTIVE_CORPSES.values())) {
            if (corpse.level() != serverLevel) {
                continue;
            }
            if (corpse.isRemoved()) {
                ACTIVE_CORPSES.remove(corpse.getUUID());
                continue;
            }
            McaCorpseData data = McaCorpseData.read(corpse);
            if (data == null) {
                ACTIVE_CORPSES.remove(corpse.getUUID());
                continue;
            }
            boolean empty = CorpseBinding.isEmpty(corpse);
            CorpseTimerPolicy.TickDecision decision = CorpseTimerPolicy.evaluate(
                    data.mcaAge(),
                    data.mcaEmptyAge(),
                    empty,
                    corpseCfg.skeletonTime(),
                    corpseCfg.emptyDespawnTime(),
                    corpseCfg.forceDespawnTime(),
                    skelOverride,
                    emptyOverride,
                    forceOverride);

            data.setMcaAge(decision.nextAge());
            data.setMcaEmptyAge(decision.nextEmptyAge());
            McaCorpseData.write(corpse, data);

            if (decision.shouldDespawn()) {
                corpse.discard();
                ACTIVE_CORPSES.remove(corpse.getUUID());
                continue;
            }

            if (CorpseBinding.isSkeleton(corpse) != decision.shouldBeSkeleton()) {
                CorpseBinding.setSkeleton(corpse, decision.shouldBeSkeleton());
            }

            // Align Corpse's native age so CorpseEntity.tick() produces the exact same skeleton state
            // without flickering or triggering Corpse's own despawn timers prematurely.
            boolean canHoldSkeletonAge = corpseCfg.forceDespawnTime() <= 0
                    || corpseCfg.forceDespawnTime() > corpseCfg.skeletonTime();
            int nativeAge = (decision.shouldBeSkeleton() && canHoldSkeletonAge)
                    ? Math.max(0, corpseCfg.skeletonTime())
                    : 0;
            CorpseBinding.syncNativeAges(corpse, nativeAge, -1);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE_CORPSES.clear();
    }
}
