package dev.otectus.mcacorpses.corpse;

import dev.otectus.mcacorpses.McaCorpses;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeConfigSpec;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sole non-mixin class allowed to name `de.maxhenkel.corpse` as string literals.
 * Reaches `CorpseEntity`, `Death`, `Death.Builder`, `ServerConfig`, `Guis`, and `CorpseContainerBase`
 * without any compile-time reference.
 */
public final class CorpseBinding {

    private static final String CORPSE_ENTITY = "de.maxhenkel.corpse.entities.CorpseEntity";
    private static final String DEATH_CLASS = "de.maxhenkel.corpse.corelib.death.Death";
    private static final String DEATH_BUILDER_CLASS = "de.maxhenkel.corpse.corelib.death.Death$Builder";
    private static final String MAIN_CLASS = "de.maxhenkel.corpse.Main";
    private static final String SERVER_CONFIG_CLASS = "de.maxhenkel.corpse.ServerConfig";
    private static final String GUIS_CLASS = "de.maxhenkel.corpse.gui.Guis";
    private static final String CONTAINER_BASE_CLASS = "de.maxhenkel.corpse.gui.CorpseContainerBase";

    private static volatile boolean resolved;
    private static volatile Class<?> corpseEntityClass;
    private static volatile Constructor<?> corpseLevelCtor;
    private static volatile Field corpseDeathField;
    private static volatile Method getDeath;
    private static volatile Method setCorpseUUID;
    private static volatile Method getCorpseUUID;
    private static volatile Method setCorpseName;
    private static volatile Method getCorpseName;
    private static volatile Method setEquipment;
    private static volatile Method getEquipment;
    private static volatile Method setCorpseModel;
    private static volatile Method isSkeleton;
    private static volatile Method setIsSkeleton;
    private static volatile Method isEmpty;
    private static volatile Field corpseAgeField;
    private static volatile Field corpseEmptyAgeField;

    private static volatile Class<?> deathClass;
    private static volatile Method deathFromNbt;
    private static volatile Method deathGetMainInventory;
    private static volatile Method deathGetArmorInventory;
    private static volatile Method deathGetOffHandInventory;
    private static volatile Method deathGetAdditionalItems;
    private static volatile Method deathGetEquipment;
    private static volatile Method deathGetPlayerUUID;
    private static volatile Method deathGetPlayerName;
    private static volatile Method deathGetTimestamp;

    private static volatile Constructor<?> deathBuilderCtor;
    private static volatile Method builderPlayerName;
    private static volatile Method builderMainInventory;
    private static volatile Method builderArmorInventory;
    private static volatile Method builderOffHandInventory;
    private static volatile Method builderAdditionalItems;
    private static volatile Method builderEquipment;
    private static volatile Method builderTimestamp;
    private static volatile Method builderExperience;
    private static volatile Method builderPosX;
    private static volatile Method builderPosY;
    private static volatile Method builderPosZ;
    private static volatile Method builderDimension;
    private static volatile Method builderModel;
    private static volatile Method builderBuild;

    private static volatile Field mainServerConfigField;
    private static volatile Field cfgOnlyOwnerAccess;
    private static volatile Field cfgCorpseDespawnTime;
    private static volatile Field cfgCorpseForceDespawnTime;
    private static volatile Field cfgCorpseSkeletonTime;
    private static volatile Field cfgSpawnCorpseOnFace;
    private static volatile Field cfgRenderEquipment;

    private static volatile Method openCorpseGuiMethod;
    private static volatile Class<?> containerBaseClass;
    private static volatile Method containerGetCorpse;

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    public record CorpseConfigSnapshot(
            boolean onlyOwnerAccess,
            int skeletonTime,
            int emptyDespawnTime,
            int forceDespawnTime,
            boolean spawnOnFace,
            boolean renderEquipment) {
        public static final CorpseConfigSnapshot DEFAULTS =
                new CorpseConfigSnapshot(false, 72000, 1200, -1, false, true);
    }

    private CorpseBinding() {
    }

