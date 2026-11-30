package dev.otectus.mcacorpses.mca;

import dev.otectus.mcacorpses.McaCorpses;
import dev.otectus.mcacorpses.util.ModIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/**
 * Registry-ID predicates for MCA Reborn entities, professions, and items.
 * Zero compile-time dependency on any MCA class.
 */
public final class McaEntities {

    public static final ResourceLocation MALE_VILLAGER = McaCorpses.location(ModIds.MCA, "male_villager");
    public static final ResourceLocation FEMALE_VILLAGER = McaCorpses.location(ModIds.MCA, "female_villager");
    public static final ResourceLocation MALE_ZOMBIE_VILLAGER = McaCorpses.location(ModIds.MCA, "male_zombie_villager");
    public static final ResourceLocation FEMALE_ZOMBIE_VILLAGER = McaCorpses.location(ModIds.MCA, "female_zombie_villager");
    public static final ResourceLocation STAFF_OF_LIFE = McaCorpses.location(ModIds.MCA, "staff_of_life");
    public static final ResourceLocation OUTLAW_PROFESSION = McaCorpses.location(ModIds.MCA, "outlaw");

    private static final Set<ResourceLocation> LIVING_VILLAGER_IDS = Set.of(MALE_VILLAGER, FEMALE_VILLAGER);
    private static final Set<ResourceLocation> ZOMBIE_VILLAGER_IDS = Set.of(MALE_ZOMBIE_VILLAGER, FEMALE_ZOMBIE_VILLAGER);

    private McaEntities() {
    }

    public static boolean isMcaLivingVillager(Entity entity) {
        if (entity == null) {
            return false;
        }
        ResourceLocation id = EntityType.getKey(entity.getType());
        return LIVING_VILLAGER_IDS.contains(id);
    }

    public static boolean isMcaZombieVillager(Entity entity) {
        if (entity == null) {
            return false;
        }
        ResourceLocation id = EntityType.getKey(entity.getType());
        return ZOMBIE_VILLAGER_IDS.contains(id);
    }

    public static boolean isMcaVillagerOrZombie(Entity entity) {
        return isMcaLivingVillager(entity) || isMcaZombieVillager(entity);
    }

    public static boolean isStaffOfLife(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return STAFF_OF_LIFE.equals(id);
    }

    public static boolean isOutlaw(Entity entity) {
        if (entity instanceof Villager villager) {
            ResourceLocation prof = BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession());
            if (OUTLAW_PROFESSION.equals(prof)) {
                return true;
            }
        }
        return McaBinding.isHostile(entity);
    }
}
