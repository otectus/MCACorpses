package dev.otectus.mcacorpses.integration.mobcompat;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.VillagerKind;
import dev.otectus.mcacorpses.util.ConfigAccess;
import dev.otectus.mcacorpses.util.ModIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reflective bridge to MCA: Mob Compatibility (`mcamobcompat`).
 * Never imports any `mcamobcompat` class directly.
 */
public final class MobCompatBridge {

    private static final String PROXY_SCOREBOARD_TAG = "mcamobcompat_proxy";
    private static final String PROXY_GUARD_UUID_KEY = "mcamobcompat:guard";

    private static final String API_CLASS = "dev.otectus.mcamobcompat.api.MobCompatibilityAPI";
    private static final String INFO_CLASS = "dev.otectus.mcamobcompat.api.CharacterInfo";
    private static final String ROLE_CLASS = "dev.otectus.mcamobcompat.character.CharacterRole";

    private static volatile boolean resolved;
    private static volatile boolean available;
    private static volatile Method isCharacterActor;
    private static volatile Method characterIdentity;
    private static volatile Method characterInfo;
    private static volatile Method infoAdapter;
    private static volatile Method infoStanding;
    private static volatile Method infoCharacter;
    private static volatile Method roleOf;
    private static volatile Method roleOutfit;

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    public record BridgedDeathContext(
            VillagerKind kind,
            Mob proxyVillager,
            UUID canonicalCharacterUuid,
            boolean hostile,
            String roleOutfit) {
    }

    private MobCompatBridge() {
    }

    public static void resolve() {
        if (resolved) {
            return;
        }
        if (!ModList.get().isLoaded(ModIds.MOB_COMPAT)) {
            resolved = true;
            available = false;
            return;
        }
        try {
            ClassLoader cl = MobCompatBridge.class.getClassLoader();
            Class<?> api = Class.forName(API_CLASS, false, cl);
            Class<?> info = Class.forName(INFO_CLASS, false, cl);
            isCharacterActor = api.getMethod("isCharacterActor", Entity.class);
            characterIdentity = api.getMethod("characterIdentity", Entity.class);
            characterInfo = api.getMethod("characterInfo", Entity.class);
            infoAdapter = info.getMethod("adapter");
            infoStanding = info.getMethod("standing");
            infoCharacter = info.getMethod("character");

            try {
                Class<?> role = Class.forName(ROLE_CLASS, false, cl);
                roleOf = role.getMethod("of", ResourceLocation.class);
                roleOutfit = role.getMethod("outfit", UUID.class);
            } catch (Throwable ignored) {
            }
            available = true;
        } catch (Throwable t) {
            warnOnce("resolve", t);
            available = false;
        }
        resolved = true;
    }

    public static boolean isAvailable() {
        resolve();
        return available;
    }

    /**
     * Hidden MCA villager proxies created by MobCompat must NEVER spawn a standalone corpse on their own.
     */
    public static boolean isHiddenProxy(Entity entity) {
        if (entity == null) {
            return false;
        }
        return entity.getTags().contains(PROXY_SCOREBOARD_TAG)
                || entity.getPersistentData().hasUUID(PROXY_GUARD_UUID_KEY);
    }

    public static Optional<BridgedDeathContext> resolveActorDeath(Entity actor) {
        if (actor == null || !ConfigAccess.bool(McaCorpsesConfig.COMMON.enableMobCompat, true)) {
            return Optional.empty();
        }
        resolve();
        if (!available || isCharacterActor == null || characterIdentity == null || characterInfo == null) {
            return Optional.empty();
        }
        try {
            if (!Boolean.TRUE.equals(isCharacterActor.invoke(null, actor))) {
                return Optional.empty();
            }
            Object optIdentity = characterIdentity.invoke(null, actor);
            if (!(optIdentity instanceof Optional<?> idOpt) || idOpt.isEmpty() || !(idOpt.get() instanceof Mob proxy)) {
                return Optional.empty();
            }
            Object optInfo = characterInfo.invoke(null, actor);
            if (!(optInfo instanceof Optional<?> infoOpt) || infoOpt.isEmpty()) {
                return Optional.empty();
            }
            Object info = infoOpt.get();
            String adapter = String.valueOf(infoAdapter.invoke(info));
            String standing = String.valueOf(infoStanding.invoke(info));
            UUID canonicalUuid = (UUID) infoCharacter.invoke(info);

            VillagerKind kind = mapAdapter(adapter);
            if (kind == null) {
                return Optional.empty();
            }
            boolean hostile = "HOSTILE".equals(standing) || kind.isHostileByKind();
            String outfit = resolveOutfit(actor, canonicalUuid);
            return Optional.of(new BridgedDeathContext(kind, proxy, canonicalUuid, hostile, outfit));
        } catch (Throwable t) {
            warnOnce("resolveActorDeath", t);
            return Optional.empty();
        }
    }

    private static VillagerKind mapAdapter(String adapter) {
        if (adapter == null) {
            return null;
        }
        return switch (adapter) {
            case "mcamobcompat:guardvillagers" -> VillagerKind.BRIDGED_GUARD;
            case "mcamobcompat:recruits" -> VillagerKind.BRIDGED_RECRUIT;
            case "mcamobcompat:workers" -> VillagerKind.BRIDGED_WORKER;
            case "mcamobcompat:wandering_traders" -> VillagerKind.BRIDGED_TRADER;
            case "mcamobcompat:pillagers" -> VillagerKind.BRIDGED_PILLAGER;
            default -> null;
        };
    }

    private static String resolveOutfit(Entity actor, UUID characterUuid) {
        if (roleOf == null || roleOutfit == null || characterUuid == null) {
            return null;
        }
        try {
            Object role = roleOf.invoke(null, EntityType.getKey(actor.getType()));
            if (role == null) {
                return null;
            }
            Object outfit = roleOutfit.invoke(role, characterUuid);
            return outfit instanceof String s && !s.isBlank() ? s : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void warnOnce(String key, Throwable t) {
        if (WARNED.add(key)) {
            McaCorpses.LOGGER.warn("MobCompatBridge '{}' failed; degrading safely.", key, t);
        }
    }
}
