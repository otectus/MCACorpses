package dev.otectus.mcacorpses.mca;

import dev.otectus.mcacorpses.McaCorpses;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sole class in MCA: Corpses allowed to name MCA Reborn's Java package roots as strings.
 * Probes all four MCA package layouts (`forge.net.conczin.mca`, `forge.net.mca`, `net.conczin.mca`,
 * `net.mca`) and binds only MCA's own unobfuscated members.
 */
public final class McaBinding {

    private static final String[] PACKAGE_ROOTS = {
            "forge.net.conczin.mca", "forge.net.mca", "net.conczin.mca", "net.mca"
    };

    private static volatile boolean resolved;
    private static volatile String packageRoot;
    private static volatile Class<?> villagerClass;
    private static volatile Class<?> zombieVillagerClass;
    private static volatile Class<?> villagerLikeClass;

    private static volatile Method getVillagerBrain;
    private static volatile Method getArmorWear;
    private static volatile Method getResidency;
    private static volatile Method getHomeVillage;
    private static volatile Method getVillageId;
    private static volatile Method getVillageName;
    private static volatile Method findNearestVillage;
    private static volatile Method isHostile;
    private static volatile Method getClothes;
    private static volatile Method setClothes;
    private static volatile Field zombieInventoryField;

    private static volatile Method familyTreeGet;
    private static volatile Method familyTreeGetOrEmpty;
    private static volatile Method familyTreeNodeIsDeceased;
    private static volatile Method familyTreeNodeSetDeceased;

    private static volatile Method graveyardGet;
    private static volatile Method graveyardFindAll;
    private static volatile Class<?> tombstoneDataClass;
    private static volatile Field tombstoneEntityDataField;
    private static volatile Field entityDataNbtField;
    private static volatile Method tombstoneSetEntity;

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    public record VillageRef(int id, String name) {
    }

    private McaBinding() {
    }

    public static void resolve() {
        resolve(McaBinding.class.getClassLoader());
    }

    /** Test-only: clears cached reflective handles before probing another jar. */
    public static void resetForProbe() {
        resolved = false;
        packageRoot = null;
        villagerClass = null;
        zombieVillagerClass = null;
        villagerLikeClass = null;
        getVillagerBrain = null;
        getArmorWear = null;
        getResidency = null;
        getHomeVillage = null;
        getVillageId = null;
        getVillageName = null;
        findNearestVillage = null;
        isHostile = null;
        getClothes = null;
        setClothes = null;
        zombieInventoryField = null;
        familyTreeGet = null;
        familyTreeGetOrEmpty = null;
        familyTreeNodeIsDeceased = null;
        familyTreeNodeSetDeceased = null;
        graveyardGet = null;
        graveyardFindAll = null;
        tombstoneDataClass = null;
        tombstoneEntityDataField = null;
        entityDataNbtField = null;
        tombstoneSetEntity = null;
    }

    /** Exposed for isolated URLClassLoader probe tests across all shipped MCA jars. */
    public static void resolve(ClassLoader loader) {
        if (resolved && loader == McaBinding.class.getClassLoader()) {
            return;
        }
        String foundRoot = null;
        Class<?> foundVillager = null;
        for (String root : PACKAGE_ROOTS) {
            try {
                foundVillager = Class.forName(root + ".entity.VillagerEntityMCA", false, loader);
                foundRoot = root;
                break;
            } catch (ClassNotFoundException ignored) {
            }
        }
        packageRoot = foundRoot;
        villagerClass = foundVillager;
        if (foundRoot == null || foundVillager == null) {
            resolved = true;
            return;
        }

        zombieVillagerClass = load(foundRoot + ".entity.ZombieVillagerEntityMCA", loader);
        villagerLikeClass = load(foundRoot + ".entity.VillagerLike", loader);

        getVillagerBrain = method(foundVillager, "getVillagerBrain");
        if (getVillagerBrain != null) {
            getArmorWear = method(getVillagerBrain.getReturnType(), "getArmorWear");
        }
        getResidency = method(foundVillager, "getResidency");
        if (getResidency != null) {
            getHomeVillage = method(getResidency.getReturnType(), "getHomeVillage");
        }
        Class<?> villageClass = load(foundRoot + ".server.world.data.Village", loader);
        if (villageClass != null) {
            getVillageId = method(villageClass, "getId");
            getVillageName = method(villageClass, "getName");
            findNearestVillage = method(villageClass, "findNearest", Entity.class);
        }
        isHostile = method(foundVillager, "isHostile");

        Class<?> clothesTarget = villagerLikeClass != null ? villagerLikeClass : foundVillager;
        getClothes = method(clothesTarget, "getClothes");
        setClothes = method(clothesTarget, "setClothes", String.class);

        if (zombieVillagerClass != null) {
            zombieInventoryField = field(zombieVillagerClass, "inventory");
        }

        Class<?> familyTreeClass = load(foundRoot + ".server.world.data.FamilyTree", loader);
        if (familyTreeClass != null) {
            familyTreeGet = method(familyTreeClass, "get", ServerLevel.class);
            familyTreeGetOrEmpty = method(familyTreeClass, "getOrEmpty", UUID.class);
        }
        Class<?> familyTreeNodeClass = load(foundRoot + ".server.world.data.FamilyTreeNode", loader);
        if (familyTreeNodeClass != null) {
            familyTreeNodeIsDeceased = method(familyTreeNodeClass, "isDeceased");
            familyTreeNodeSetDeceased = method(familyTreeNodeClass, "setDeceased", boolean.class);
        }

        Class<?> graveyardClass = load(foundRoot + ".server.world.data.GraveyardManager", loader);
        if (graveyardClass != null) {
            graveyardGet = method(graveyardClass, "get", ServerLevel.class);
            graveyardFindAll = method(graveyardClass, "findAll", AABB.class, boolean.class, boolean.class);
        }
        tombstoneDataClass = load(foundRoot + ".block.TombstoneBlock$Data", loader);
        if (tombstoneDataClass != null) {
            tombstoneEntityDataField = field(tombstoneDataClass, "entityData");
            tombstoneSetEntity = method(tombstoneDataClass, "setEntity", Entity.class);
        }
        Class<?> entityDataClass = load(foundRoot + ".block.TombstoneBlock$Data$EntityData", loader);
        if (entityDataClass != null) {
            entityDataNbtField = field(entityDataClass, "nbt");
        }

        resolved = true;
    }