    public static void resolve() {
        if (resolved) {
            return;
        }
        ClassLoader primary = CorpseBinding.class.getClassLoader();
        resolve(primary);
        if (!hasCoreHandles()) {
            ClassLoader corpseLoader = findCorpseModClassLoader();
            if (corpseLoader != null && corpseLoader != primary) {
                resolved = false;
                resolve(corpseLoader);
            }
        }
        if (!hasCoreHandles()) {
            ClassLoader ctxLoader = Thread.currentThread().getContextClassLoader();
            if (ctxLoader != null && ctxLoader != primary) {
                resolved = false;
                resolve(ctxLoader);
            }
        }
        if (!hasCoreHandles() && WARNED.add("resolve_summary")) {
            McaCorpses.LOGGER.warn(
                    "CorpseBinding incomplete: corpseEntityClass={}, corpseLevelCtor={}, deathClass={}, deathBuilderCtor={}, corpseDeathField={}, primaryLoader={}",
                    corpseEntityClass, corpseLevelCtor, deathClass, deathBuilderCtor, corpseDeathField, primary);
        }
    }

    private static boolean hasCoreHandles() {
        return corpseEntityClass != null && corpseLevelCtor != null && deathBuilderCtor != null && corpseDeathField != null;
    }

    private static ClassLoader findCorpseModClassLoader() {
        try {
            return net.minecraftforge.fml.ModList.get()
                    .getModObjectById(dev.otectus.mcacorpses.util.ModIds.CORPSE)
                    .map(obj -> obj.getClass().getClassLoader())
                    .orElse(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Test-only: clears cached reflective handles before probing another jar. */
    public static void resetForProbe() {
        resolved = false;
        corpseEntityClass = null;
        corpseLevelCtor = null;
        corpseDeathField = null;
        getDeath = null;
        setCorpseUUID = null;
        getCorpseUUID = null;
        setCorpseName = null;
        getCorpseName = null;
        setEquipment = null;
        getEquipment = null;
        setCorpseModel = null;
        isSkeleton = null;
        setIsSkeleton = null;
        isEmpty = null;
        corpseAgeField = null;
        corpseEmptyAgeField = null;
        deathClass = null;
        deathFromNbt = null;
        deathGetMainInventory = null;
        deathGetArmorInventory = null;
        deathGetOffHandInventory = null;
        deathGetAdditionalItems = null;
        deathGetEquipment = null;
        deathGetPlayerUUID = null;
        deathGetPlayerName = null;
        deathGetTimestamp = null;
        deathBuilderCtor = null;
        builderPlayerName = null;
        builderMainInventory = null;
        builderArmorInventory = null;
        builderOffHandInventory = null;
        builderAdditionalItems = null;
        builderEquipment = null;
        builderTimestamp = null;
        builderExperience = null;
        builderPosX = null;
        builderPosY = null;
        builderPosZ = null;
        builderDimension = null;
        builderModel = null;
        builderBuild = null;
        mainServerConfigField = null;
        cfgOnlyOwnerAccess = null;
        cfgCorpseDespawnTime = null;
        cfgCorpseForceDespawnTime = null;
        cfgCorpseSkeletonTime = null;
        cfgSpawnCorpseOnFace = null;
        cfgRenderEquipment = null;
        openCorpseGuiMethod = null;
        containerBaseClass = null;
        containerGetCorpse = null;
    }

    public static void resolve(ClassLoader loader) {
        if (resolved && loader == CorpseBinding.class.getClassLoader()) {
            return;
        }
        corpseEntityClass = load(CORPSE_ENTITY, loader);
        if (corpseEntityClass != null) {
            corpseLevelCtor = ctor(corpseEntityClass, Level.class);
            corpseDeathField = field(corpseEntityClass, "death");
            getDeath = method(corpseEntityClass, "getDeath");
            setCorpseUUID = method(corpseEntityClass, "setCorpseUUID", UUID.class);
            getCorpseUUID = method(corpseEntityClass, "getCorpseUUID");
            setCorpseName = method(corpseEntityClass, "setCorpseName", String.class);
            getCorpseName = method(corpseEntityClass, "getCorpseName");
            setEquipment = method(corpseEntityClass, "setEquipment", NonNullList.class);
            getEquipment = method(corpseEntityClass, "getEquipment");
            setCorpseModel = method(corpseEntityClass, "setCorpseModel", byte.class);
            isSkeleton = method(corpseEntityClass, "isSkeleton");
            setIsSkeleton = method(corpseEntityClass, "setIsSkeleton", boolean.class);
            isEmpty = method(corpseEntityClass, "isEmpty");
            corpseAgeField = field(corpseEntityClass, "age");
            corpseEmptyAgeField = field(corpseEntityClass, "emptyAge");
        }

        deathClass = load(DEATH_CLASS, loader);
        if (deathClass != null) {
            deathFromNbt = method(deathClass, "fromNBT", CompoundTag.class);
            deathGetMainInventory = method(deathClass, "getMainInventory");
            deathGetArmorInventory = method(deathClass, "getArmorInventory");
            deathGetOffHandInventory = method(deathClass, "getOffHandInventory");
            deathGetAdditionalItems = method(deathClass, "getAdditionalItems");
            deathGetEquipment = method(deathClass, "getEquipment");
            deathGetPlayerUUID = method(deathClass, "getPlayerUUID");
            deathGetPlayerName = method(deathClass, "getPlayerName");
            deathGetTimestamp = method(deathClass, "getTimestamp");
        }

        Class<?> builderClass = load(DEATH_BUILDER_CLASS, loader);
        if (builderClass != null) {
            deathBuilderCtor = ctor(builderClass, UUID.class, UUID.class);
            builderPlayerName = method(builderClass, "playerName", String.class);
            builderMainInventory = method(builderClass, "mainInventory", NonNullList.class);
            builderArmorInventory = method(builderClass, "armorInventory", NonNullList.class);
            builderOffHandInventory = method(builderClass, "offHandInventory", NonNullList.class);
            builderAdditionalItems = method(builderClass, "additionalItems", NonNullList.class);
            builderEquipment = method(builderClass, "equipment", NonNullList.class);
            builderTimestamp = method(builderClass, "timestamp", long.class);
            builderExperience = method(builderClass, "experience", int.class);
            builderPosX = method(builderClass, "posX", double.class);
            builderPosY = method(builderClass, "posY", double.class);
            builderPosZ = method(builderClass, "posZ", double.class);
            builderDimension = method(builderClass, "dimension", String.class);
            builderModel = method(builderClass, "model", byte.class);
            builderBuild = method(builderClass, "build");
        }

        Class<?> mainClass = load(MAIN_CLASS, loader);
        if (mainClass != null) {
            mainServerConfigField = field(mainClass, "SERVER_CONFIG");
        }
        Class<?> serverCfgClass = load(SERVER_CONFIG_CLASS, loader);
        if (serverCfgClass != null) {
            cfgOnlyOwnerAccess = field(serverCfgClass, "onlyOwnerAccess");
            cfgCorpseDespawnTime = field(serverCfgClass, "corpseDespawnTime");
            cfgCorpseForceDespawnTime = field(serverCfgClass, "corpseForceDespawnTime");
            cfgCorpseSkeletonTime = field(serverCfgClass, "corpseSkeletonTime");
            cfgSpawnCorpseOnFace = field(serverCfgClass, "spawnCorpseOnFace");
            cfgRenderEquipment = field(serverCfgClass, "renderEquipment");
        }

        Class<?> guisClass = load(GUIS_CLASS, loader);
        if (guisClass != null && corpseEntityClass != null) {
            openCorpseGuiMethod = method(guisClass, "openCorpseGUI", ServerPlayer.class, corpseEntityClass);
        }

        containerBaseClass = load(CONTAINER_BASE_CLASS, loader);
        if (containerBaseClass != null) {
            containerGetCorpse = method(containerBaseClass, "getCorpse");
        }

        resolved = true;
    }

    public static boolean isAvailable() {
        resolve();
        return hasCoreHandles();
    }

    public static boolean isCorpseEntity(Entity entity) {
        resolve();
        return entity != null && corpseEntityClass != null && corpseEntityClass.isInstance(entity);
    }

    public static boolean isCorpseContainer(AbstractContainerMenu menu) {
        resolve();
        return menu != null && containerBaseClass != null && containerBaseClass.isInstance(menu);
    }

    public static Entity getCorpseFromContainer(AbstractContainerMenu menu) {
        resolve();
        if (!isCorpseContainer(menu) || containerGetCorpse == null) {
            return null;
        }
        try {
            Object result = containerGetCorpse.invoke(menu);
            return result instanceof Entity entity ? entity : null;
        } catch (Throwable t) {
            warnOnce("getCorpseFromContainer", t);
            return null;
        }
    }

    public static Object createDeath(
            UUID villagerUuid,
            String villagerName,
            NonNullList<ItemStack> mainInventory,
            NonNullList<ItemStack> armorInventory,
            NonNullList<ItemStack> offHandInventory,
            NonNullList<ItemStack> additionalItems,
            NonNullList<ItemStack> equipment,
            double x,
            double y,
            double z,
            String dimension,
            long timestamp) {
        resolve();
        if (deathBuilderCtor == null || builderBuild == null) {
            return null;
        }
        try {
            Object builder = deathBuilderCtor.newInstance(villagerUuid, UUID.randomUUID());
            if (builderPlayerName != null) builderPlayerName.invoke(builder, villagerName);
            if (builderMainInventory != null) builderMainInventory.invoke(builder, mainInventory);
            if (builderArmorInventory != null) builderArmorInventory.invoke(builder, armorInventory);
            if (builderOffHandInventory != null) builderOffHandInventory.invoke(builder, offHandInventory);
            if (builderAdditionalItems != null) builderAdditionalItems.invoke(builder, additionalItems);
            if (builderEquipment != null) builderEquipment.invoke(builder, equipment);
            if (builderTimestamp != null) builderTimestamp.invoke(builder, timestamp);
            if (builderExperience != null) builderExperience.invoke(builder, 0);
            if (builderPosX != null) builderPosX.invoke(builder, x);
            if (builderPosY != null) builderPosY.invoke(builder, y);
            if (builderPosZ != null) builderPosZ.invoke(builder, z);
            if (builderDimension != null) builderDimension.invoke(builder, dimension);
            if (builderModel != null) builderModel.invoke(builder, (byte) 0);
            return builderBuild.invoke(builder);
        } catch (Throwable t) {
            warnOnce("createDeath", t);
            return null;
        }
    }

    public static Entity createCorpseEntity(
            Level level,
            Object death,
            UUID villagerUuid,
            String villagerName,
            NonNullList<ItemStack> equipment,
            double x,
            double y,
            double z,
            float yRot) {
        resolve();
        if (corpseLevelCtor == null || death == null || corpseDeathField == null) {
            return null;
        }
        try {
            Entity corpse = (Entity) corpseLevelCtor.newInstance(level);
            corpseDeathField.set(corpse, death);
            if (setCorpseUUID != null) setCorpseUUID.invoke(corpse, villagerUuid);
            if (setCorpseName != null) setCorpseName.invoke(corpse, villagerName);
            if (setEquipment != null) setEquipment.invoke(corpse, equipment);
            if (setCorpseModel != null) setCorpseModel.invoke(corpse, (byte) 0);
            double clampedY = Math.max(y, level.getMinBuildHeight());
            corpse.setPos(x, clampedY, z);
            corpse.setYRot(yRot);
            return corpse;
        } catch (Throwable t) {
            warnOnce("createCorpseEntity", t);
            return null;
        }
    }

    public static Object getDeath(Entity corpse) {
        resolve();
        if (!isCorpseEntity(corpse) || getDeath == null) {
            return null;
        }
        try {
            return getDeath.invoke(corpse);
        } catch (Throwable t) {
            warnOnce("getDeath", t);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public static NonNullList<ItemStack> getCorpseEquipment(Entity corpse) {
        resolve();
        if (!isCorpseEntity(corpse) || getEquipment == null) {
            return NonNullList.create();
        }
        try {
            Object list = getEquipment.invoke(corpse);
            return list instanceof NonNullList<?> nnl ? (NonNullList<ItemStack>) nnl : NonNullList.create();
        } catch (Throwable t) {
            warnOnce("getCorpseEquipment", t);
            return NonNullList.create();
        }
    }

    public static void setCorpseEquipment(Entity corpse, NonNullList<ItemStack> equipment) {
        resolve();
        if (!isCorpseEntity(corpse) || setEquipment == null || equipment == null) {
            return;
        }
        try {
            setEquipment.invoke(corpse, equipment);
        } catch (Throwable t) {
            warnOnce("setCorpseEquipment", t);
        }
    }

    public static boolean isSkeleton(Entity corpse) {
        resolve();
        if (!isCorpseEntity(corpse) || isSkeleton == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isSkeleton.invoke(corpse));
        } catch (Throwable t) {
            warnOnce("isSkeleton", t);
            return false;
        }
    }

    public static void setSkeleton(Entity corpse, boolean skeleton) {
        resolve();
        if (!isCorpseEntity(corpse) || setIsSkeleton == null) {
            return;
        }
        try {
            setIsSkeleton.invoke(corpse, skeleton);
        } catch (Throwable t) {
            warnOnce("setSkeleton", t);
        }
    }

    public static boolean isEmpty(Entity corpse) {
        resolve();
        if (!isCorpseEntity(corpse) || isEmpty == null) {
            return true;
        }
        try {
            return Boolean.TRUE.equals(isEmpty.invoke(corpse));
        } catch (Throwable t) {
            warnOnce("isEmpty", t);
            return true;
        }
    }

    public static void syncNativeAges(Entity corpse, int age, int emptyAge) {
        resolve();
        if (!isCorpseEntity(corpse)) {
            return;
        }
        try {
            if (corpseAgeField != null) {
                corpseAgeField.setInt(corpse, age);
            }
            if (corpseEmptyAgeField != null) {
                corpseEmptyAgeField.setInt(corpse, emptyAge);
            }
        } catch (Throwable t) {
            warnOnce("syncNativeAges", t);
        }
    }

    public static Optional<UUID> getCorpseUuid(Entity corpse) {
        resolve();
        if (!isCorpseEntity(corpse) || getCorpseUUID == null) {
            return Optional.empty();
        }
        try {
            Object val = getCorpseUUID.invoke(corpse);
            if (val instanceof Optional<?> opt && opt.isPresent() && opt.get() instanceof UUID id) {
                return Optional.of(id);
            }
            return Optional.empty();
        } catch (Throwable t) {
            warnOnce("getCorpseUuid", t);
            return Optional.empty();
        }
    }

    public static String getCorpseName(Entity corpse) {
        resolve();
        if (!isCorpseEntity(corpse) || getCorpseName == null) {
            return "";
        }
        try {
            Object val = getCorpseName.invoke(corpse);
            return val instanceof String s ? s : "";
        } catch (Throwable t) {
            warnOnce("getCorpseName", t);
            return "";
        }
    }

    @SuppressWarnings("unchecked")
    public static NonNullList<ItemStack> deathList(Object death, String which) {
        resolve();
        if (death == null) {
            return NonNullList.create();
        }
        Method m = switch (which) {
            case "main" -> deathGetMainInventory;
            case "armor" -> deathGetArmorInventory;
            case "offhand" -> deathGetOffHandInventory;
            case "additional" -> deathGetAdditionalItems;
            case "equipment" -> deathGetEquipment;
            default -> null;
        };
        if (m == null) {
            return NonNullList.create();
        }
        try {
            Object res = m.invoke(death);
            return res instanceof NonNullList<?> nnl ? (NonNullList<ItemStack>) nnl : NonNullList.create();
        } catch (Throwable t) {
            warnOnce("deathList:" + which, t);
            return NonNullList.create();
        }
    }

    public static boolean openCorpseGui(ServerPlayer player, Entity corpse) {
        resolve();
        if (player == null || !isCorpseEntity(corpse) || openCorpseGuiMethod == null) {
            return false;
        }
        try {
            openCorpseGuiMethod.invoke(null, player, corpse);
            return true;
        } catch (Throwable t) {
            warnOnce("openCorpseGui", t);
            return false;
        }
    }

    public static CorpseConfigSnapshot serverConfig() {
        resolve();
        if (mainServerConfigField == null) {
            return CorpseConfigSnapshot.DEFAULTS;
        }
        try {
            Object cfg = mainServerConfigField.get(null);
            if (cfg == null) {
                return CorpseConfigSnapshot.DEFAULTS;
            }
            return new CorpseConfigSnapshot(
                    readBool(cfg, cfgOnlyOwnerAccess, CorpseConfigSnapshot.DEFAULTS.onlyOwnerAccess()),
                    readInt(cfg, cfgCorpseSkeletonTime, CorpseConfigSnapshot.DEFAULTS.skeletonTime()),
                    readInt(cfg, cfgCorpseDespawnTime, CorpseConfigSnapshot.DEFAULTS.emptyDespawnTime()),
                    readInt(cfg, cfgCorpseForceDespawnTime, CorpseConfigSnapshot.DEFAULTS.forceDespawnTime()),
                    readBool(cfg, cfgSpawnCorpseOnFace, CorpseConfigSnapshot.DEFAULTS.spawnOnFace()),
                    readBool(cfg, cfgRenderEquipment, CorpseConfigSnapshot.DEFAULTS.renderEquipment())
            );
        } catch (Throwable t) {
            warnOnce("serverConfig", t);
            return CorpseConfigSnapshot.DEFAULTS;
        }
    }

    public static boolean allCoreMembersBound() {
        resolve();
        return corpseEntityClass != null
                && corpseLevelCtor != null
                && corpseDeathField != null
                && getDeath != null
                && setCorpseUUID != null
                && getCorpseUUID != null
                && setCorpseName != null
                && getCorpseName != null
                && setEquipment != null
                && getEquipment != null
                && setCorpseModel != null
                && isSkeleton != null
                && setIsSkeleton != null
                && isEmpty != null
                && corpseAgeField != null
                && corpseEmptyAgeField != null
                && deathClass != null
                && deathFromNbt != null
                && deathGetMainInventory != null
                && deathGetArmorInventory != null
                && deathGetOffHandInventory != null
                && deathGetAdditionalItems != null
                && deathGetEquipment != null
                && deathBuilderCtor != null
                && builderBuild != null
                && mainServerConfigField != null
                && cfgOnlyOwnerAccess != null
                && cfgCorpseDespawnTime != null
                && cfgCorpseForceDespawnTime != null
                && cfgCorpseSkeletonTime != null
                && cfgSpawnCorpseOnFace != null
                && cfgRenderEquipment != null
                && openCorpseGuiMethod != null
                && containerBaseClass != null
                && containerGetCorpse != null;
    }

    private static boolean readBool(Object cfg, Field f, boolean fallback) {
        if (f == null) return fallback;
        try {
            Object val = f.get(cfg);
            if (val instanceof ForgeConfigSpec.BooleanValue bv) {
                Boolean b = bv.get();
                return b == null ? fallback : b;
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static int readInt(Object cfg, Field f, int fallback) {
        if (f == null) return fallback;
        try {
            Object val = f.get(cfg);
            if (val instanceof ForgeConfigSpec.IntValue iv) {
                Integer i = iv.get();
                return i == null ? fallback : i;
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private static Class<?> load(String name, ClassLoader loader) {
        try {
            return Class.forName(name, false, loader);
        } catch (Throwable t) {
            if (WARNED.add("load:" + name)) {
                McaCorpses.LOGGER.warn("CorpseBinding failed to load '{}' with loader {}: {}", name, loader, t.toString());
            }
            return null;
        }
    }

    private static Constructor<?> ctor(Class<?> owner, Class<?>... params) {
        if (owner == null) return null;
        try {
            Constructor<?> c = owner.getDeclaredConstructor(params);
            c.setAccessible(true);
            return c;
        } catch (Throwable t) {
            if (WARNED.add("ctor:" + owner.getName())) {
                McaCorpses.LOGGER.warn("CorpseBinding failed to find constructor on {}: {}", owner.getName(), t.toString());
            }
            return null;
        }
    }

    private static Method method(Class<?> owner, String name, Class<?>... params) {
        if (owner == null || (params != null && java.util.Arrays.stream(params).anyMatch(p -> p == null))) {
            return null;
        }
        try {
            Method m = owner.getMethod(name, params);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException e) {
            try {
                Method m = owner.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (Throwable t) {
                if (WARNED.add("method:" + owner.getName() + "." + name)) {
                    McaCorpses.LOGGER.warn("CorpseBinding failed to find method {}.{}: {}", owner.getName(), name, t.toString());
                }
                return null;
            }
        } catch (Throwable t) {
            if (WARNED.add("method:" + owner.getName() + "." + name)) {
                McaCorpses.LOGGER.warn("CorpseBinding failed to inspect method {}.{}: {}", owner.getName(), name, t.toString());
            }
            return null;
        }
    }

    private static Field field(Class<?> owner, String name) {
        if (owner == null) return null;
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException ignored) {
            return null;
        }
    }

    private static void warnOnce(String key, Throwable t) {
        if (WARNED.add(key)) {
            McaCorpses.LOGGER.warn("CorpseBinding call '{}' failed; degrading safely.", key, t);
        }
    }
}
