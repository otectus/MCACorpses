package dev.otectus.mcacorpses.integration.reputation;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.McaCorpseData;
import dev.otectus.mcacorpses.mca.McaBinding;
import dev.otectus.mcacorpses.util.ConfigAccess;
import dev.otectus.mcacorpses.util.ModIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Optional bridge to MCA: Reputation (`mcareputation`).
 * Drift-checks Reputation's capability set at startup per family compatibility rules, and records
 * {@code mcacorpses:corpse_looted} (when Crime is absent/disabled) and {@code mcacorpses:villager_revived}.
 */
public final class ReputationBridge {

    private static final String API_CLASS = "dev.otectus.mcareputation.api.McaReputationApi";
    private static final String REQUEST_CLASS = "dev.otectus.mcareputation.api.ReputationRequest";
    private static final String BUILDER_CLASS = "dev.otectus.mcareputation.api.ReputationRequest$Builder";
    private static final String CAPABILITIES_CLASS = "dev.otectus.mcareputation.api.ReputationCapabilities";
    private static final String COMMUNITY_KEY_CLASS = "dev.otectus.mcareputation.community.CommunityKey";
    private static final String SUBJECT_CLASS = "dev.otectus.mcareputation.incident.IncidentSubject";

    private static final ResourceLocation SOURCE_ID = McaCorpses.id("corpses");
    private static final ResourceLocation INCIDENT_LOOTED = McaCorpses.id("corpse_looted");
    private static final ResourceLocation INCIDENT_REVIVED = McaCorpses.id("villager_revived");

    private static volatile boolean resolved;
    private static volatile boolean available;
    private static volatile boolean driftChecked;

    private static volatile Method apiRecord;
    private static volatile Method apiCapabilities;
    private static volatile Method capsFeatures;
    private static volatile Method capsEnabled;
    private static volatile Method communityKeyOf;
    private static volatile Method subjectVillager;
    private static volatile Method requestBuilder;
    private static volatile Method builderDedupeKey;
    private static volatile Method builderSubject;
    private static volatile Method builderWitnesses;
    private static volatile Method builderGameTime;
    private static volatile Method builderBuild;

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private ReputationBridge() {
    }

    public static void resolve() {
        if (resolved) {
            return;
        }
        if (!ModList.get().isLoaded(ModIds.MCA_REPUTATION)) {
            resolved = true;
            available = false;
            return;
        }
        try {
            ClassLoader cl = ReputationBridge.class.getClassLoader();
            Class<?> api = Class.forName(API_CLASS, false, cl);
            Class<?> request = Class.forName(REQUEST_CLASS, false, cl);
            Class<?> builder = Class.forName(BUILDER_CLASS, false, cl);
            Class<?> caps = Class.forName(CAPABILITIES_CLASS, false, cl);
            Class<?> communityKey = Class.forName(COMMUNITY_KEY_CLASS, false, cl);
            Class<?> subject = Class.forName(SUBJECT_CLASS, false, cl);

            apiRecord = api.getMethod("record", request);
            apiCapabilities = api.getMethod("capabilities", MinecraftServer.class);
            capsFeatures = caps.getMethod("features");
            capsEnabled = caps.getMethod("enabled");
            communityKeyOf = communityKey.getMethod("of", ResourceLocation.class, int.class);
            subjectVillager = subject.getMethod("villager", UUID.class, String.class, String.class);
            requestBuilder = request.getMethod("builder", MinecraftServer.class, UUID.class,
                    communityKey, ResourceLocation.class, ResourceLocation.class);
            builderDedupeKey = builder.getMethod("dedupeKey", String.class);
            builderSubject = builder.getMethod("subject", subject);
            builderWitnesses = builder.getMethod("witnesses", Iterable.class);
            builderGameTime = builder.getMethod("gameTime", long.class);
            builderBuild = builder.getMethod("build");
            available = true;
        } catch (Throwable t) {
            warnOnce("resolve", t);
            available = false;
        }
        resolved = true;
    }