    public static boolean isAvailable() {
        resolve();
        return villagerClass != null;
    }

    public static String packageRoot() {
        resolve();
        return packageRoot;
    }

    public static boolean isMcaVillagerInstance(Entity entity) {
        resolve();
        return villagerClass != null && villagerClass.isInstance(entity);
    }

    public static boolean isMcaZombieVillagerInstance(Entity entity) {
        resolve();
        return zombieVillagerClass != null && zombieVillagerClass.isInstance(entity);
    }

    public static boolean wearsArmor(Entity entity) {
        resolve();
        if (entity == null || !isMcaVillagerInstance(entity) || getVillagerBrain == null || getArmorWear == null) {
            return false;
        }
        try {
            Object brain = getVillagerBrain.invoke(entity);
            return brain != null && Boolean.TRUE.equals(getArmorWear.invoke(brain));
        } catch (Throwable t) {
            warnOnce("wearsArmor", t);
            return false;
        }
    }

    public static boolean isHostile(Entity entity) {
        resolve();
        if (entity == null || !isMcaVillagerInstance(entity) || isHostile == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isHostile.invoke(entity));
        } catch (Throwable t) {
            warnOnce("isHostile", t);
            return false;
        }
    }

    public static Container zombieInventory(Entity zombieVillager) {
        resolve();
        if (zombieVillager == null || !isMcaZombieVillagerInstance(zombieVillager) || zombieInventoryField == null) {
            return null;
        }
        try {
            Object inv = zombieInventoryField.get(zombieVillager);
            return inv instanceof Container container ? container : null;
        } catch (Throwable t) {
            warnOnce("zombieInventory", t);
            return null;
        }
    }

    public static Optional<VillageRef> homeVillage(Entity entity) {
        resolve();
        if (entity == null || !isMcaVillagerInstance(entity) || getResidency == null || getHomeVillage == null) {
            return Optional.empty();
        }
        try {
            Object residency = getResidency.invoke(entity);
            if (residency == null) {
                return Optional.empty();
            }
            Object opt = getHomeVillage.invoke(residency);
            return extractVillageRef(opt);
        } catch (Throwable t) {
            warnOnce("homeVillage", t);
            return Optional.empty();
        }
    }

    public static Optional<VillageRef> nearestVillage(Entity anchor) {
        resolve();
        if (anchor == null || findNearestVillage == null) {
            return Optional.empty();
        }
        try {
            Object opt = findNearestVillage.invoke(null, anchor);
            return extractVillageRef(opt);
        } catch (Throwable t) {
            warnOnce("nearestVillage", t);
            return Optional.empty();
        }
    }

    private static Optional<VillageRef> extractVillageRef(Object optionalVillage) throws Throwable {
        if (!(optionalVillage instanceof Optional<?> opt) || opt.isEmpty()) {
            return Optional.empty();
        }
        Object village = opt.get();
        if (getVillageId == null || getVillageName == null) {
            return Optional.empty();
        }
        int id = (int) getVillageId.invoke(village);
        String name = (String) getVillageName.invoke(village);
        return Optional.of(new VillageRef(id, name == null ? "" : name));
    }

    public static String getClothes(Entity entity) {
        resolve();
        if (entity == null || getClothes == null || !getClothes.getDeclaringClass().isInstance(entity)) {
            return null;
        }
        try {
            Object value = getClothes.invoke(entity);
            return value instanceof String s ? s : null;
        } catch (Throwable t) {
            warnOnce("getClothes", t);
            return null;
        }
    }

    public static boolean setClothes(Entity entity, String clothes) {
        resolve();
        if (entity == null || clothes == null || setClothes == null || !setClothes.getDeclaringClass().isInstance(entity)) {
            return false;
        }
        try {
            setClothes.invoke(entity, clothes);
            return true;
        } catch (Throwable t) {
            warnOnce("setClothes", t);
            return false;
        }
    }

    /**
     * Checks whether MCA's FamilyTree currently records {@code villagerUuid} as deceased.
     * Returns empty if the node is not found or FamilyTree cannot be queried.
     */
    public static Optional<Boolean> isDeceasedInFamilyTree(ServerLevel level, UUID villagerUuid) {
        resolve();
        if (level == null || villagerUuid == null || familyTreeGet == null || familyTreeGetOrEmpty == null
                || familyTreeNodeIsDeceased == null) {
            return Optional.empty();
        }
        try {
            Object tree = familyTreeGet.invoke(null, level);
            if (tree == null) {
                return Optional.empty();
            }
            Object optNode = familyTreeGetOrEmpty.invoke(tree, villagerUuid);
            if (!(optNode instanceof Optional<?> opt) || opt.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(Boolean.TRUE.equals(familyTreeNodeIsDeceased.invoke(opt.get())));
        } catch (Throwable t) {
            warnOnce("isDeceasedInFamilyTree", t);
            return Optional.empty();
        }
    }

    public static boolean setDeceasedInFamilyTree(ServerLevel level, UUID villagerUuid, boolean deceased) {
        resolve();
        if (level == null || villagerUuid == null || familyTreeGet == null || familyTreeGetOrEmpty == null
                || familyTreeNodeSetDeceased == null) {
            return false;
        }
        try {
            Object tree = familyTreeGet.invoke(null, level);
            if (tree == null) {
                return false;
            }
            Object optNode = familyTreeGetOrEmpty.invoke(tree, villagerUuid);
            if (!(optNode instanceof Optional<?> opt) || opt.isEmpty()) {
                return false;
            }
            familyTreeNodeSetDeceased.invoke(opt.get(), deceased);
            return true;
        } catch (Throwable t) {
            warnOnce("setDeceasedInFamilyTree", t);
            return false;
        }
    }

    /**
     * Searches nearby filled MCA tombstones and clears any holding {@code villagerUuid} so the
     * revived villager cannot also be resurrected a second time from a village grave.
     */
    public static int clearMatchingTombstones(ServerLevel level, BlockPos center, UUID villagerUuid, int radius) {
        resolve();
        if (level == null || center == null || villagerUuid == null || graveyardGet == null
                || graveyardFindAll == null || tombstoneDataClass == null || tombstoneEntityDataField == null
                || entityDataNbtField == null || tombstoneSetEntity == null) {
            return 0;
        }
        int cleared = 0;
        try {
            Object graveyard = graveyardGet.invoke(null, level);
            if (graveyard == null) {
                return 0;
            }
            AABB box = new AABB(center).inflate(radius);
            Object rawList = graveyardFindAll.invoke(graveyard, box, false, true);
            if (!(rawList instanceof List<?> positions)) {
                return 0;
            }
            for (Object item : positions) {
                if (!(item instanceof BlockPos pos)) {
                    continue;
                }
                BlockEntity be = level.getBlockEntity(pos);
                if (be == null || !tombstoneDataClass.isInstance(be)) {
                    continue;
                }
                Object optData = tombstoneEntityDataField.get(be);
                if (!(optData instanceof Optional<?> opt) || opt.isEmpty()) {
                    continue;
                }
                Object nbtObj = entityDataNbtField.get(opt.get());
                if (nbtObj instanceof CompoundTag tag && tag.hasUUID("UUID")
                        && villagerUuid.equals(tag.getUUID("UUID"))) {
                    tombstoneSetEntity.invoke(be, new Object[]{null});
                    cleared++;
                }
            }
        } catch (Throwable t) {
            warnOnce("clearMatchingTombstones", t);
        }
        return cleared;
    }

    /** Used by McaBindingProbeTest to assert all core handles resolved. */
    public static boolean allCoreMembersBound() {
        resolve();
        return villagerClass != null
                && zombieVillagerClass != null
                && getVillagerBrain != null
                && getArmorWear != null
                && getResidency != null
                && getHomeVillage != null
                && getVillageId != null
                && getVillageName != null
                && findNearestVillage != null
                && isHostile != null
                && getClothes != null
                && setClothes != null
                && zombieInventoryField != null
                && familyTreeGet != null
                && familyTreeGetOrEmpty != null
                && familyTreeNodeIsDeceased != null
                && familyTreeNodeSetDeceased != null
                && graveyardGet != null
                && graveyardFindAll != null
                && tombstoneDataClass != null
                && tombstoneEntityDataField != null
                && entityDataNbtField != null
                && tombstoneSetEntity != null;
    }

    private static Class<?> load(String name, ClassLoader loader) {
        try {
            return Class.forName(name, false, loader);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    private static Method method(Class<?> owner, String name, Class<?>... params) {
        if (owner == null) {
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
            } catch (NoSuchMethodException ignored) {
                return null;
            }
        }
    }

    private static Field field(Class<?> owner, String name) {
        if (owner == null) {
            return null;
        }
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
            McaCorpses.LOGGER.warn("McaBinding call '{}' failed; degrading safely.", key, t);
        }
    }
}
