package dev.otectus.mcacorpses.integration.mobcompat;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.McaCorpsesConfig;
import dev.otectus.mcacorpses.corpse.VillagerKind;
import dev.otectus.mcacorpses.util.ConfigAccess;
import dev.otectus.mcacorpses.util.ModIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLEnvironment;

import java.lang.reflect.Method;
import java.util.Collection;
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
    private static volatile Method infoActor;
    private static volatile Method actorOwner;
    private static volatile Method infoLifecycle;
    private static volatile Method infoLawEnforcement;
    private static volatile Method adapterOf;
    private static volatile Method adapterId;
    private static volatile Method adapterStanding;
    private static volatile Method appearanceMode;
    private static volatile Method capabilities;
    private static volatile Method inspectRole;
    private static volatile Method nativeOwner;
    private static volatile Object serverConfig;
    private static volatile Object clientConfig;
    private static boolean clientRendererResolved;
    private static Method renderDetached;
    private static volatile Method roleOf;
    private static volatile Method roleOutfit;

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    public record BridgedDeathContext(
            VillagerKind kind,
            Mob proxyVillager,
            UUID canonicalCharacterUuid,
            boolean hostile,
            String roleOutfit,
            boolean mcaAppearance,
            boolean roleOutfits,
            UUID owner) {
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
            infoActor = info.getMethod("actor");
            infoLifecycle = info.getMethod("lifecycle");
            try {
                infoLawEnforcement = info.getMethod("lawEnforcement");
            } catch (NoSuchMethodException ignored) {
                // Older MobCompat releases do not identify law enforcement.
            }
            actorOwner = api.getMethod("getOwner", Entity.class);

            try {
                Class<?> bridge = Class.forName("dev.otectus.mcamobcompat.character.CharacterBridge", false, cl);
                Class<?> adapter = Class.forName("dev.otectus.mcamobcompat.character.NativeCharacterAdapter", false, cl);
                adapterOf = bridge.getMethod("adapterOf", Entity.class);
                appearanceMode = adapter.getMethod("appearanceMode");
                capabilities = adapter.getMethod("capabilities", Mob.class);
                adapterId = adapter.getMethod("id");
                adapterStanding = adapter.getMethod("standing", Mob.class);
                Class<?> config = Class.forName("dev.otectus.mcamobcompat.McaMobCompatConfig", false, cl);
                serverConfig = config.getField("SERVER").get(null);
                clientConfig = config.getField("CLIENT").get(null);
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Older builds still supply character identity and standing.
            }

            if (adapterOf != null) {
                try {
                    inspectRole = adapterOf.getReturnType().getMethod("inspect", Mob.class);
                    nativeOwner = inspectRole.getReturnType().getMethod("owner");
                } catch (ReflectiveOperationException | LinkageError ignored) {
                    // Fall back to the generic ownership query.
                }
            }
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

    public static boolean isActiveGuard(Entity actor) {
        if (!(actor instanceof Mob) || !ConfigAccess.bool(McaCorpsesConfig.COMMON.enableMobCompat, true)) return false;
        resolve();
        if (!available || infoLawEnforcement == null) return false;
        try {
            var info = ((Optional<?>) characterInfo.invoke(null, actor)).orElse(null);
            return info != null && actor.getUUID().equals(infoActor.invoke(info))
                    && "ACTIVE".equals(String.valueOf(infoLifecycle.invoke(info)))
                    && !"HOSTILE".equals(String.valueOf(infoStanding.invoke(info)))
                    && Boolean.TRUE.equals(infoLawEnforcement.invoke(info));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            warnOnce("isActiveGuard", failure);
            return false;
        }
    }

    public static Optional<BridgedDeathContext> resolveActorDeath(Entity actor) {
        if (!(actor instanceof Mob mob) || !ConfigAccess.bool(McaCorpsesConfig.COMMON.enableMobCompat, true)) {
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
            Optional<?> identity = (Optional<?>) characterIdentity.invoke(null, actor);
            Mob proxy = identity.orElse(null) instanceof Mob person ? person : null;
            Optional<?> optInfo = (Optional<?>) characterInfo.invoke(null, actor);
            Object info = optInfo.orElse(null);
            if (info != null) {
                String lifecycle = String.valueOf(infoLifecycle.invoke(info));
                if (!actor.getUUID().equals(infoActor.invoke(info))
                        || !(lifecycle.equals("ACTIVE") || lifecycle.equals("WAITING") || lifecycle.equals("SUSPENDED"))) {
                    return Optional.empty();
                }
            }

            Object adapter = adapterOf == null ? null : adapterOf.invoke(null, mob);
            Object adapterIdValue = info != null ? infoAdapter.invoke(info)
                    : adapter != null && adapterId != null ? adapterId.invoke(adapter) : null;
            Object standing = info != null ? infoStanding.invoke(info)
                    : adapter != null && adapterStanding != null ? adapterStanding.invoke(adapter, mob) : null;
            VillagerKind kind = mapAdapter(String.valueOf(adapterIdValue));
            UUID canonicalUuid = info == null ? actor.getUUID() : (UUID) infoCharacter.invoke(info);
            boolean hostile = "HOSTILE".equals(String.valueOf(standing));
            boolean useMca = proxy != null && usesMcaAppearance(adapter, mob);
            boolean outfits = useMca && configFlag(serverConfig, "roleOutfits");
            String outfit = outfits ? resolveOutfit(actor, canonicalUuid) : null;
            return Optional.of(new BridgedDeathContext(kind, proxy, canonicalUuid,
                    hostile || kind.isHostileByKind(), outfit, useMca, outfits, resolveOwner(adapter, mob)));
        } catch (Throwable t) {
            warnOnce("resolveActorDeath", t);
            return Optional.empty();
        }
    }

    private static VillagerKind mapAdapter(String adapter) {
        return switch (adapter) {
            case "mcamobcompat:guardvillagers" -> VillagerKind.BRIDGED_GUARD;
            case "mcamobcompat:recruits" -> VillagerKind.BRIDGED_RECRUIT;
            case "mcamobcompat:workers" -> VillagerKind.BRIDGED_WORKER;
            case "mcamobcompat:wandering_traders" -> VillagerKind.BRIDGED_TRADER;
            case "mcamobcompat:pillagers" -> VillagerKind.BRIDGED_PILLAGER;
            default -> VillagerKind.BRIDGED_CHARACTER;
        };
    }

    private static boolean usesMcaAppearance(Object adapter, Mob actor) throws ReflectiveOperationException {
        if (adapterOf == null || appearanceMode == null || capabilities == null) {
            return true;
        }
        return adapter != null && "MCA".equals(String.valueOf(appearanceMode.invoke(adapter)))
                && ((Collection<?>) capabilities.invoke(adapter, actor)).stream()
                        .anyMatch(capability -> "MCA_APPEARANCE".equals(String.valueOf(capability)));
    }

    private static UUID resolveOwner(Object adapter, Mob actor) {
        try {
            if (adapter != null && inspectRole != null && nativeOwner != null) {
                Object role = inspectRole.invoke(adapter, actor);
                if (role != null && nativeOwner.invoke(role) instanceof UUID owner) {
                    return owner;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            warnOnce("nativeOwner", failure);
        }
        try {
            Optional<?> owner = (Optional<?>) actorOwner.invoke(null, actor);
            return (UUID) owner.orElse(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            warnOnce("actorOwner", failure);
            return null;
        }
    }

    public static boolean usesNativeClientAppearance(ResourceLocation actorType) {
        resolve();
        if (!configFlag(clientConfig, "mcaAppearance")) {
            return true;
        }
        if (Boolean.TRUE.equals(configValue(clientConfig, "keepOriginalGuardRecruitWorkerModels"))
                && java.util.Set.of("guardvillagers", "recruits", "workers").contains(actorType.getNamespace())) {
            return true;
        }
        Object configured = configValue(clientConfig, "nativeRenderTypes");
        return configured instanceof Collection<?> types && types.stream()
                .anyMatch(type -> type instanceof String id && actorType.equals(ResourceLocation.tryParse(id.trim())));
    }

    public static boolean showsRoleOutfits() {
        return configFlag(clientConfig, "roleOutfits");
    }

    /** Called from the client render path only. Older Mob Compat builds use the regular MCA renderer. */
    public static boolean renderDetachedCharacter(
            LivingEntity actor, LivingEntity identity,
            UUID character, boolean outfits, Object poseStack, Object buffers, int light) {
        if (FMLEnvironment.dist != Dist.CLIENT) {
            return false;
        }
        if (!clientRendererResolved) {
            clientRendererResolved = true;
            if (isAvailable()) {
                try {
                    ClassLoader loader = MobCompatBridge.class.getClassLoader();
                    Class<?> render = Class.forName("dev.otectus.mcamobcompat.client.CharacterRenderHandler", false, loader);
                    Class<?> poses = Class.forName("com.mojang.blaze3d.vertex.PoseStack", false, loader);
                    Class<?> buffersType = Class.forName("net.minecraft.client.renderer.MultiBufferSource", false, loader);
                    renderDetached = render.getMethod("renderDetachedCharacter", LivingEntity.class, LivingEntity.class,
                            UUID.class, boolean.class, poses, buffersType, int.class);
                } catch (ReflectiveOperationException | LinkageError ignored) {
                    // This build has no detached rendering integration.
                }
            }
        }
        if (renderDetached == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(renderDetached.invoke(null, actor, identity, character, outfits,
                    poseStack, buffers, light));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            warnOnce("renderDetachedCharacter", failure);
            return false;
        }
    }

    private static boolean configFlag(Object config, String field) {
        return !Boolean.FALSE.equals(configValue(config, field));
    }

    private static Object configValue(Object config, String field) {
        if (config != null) {
            try {
                Object value = config.getClass().getField(field).get(config);
                if (value instanceof net.minecraftforge.common.ForgeConfigSpec.ConfigValue<?> option) {
                    return option.get();
                }
            } catch (ReflectiveOperationException | IllegalStateException | LinkageError ignored) {
                // The setting is absent on this build.
            }
        }
        return null;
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