    public static void checkCapabilities(MinecraftServer server) {
        if (driftChecked || server == null || !isAvailable() || apiCapabilities == null || capsFeatures == null) {
            return;
        }
        driftChecked = true;
        try {
            Object caps = apiCapabilities.invoke(null, server);
            if (caps == null) {
                return;
            }
            Object rawFeatures = capsFeatures.invoke(caps);
            boolean enabled = Boolean.TRUE.equals(capsEnabled.invoke(caps));
            if (rawFeatures instanceof Set<?> features && !features.contains("standing_change")) {
                McaCorpses.LOGGER.warn("MCA: Reputation missing expected capability 'standing_change'; standing hooks may degrade.");
            }
            McaCorpses.debug("Verified MCA: Reputation capabilities (enabled={}).", enabled);
        } catch (Throwable t) {
            warnOnce("checkCapabilities", t);
        }
    }

    public static boolean isAvailable() {
        resolve();
        return available && ConfigAccess.bool(McaCorpsesConfig.COMMON.enableReputation, true);
    }

    public static void recordCorpseLooted(
            ServerLevel level,
            ServerPlayer player,
            Entity corpse,
            McaCorpseData data,
            List<UUID> witnessUuids) {
        recordIncident(level, player, corpse, data, INCIDENT_LOOTED, "victim",
                "loot:" + corpse.getUUID() + ":" + player.getUUID(), witnessUuids);
    }

    public static void recordVillagerRevived(
            ServerLevel level,
            ServerPlayer player,
            Entity corpse,
            McaCorpseData data) {
        recordIncident(level, player, corpse, data, INCIDENT_REVIVED, "beneficiary",
                "revive:" + data.villagerUuid() + ":" + level.getGameTime(), List.of());
    }

    private static void recordIncident(
            ServerLevel level,
            ServerPlayer player,
            Entity anchor,
            McaCorpseData data,
            ResourceLocation incidentType,
            String subjectRole,
            String dedupeKey,
            List<UUID> witnesses) {
        if (level == null || player == null || anchor == null || data == null || !isAvailable()) {
            return;
        }
        checkCapabilities(level.getServer());
        try {
            int villageId = resolveVillageId(anchor, data);
            if (villageId < 0) {
                return;
            }
            Object optKey = communityKeyOf.invoke(null, level.dimension().location(), villageId);
            if (!(optKey instanceof Optional<?> keyOpt) || keyOpt.isEmpty()) {
                return;
            }
            Object builder = requestBuilder.invoke(
                    null, level.getServer(), player.getUUID(), keyOpt.get(), incidentType, SOURCE_ID);
            builderDedupeKey.invoke(builder, dedupeKey);
            builderGameTime.invoke(builder, level.getGameTime());

            String name = data.villagerName().isBlank() ? "Villager" : data.villagerName();
            Object subj = subjectVillager.invoke(null, data.villagerUuid(), name, subjectRole);
            builderSubject.invoke(builder, subj);
            if (witnesses != null && !witnesses.isEmpty()) {
                builderWitnesses.invoke(builder, witnesses);
            }
            Object req = builderBuild.invoke(builder);
            apiRecord.invoke(null, req);
        } catch (Throwable t) {
            warnOnce("recordIncident:" + incidentType, t);
        }
    }

    private static int resolveVillageId(Entity anchor, McaCorpseData data) {
        if (data.homeVillageId().isPresent()) {
            return data.homeVillageId().getAsInt();
        }
        return McaBinding.nearestVillage(anchor).map(McaBinding.VillageRef::id).orElse(-1);
    }

    private static void warnOnce(String key, Throwable t) {
        if (WARNED.add(key)) {
            McaCorpses.LOGGER.warn("ReputationBridge '{}' failed; degrading safely.", key, t);
        }
    }
}
